package cn.edu.haut.hautbox.data.campus

import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.ScheduleData
import org.json.JSONArray
import org.json.JSONObject

data class PeerCourseSlot(
    val name: String,
    val day: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val weeks: Set<Int>,
) {
    fun activeIn(week: Int): Boolean = weeks.isEmpty() || weeks.contains(week)

    fun toJson(): JSONObject = JSONObject()
        .put("n", name)
        .put("d", day)
        .put("s", startPeriod)
        .put("e", endPeriod)
        .put("w", JSONArray(weeks.sorted()))

    companion object {
        fun fromJson(o: JSONObject): PeerCourseSlot? {
            val d = o.optInt("d", 0)
            val s = o.optInt("s", 0)
            val e = o.optInt("e", 0)
            if (d !in 1..7 || s !in 1..12 || e !in s..12) return null
            val wa = o.optJSONArray("w")
            val weeks = LinkedHashSet<Int>()
            if (wa != null) {
                for (i in 0 until wa.length()) weeks.add(wa.optInt(i))
            }
            return PeerCourseSlot(
                name = o.optString("n", "课程").ifBlank { "课程" },
                day = d,
                startPeriod = s,
                endPeriod = e,
                weeks = weeks,
            )
        }
    }
}

data class PeerSchedule(
    val label: String,
    val termLabel: String,
    val slots: List<PeerCourseSlot>,
)

enum class SlotMatchState {
    BOTH_FREE,
    ME_BUSY,
    PEER_BUSY,
    BOTH_BUSY,
}

data class BigSlotCell(
    val day: Int,
    val slotIndex: Int, // 0..4 => 1-2, 3-4, 5-6, 7-8, 9-10
    val periodRange: IntRange,
    val state: SlotMatchState,
    val myCourseName: String?,
    val peerCourseName: String?,
)

/**
 * 室友 / 情侣「共同空课」纯离线对比引擎：
 * 导出脱敏紧凑 JSON（绝不含学号/密码/Cookie），纯本地计算双方共同空闲时段。
 */
object PeerScheduleMatcher {

    val BIG_SLOTS: List<Pair<String, IntRange>> = listOf(
        "1-2" to (1..2),
        "3-4" to (3..4),
        "5-6" to (5..6),
        "7-8" to (7..8),
        "9-10" to (9..10),
    )

    fun exportCompactJson(data: ScheduleData, label: String? = null): String {
        val nick = label?.trim()?.takeIf { it.isNotEmpty() } ?: data.student.name ?: "同学"
        val termLabel = data.student.termName ?: data.term?.displayLabel ?: "当前学期"
        val slots = data.courses.map { c ->
            PeerCourseSlot(c.name, c.day, c.startPeriod, c.endPeriod, c.weeks)
        }
        return JSONObject()
            .put("type", "haut-peer-schedule")
            .put("v", 1)
            .put("label", nick)
            .put("term", termLabel)
            .put("slots", JSONArray().apply { slots.forEach { put(it.toJson()) } })
            .toString()
    }

    fun parseCompactJson(raw: String): Result<PeerSchedule> = runCatching {
        val clean = raw.trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        require(start >= 0 && end > start) { "未识别到有效的课表 JSON 数据" }
        val root = JSONObject(clean.substring(start, end + 1))
        val arr = root.optJSONArray("slots") ?: error("缺少 slots 课程时段")
        val slots = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                PeerCourseSlot.fromJson(o)?.let { add(it) }
            }
        }
        require(slots.isNotEmpty()) { "对方课表里暂无课程数据" }
        PeerSchedule(
            label = root.optString("label", "对方课表").ifBlank { "对方课表" },
            termLabel = root.optString("term", ""),
            slots = slots,
        )
    }

    fun compareWeek(
        myCourses: List<Course>,
        peerSlots: List<PeerCourseSlot>,
        week: Int,
        dayCount: Int = 5,
    ): List<BigSlotCell> = buildList {
        for (day in 1..dayCount.coerceIn(5, 7)) {
            BIG_SLOTS.forEachIndexed { idx, (_, range) ->
                val myHit = myCourses.firstOrNull { c ->
                    c.day == day && c.activeIn(week) && !(c.endPeriod < range.first || c.startPeriod > range.last)
                }
                val peerHit = peerSlots.firstOrNull { p ->
                    p.day == day && p.activeIn(week) && !(p.endPeriod < range.first || p.startPeriod > range.last)
                }
                val state = when {
                    myHit == null && peerHit == null -> SlotMatchState.BOTH_FREE
                    myHit != null && peerHit != null -> SlotMatchState.BOTH_BUSY
                    myHit != null -> SlotMatchState.ME_BUSY
                    else -> SlotMatchState.PEER_BUSY
                }
                add(
                    BigSlotCell(
                        day = day,
                        slotIndex = idx,
                        periodRange = range,
                        state = state,
                        myCourseName = myHit?.name,
                        peerCourseName = peerHit?.name,
                    ),
                )
            }
        }
    }

    fun summarizeBestFreeSlots(cells: List<BigSlotCell>): List<String> {
        return cells
            .filter { it.state == SlotMatchState.BOTH_FREE }
            .groupBy { it.day }
            .entries
            .sortedBy { it.key }
            .map { (day, list) ->
                val periods = list.joinToString("、") { "${it.periodRange.first}-${it.periodRange.last}节" }
                "${PeriodTimes.weekFull[day - 1]}：$periods"
            }
    }

    fun demoPeerSchedule(): PeerSchedule = PeerSchedule(
        label = "林同学（演示）",
        termLabel = "2026-2027 第一学期",
        slots = listOf(
            PeerCourseSlot("概率论与数理统计", day = 1, startPeriod = 1, endPeriod = 2, weeks = (1..16).toSet()),
            PeerCourseSlot("大学物理 B", day = 1, startPeriod = 5, endPeriod = 6, weeks = (1..16).toSet()),
            PeerCourseSlot("软件工程导论", day = 2, startPeriod = 3, endPeriod = 4, weeks = (1..16).toSet()),
            PeerCourseSlot("马克思主义基本原理", day = 3, startPeriod = 1, endPeriod = 2, weeks = (1..16).toSet()),
            PeerCourseSlot("计算机网络", day = 3, startPeriod = 5, endPeriod = 6, weeks = (1..16).toSet()),
            PeerCourseSlot("数据库系统概论", day = 4, startPeriod = 3, endPeriod = 4, weeks = (1..16).toSet()),
            PeerCourseSlot("体育（羽毛球）", day = 4, startPeriod = 7, endPeriod = 8, weeks = (1..16).toSet()),
            PeerCourseSlot("Web 前端开发", day = 5, startPeriod = 1, endPeriod = 2, weeks = (1..16).toSet()),
        ),
    )
}
