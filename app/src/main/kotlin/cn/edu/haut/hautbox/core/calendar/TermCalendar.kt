package cn.edu.haut.hautbox.core.calendar

import cn.edu.haut.hautbox.data.model.Term
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * 河南工业大学校历推算（正方接口不返回 DQZ 当前教学周）。
 */
object TermCalendar {
    private val knownTerms: Map<String, Pair<LocalDate, Int>> = mapOf(
        "2026-3" to (LocalDate.of(2026, 8, 31) to 20),
        "2025-12" to (LocalDate.of(2026, 3, 2) to 20),
        "2025-3" to (LocalDate.of(2025, 9, 1) to 20),
        "2024-12" to (LocalDate.of(2025, 2, 24) to 20),
        "2024-3" to (LocalDate.of(2024, 9, 2) to 20),
    )

    private fun mondayOnOrAfter(d: LocalDate): LocalDate {
        val delta = (DayOfWeek.MONDAY.value - d.dayOfWeek.value + 7) % 7
        return d.plusDays(delta.toLong())
    }

    /** 开学第一周周一 + 总周数 */
    fun startOf(term: Term, override: LocalDate? = null): Pair<LocalDate, Int> {
        if (override != null) return override to 20
        knownTerms[term.key]?.let { return it }
        val year = term.xnm.toIntOrNull() ?: LocalDate.now().year
        return if (term.xqm == "12") {
            mondayOnOrAfter(LocalDate.of(year + 1, 3, 1)) to 20
        } else {
            mondayOnOrAfter(LocalDate.of(year, 9, 1)) to 20
        }
    }

    /** 今天处于第几周（1 起）；未开学返回 null */
    fun weekOf(
        term: Term,
        now: LocalDate = LocalDate.now(),
        override: LocalDate? = null,
    ): Int? {
        val (start, _) = startOf(term, override)
        val days = ChronoUnit.DAYS.between(start, now)
        if (days < 0) return null
        return (days / 7L).toInt() + 1
    }

    /** 根据月份推算当前学期：8 月起算新学年第一学期，2~7 月算第二学期 */
    fun currentTerm(now: LocalDate = LocalDate.now()): Term {
        return when {
            now.monthValue >= 8 -> Term(
                xnm = now.year.toString(),
                xqm = "3",
                label = "${now.year}-${now.year + 1} 第一学期",
            )
            now.monthValue <= 1 -> Term(
                xnm = (now.year - 1).toString(),
                xqm = "3",
                label = "${now.year - 1}-${now.year} 第一学期",
            )
            else -> Term(
                xnm = (now.year - 1).toString(),
                xqm = "12",
                label = "${now.year - 1}-${now.year} 第二学期",
            )
        }
    }
}
