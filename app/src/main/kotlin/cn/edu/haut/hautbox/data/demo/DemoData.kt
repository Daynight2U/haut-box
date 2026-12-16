package cn.edu.haut.hautbox.data.demo

import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.ExamItem
import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.PracticalCourse
import cn.edu.haut.hautbox.data.model.ScheduleData
import cn.edu.haut.hautbox.data.model.StudentInfo
import cn.edu.haut.hautbox.data.model.Term
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * 演示模式数据（模拟河南工业大学莲花街校区真实课程、实践环节、多学期成绩与考试安排）。
 * 用于登录前体验界面或作为截图/UI 测试基准数据。
 */
object DemoData {
    val currentTerm: Term = TermCalendar.currentTerm()

    val terms: List<Term> by lazy {
        val curY = currentTerm.xnm.toIntOrNull() ?: 2026
        listOf(
            currentTerm,
            Term((curY - 1).toString(), "12", "${curY - 1}-$curY 第二学期"),
            Term((curY - 1).toString(), "3", "${curY - 1}-$curY 第一学期"),
            Term((curY - 2).toString(), "12", "${curY - 2}-${curY - 1} 第二学期"),
        )
    }

    fun schedule(term: Term = currentTerm, now: LocalDate = LocalDate.now()): ScheduleData {
        val (start, totalWeeks) = TermCalendar.startOf(term)
        val week = TermCalendar.weekOf(term, now = now)?.coerceIn(1, totalWeeks) ?: 10
        val allWeeks = (1..16).toSet()
        val earlyWeeks = (1..12).toSet()

        return ScheduleData(
            student = StudentInfo(
                name = "张工大",
                id = "202414070108",
                grade = "2024",
                major = "计算机科学与技术",
                className = "计科2401",
                currentWeek = week,
                termName = term.displayLabel,
                termStart = start.toString(),
                totalWeeks = totalWeeks,
            ),
            courses = listOf(
                Course(
                    id = "demo-1",
                    name = "数据结构与算法",
                    courseCode = "Z0103101",
                    teacher = "王志远",
                    room = "莲4号教学楼214",
                    day = 1,
                    startPeriod = 1,
                    endPeriod = 2,
                    weeks = allWeeks,
                    rawWeeks = "1-16周",
                    credits = "4.0",
                    nature = "必修",
                ),
                Course(
                    id = "demo-2",
                    name = "大学英语（三）",
                    courseCode = "T0111103",
                    teacher = "陈蕾",
                    room = "莲8号教学楼311",
                    day = 1,
                    startPeriod = 3,
                    endPeriod = 4,
                    weeks = allWeeks,
                    rawWeeks = "1-16周",
                    credits = "2.5",
                    nature = "必修",
                ),
                Course(
                    id = "demo-3",
                    name = "操作系统原理",
                    courseCode = "Z0103204",
                    teacher = "李明辉",
                    room = "莲32号教学楼528",
                    day = 1,
                    startPeriod = 5,
                    endPeriod = 6,
                    weeks = allWeeks,
                    rawWeeks = "1-16周",
                    credits = "3.5",
                    nature = "必修",
                ),
                Course(
                    id = "demo-4",
                    name = "高等数学 A（下）",
                    courseCode = "T0112002",
                    teacher = "赵敏",
                    room = "莲4号教学楼106",
                    day = 2,
                    startPeriod = 1,
                    endPeriod = 2,
                    weeks = allWeeks,
                    rawWeeks = "1-16周",
                    credits = "5.0",
                    nature = "必修",
                ),
                Course(
                    id = "demo-5",
                    name = "计算机组成原理",
                    courseCode = "Z0103201",
                    teacher = "周建国",
                    room = "莲32号教学楼402",
                    day = 2,
                    startPeriod = 5,
                    endPeriod = 6,
                    weeks = earlyWeeks,
                    rawWeeks = "1-12周",
                    credits = "3.5",
                    nature = "必修",
                ),
                Course(
                    id = "demo-6",
                    name = "数字逻辑实验",
                    courseCode = "Z0103209",
                    teacher = "杨柳",
                    room = "实验楼B305",
                    day = 2,
                    startPeriod = 9,
                    endPeriod = 10,
                    weeks = setOf(2, 4, 6, 8, 10, 12, 14),
                    rawWeeks = "2-14周(双)",
                    credits = "1.0",
                    nature = "必修",
                ),
                Course(
                    id = "demo-7",
                    name = "数据结构与算法",
                    courseCode = "Z0103101",
                    teacher = "王志远",
                    room = "莲4号教学楼214",
                    day = 3,
                    startPeriod = 3,
                    endPeriod = 4,
                    weeks = allWeeks,
                    rawWeeks = "1-16周",
                    credits = "4.0",
                    nature = "必修",
                ),
                Course(
                    id = "demo-8",
                    name = "数据库系统概论",
                    courseCode = "Z0103302",
                    teacher = "刘恺",
                    room = "莲32号教学楼501",
                    day = 3,
                    startPeriod = 7,
                    endPeriod = 8,
                    weeks = allWeeks,
                    rawWeeks = "1-16周",
                    credits = "3.0",
                    nature = "必修",
                ),
                Course(
                    id = "demo-9",
                    name = "马克思主义基本原理",
                    courseCode = "T0116102",
                    teacher = "崔荣",
                    room = "莲1号教学楼112",
                    day = 4,
                    startPeriod = 1,
                    endPeriod = 2,
                    weeks = allWeeks,
                    rawWeeks = "1-16周",
                    credits = "3.0",
                    nature = "必修",
                ),
                Course(
                    id = "demo-10",
                    name = "网球运动",
                    courseCode = "T0119104",
                    teacher = "张梓承",
                    room = "北区网球场",
                    day = 4,
                    startPeriod = 5,
                    endPeriod = 6,
                    weeks = (3..15).toSet(),
                    rawWeeks = "3-15周",
                    credits = "1.0",
                    nature = "必修",
                ),
                Course(
                    id = "demo-11",
                    name = "线性代数",
                    courseCode = "T0112008",
                    teacher = "孙晓东",
                    room = "莲8号教学楼204",
                    day = 5,
                    startPeriod = 1,
                    endPeriod = 2,
                    weeks = earlyWeeks,
                    rawWeeks = "1-12周",
                    credits = "2.5",
                    nature = "必修",
                ),
                Course(
                    id = "demo-12",
                    name = "人工智能导论",
                    courseCode = "Z0103408",
                    teacher = "高翔",
                    room = "莲32号教学楼310",
                    day = 5,
                    startPeriod = 3,
                    endPeriod = 4,
                    weeks = allWeeks,
                    rawWeeks = "1-16周",
                    credits = "2.0",
                    nature = "选修",
                ),
            ),
            practicalCourses = listOf(
                PracticalCourse(
                    name = "软件工程综合实践",
                    teacher = "王志远, 李明辉",
                    rawWeeks = "17-18周",
                    weeks = setOf(17, 18),
                    credits = "2.0",
                    category = "实践环节",
                ),
                PracticalCourse(
                    name = "创新创业导论（线上）",
                    teacher = "学习通001",
                    rawWeeks = "3-12周",
                    weeks = (3..12).toSet(),
                    credits = "1.0",
                    category = "通识选修",
                    note = "在学习通平台完成在线学习与考核",
                ),
            ),
            term = term,
        )
    }

    fun exams(now: LocalDateTime = LocalDateTime.now()): List<ExamItem> {
        fun at(daysOffset: Long, hour: Int, min: Int, durHours: Long = 2): Pair<String, Long> {
            val start = now.toLocalDate().plusDays(daysOffset).atTime(hour, min)
            val end = start.plusHours(durHours)
            val str = "%04d-%02d-%02d(%02d:%02d-%02d:%02d)".format(
                start.year, start.monthValue, start.dayOfMonth,
                start.hour, start.minute, end.hour, end.minute,
            )
            val millis = start.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            return str to millis
        }

        val (t1, m1) = at(3, 9, 0)
        val (t2, m2) = at(7, 14, 30)
        val (t3, m3) = at(12, 16, 20)
        val (t4, m4) = at(-5, 9, 0)

        return listOf(
            ExamItem("数据结构与算法", t1, "莲4号教学楼214", "28", "闭卷笔试", "Z0103101", "期末集中考试", m1),
            ExamItem("操作系统原理", t2, "莲32号教学楼501", "42", "闭卷笔试", "Z0103204", "期末集中考试", m2),
            ExamItem("大学英语（三）", t3, "莲8号教学楼311", "16", "闭卷+听力", "T0111103", "期末集中考试", m3),
            ExamItem("计算机组成原理（期中）", t4, "莲32号教学楼402", "19", "随堂测验", "Z0103201", "分散随堂考试", m4),
        )
    }

    fun gradesByTerm(): Map<String, List<GradeItem>> {
        val tList = terms
        val t0 = tList[0]
        val t1 = tList[1]
        val t2 = tList[2]
        val t3 = tList[3]

        return mapOf(
            t0.key to listOf(
                GradeItem("数据结构与算法", "93", 93.0, 4.0, 4.3, "必修课", "学科平台", "王志远", "Z0103101", "正常考试", t0.key, t0.displayLabel, true),
                GradeItem("操作系统原理", "89", 89.0, 3.5, 3.9, "必修课", "专业核心", "李明辉", "Z0103204", "正常考试", t0.key, t0.displayLabel, true),
                GradeItem("大学英语（三）", "86", 86.0, 2.5, 3.6, "必修课", "通识教育", "陈蕾", "T0111103", "正常考试", t0.key, t0.displayLabel, true),
                GradeItem("数字逻辑实验", "优", 95.0, 1.0, 4.5, "必修课", "实践环节", "杨柳", "Z0103209", "正常考试", t0.key, t0.displayLabel, true),
                GradeItem("人工智能导论", "91", 91.0, 2.0, 4.1, "选修课", "专业拓展", "高翔", "Z0103408", "正常考试", t0.key, t0.displayLabel, true),
                GradeItem("形势与政策（四）", "97", 97.0, 0.25, 4.7, "必修课", "通识教育", "李利平", "T0116109", "正常考试", t0.key, t0.displayLabel, true),
            ),
            t1.key to listOf(
                GradeItem("高等数学 A（上）", "88", 88.0, 5.0, 3.8, "必修课", "通识教育", "赵敏", "T0112001", "正常考试", t1.key, t1.displayLabel, true),
                GradeItem("程序设计基础", "94", 94.0, 4.0, 4.4, "必修课", "学科平台", "王志远", "Z0103001", "正常考试", t1.key, t1.displayLabel, true),
                GradeItem("大学物理实验", "85", 85.0, 2.0, 3.5, "必修课", "通识教育", "白燕枝", "T0112141", "正常考试", t1.key, t1.displayLabel, true),
            ),
            t2.key to listOf(
                GradeItem("离散数学", "84", 84.0, 3.5, 3.4, "必修课", "专业核心", "周建国", "Z0103105", "正常考试", t2.key, t2.displayLabel, true),
                GradeItem("线性代数", "90", 90.0, 2.5, 4.0, "必修课", "通识教育", "孙晓东", "T0112008", "正常考试", t2.key, t2.displayLabel, true),
            ),
            t3.key to listOf(
                GradeItem("大学计算机基础", "82", 82.0, 2.5, 3.2, "必修课", "通识教育", "刘恺", "T0103001", "正常考试", t3.key, t3.displayLabel, true),
                GradeItem("思想道德与法治", "87", 87.0, 3.0, 3.7, "必修课", "通识教育", "崔荣", "T0116101", "正常考试", t3.key, t3.displayLabel, true),
            ),
        )
    }
}
