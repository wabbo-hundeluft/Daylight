package app.daylight

import android.app.job.*
import android.content.ComponentName
import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

internal class Updates(private val app:Context) {
    val prefs=app.getSharedPreferences("updates",Context.MODE_PRIVATE)
    private val scheduler get()=app.getSystemService(JobScheduler::class.java)
    companion object {
        private const val JOB=1420
        private val mutex=Mutex()
    }

    fun available():String? = prefs.getString("latest",null)?.takeIf { Releases.newer(it) }

    fun schedule() {
        if(!enabled() || scheduler.getPendingJob(JOB)!=null) return
        scheduler.schedule(JobInfo.Builder(JOB,ComponentName(app,UpdateJob::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPeriodic(Releases.INTERVAL)
            .setPersisted(true).build())
    }

    enum class Result { OK, ACCESS, OFFLINE, INVALID, SKIPPED }

    suspend fun check(force:Boolean=false) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if(!enabled() || (!force && !Releases.due(System.currentTimeMillis(),prefs.getLong("last",0))))
                return@withLock Result.SKIPPED
            val result=try {
                val tag=Releases.latest(credential())
                ensureActive()
                prefs.edit().putString("latest",tag).apply()
                Result.OK
            } catch(e:CancellationException) { throw e }
              catch(_:Releases.AccessDenied) { Result.ACCESS }
              catch(_:IOException) { Result.OFFLINE }
              catch(_:java.security.GeneralSecurityException) { Result.ACCESS }
              catch(_:Exception) { Result.INVALID }
            val now=System.currentTimeMillis()
            prefs.edit().putString("status",result.name)
                .putLong("last",if(result==Result.OFFLINE) now-Releases.INTERVAL+3600000 else now).apply()
            result
        }
    }

    fun enabled()=prefs.getBoolean("enabled",false)
    private fun credential()=UpdateKey.open(prefs.getString("key",null) ?: throw java.security.InvalidKeyException())

    suspend fun connect(token:String)=withContext(Dispatchers.IO) {
        mutex.withLock {
            if(!token.startsWith("github_pat_") || token.length !in 24..256) return@withLock Result.ACCESS
            try {
                val tag=Releases.latest(token)
                ensureActive()
                val encrypted=UpdateKey.seal(token)
                prefs.edit().putString("key",encrypted).putBoolean("enabled",true)
                    .putString("status",Result.OK.name).putString("latest",tag)
                    .putLong("last",System.currentTimeMillis()).apply()
                schedule()
                Result.OK
            } catch(e:CancellationException) { throw e }
              catch(_:Releases.AccessDenied) { Result.ACCESS }
              catch(_:IOException) { Result.OFFLINE }
              catch(_:Exception) { Result.INVALID }
        }
    }

    suspend fun disconnect()=withContext(Dispatchers.IO) {
        mutex.withLock {
            scheduler.cancel(JOB)
            prefs.edit().clear().commit()
            runCatching { UpdateKey.clear() }
            Unit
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
