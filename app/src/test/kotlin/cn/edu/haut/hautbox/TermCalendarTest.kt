package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.data.model.Term
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TermCalendarTest {

    @Test
    fun infersCurrentTermByMonth() {
        val autumn = TermCalendar.currentTerm(LocalDate.of(2026, 9, 10))
        assertEquals("2026-3", autumn.key)

        val winterJan = TermCalendar.currentTerm(LocalDate.of(2027, 1, 5))
        assertEquals("2026-3", winterJan.key)

        val spring = TermCalendar.currentTerm(LocalDate.of(2026, 4, 20))
        assertEquals("2025-12", spring.key)
    }

    @Test
    fun computesTeachingWeekAndSupportsOverride() {
        val term = Term("2026", "3")
        assertEquals(1, TermCalendar.weekOf(term, now = LocalDate.of(2026, 8, 31)))
        assertEquals(2, TermCalendar.weekOf(term, now = LocalDate.of(2026, 9, 7)))
        assertNull(TermCalendar.weekOf(term, now = LocalDate.of(2026, 8, 25)))

        val overridden = TermCalendar.weekOf(
            term,
            now = LocalDate.of(2026, 9, 7),
            override = LocalDate.of(2026, 9, 7),
        )
        assertEquals(1, overridden)
    }
}
