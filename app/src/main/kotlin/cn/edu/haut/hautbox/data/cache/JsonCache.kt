package cn.edu.haut.hautbox.data.cache

import android.content.SharedPreferences
import org.json.JSONObject

data class CachedEntry(
    val raw: String,
    val atMillis: Long,
) {
    fun isFresh(ttlMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean =
        nowMillis - atMillis < ttlMillis
}

/**
 * 原始报文 + 时间戳缓存（基于 SharedPreferences），断网秒开且保留 TTL 节流。
 */
class JsonCache(private val prefs: SharedPreferences) {

    fun get(slot: String, key: String): CachedEntry? {
        val raw = prefs.getString(cacheKey(slot, key), null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            CachedEntry(
                raw = o.getString("raw"),
                atMillis = o.getLong("at"),
            )
        }.getOrNull()
    }

    fun isFresh(slot: String, key: String, ttlMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val c = get(slot, key) ?: return false
        return c.isFresh(ttlMillis, nowMillis)
    }

    fun put(slot: String, key: String, raw: String, atMillis: Long = System.currentTimeMillis()) {
        val payload = JSONObject()
            .put("raw", raw)
            .put("at", atMillis)
            .toString()
        prefs.edit().putString(cacheKey(slot, key), payload).apply()
    }

    fun clearAll() {
        val editor = prefs.edit()
        for (k in prefs.all.keys) {
            if (k.startsWith(PREFIX)) editor.remove(k)
        }
        editor.apply()
    }

    companion object {
        private const val PREFIX = "jc::"
        private fun cacheKey(slot: String, key: String): String = "$PREFIX$slot::$key"
    }
}
