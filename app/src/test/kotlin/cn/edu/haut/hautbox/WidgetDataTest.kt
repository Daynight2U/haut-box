package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.widget.WidgetData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WidgetDataTest {

    @Test
    fun parsesSnapshotAndComputesTodayAndUpcoming() {
        val json = """
            {
              "student": "张同学",
              "term": "2026-2027 第一学期",
              "termStart": "2026-08-31",
              "periods": [["08:30","09:15"],["09:20","10:05"],["10:25","11:10"],["11:15","12:00"]],
              "courses": [
                {"n":"数据结构","r":"莲4-214","d":1,"s":1,"e":2,"w":[1,2,3]},
                {"n":"高等数学","r":"莲8-311","d":1,"s":3,"e":4,"w":[1,2,3]}
              ]
            }
        """.trimIndent()

        val data = WidgetData.parse(json)
        assertEquals("张同学", data.student)
        assertEquals(2, data.courses.size)

        // 2026-08-31 周一 第1周 09:00（正在上数据结构，10:25还有高等数学）
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.AUGUST, 31, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(1, data.weekOf(now))

        val today = data.today(now)
        assertEquals(2, today.size)
        assertEquals("数据结构", today[0].name)

        val upcoming = data.upcoming(now)
        assertTrue(upcoming.isNotEmpty())
        assertEquals("数据结构", upcoming[0].name)
        assertEquals(65, upcoming[0].remainMinutes(now))
        assertEquals(85, upcoming[1].minutesTo(now))
    }

    @Test
    fun skippedKeysExcludeOnlyTargetDateAndKeepOtherDays() {
        val json = """
            {
              "student": "张同学",
              "term": "2026-2027 第一学期",
              "termStart": "2026-08-31",
              "skipped": ["2026-08-31::c1"],
              "periods": [["08:30","09:15"],["09:20","10:05"],["10:25","11:10"],["11:15","12:00"]],
              "courses": [
                {"id":"c1","n":"数据结构","r":"莲4-214","d":1,"s":1,"e":2,"w":[1,2]},
                {"id":"c2","n":"高等数学","r":"莲8-311","d":1,"s":3,"e":4,"w":[1,2]}
              ]
            }
        """.trimIndent()

        val data = WidgetData.parse(json)
        val week1Monday = Calendar.getInstance().apply {
            set(2026, Calendar.AUGUST, 31, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayW1 = data.today(week1Monday)
        assertEquals(1, todayW1.size)
        assertEquals("高等数学", todayW1[0].name)

        val upcomingW1 = data.upcoming(week1Monday)
        assertEquals("高等数学", upcomingW1[0].name)

        // 第二周周一未停课，数据结构依然正常出现
        val week2Monday = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 7, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayW2 = data.today(week2Monday)
        assertEquals(2, todayW2.size)
        assertEquals("数据结构", todayW2[0].name)
    }

    @Test
    fun dateRemapsSupportHolidayOffAndWeekdaySubstitution() {
        val json = """
            {
              "student": "张同学",
              "term": "2026-2027 第一学期",
              "termStart": "2026-08-31",
              "remaps": {
                "2026-08-31": 0,
                "2026-09-06": 1
              },
              "periods": [["08:30","09:15"],["09:20","10:05"]],
              "courses": [
                {"id":"c1","n":"数据结构","r":"莲4-214","d":1,"s":1,"e":2,"w":[1,2]}
              ]
            }
        """.trimIndent()

        val data = WidgetData.parse(json)
        // 周一被设为放假 (0) -> 当日无课
        val holidayMonday = Calendar.getInstance().apply {
            set(2026, Calendar.AUGUST, 31, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals(0, data.today(holidayMonday).size)

        // 周日被调休按周一 (1) 上课 -> 出现数据结构
        val makeupSunday = Calendar.getInstance().apply {
            set(2026, Calendar.SEPTEMBER, 6, 8, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sundayClasses = data.today(makeupSunday)
        assertEquals(1, sundayClasses.size)
        assertEquals("数据结构", sundayClasses[0].name)
    }
}
