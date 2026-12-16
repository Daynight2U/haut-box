package cn.edu.haut.hautbox.data.campus

import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.ScheduleData
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * 课表导出器：生成纯文本周课表摘要 & 标准 RFC 5545 (.ics) 日历文件，支持导入系统日历或分享给同学。
 */
object ScheduleExporter {

    private val ICS_DATE = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val ICS_TIME = DateTimeFormatter.ofPattern("HHmmss")

    fun buildTextSummary(data: ScheduleData, week: Int): String {
        val termLabel = data.student.termName ?: data.term?.displayLabel ?: "当前学期"
        val sb = StringBuilder()
        sb.appendLine("📅 HAUT BOX 课表 · $termLabel · 第 $week 周")
        data.student.name?.let { sb.appendLine("同学：$it ${data.student.className.orEmpty()}") }
        sb.appendLine("--------------------------------")
        val inWeek = data.coursesInWeek(week)
        for (d in 1..7) {
            val dayCourses = inWeek.filter { it.day == d }.sortedBy { it.startPeriod }
            if (dayCourses.isEmpty()) continue
            sb.appendLine("【${PeriodTimes.weekFull[d - 1]}】")
            for (c in dayCourses) {
                val room = c.shortRoom ?: c.room ?: "地点待定"
                sb.appendLine("  · 第${c.startPeriod}-${c.endPeriod}节  ${c.name}  [$room]")
            }
        }
        return sb.toString().trim()
    }

    fun buildIcs(
        data: ScheduleData,
        periods: List<Pair<String, String>>,
        termStartOverride: LocalDate? = null,
    ): String {
        val term = data.term ?: TermCalendar.currentTerm()
        val startMonday = data.student.termStart?.let {
            runCatching { LocalDate.parse(it.replace('/', '-')) }.getOrNull()
        } ?: TermCalendar.startOf(term, override = termStartOverride).first

        val sb = StringBuilder()
        sb.appendLine("BEGIN:VCALENDAR")
        sb.appendLine("VERSION:2.0")
        sb.appendLine("PRODID:-//HAUT BOX//Timetable//ZH")
        sb.appendLine("CALSCALE:GREGORIAN")
        sb.appendLine("X-WR-CALNAME:HAUT BOX ${term.displayLabel}")
        sb.appendLine("X-WR-TIMEZONE:Asia/Shanghai")

        for (c in data.courses) {
            val startStr = periods.getOrNull(c.startPeriod - 1)?.first ?: "08:30"
            val endStr = periods.getOrNull(c.endPeriod - 1)?.second ?: "10:05"
            val st = runCatching { LocalTime.parse(startStr) }.getOrDefault(LocalTime.of(8, 30))
            val et = runCatching { LocalTime.parse(endStr) }.getOrDefault(LocalTime.of(10, 5))
            val activeWeeks = c.weeks.ifEmpty { (1..16).toSet() }

            for (w in activeWeeks.sorted()) {
                val date = startMonday.plusDays(((w - 1) * 7 + (c.day - 1)).toLong())
                val uid = "haut-${c.id}-w$w@hautbox"
                sb.appendLine("BEGIN:VEVENT")
                sb.appendLine("UID:$uid")
                sb.appendLine("DTSTART;TZID=Asia/Shanghai:${date.format(ICS_DATE)}T${st.format(ICS_TIME)}")
                sb.appendLine("DTEND;TZID=Asia/Shanghai:${date.format(ICS_DATE)}T${et.format(ICS_TIME)}")
                sb.appendLine("SUMMARY:${escapeIcs(c.name)}")
                if (!c.room.isNullOrBlank()) {
                    sb.appendLine("LOCATION:${escapeIcs(c.room)}")
                }
                val desc = listOfNotNull(
                    c.teacher?.let { "教师：$it" },
                    c.rawWeeks?.let { "周次：$it" },
                ).joinToString(" | ")
                if (desc.isNotBlank()) {
                    sb.appendLine("DESCRIPTION:${escapeIcs(desc)}")
                }
                sb.appendLine("END:VEVENT")
            }
        }
        sb.appendLine("END:VCALENDAR")
        return sb.toString()
    }

    private fun escapeIcs(s: String): String =
        s.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n")
}
