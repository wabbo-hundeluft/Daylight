package app.daylight

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34])
class ReleaseTest {
    private val context:Context get()=RuntimeEnvironment.getApplication()
    private val sample="""{"tag_name":"v1.10.0","draft":false,"prerelease":false,
        "assets":[{"name":"Daylight-1.10.0.apk","state":"uploaded","size":100}]}"""

    @Test fun numericOrder() {
        assertTrue(Releases.newer("v1.10.0","1.9.9"))
        assertTrue(Releases.newer("2.0.0","1.10.0"))
        assertFalse(Releases.newer("1.5.0","1.5.0"))
        assertFalse(Releases.newer("v1.4.2","1.5.0"))
        assertFalse(Releases.newer("v1.5.1-beta","1.5.0"))
        assertFalse(Releases.newer("v99999999999.0.0","1.5.0"))
    }

    @Test fun onlyCompletedStableApks() {
        assertEquals("v1.10.0",Releases.parse(sample))
        for(invalid in listOf(sample.replace("false","true"),sample.replace("apk","zip"),
            sample.replace("uploaded","new"),sample.replace(":100",":0"),
            sample.replace("v1.10.0","v1.10.0-rc1"),"{}","not json")) {
            assertTrue(runCatching { Releases.parse(invalid) }.isFailure)
        }
        assertEquals("https://github.com/wabbo-hundeluft/Daylight/releases/tag/v1.10.0",
            Releases.url("v1.10.0"))
        assertTrue(runCatching { Releases.url("../evil") }.isFailure)
    }

    @Test fun dailyThrottleAndClockCorrection() {
        assertTrue(Releases.due(1234,0))
        assertFalse(Releases.due(1234+Releases.INTERVAL-1,1234))
        assertTrue(Releases.due(1234+Releases.INTERVAL,1234))
        assertTrue(Releases.due(1200,1234))
    }

    @Test fun recentBackgroundCheckDoesNotHideUpdatesInForeground() = runBlocking {
        android.os.SystemClock.setCurrentTimeMillis(1_700_000_000_000L)
        var requests = 0
        val store = Updates(context) { requests++; "v1.10.0" }
        store.prefs.edit().clear().putLong("last", System.currentTimeMillis() - 3_600_000).commit()
        assertEquals(Updates.Result.SKIPPED, store.check())
        assertNull(store.available())
        assertEquals(Updates.Result.OK, store.check(foreground = true))
        assertEquals("v1.10.0", store.available())
        assertEquals(Updates.Result.OK, store.check(foreground = true))
        assertEquals(2, requests)
    }

    @Test fun schedulesOnePublicCheckAndDropsLegacyToken() = runBlocking {
        val store=Updates(context)
        val scheduler=context.getSystemService(JobScheduler::class.java)
        store.prefs.edit().clear().putBoolean("enabled",true).putString("key","legacy").commit()
        val migrated=Updates(context)
        assertFalse(store.prefs.contains("key"))
        assertFalse(store.prefs.contains("enabled"))
        store.prefs.edit().putLong("last",System.currentTimeMillis()).putString("latest","v1.10.0").apply()
        migrated.schedule()
        migrated.schedule()
        val job=scheduler.allPendingJobs.single { it.service.className==UpdateJob::class.java.name }
        assertEquals(JobInfo.NETWORK_TYPE_ANY,job.networkType)
        assertTrue(job.isPersisted)
        assertTrue(job.isPeriodic)
        assertEquals(Releases.INTERVAL,job.intervalMillis)
        assertEquals(Updates.Result.SKIPPED,store.check())
        assertEquals("v1.10.0",store.available())
        store.prefs.edit().putString("latest","v1.4.2").apply()
        assertNull(store.available())
        assertEquals("https://github.com/wabbo-hundeluft/Daylight/releases/download/v1.10.0/Daylight-1.10.0.apk",
            Releases.apkUrl("v1.10.0"))
    }
}
