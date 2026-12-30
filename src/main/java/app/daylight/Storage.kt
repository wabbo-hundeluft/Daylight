package app.daylight

import android.app.WallpaperManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.util.UUID
import kotlin.math.*

data class Paper(val folder: File, val title: String, val schedule: Schedule, val place: Place? = null, val crop: Crop = Crop()) {
    fun image(i: Int) = File(folder, "$i.jpg")
    fun encode(): String = JSONObject().apply {
        put("id",folder.name)
        put("title",title)
        put("zoom",crop.zoom.toDouble())
        put("cx",crop.cx.toDouble())
        put("cy",crop.cy.toDouble())
        put("mode",schedule.mode.name)
        put("light",schedule.light)
        put("dark",schedule.dark)
        put("keys",JSONArray().apply {
            schedule.keys.forEach { put(JSONArray(listOf(it.index,it.value,it.azimuth,it.legacyAppearance ?: -1))) }
        })
        place?.let { put("lat",it.lat); put("lon",it.lon) }
    }.toString()

    companion object {
        fun decode(root: File, raw: String): Paper = with(JSONObject(raw)) {
            val data = getJSONArray("keys")
            val keys = List(data.length()) { i ->
                with(data.getJSONArray(i)) { Key(getInt(0),getDouble(1),getDouble(2),optInt(3,-1).takeIf { it >= 0 }) }
            }
            val s = Schedule(Mode.valueOf(getString("mode")),keys,
                optInt("light",-1).takeIf { it >= 0 },optInt("dark",-1).takeIf { it >= 0 })
            Paper(File(root, getString("id")),getString("title"),s,
                if (has("lat")) Place(getDouble("lat"),getDouble("lon")) else null,
                Crop(optDouble("zoom",1.0).toFloat(),optDouble("cx",0.5).toFloat(),optDouble("cy",0.5).toFloat()))
        }
    }
}

fun Context.nightMode() = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

class Storage(private val ctx: Context) {
    private val root = File(ctx.filesDir,"pictures").apply { mkdirs() }
    val prefs = ctx.getSharedPreferences("paper",Context.MODE_PRIVATE)
    val manager get() = WallpaperManager.getInstance(ctx)
    private fun systemId() = runCatching { manager.getWallpaperId(WallpaperManager.FLAG_SYSTEM) }.getOrDefault(-1)

    fun active(): Boolean {
        // Older Android versions may hide WallpaperInfo. Never request QUERY_ALL_PACKAGES.
        if (android.os.Build.VERSION.SDK_INT < 34 && DayService.bound > 0) return true
        return runCatching {
        manager.wallpaperInfo?.packageName == ctx.packageName ||
            (android.os.Build.VERSION.SDK_INT >= 34 &&
                manager.getWallpaperInfo(WallpaperManager.FLAG_LOCK)?.packageName == ctx.packageName)
        }.getOrDefault(false)
    }

    fun begin(paper: Paper) {
        prefs.edit().putString("pending",paper.encode()).putBoolean("wasActive",active())
            .putInt("previousId",systemId()).apply()
    }

    // Some OEM pickers do not report RESULT_OK. A new component or a changed
    // wallpaper ID can confirm the switch, including after process recreation.
    fun confirmed(resultOk: Boolean): Boolean {
        if (!active()) return false
        val before = prefs.getInt("previousId",-1)
        val after = systemId()
        return resultOk || !prefs.getBoolean("wasActive",true) ||
            (before > 0 && after > 0 && before != after &&
                runCatching { manager.wallpaperInfo?.packageName == ctx.packageName }.getOrDefault(false))
    }

    private val cache = mutableMapOf<String, Pair<String,Paper>>()

    @Synchronized fun get(key: String): Paper? {
        val raw = prefs.getString(key,null)
        if (raw == null) {
            cache.remove(key)
            return null
        }
        cache[key]?.let { if (it.first == raw) return it.second }
        val paper = runCatching { Paper.decode(root,raw) }.getOrNull() ?: return null
        cache[key] = raw to paper
        return paper
    }
    private fun saved(p:Paper)="saved."+p.folder.name

    fun library():List<Paper> {
        val all=prefs.all
        return all.keys.filter { it.startsWith("saved.") }
            .sortedByDescending { all["added."+it.removePrefix("saved.")] as? Long ?: 0L }
            .mapNotNull { get(it) }.filter { it.folder.isDirectory }
    }

    fun collect(p:Paper) {
        if(prefs.contains(saved(p))) return
        prefs.edit().putString(saved(p),p.encode())
            .putLong("added."+p.folder.name,System.currentTimeMillis()).apply()
    }

    fun forget(p:Paper):Boolean {
        if(listOf("current","pending","preview").any { get(it)?.folder==p.folder }) return false
        prefs.edit().remove(saved(p)).remove("added."+p.folder.name).apply()
        get(saved(p)) // Drop the decoded metadata along with its key.
        return true
    }

    fun stage(p: Paper) {
        prefs.edit().putString("preview",p.encode()).apply()
    }
    fun adjustPending(original: Paper, crop:Crop) {
        if(get("pending")==original) prefs.edit().putString("pending",original.copy(crop=crop).encode()).apply()
    }
    fun finish(confirmed: Boolean) {
        val temp = get("pending")
        val edit = prefs.edit().remove("pending")
        if (confirmed && temp != null) {
            get("current")?.let(::collect)
            val data=temp.encode()
            edit.putString("current",data).putString(saved(temp),data).remove("preview")
            if(!prefs.contains(saved(temp))) edit.putLong("added."+temp.folder.name,System.currentTimeMillis())
        }
        edit.apply()
        if (confirmed) clean()
    }
    fun discard() {
        prefs.edit().remove("preview").remove("pending").apply()
        clean()
    }
    fun clean() {
        val keep = listOf("current","pending","preview").mapNotNull { get(it)?.folder }
        root.listFiles()?.filterNot { it in keep || prefs.contains("saved."+it.name) }?.forEach { it.deleteRecursively() }
    }

    suspend fun prepare(uri: Uri, progress:(Int,Int)->Unit = {_,_->}): Paper = withContext(Dispatchers.IO) {
        val dir = File(root,UUID.randomUUID().toString())
        val copy = File(dir,"source.heic")
        val resolver = ctx.contentResolver
        var success = false
        try {
            if (!dir.mkdir()) throw Problem(Issue.STORAGE)
            val title = runCatching {
                resolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull()?.substringBeforeLast('.')?.trim()?.take(128).orEmpty().ifBlank { "Wallpaper" }
            resolver.openInputStream(uri)?.use { input ->
                copy.outputStream().use { out ->
                    val buf = ByteArray(128*1024)
                    var size = 0L
                    while (true) {
                        ensureActive()
                        val n = input.read(buf)
                        if (n < 0) break
                        if (size % (4*1024*1024) < buf.size && dir.usableSpace < 32L*1024*1024)
                            throw Problem(Issue.STORAGE)
                        size += n
                        if (size > 1024L*1024*1024) throw Problem(Issue.STORAGE)
                        out.write(buf,0,n)
                    }
                }
            } ?: throw Problem(Issue.DAMAGED)
            val container = Heif.inspect(copy)
            val primary=RandomAccessFile(copy,"r").use {
                it.seek(container.primaryOffset)
                if (container.wide) it.readInt() else it.readUnsignedShort()
            }
            val paper = Paper(dir,title,container.schedule)
            val indices=paper.schedule.indices
            progress(0,indices.size)
            for ((position,index) in indices.withIndex()) {
                ensureActive()
                if (dir.usableSpace < 24L*1024*1024) throw Problem(Issue.STORAGE)
                container.pointAt(copy,index)
                val bitmap = decode(copy,container.grids[index])
                try {
                    ensureActive()
                    paper.image(index).outputStream().buffered().use {
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG,94,it)) throw Problem(Issue.STORAGE)
                    }
                } finally { bitmap.recycle() }
                progress(position+1,indices.size)
            }
            container.pointAt(copy,container.images.indexOf(primary))
            if(!copy.renameTo(File(dir,"original.heic"))) throw Problem(Issue.STORAGE)
            success = true
            paper
        } catch (e: CancellationException) { throw e }
        catch (e: Problem) { throw e }
        catch (e: OutOfMemoryError) { throw Problem(Issue.DECODE) }
        catch (e: Exception) {
            throw Problem(if (dir.usableSpace < 24L*1024*1024) Issue.STORAGE else Issue.DAMAGED)
        } finally {
            copy.delete()
            if (!success) dir.deleteRecursively()
        }
    }

    private suspend fun decode(copy: File, grid: TileGrid?): Bitmap {
        val limit = ctx.resources.displayMetrics.let { max(it.widthPixels,it.heightPixels).coerceIn(1920,3000) }
        if (grid?.preferSoftware==true) {
            try { return grid.render(copy,limit) }
            catch (e: CancellationException) { throw e }
            catch (_: LinkageError) { /* Platform-only ABI */ }
            catch (_: Exception) { /* Try the platform decoder below. */ }
        }
        return try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(copy)) { d, info, _ ->
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val w = info.size.width
                val h = info.size.height
                require(w.toLong()*h in 1..120_000_000L)
                // Preserve both edges for later reframing. Bound peak import memory.
                val scale = minOf(1.0,limit.toDouble()/h,sqrt(12_000_000.0/w/h))
                val width = (w*scale).roundToInt().coerceAtLeast(1)
                val height = (h*scale).roundToInt().coerceAtLeast(1)
                d.setTargetSize(width,height)
                d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            }
        } catch (e: Exception) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(copy.path)
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_IMAGE_WIDTH)?.toLongOrNull() ?: 0
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_IMAGE_HEIGHT)?.toLongOrNull() ?: 0
                if (w !in 1..10000 || h !in 1..10000 || w*h > 18_000_000L) throw Problem(Issue.DECODE)
                retriever.primaryImage ?: throw Problem(Issue.DECODE)
            } catch (failure: Exception) { throw Problem(Issue.DECODE) }
            finally { retriever.release() }
        }
    }
}
