package cn.edu.haut.hautbox.widget

import android.content.Context
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.data.campus.DeadlineItem
import cn.edu.haut.hautbox.data.campus.UtilitySummary
import cn.edu.haut.hautbox.data.model.Course
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 桌面小组件与课前提醒共享的日程快照。纯本地读取，毫秒级刷新。
 */
class WidgetData private constructor(
    val student: String,
    val term: String,
    val termStart: Calendar,
    val periods: List<Pair<String, String>>,
    val courses: List<CourseSnap>,
    val skippedKeys: Set<String> = emptySet(),
    val remaps: Map<String, Int> = emptyMap(),
) {
    data class CourseSnap(
        val id: String = "",
        val name: String,
        val room: String,
        val day: Int,
        val start: Int,
        val end: Int,
        val weeks: Set<Int>,
    )

    data class DormSnap(
        val roomName: String,
        val electricKwh: Double,
        val daysLeft: Int?,
        val isLow: Boolean,
    )

    data class Occ(
        val name: String,
        val room: String,
        val start: Calendar,
        val end: Calendar,
        val dayOffset: Int,
    ) {
        fun minutesTo(c: Calendar): Int = ((start.timeInMillis - c.timeInMillis) / 60_000L).toInt()
        fun remainMinutes(c: Calendar): Int = ((end.timeInMillis - c.timeInMillis) / 60_000L).toInt()
    }

    fun weekOf(day: Calendar): Int {
        val a = atMidnight(termStart)
        val b = atMidnight(day)
        val days = ((b.timeInMillis - a.timeInMillis) / 86_400_000L).toInt()
        if (days < 0) return 0
        return days / 7 + 1
    }

    private fun effectiveWeekday(day: Calendar): Int? {
        if (remaps.isNotEmpty()) {
            val ymd = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(day.time)
            val mapped = remaps[ymd]
            if (mapped != null) {
                return if (mapped in 1..7) mapped else null
            }
        }
        return day.get(Calendar.DAY_OF_WEEK).let { if (it == Calendar.SUNDAY) 7 else it - 1 }
    }

    private fun isSkipped(day: Calendar, courseId: String): Boolean {
        if (courseId.isEmpty() || skippedKeys.isEmpty()) return false
        val ymd = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(day.time)
        return skippedKeys.contains("$ymd::$courseId")
    }

    fun upcoming(now: Calendar): List<Occ> {
        val out = ArrayList<Occ>()
        val base = atMidnight(now)
        for (offset in 0..7) {
            val day = (base.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, offset) }
            val week = weekOf(day)
            if (week <= 0 || week > 30) continue
            val weekday = effectiveWeekday(day) ?: continue
            for (c in courses) {
                if (c.day != weekday) continue
                if (c.weeks.isNotEmpty() && !c.weeks.contains(week)) continue
                if (isSkipped(day, c.id)) continue
                val s = timeAt(day, c.start, first = true) ?: continue
                val e = timeAt(day, c.end, first = false) ?: continue
                if (e.timeInMillis <= now.timeInMillis) continue
                out.add(Occ(c.name, c.room, s, e, offset))
            }
        }
        out.sortBy { it.start.timeInMillis }
        return out
    }

    fun today(now: Calendar): List<Occ> {
        val base = atMidnight(now)
        val week = weekOf(base)
        if (week <= 0) return emptyList()
        val weekday = effectiveWeekday(base) ?: return emptyList()
        return courses
            .filter { it.day == weekday && (it.weeks.isEmpty() || it.weeks.contains(week)) && !isSkipped(base, it.id) }
            .sortedBy { it.start }
            .mapNotNull { c ->
                val s = timeAt(base, c.start, true) ?: return@mapNotNull null
                val e = timeAt(base, c.end, false) ?: return@mapNotNull null
                Occ(c.name, c.room, s, e, 0)
            }
    }

    private fun timeAt(day: Calendar, period: Int, first: Boolean): Calendar? {
        val idx = period - 1
        if (idx < 0 || idx >= periods.size) return null
        val hm = if (first) periods[idx].first else periods[idx].second
        val parts = hm.split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return (day.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    companion object {
        private const val PREFS = "haut_widget"
        private const val KEY = "snapshot"

        fun atMidnight(c: Calendar): Calendar = (c.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        fun load(ctx: Context): WidgetData? {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
                ?: return null
            return runCatching { parse(raw) }.getOrNull()
        }

        fun saveSnapshot(
            ctx: Context,
            student: String,
            term: String,
            termStartYmd: String,
            periods: List<Pair<String, String>>,
            courses: List<Course>,
            skippedKeys: Set<String> = emptySet(),
            remaps: Map<String, Int> = emptyMap(),
        ) {
            val remapObj = JSONObject().apply {
                for ((k, v) in remaps) put(k, v)
            }
            val payload = JSONObject()
                .put("student", student)
                .put("term", term)
                .put("termStart", termStartYmd)
                .put("skipped", JSONArray(skippedKeys.sorted()))
                .put("remaps", remapObj)
                .put(
                    "periods",
                    JSONArray().apply {
                        for ((s, e) in periods) put(JSONArray().put(s).put(e))
                    },
                )
                .put(
                    "courses",
                    JSONArray().apply {
                        for (c in courses) {
                            put(
                                JSONObject()
                                    .put("id", c.id)
                                    .put("n", c.name)
                                    .put("r", c.shortRoom ?: "")
                                    .put("d", c.day)
                                    .put("s", c.startPeriod)
                                    .put("e", c.endPeriod)
                                    .put("w", JSONArray(c.weeks.sorted())),
                            )
                        }
                    },
                )
                .toString()
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, payload).apply()
        }

        fun saveCampusExtras(
            ctx: Context,
            deadlines: List<DeadlineItem>,
            utility: UtilitySummary,
        ) {
            val ddlArr = JSONArray().apply {
                deadlines.filter { !it.done }.sortedBy { it.dueMillis }.take(3).forEach { d ->
                    put(JSONObject().put("t", d.title).put("due", d.dueMillis))
                }
            }
            val utilObj = JSONObject()
            utility.latest?.let { rec ->
                utilObj.put("room", rec.roomName)
                    .put("kwh", rec.electricKwh)
                    .put("days", utility.estimatedDaysLeft ?: -1)
                    .put("low", utility.isLowBalance)
            }
            val payload = JSONObject()
                .put("ddls", ddlArr)
                .put("util", utilObj)
                .toString()
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString("campus_extras", payload).apply()
        }

        fun loadCampusExtras(ctx: Context): Pair<List<Pair<String, Long>>, DormSnap?> {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("campus_extras", null)
                ?: return emptyList<Pair<String, Long>>() to null
            return runCatching {
                val o = JSONObject(raw)
                val ddls = buildList {
                    val arr = o.optJSONArray("ddls") ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val t = item.optString("t", "")
                        if (t.isNotBlank()) add(t to item.optLong("due", 0L))
                    }
                }
                val uo = o.optJSONObject("util")
                val dorm = if (uo != null && uo.has("kwh")) {
                    DormSnap(
                        roomName = uo.optString("room", "宿舍电费"),
                        electricKwh = uo.optDouble("kwh", 0.0),
                        daysLeft = uo.optInt("days", -1).takeIf { it >= 0 },
                        isLow = uo.optBoolean("low", false),
                    )
                } else null
                ddls to dorm
            }.getOrDefault(emptyList<Pair<String, Long>>() to null)
        }

        fun clear(ctx: Context) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY).apply()
        }

        fun parse(raw: String): WidgetData {
            val o = JSONObject(raw)
            val startStr = o.optString("termStart", "")
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val termStart = Calendar.getInstance().apply {
                val parsed = runCatching { fmt.parse(startStr) }.getOrNull()
                if (parsed != null) {
                    time = parsed
                } else {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                }
            }

            val periods = ArrayList<Pair<String, String>>()
            val pa = o.optJSONArray("periods") ?: JSONArray()
            for (i in 0 until pa.length()) {
                val p = pa.optJSONArray(i) ?: continue
                periods.add(p.optString(0, "08:30") to p.optString(1, "09:15"))
            }

            val courses = ArrayList<CourseSnap>()
            val ca = o.optJSONArray("courses") ?: JSONArray()
            for (i in 0 until ca.length()) {
                val c = ca.optJSONObject(i) ?: continue
                val weeks = HashSet<Int>()
                val wa = c.optJSONArray("w")
                if (wa != null) {
                    for (k in 0 until wa.length()) weeks.add(wa.optInt(k))
                }
                courses.add(
                    CourseSnap(
                        id = c.optString("id", ""),
                        name = c.optString("n", ""),
                        room = c.optString("r", ""),
                        day = c.optInt("d", 1),
                        start = c.optInt("s", 1),
                        end = c.optInt("e", 1),
                        weeks = weeks,
                    ),
                )
            }

            val skipped = HashSet<String>()
            val sa = o.optJSONArray("skipped")
            if (sa != null) {
                for (i in 0 until sa.length()) {
                    sa.optString(i, "").takeIf { it.isNotEmpty() }?.let { skipped.add(it) }
                }
            }

            val remaps = HashMap<String, Int>()
            val ro = o.optJSONObject("remaps")
            if (ro != null) {
                val keys = ro.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = ro.optInt(k, -1)
                    if (v in 0..7) remaps[k] = v
                }
            }

            return WidgetData(
                student = o.optString("student", ""),
                term = o.optString("term", ""),
                termStart = termStart,
                periods = periods.ifEmpty { PeriodTimes.defaults },
                courses = courses,
                skippedKeys = skipped,
                remaps = remaps,
            )
        }
    }
}
