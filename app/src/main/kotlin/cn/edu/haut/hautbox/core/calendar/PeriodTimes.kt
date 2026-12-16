package cn.edu.haut.hautbox.core.calendar

import org.json.JSONArray

/**
 * 河南工业大学常用作息时间（12 节），用户可在设置中自定义修改并同步到桌面小组件与课前提醒。
 */
object PeriodTimes {
    val defaults: List<Pair<String, String>> = listOf(
        "08:30" to "09:15",
        "09:20" to "10:05",
        "10:25" to "11:10",
        "11:15" to "12:00",
        "14:30" to "15:15",
        "15:20" to "16:05",
        "16:25" to "17:10",
        "17:15" to "18:00",
        "19:00" to "19:45",
        "19:50" to "20:35",
        "20:40" to "21:25",
        "21:30" to "22:15",
    )

    val count: Int get() = defaults.size

    val weekLabels = listOf("一", "二", "三", "四", "五", "六", "日")
    val weekFull = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun encode(periods: List<Pair<String, String>>): String {
        val arr = JSONArray()
        for ((s, e) in periods) {
            arr.put(JSONArray().put(s).put(e))
        }
        return arr.toString()
    }

    fun decode(raw: String?): List<Pair<String, String>> {
        if (raw.isNullOrBlank()) return defaults
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() != count) return defaults
            buildList {
                for (i in 0 until arr.length()) {
                    val p = arr.getJSONArray(i)
                    add(p.getString(0) to p.getString(1))
                }
            }
        }.getOrDefault(defaults)
    }
}
