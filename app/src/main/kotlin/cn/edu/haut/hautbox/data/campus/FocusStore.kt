package cn.edu.haut.hautbox.data.campus

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class FocusSession(
    val id: String,
    val courseName: String,
    val durationMinutes: Int,
    val completedAtMillis: Long,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("course", courseName)
        .put("mins", durationMinutes)
        .put("at", completedAtMillis)

    companion object {
        fun fromJson(o: JSONObject): FocusSession? {
            val id = o.optString("id", "").ifEmpty { return null }
            return FocusSession(
                id = id,
                courseName = o.optString("course", "自由自习"),
                durationMinutes = o.optInt("mins", 25),
                completedAtMillis = o.optLong("at", System.currentTimeMillis()),
            )
        }
    }
}

data class FocusStats(
    val todayMinutes: Int,
    val totalMinutes: Int,
    val totalSessions: Int,
    val last7Days: List<Pair<String, Int>>,
)

object FocusAnalyzer {
    fun summarize(
        sessions: List<FocusSession>,
        today: LocalDate = LocalDate.now(),
    ): FocusStats {
        val zone = ZoneId.systemDefault()
        val byDate = HashMap<LocalDate, Int>()
        var totalMins = 0

        for (s in sessions) {
            totalMins += s.durationMinutes
            val d = Instant.ofEpochMilli(s.completedAtMillis).atZone(zone).toLocalDate()
            byDate[d] = (byDate[d] ?: 0) + s.durationMinutes
        }

        val last7 = (6 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val label = if (offset == 0) "今天" else "${d.monthValue}/${d.dayOfMonth}"
            label to (byDate[d] ?: 0)
        }

        return FocusStats(
            todayMinutes = byDate[today] ?: 0,
            totalMinutes = totalMins,
            totalSessions = sessions.size,
            last7Days = last7,
        )
    }

    fun encodeSessions(list: List<FocusSession>): String =
        JSONArray().apply { list.take(120).forEach { put(it.toJson()) } }.toString()

    fun decodeSessions(raw: String?): List<FocusSession> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    FocusSession.fromJson(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadFromPrefs(prefs: SharedPreferences): List<FocusSession> =
        decodeSessions(prefs.getString("focusSessions", null))

    fun saveToPrefs(prefs: SharedPreferences, list: List<FocusSession>) {
        prefs.edit().putString("focusSessions", encodeSessions(list)).apply()
    }
}
