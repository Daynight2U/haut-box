package cn.edu.haut.hautbox.data.campus

import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.data.model.ExamItem
import cn.edu.haut.hautbox.data.model.ScheduleData
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 课表导出器：生成纯文本周课表摘要 & 标准 RFC 5545 (.ics) 日历文件（CRLF、含 VALARM 提醒与考试安排）。
 */
object ScheduleExporter {

    private const val CRLF = "\r\n"
    private val SHANGHAI = ZoneId.of("Asia/Shanghai")
    private val ICS_DATE = DateTimeFormatter.ofPattern("yyyyMMdd")
    private val ICS_TIME = DateTimeFormatter.ofPattern("HHmmss")
    private val RANGE_RE = Regex("""(\d{1,2}):(\d{2})\s*[-~至]\s*(\d{1,2}):(\d{2})""")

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
        exams: List<ExamItem> = emptyList(),
        deadlines: List<DeadlineItem> = emptyList(),
        includeAlarms: Boolean = true,
    ): String {
        val term = data.term ?: TermCalendar.currentTerm()
        val startMonday = data.student.termStart?.let {
            runCatching { LocalDate.parse(it.replace('/', '-')) }.getOrNull()
        } ?: TermCalendar.startOf(term, override = termStartOverride).first

        val sb = StringBuilder()
        fun line(s: String) {
            sb.append(s).append(CRLF)
        }

        line("BEGIN:VCALENDAR")
        line("VERSION:2.0")
        line("PRODID:-//HAUT BOX//Timetable//ZH")
        line("CALSCALE:GREGORIAN")
        line("X-WR-CALNAME:HAUT BOX ${term.displayLabel}")
        line("X-WR-TIMEZONE:Asia/Shanghai")

        for (c in data.courses) {
            val startStr = periods.getOrNull(c.startPeriod - 1)?.first ?: "08:30"
            val endStr = periods.getOrNull(c.endPeriod - 1)?.second ?: "10:05"
            val st = runCatching { LocalTime.parse(startStr) }.getOrDefault(LocalTime.of(8, 30))
            val et = runCatching { LocalTime.parse(endStr) }.getOrDefault(LocalTime.of(10, 5))
            val activeWeeks = c.weeks.ifEmpty { (1..16).toSet() }

            for (w in activeWeeks.sorted()) {
                val date = startMonday.plusDays(((w - 1) * 7 + (c.day - 1)).toLong())
                val uid = "haut-${c.id}-w$w@hautbox"
                line("BEGIN:VEVENT")
                line("UID:$uid")
                line("DTSTART;TZID=Asia/Shanghai:${date.format(ICS_DATE)}T${st.format(ICS_TIME)}")
                line("DTEND;TZID=Asia/Shanghai:${date.format(ICS_DATE)}T${et.format(ICS_TIME)}")
                line("SUMMARY:${escapeIcs(c.name)}")
                if (!c.room.isNullOrBlank()) {
                    line("LOCATION:${escapeIcs(c.room)}")
                }
                val desc = listOfNotNull(
                    c.teacher?.let { "教师：$it" },
                    c.rawWeeks?.let { "周次：$it" },
                ).joinToString(" | ")
                if (desc.isNotBlank()) {
                    line("DESCRIPTION:${escapeIcs(desc)}")
                }
                if (includeAlarms) {
                    line("BEGIN:VALARM")
                    line("ACTION:DISPLAY")
                    line("DESCRIPTION:${escapeIcs("15 分钟后上课：${c.name}")}")
                    line("TRIGGER:-PT15M")
                    line("END:VALARM")
                }
                line("END:VEVENT")
            }
        }

        exams.forEachIndexed { idx, e ->
            val startMs = e.startAtMillis ?: return@forEachIndexed
            val startDt = Instant.ofEpochMilli(startMs).atZone(SHANGHAI).toLocalDateTime()
            val endDt = parseExamEnd(startDt.toLocalDate(), e.time) ?: startDt.plusMinutes(120)
            val safeEnd = if (endDt.isAfter(startDt)) endDt else startDt.plusMinutes(120)
            val loc = listOfNotNull(
                e.room?.takeIf { it.isNotBlank() },
                e.seat?.takeIf { it.isNotBlank() }?.let { "座位 $it" },
            ).joinToString(" ")
            val desc = listOfNotNull(
                e.mode?.takeIf { it.isNotBlank() }?.let { "形式：$it" },
                e.time?.takeIf { it.isNotBlank() }?.let { "时间：$it" },
            ).joinToString(" | ")

            line("BEGIN:VEVENT")
            line("UID:haut-exam-$idx-$startMs@hautbox")
            line("DTSTART;TZID=Asia/Shanghai:${startDt.toLocalDate().format(ICS_DATE)}T${startDt.toLocalTime().format(ICS_TIME)}")
            line("DTEND;TZID=Asia/Shanghai:${safeEnd.toLocalDate().format(ICS_DATE)}T${safeEnd.toLocalTime().format(ICS_TIME)}")
            line("SUMMARY:${escapeIcs("[考试] ${e.name}")}")
            if (loc.isNotBlank()) line("LOCATION:${escapeIcs(loc)}")
            if (desc.isNotBlank()) line("DESCRIPTION:${escapeIcs(desc)}")
            if (includeAlarms) {
                line("BEGIN:VALARM")
                line("ACTION:DISPLAY")
                line("DESCRIPTION:${escapeIcs("60 分钟后考试：${e.name}")}")
                line("TRIGGER:-PT60M")
                line("END:VALARM")
            }
            line("END:VEVENT")
        }

        deadlines.filter { !it.done }.forEachIndexed { idx, d ->
            val dueDt = Instant.ofEpochMilli(d.dueMillis).atZone(SHANGHAI).toLocalDateTime()
            val startDt = dueDt.minusMinutes(30)
            val desc = listOfNotNull(
                d.courseName?.takeIf { it.isNotBlank() }?.let { "课程：$it" },
                d.note?.takeIf { it.isNotBlank() },
            ).joinToString(" | ")
            line("BEGIN:VEVENT")
            line("UID:haut-ddl-${d.id.ifBlank { idx.toString() }}@hautbox")
            line("DTSTART;TZID=Asia/Shanghai:${startDt.toLocalDate().format(ICS_DATE)}T${startDt.toLocalTime().format(ICS_TIME)}")
            line("DTEND;TZID=Asia/Shanghai:${dueDt.toLocalDate().format(ICS_DATE)}T${dueDt.toLocalTime().format(ICS_TIME)}")
            line("SUMMARY:${escapeIcs("[DDL] ${d.title}")}")
            if (desc.isNotBlank()) line("DESCRIPTION:${escapeIcs(desc)}")
            if (includeAlarms) {
                line("BEGIN:VALARM")
                line("ACTION:DISPLAY")
                line("DESCRIPTION:${escapeIcs("2 小时后截止：${d.title}")}")
                line("TRIGGER:-PT120M")
                line("END:VALARM")
            }
            line("END:VEVENT")
        }

        line("END:VCALENDAR")
        return sb.toString()
    }

    private fun parseExamEnd(date: LocalDate, rawTime: String?): java.time.LocalDateTime? {
        val m = RANGE_RE.find(rawTime.orEmpty()) ?: return null
        val h2 = m.groupValues[3].toIntOrNull() ?: return null
        val min2 = m.groupValues[4].toIntOrNull() ?: return null
        if (h2 !in 0..23 || min2 !in 0..59) return null
        return date.atTime(h2, min2)
    }

    private fun escapeIcs(s: String): String =
        s.replace("\\", "\\\\").replace(",", "\\,").replace(";", "\\;").replace("\n", "\\n")
}
