package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.data.campus.CampusDirectory
import cn.edu.haut.hautbox.data.campus.FocusAnalyzer
import cn.edu.haut.hautbox.data.campus.FocusSession
import cn.edu.haut.hautbox.data.campus.GpaSimulator
import cn.edu.haut.hautbox.data.campus.PlannedCourse
import cn.edu.haut.hautbox.data.campus.ScheduleExporter
import cn.edu.haut.hautbox.data.demo.DemoData
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.GradeSummary
import cn.edu.haut.hautbox.ui.state.FocusTimerController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GpaAndScheduleExtrasTest {

    @Test
    fun `gpaSimulator projects grades and reverses target score`() {
        val current = GradeSummary(
            items = emptyList(),
            gpa = 3.5,
            credits = 10.0,
            averageScore = 85.0,
            count = 4,
            passCount = 4,
        )
        val proj = GpaSimulator.project(
            current,
            listOf(
                PlannedCourse("p1", "算法设计", credits = 4.0, expectedScore = 95), // 4.5 GPA
                PlannedCourse("p2", "汇编语言", credits = 2.0, expectedScore = 85), // 3.5 GPA
            ),
        )
        // (10*3.5 + 4*4.5 + 2*3.5) / 16 = (35 + 18 + 7) / 16 = 60 / 16 = 3.75
        assertEquals(3.75, proj.projectedGpa, 0.01)
        assertEquals(0.25, proj.delta, 0.01)
        assertEquals(16.0, proj.totalCreditsAfter, 0.1)

        val req = GpaSimulator.requiredForTarget(
            currentGpa = 3.5,
            currentCredits = 20.0,
            remainingCredits = 10.0,
            targetGpa = 3.8,
        )
        // (30 * 3.8 - 20 * 3.5) / 10 = (114 - 70) / 10 = 4.4 -> ~94 分
        assertNotNull(req)
        assertEquals(4.4, req!!.first, 0.01)
        assertEquals(94, req.second)
    }

    @Test
    fun `scheduleExporter builds text summary and valid ics calendar`() {
        val sch = DemoData.schedule(DemoData.currentTerm, LocalDate.of(2026, 11, 4))
        val text = ScheduleExporter.buildTextSummary(sch, week = 9)
        assertTrue(text.contains("第 9 周"))
        assertTrue(text.contains("HAUT BOX"))

        val ics = ScheduleExporter.buildIcs(sch, PeriodTimes.defaults)
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("BEGIN:VEVENT"))
        assertTrue(ics.contains("END:VCALENDAR"))
    }

    @Test
    fun `campusDirectory detects building switch and free slots`() {
        val c1 = Course(id = "1", name = "高数", room = "莲32号教学楼204", day = 1, startPeriod = 1, endPeriod = 2, weeks = setOf(1))
        val c2 = Course(id = "2", name = "大英", room = "莲4号教学楼305", day = 1, startPeriod = 3, endPeriod = 4, weeks = setOf(1))
        val c3 = Course(id = "3", name = "线代", room = "莲32号教学楼401", day = 1, startPeriod = 3, endPeriod = 4, weeks = setOf(1))

        val hint = CampusDirectory.detectBuildingSwitch(c1, c2)
        assertNotNull(hint)
        assertTrue(hint!!.message.contains("换楼"))

        assertNull(CampusDirectory.detectBuildingSwitch(c1, c3))
        assertFalse(CampusDirectory.isUserFreeAt(listOf(c1), week = 1, day = 1, periodStart = 1, periodEnd = 2))
        assertTrue(CampusDirectory.isUserFreeAt(listOf(c1), week = 1, day = 1, periodStart = 3, periodEnd = 4))
    }

    @Test
    fun `focusAnalyzer aggregates today minutes and 7 day bars`() {
        val today = LocalDate.of(2026, 11, 4)
        val zone = ZoneId.systemDefault()
        val tToday = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val tYesterday = today.minusDays(1).atTime(20, 0).atZone(zone).toInstant().toEpochMilli()

        val stats = FocusAnalyzer.summarize(
            sessions = listOf(
                FocusSession("f1", "算法", 25, tToday),
                FocusSession("f2", "英语", 45, tToday + 3600_000L),
                FocusSession("f3", "数据库", 60, tYesterday),
            ),
            today = today,
        )
        assertEquals(70, stats.todayMinutes)
        assertEquals(130, stats.totalMinutes)
        assertEquals(3, stats.totalSessions)
        assertEquals(7, stats.last7Days.size)
        assertEquals("今天", stats.last7Days.last().first)
        assertEquals(70, stats.last7Days.last().second)
    }

    @Test
    fun `focusTimerController tracks wall clock and real elapsed finish`() {
        var now = 1_000_000L
        val timer = FocusTimerController { now }
        timer.setDuration(25)
        timer.courseName = "数据结构与算法"

        assertFalse(timer.isRunning)
        assertFalse(timer.isActive)
        assertEquals("25:00", FocusTimerController.formatClock(timer.remainingMs()))

        // 启动后推进 7 分 10 秒 -> 剩余 17:50，真实经过 7 分钟
        timer.start()
        assertTrue(timer.isRunning)
        now += 7 * 60_000L + 10_000L
        assertEquals("17:50", FocusTimerController.formatClock(timer.remainingMs()))

        // 暂停再恢复后保持进度不丢
        timer.pause()
        assertFalse(timer.isRunning)
        assertTrue(timer.isActive)
        now += 120_000L
        assertEquals("17:50", FocusTimerController.formatClock(timer.remainingMs()))

        timer.start()
        now += 60_000L // 共计真实专注 8 分 10 秒
        assertEquals(8, timer.finish())
        assertFalse(timer.isActive)
        assertEquals("25:00", FocusTimerController.formatClock(timer.remainingMs()))

        // 不满 1 分钟不计入统计，防止误触刷时长
        timer.start()
        now += 45_000L
        assertNull(timer.finish())
    }
}
