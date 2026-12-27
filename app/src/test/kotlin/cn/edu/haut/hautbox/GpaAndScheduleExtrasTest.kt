package cn.edu.haut.hautbox

import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.data.campus.AppUpdateChecker
import cn.edu.haut.hautbox.data.campus.BackupPayload
import cn.edu.haut.hautbox.data.campus.CampusDirectory
import cn.edu.haut.hautbox.data.campus.DateRemap
import cn.edu.haut.hautbox.data.campus.DateRemapStore
import cn.edu.haut.hautbox.data.campus.DeadlineItem
import cn.edu.haut.hautbox.data.campus.DeadlineStore
import cn.edu.haut.hautbox.data.campus.DeadlineUrgency
import cn.edu.haut.hautbox.data.campus.FocusAnalyzer
import cn.edu.haut.hautbox.data.campus.FocusSession
import cn.edu.haut.hautbox.data.campus.GpaSimulator
import cn.edu.haut.hautbox.data.campus.GradeAnalytics
import cn.edu.haut.hautbox.data.campus.HautLibraryOpacClient
import cn.edu.haut.hautbox.data.campus.LocalBackupManager
import cn.edu.haut.hautbox.data.campus.PeerScheduleMatcher
import cn.edu.haut.hautbox.data.campus.PlannedCourse
import cn.edu.haut.hautbox.data.campus.SlotMatchState
import cn.edu.haut.hautbox.data.campus.ScheduleExporter
import cn.edu.haut.hautbox.data.campus.UtilityMeterRecord
import cn.edu.haut.hautbox.data.campus.WebDavBackupClient
import cn.edu.haut.hautbox.data.demo.DemoData
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.GradeSummary
import cn.edu.haut.hautbox.data.store.CourseOverride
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

        val ics = ScheduleExporter.buildIcs(
            data = sch,
            periods = PeriodTimes.defaults,
            exams = DemoData.exams(),
            deadlines = DeadlineStore.demoDeadlines(),
        )
        assertTrue(ics.contains("\r\n"))
        assertTrue(ics.contains("BEGIN:VCALENDAR"))
        assertTrue(ics.contains("BEGIN:VEVENT"))
        assertTrue(ics.contains("BEGIN:VALARM"))
        assertTrue(ics.contains("TRIGGER:-PT15M"))
        assertTrue(ics.contains("[考试]"))
        assertTrue(ics.contains("[DDL]"))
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
        val timer = FocusTimerController(clock = { now })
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

    @Test
    fun `focusTimerController snapshot survives process recreation`() {
        var now = 2_000_000L
        val original = FocusTimerController(clock = { now })
        original.setDuration(45)
        original.updateCourse("操作系统原理")
        original.start()
        now += 10 * 60_000L
        val snap = original.snapshot()

        val restored = FocusTimerController(clock = { now })
        restored.restore(snap)
        assertEquals(45, restored.durationMinutes)
        assertEquals("操作系统原理", restored.courseName)
        assertTrue(restored.isRunning)
        assertEquals("35:00", FocusTimerController.formatClock(restored.remainingMs()))

        // 进程杀掉后时间已过结束点 -> 直接判定已完成
        now += 36 * 60_000L
        assertTrue(restored.isFinished())
    }

    @Test
    fun `deadlineStore formats urgency and round-trips json`() {
        val base = 1_762_220_000_000L
        val urgent = DeadlineItem("d1", "红黑树实验", "数据结构", base + 5 * 3_600_000L, false, "交截图")
        val overdue = DeadlineItem("d2", "旧作业", null, base - 2 * 3_600_000L, false)
        assertEquals(DeadlineUrgency.CRITICAL, DeadlineStore.urgencyOf(urgent, base))
        assertEquals("剩 5 小时", DeadlineStore.formatCountdown(urgent.dueMillis, base))
        assertEquals(DeadlineUrgency.OVERDUE, DeadlineStore.urgencyOf(overdue, base))
        assertTrue(DeadlineStore.formatCountdown(overdue.dueMillis, base).contains("逾期"))

        val decoded = DeadlineStore.decode(DeadlineStore.encode(listOf(urgent, overdue)))
        assertEquals(2, decoded.size)
        assertEquals("红黑树实验", decoded[0].title)
        assertEquals("交截图", decoded[0].note)
    }

    @Test
    fun `localBackupManager round-trips personal data without credentials`() {
        val payload = BackupPayload(
            schemaVersion = LocalBackupManager.SCHEMA_VERSION,
            exportedAtMillis = 123456L,
            periods = PeriodTimes.defaults,
            termStartOverride = LocalDate.of(2026, 8, 31),
            customCourses = listOf(Course("custom-1", "考研数学", day = 6, startPeriod = 1, endPeriod = 2, weeks = setOf(1, 2), isCustom = true)),
            courseOverrides = mapOf("c1" to CourseOverride("c1", "数据结构（改）", "莲8-101", "王老师", 1, 3, 4, setOf(1, 3), "1,3周")),
            skippedClassKeys = setOf("2026-11-04::c1"),
            deadlines = DeadlineStore.demoDeadlines(1_762_220_000_000L),
            utilityRecords = listOf(UtilityMeterRecord("u1", 1000L, "莲2-408", 55.2, 8.1)),
            focusSessions = listOf(FocusSession("f1", "高数", 25, 2000L)),
            savedBooks = HautLibraryOpacClient.demoBooks().take(1),
            librarySearchHistory = listOf("数据结构", "算法导论"),
            dateRemaps = listOf(DateRemap("2026-10-10", 3, "国庆调休")),
        )
        val json = LocalBackupManager.exportJson(payload)
        assertFalse(json.contains("password", ignoreCase = true))
        assertFalse(json.contains("cookie", ignoreCase = true))

        val restored = LocalBackupManager.importJson(json).getOrThrow()
        assertEquals(1, restored.customCourses.size)
        assertEquals("数据结构（改）", restored.courseOverrides["c1"]?.name)
        assertEquals(setOf("2026-11-04::c1"), restored.skippedClassKeys)
        assertEquals(3, restored.deadlines.size)
        assertEquals(1, restored.savedBooks.size)
        assertEquals(listOf("数据结构", "算法导论"), restored.librarySearchHistory)
        assertEquals(1, restored.dateRemaps.size)
        assertEquals(3, restored.dateRemaps[0].targetDayOfWeek)
    }

    @Test
    fun `dateRemapStore resolves holiday and makeup weekday`() {
        val remaps = listOf(
            DateRemap("2026-10-01", 0, "国庆"),
            DateRemap("2026-10-10", 3, "补周三"),
        )
        assertNull(DateRemapStore.effectiveWeekday(LocalDate.of(2026, 10, 1), remaps))
        assertEquals(3, DateRemapStore.effectiveWeekday(LocalDate.of(2026, 10, 10), remaps))
        assertEquals(2, DateRemapStore.effectiveWeekday(LocalDate.of(2026, 10, 13), remaps))

        val rt = DateRemapStore.decode(DateRemapStore.encode(remaps))
        assertEquals(2, rt.size)
        assertTrue(rt[0].isHoliday)
        assertEquals("调休 · 按周三课表", rt[1].summaryLabel)
    }

    @Test
    fun `gradeAnalytics computes score bands and credit buckets`() {
        val items = listOf(
            GradeItem("高数", "92", 92.0, 5.0, 4.2, "必修课", courseCode = "M1"),
            GradeItem("线代", "84", 84.0, 3.0, 3.4, "必修课", courseCode = "M2"),
            GradeItem("摄影", "95", 95.0, 2.0, 4.5, "选修课", courseCode = "E1"),
            GradeItem("金工实习", "78", 78.0, 2.0, 2.8, "实践环节", courseCode = "P1"),
        )
        val summary = GradeAnalytics.compute(items)
        assertEquals(4, summary.totalNumeric)
        assertEquals(50, summary.excellentRate) // 2 of 4 are 90+
        assertEquals(2, summary.bands.first { it.label == "90+" }.count)
        assertEquals(1, summary.bands.first { it.label == "80-89" }.count)
        assertEquals(8.0, summary.buckets.first { it.label == "必修" }.credits, 0.01)
        assertEquals(2.0, summary.buckets.first { it.label == "选修" }.credits, 0.01)
        assertEquals(2.0, summary.buckets.first { it.label == "实践/其他" }.credits, 0.01)
    }

    @Test
    fun `webDavBackupClient resolves target URL and Basic Auth header`() {
        assertEquals(
            "https://dav.jianguoyun.com/dav/haut-box/backup.json",
            WebDavBackupClient.resolveTargetUrl("https://dav.jianguoyun.com/dav/", "/haut-box/backup.json"),
        )
        val header = WebDavBackupClient.buildBasicAuthHeader("user@haut.edu.cn", "secret123")
        assertTrue(header.startsWith("Basic "))
        assertEquals("Basic dXNlckBoYXV0LmVkdS5jbjpzZWNyZXQxMjM=", header)
    }

    @Test
    fun `peerScheduleMatcher exports parses and finds common free slots`() {
        val sch = DemoData.schedule(DemoData.currentTerm, LocalDate.of(2026, 11, 4))
        val compact = PeerScheduleMatcher.exportCompactJson(sch, label = "我的课表")
        assertFalse(compact.contains("password", ignoreCase = true))
        val parsed = PeerScheduleMatcher.parseCompactJson(compact).getOrThrow()
        assertEquals("我的课表", parsed.label)
        assertTrue(parsed.slots.isNotEmpty())

        val peer = PeerScheduleMatcher.demoPeerSchedule()
        val cells = PeerScheduleMatcher.compareWeek(sch.courses, peer.slots, week = 9, dayCount = 5)
        assertEquals(25, cells.size)
        assertTrue(cells.any { it.state == SlotMatchState.BOTH_FREE })
        val summary = PeerScheduleMatcher.summarizeBestFreeSlots(cells)
        assertTrue(summary.isNotEmpty())
    }

    @Test
    fun `appUpdateChecker compares versions and builds domestic mirror apk urls`() {
        assertTrue(AppUpdateChecker.compareVersions("2.3.0", "2.4.0") < 0)
        assertEquals(0, AppUpdateChecker.compareVersions("v2.4.0", "2.4.0"))
        assertTrue(AppUpdateChecker.compareVersions("2.4.1", "2.4.0") > 0)

        val sample = """
            {
              "tag_name": "v2.4.0",
              "name": "HAUT BOX v2.4.0",
              "body": "- 共同空课对比\n- 国内直连镜像下载",
              "html_url": "https://github.com/Daynight2U/haut-box/releases/tag/v2.4.0",
              "assets": [
                {
                  "name": "haut-box-v2.4.0-universal.apk",
                  "size": 1410000,
                  "browser_download_url": "https://github.com/Daynight2U/haut-box/releases/download/v2.4.0/haut-box-v2.4.0-universal.apk"
                }
              ]
            }
        """.trimIndent()
        val info = AppUpdateChecker.parseReleaseJson(sample, currentVersion = "2.3.0")
        assertTrue(info.hasUpdate)
        assertEquals("2.4.0", info.versionName)
        assertEquals(1410000L, info.apkSizeBytes)

        val ghfast = AppUpdateChecker.DOWNLOAD_MIRRORS.first { it.id == "ghfast" }
        val ghproxy = AppUpdateChecker.DOWNLOAD_MIRRORS.first { it.id == "ghproxy" }
        val direct = AppUpdateChecker.DOWNLOAD_MIRRORS.first { it.id == "direct" }
        assertTrue(info.mirroredApkUrl(ghfast)!!.startsWith("https://ghfast.top/https://github.com/"))
        assertTrue(info.mirroredApkUrl(ghproxy)!!.startsWith("https://gh-proxy.com/https://github.com/"))
        assertTrue(info.mirroredApkUrl(direct)!!.startsWith("https://github.com/"))
    }

    @Test
    fun `gradeAnalytics detects newly published grades and graduation progress`() {
        val prev = listOf(
            GradeItem("高数", "90", 90.0, 5.0, 4.0, "必修课", courseCode = "M1", termLabel = "2026秋"),
        )
        val curr = listOf(
            GradeItem("高数", "90", 90.0, 5.0, 4.0, "必修课", courseCode = "M1", termLabel = "2026秋"),
            GradeItem("数据结构", "94", 94.0, 4.0, 4.4, "必修课", courseCode = "CS1", termLabel = "2026秋"),
        )
        val diff = GradeAnalytics.findNewlyPublished(prev, curr)
        assertEquals(1, diff.size)
        assertEquals("数据结构", diff[0].name)

        assertEquals(0, GradeAnalytics.findNewlyPublished(emptyList(), curr).size)
        assertEquals(50, GradeAnalytics.graduationProgressPercent(80.0, 160.0))
        assertEquals(100, GradeAnalytics.graduationProgressPercent(180.0, 160.0))
    }
}
