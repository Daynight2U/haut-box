package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.data.api.ZfApi
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.GradeSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZfParserTest {

    private fun readFixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResourceAsStream("fixtures/$name")) {
            "Missing fixture: $name"
        }.bufferedReader(Charsets.UTF_8).readText()

    @Test
    fun parsesRealHautScheduleAndPracticalCourses() {
        val raw = readFixture("schedule.json")
        val data = ZfApi.parseSchedule(raw, xnm = "2026", xqm = "3")

        assertEquals("张同学", data.student.name)
        assertEquals("202400000001", data.student.id)
        assertEquals("示例2401", data.student.className)
        assertTrue(data.courses.isNotEmpty())
        assertTrue(data.practicalCourses.isNotEmpty())

        val first = data.courses.first()
        assertEquals("习近平新时代中国特色社会主义思想概论", first.name)
        assertEquals("莲4-214", first.shortRoom)
        assertEquals(1, first.day)
        assertEquals(3, first.startPeriod)
        assertEquals(4, first.endPeriod)
        assertTrue(first.activeIn(5))
        assertFalse(first.activeIn(2))

        val sjkNames = data.practicalCourses.map { it.name }
        assertTrue(sjkNames.contains("认识实习"))
        assertTrue(sjkNames.contains("通风课程设计"))
    }

    @Test
    fun parsesRealHautExams() {
        val raw = readFixture("exam.json")
        val exams = ZfApi.parseExams(raw)
        assertEquals(5, exams.size)
        val first = exams.first()
        assertEquals("机械设计基础", first.name)
        assertEquals("69", first.seat)
        assertEquals("莲4号教学楼322", first.room)
        assertNotNull(first.startAtMillis)
        assertEquals("16:20 - 18:20", first.timeRangeText)
    }

    @Test
    fun parsesRealHautGradesAndComputesBigDecimalGpa() {
        val raw = readFixture("grade.json")
        val grades = ZfApi.parseGrades(raw, termKey = "2025-12", termLabel = "2025-2026 第二学期")
        assertTrue(grades.isNotEmpty())
        val first = grades.first()
        assertEquals("创业教育", first.name)
        assertEquals("90", first.score)
        assertEquals(true, first.isPass)

        val summary = GradeSummary.of(grades)
        assertEquals(grades.size, summary.count)
        assertTrue(summary.gpa > 3.0)
        assertTrue(summary.credits > 10.0)
    }

    @Test
    fun weekParserHandlesOddEvenAndDiscreteRanges() {
        assertEquals(setOf(1, 3, 5, 7), Course.parseWeeks("1-8周(单)"))
        assertEquals(setOf(2, 4, 6, 8), Course.parseWeeks("1-8周(双)"))
        assertEquals(setOf(3, 5, 7, 14), Course.parseWeeks("3,5,7,第14周"))
    }

    @Test
    fun gradeSummaryDeduplicatesRetakesKeepingHighestGpa() {
        val list = listOf(
            GradeItem(name = "高等数学", courseCode = "M01", score = "52", numericScore = 52.0, credit = 5.0, gpa = 0.0, isPass = false),
            GradeItem(name = "高等数学", courseCode = "M01", score = "85", numericScore = 85.0, credit = 5.0, gpa = 3.5, isPass = true),
            GradeItem(name = "大学英语", courseCode = "E01", score = "90", numericScore = 90.0, credit = 3.0, gpa = 4.0, isPass = true),
        )
        val summary = GradeSummary.of(list, deduplicateRetakes = true)
        assertEquals(2, summary.count)
        assertEquals(8.0, summary.credits, 0.001)
        // (5*3.5 + 3*4.0) / 8 = 29.5 / 8 = 3.6875 -> 3.69
        assertEquals(3.69, summary.gpa, 0.001)
    }
}
