package app.daylight

import android.app.job.*
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

internal class Updates(private val app:Context, private val fetchLatest:()->String=Releases::latest) {
    val prefs=app.getSharedPreferences("updates",Context.MODE_PRIVATE)
    init {
        if(prefs.contains("key") || prefs.contains("enabled")) {
            prefs.edit().remove("key").remove("enabled").remove("last").remove("status").apply()
            runCatching { UpdateKey.clear() }
        }
    }

    private val scheduler get()=app.getSystemService(JobScheduler::class.java)
    companion object {
        private const val JOB=1420
        private val mutex=Mutex()
    }

    fun available():String? = prefs.getString("latest",null)?.takeIf { Releases.newer(it) }

    fun schedule() {
        if(scheduler.getPendingJob(JOB)!=null) return
        scheduler.schedule(JobInfo.Builder(JOB,ComponentName(app,UpdateJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(Releases.INTERVAL)
            .setPersisted(true).build())
    }

    enum class Result { OK, OFFLINE, INVALID, SKIPPED }

    suspend fun check(foreground:Boolean=false) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (!foreground && !Releases.due(System.currentTimeMillis(), prefs.getLong("last",0)))
                return@withLock Result.SKIPPED
            val result=try {
                val tag=fetchLatest()
                ensureActive()
                prefs.edit().putString("latest",tag).apply()
                Result.OK
            } catch(e:CancellationException) { throw e }
              catch(_:IOException) { Result.OFFLINE }
              catch(_:Exception) { Result.INVALID }
            val now=System.currentTimeMillis()
            prefs.edit().putString("status",result.name)
                .putLong("last",if(result==Result.OFFLINE) now-Releases.INTERVAL+3600000 else now).apply()
            result
        }
    }


}

class UpdateJob:JobService() {
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var running:Job?=null
    override fun onStartJob(params:JobParameters):Boolean {
        running=scope.launch {
            val result=Updates(applicationContext).check()
            if(isActive) jobFinished(params,result==Updates.Result.OFFLINE)
        }
        return true
    }
    override fun onStopJob(params:JobParameters):Boolean {
        running?.cancel()
        return true
    }
    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
