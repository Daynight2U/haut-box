package cn.edu.haut.hautbox

import android.content.Context
import cn.edu.haut.hautbox.data.cache.JsonCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineCacheTest {

    @Test
    fun cachesRawPayloadRespectsTtlAndClearsCleanly() {
        val ctx = RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences("test_cache_prefs", Context.MODE_PRIVATE)
        val cache = JsonCache(prefs)

        val t0 = 1_000_000L
        cache.put("schedule", "2026-3", """{"ok":true}""", atMillis = t0)

        assertTrue(cache.isFresh("schedule", "2026-3", ttlMillis = 60_000L, nowMillis = t0 + 30_000L))
        assertFalse(cache.isFresh("schedule", "2026-3", ttlMillis = 60_000L, nowMillis = t0 + 70_000L))

        val stale = cache.get("schedule", "2026-3")
        assertNotNull(stale)
        assertEquals("""{"ok":true}""", stale?.raw)

        cache.clearAll()
        assertNull(cache.get("schedule", "2026-3"))
    }
}
