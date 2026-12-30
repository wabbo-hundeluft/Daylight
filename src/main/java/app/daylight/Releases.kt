package app.daylight

import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

internal object Releases {
    const val REPO="wabbo-hundeluft/Daylight"
    const val INTERVAL=24L*60*60*1000
    private val pattern=Regex("""v?(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})\.(0|[1-9][0-9]{0,8})""")
    private fun parts(tag:String) = pattern.matchEntire(tag)?.groupValues?.drop(1)?.map { it.toInt() }

    fun newer(tag:String,installed:String=BuildConfig.VERSION_NAME):Boolean {
        val remote=parts(tag) ?: return false
        val local=parts(installed) ?: return false
        return remote.indices.firstOrNull { remote[it]!=local[it] }?.let { remote[it]>local[it] } ?: false
    }

    fun due(now:Long,last:Long) = last<=0L || now<last || now-last>=INTERVAL

    fun url(tag:String):String {
        require(parts(tag)!=null)
        return "https://github.com/$REPO/releases/tag/$tag"
    }

    fun parse(body:String):String {
        val release=JSONObject(body)
        val tag=release.getString("tag_name")
        require(parts(tag)!=null && !release.getBoolean("draft") && !release.getBoolean("prerelease"))
        val assets=release.getJSONArray("assets")
        require((0 until assets.length()).any {
            val file=assets.getJSONObject(it)
            file.optString("name")=="Daylight-${tag.removePrefix("v")}.apk" &&
                file.optString("state")=="uploaded" && file.optLong("size")>0
        })
        return tag
    }

    class AccessDenied: IOException()

    fun latest(token:String?):String {
        val connection=URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects=false
            connection.useCaches=false
            connection.connectTimeout=6000
            connection.readTimeout=8000
            connection.setRequestProperty("Accept","application/vnd.github+json")
            connection.setRequestProperty("User-Agent","Daylight-Android")
            if(token!=null) connection.setRequestProperty("Authorization","Bearer $token")
            when(val code=connection.responseCode) {
                200 -> return connection.inputStream.bufferedReader().use { reader ->
                    val buffer=CharArray(4096)
                    val body=StringBuilder()
                    while(true) {
                        val count=reader.read(buffer)
                        if(count<0) break
                        if(body.length+count>512*1024) throw IOException()
                        body.append(buffer,0,count)
                    }
                    parse(body.toString())
                }
                401,404 -> throw AccessDenied()
                403 -> if(connection.getHeaderField("X-RateLimit-Remaining")=="0") throw IOException() else throw AccessDenied()
                else -> throw IOException("HTTP $code")
            }
        } finally { connection.disconnect() }
    }
}
