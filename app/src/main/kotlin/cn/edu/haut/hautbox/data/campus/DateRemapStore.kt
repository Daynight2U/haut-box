package cn.edu.haut.hautbox.data.campus

import android.content.SharedPreferences
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * 国家法定节假日调休/补课映射规则。
 * targetDayOfWeek = 0 表示全天放假停课；1..7 表示该日按周一..周日课表运行。
 */
data class DateRemap(
    val dateYmd: String,
    val targetDayOfWeek: Int,
    val note: String = "",
) {
    val isHoliday: Boolean get() = targetDayOfWeek == 0

    val summaryLabel: String
        get() = if (targetDayOfWeek in 1..7) {
            "调休 · 按${PeriodTimes.weekFull[targetDayOfWeek - 1]}课表"
        } else {
            "节假日 · 全天停课"
        }

    fun toJson(): JSONObject = JSONObject()
        .put("d", dateYmd)
        .put("t", targetDayOfWeek)
        .put("n", note)

    companion object {
        fun fromJson(o: JSONObject): DateRemap? {
            val d = o.optString("d", "").trim()
            if (d.length != 10) return null
            val t = o.optInt("t", -1)
            if (t !in 0..7) return null
            return DateRemap(
                dateYmd = d,
                targetDayOfWeek = t,
                note = o.optString("n", "").trim(),
            )
        }
    }
}

object DateRemapStore {
    private const val PREF_KEY = "dateRemaps_v1"

    /** 返回该日期实际应使用的星期（1..7），若该日被设为放假停课则返回 null。 */
    fun effectiveWeekday(date: LocalDate, remaps: List<DateRemap>): Int? {
        val hit = findFor(date, remaps) ?: return date.dayOfWeek.value
        return if (hit.targetDayOfWeek in 1..7) hit.targetDayOfWeek else null
    }

    fun findFor(date: LocalDate, remaps: List<DateRemap>): DateRemap? {
        if (remaps.isEmpty()) return null
        val ymd = date.toString()
        return remaps.firstOrNull { it.dateYmd == ymd }
    }

    fun encode(list: List<DateRemap>): String =
        JSONArray().apply { list.take(60).forEach { put(it.toJson()) } }.toString()

    fun decode(raw: String?): List<DateRemap> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    DateRemap.fromJson(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadFromPrefs(prefs: SharedPreferences): List<DateRemap> =
        decode(prefs.getString(PREF_KEY, null))

    fun saveToPrefs(prefs: SharedPreferences, list: List<DateRemap>) {
        prefs.edit().putString(PREF_KEY, encode(list)).apply()
    }
}
