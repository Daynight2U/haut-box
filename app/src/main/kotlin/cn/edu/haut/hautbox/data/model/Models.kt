package cn.edu.haut.hautbox.data.model

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.ceil
import kotlin.math.floor

private fun JSONObject.pick(vararg keys: String): String? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val v = optString(k, "").trim()
        if (v.isNotEmpty() && v != "null") return v
    }
    return null
}

private fun JSONObject.pickDouble(vararg keys: String): Double? {
    for (k in keys) {
        if (!has(k) || isNull(k)) continue
        val raw = opt(k) ?: continue
        if (raw is Number) return raw.toDouble()
        val parsed = raw.toString().trim().toDoubleOrNull()
        if (parsed != null) return parsed
    }
    return null
}

/**
 * 学期标识。正方约定：xqm 3=第一学期，12=第二学期，16=第三学期。
 */
data class Term(
    val xnm: String,
    val xqm: String,
    val label: String = "",
) {
    val key: String get() = "$xnm-$xqm"

    val displayLabel: String
        get() {
            val y = xnm.toIntOrNull()
            return if (y == null) {
                label.ifEmpty { termName(xqm) }
            } else {
                "$y-${y + 1} ${termName(xqm)}"
            }
        }

    val shortLabel: String
        get() {
            val y = xnm.toIntOrNull() ?: return displayLabel
            val tail = ((y + 1) % 100).toString().padStart(2, '0')
            val half = when (xqm) {
                "3" -> "上"
                "12" -> "下"
                else -> "三"
            }
            return "${y % 100}-$tail $half"
        }

    fun toJson(): JSONObject = JSONObject()
        .put("xnm", xnm)
        .put("xqm", xqm)
        .put("label", label)

    companion object {
        fun fromJson(o: JSONObject): Term = Term(
            xnm = o.optString("xnm", ""),
            xqm = o.optString("xqm", ""),
            label = o.optString("label", ""),
        )

        fun termName(xqm: String): String = when (xqm) {
            "3" -> "第一学期"
            "12" -> "第二学期"
            "16" -> "第三学期"
            else -> "第${xqm}学期"
        }
    }
}

data class StudentInfo(
    val name: String? = null,
    val id: String? = null,
    val grade: String? = null,
    val major: String? = null,
    val className: String? = null,
    val currentWeek: Int? = null,
    val termName: String? = null,
    val termStart: String? = null,
    val termEnd: String? = null,
    val totalWeeks: Int? = null,
) {
    companion object {
        fun fromXsxx(xs: JSONObject): StudentInfo {
            var week = xs.pick("DQZ", "dqz", "ZC")?.toIntOrNull()
            val start = xs.pick("XQKSSJ1", "xqkssj1")
            val end = xs.pick("XQJSSJ1", "xqjssj1")
            var total: Int? = null
            if (start != null && end != null) {
                val s = runCatching { LocalDate.parse(start.replace('/', '-')) }.getOrNull()
                val e = runCatching { LocalDate.parse(end.replace('/', '-')) }.getOrNull()
                if (s != null && e != null) {
                    val days = java.time.temporal.ChronoUnit.DAYS.between(s, e).toDouble()
                    total = ceil(days / 7.0).toInt().coerceIn(1, 30)
                    if (week == null) {
                        val elapsed = java.time.temporal.ChronoUnit.DAYS.between(s, LocalDate.now()).toDouble()
                        week = floor(elapsed / 7.0).toInt() + 1
                    }
                }
            }
            return StudentInfo(
                name = xs.pick("XM", "xm"),
                id = xs.pick("XH_ID", "XH", "xh"),
                grade = xs.pick("NJDM_DISPLAY", "NJDM_ID", "NJDM", "njmc"),
                major = xs.pick("ZYMCC", "ZYMC", "zymc"),
                className = xs.pick("BH_ID", "BJMC", "bj"),
                currentWeek = week?.takeIf { it in 1..39 },
                termName = xs.pick("XQMMC", "xqmmc"),
                termStart = start,
                termEnd = end,
                totalWeeks = total,
            )
        }
    }
}

data class Course(
    val id: String,
    val name: String,
    val courseCode: String? = null,
    val teacher: String? = null,
    val room: String? = null,
    /** 1 = 周一 ... 7 = 周日 */
    val day: Int,
    val startPeriod: Int,
    val endPeriod: Int,
    val weeks: Set<Int>,
    val rawWeeks: String? = null,
    val credits: String? = null,
    val nature: String? = null,
    val isCustom: Boolean = false,
) {
    fun activeIn(week: Int): Boolean = weeks.isEmpty() || weeks.contains(week)

    val shortRoom: String?
        get() = room?.let { shortenRoom(it) }

    fun toCustomJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("courseCode", courseCode ?: "")
        .put("teacher", teacher ?: "")
        .put("room", room ?: "")
        .put("day", day)
        .put("startPeriod", startPeriod)
        .put("endPeriod", endPeriod)
        .put("rawWeeks", rawWeeks ?: "")
        .put("weeks", JSONArray(weeks.sorted()))
        .put("credits", credits ?: "")
        .put("nature", nature ?: "自定义")

    companion object {
        private val ROOM_RE = Regex("""^(\D{0,4}?)(\d{1,3})\s*号?\s*教学?楼?\s*(\d{2,4})""")

        fun shortenRoom(room: String): String {
            val m = ROOM_RE.find(room.trim())
            if (m != null) {
                return "${m.groupValues[1]}${m.groupValues[2]}-${m.groupValues[3]}"
            }
            return room.trim()
        }

        /** 解析 "1-16周" / "1-8周(单)" / "2-14周(双)" / "3,5,7周" / "第14周" */
        fun parseWeeks(raw: String?): Set<Int> {
            if (raw.isNullOrBlank()) return emptySet()
            val text = raw.replace("周", "").replace("第", "").replace(" ", "")
            val oddOnly = raw.contains('单')
            val evenOnly = raw.contains('双')
            val out = LinkedHashSet<Int>()
            for (seg in text.split(',', '，', '、')) {
                val clean = seg.replace(Regex("""[^0-9\-]"""), "")
                if (clean.isEmpty()) continue
                if ('-' in clean) {
                    val parts = clean.split('-')
                    val a = parts.getOrNull(0)?.toIntOrNull() ?: continue
                    val b = parts.getOrNull(1)?.toIntOrNull() ?: a
                    val limit = minOf(b, a + 30)
                    for (w in a..limit) {
                        if (oddOnly && w % 2 == 0) continue
                        if (evenOnly && w % 2 != 0) continue
                        out.add(w)
                    }
                } else {
                    val w = clean.toIntOrNull() ?: continue
                    if (oddOnly && w % 2 == 0) continue
                    if (evenOnly && w % 2 != 0) continue
                    out.add(w)
                }
            }
            return out
        }

        /** 解析节次 "1-2" / "3" / "05-06节" */
        fun parsePeriods(jcs: String?, jcor: String?): Pair<Int, Int> {
            val src = (jcs ?: jcor ?: "1-2").replace("节", "")
            val parts = src.split('-')
            val a = parts.firstOrNull()?.replace(Regex("""[^0-9]"""), "")?.toIntOrNull() ?: 1
            val b = parts.getOrNull(1)?.replace(Regex("""[^0-9]"""), "")?.toIntOrNull() ?: a
            return a.coerceIn(1, 12) to maxOf(a, b).coerceIn(1, 12)
        }

        fun fromKb(m: JSONObject, index: Int = 0): Course? {
            val name = m.pick("kcmc", "KCBM_DISPLAY", "kcbm") ?: return null
            val day = m.pick("xqj", "XQJ")?.toIntOrNull()
                ?: when (m.pick("xqjmc", "XQJMC")) {
                    "星期一" -> 1
                    "星期二" -> 2
                    "星期三" -> 3
                    "星期四" -> 4
                    "星期五" -> 5
                    "星期六" -> 6
                    "星期日" -> 7
                    else -> 1
                }
            val (s, e) = parsePeriods(m.pick("jcs", "jc"), m.pick("jcor"))
            val rawWeeks = m.pick("zcd", "zcmc")
            val weeks = parseWeeks(rawWeeks ?: m.pick("xqjmc"))
            val code = m.pick("kch", "kch_id")
            val room = m.pick("cdmc", "jxdd", "cdmc_id")
            return Course(
                id = "${code ?: name}-$day-$s-$e-$index",
                name = name,
                courseCode = code,
                teacher = m.pick("xm", "jsxm"),
                room = room,
                day = day.coerceIn(1, 7),
                startPeriod = s,
                endPeriod = e,
                weeks = weeks,
                rawWeeks = rawWeeks,
                credits = m.pick("xf"),
                nature = m.pick("kcxz", "kclb", "kclbmc"),
                isCustom = false,
            )
        }

        fun fromCustomJson(o: JSONObject): Course? {
            val name = o.optString("name", "").trim()
            if (name.isEmpty()) return null
            val wa = o.optJSONArray("weeks")
            val weeks = LinkedHashSet<Int>()
            if (wa != null) {
                for (i in 0 until wa.length()) {
                    val w = wa.optInt(i, -1)
                    if (w > 0) weeks.add(w)
                }
            }
            val rawWeeks = o.optString("rawWeeks", "").ifEmpty { null }
            return Course(
                id = o.optString("id", "custom-$name-${o.optInt("day", 1)}-${o.optInt("startPeriod", 1)}"),
                name = name,
                courseCode = o.optString("courseCode", "").ifEmpty { null },
                teacher = o.optString("teacher", "").ifEmpty { null },
                room = o.optString("room", "").ifEmpty { null },
                day = o.optInt("day", 1).coerceIn(1, 7),
                startPeriod = o.optInt("startPeriod", 1).coerceIn(1, 12),
                endPeriod = o.optInt("endPeriod", 2).coerceIn(1, 12),
                weeks = if (weeks.isEmpty() && rawWeeks != null) parseWeeks(rawWeeks) else weeks,
                rawWeeks = rawWeeks,
                credits = o.optString("credits", "").ifEmpty { null },
                nature = o.optString("nature", "自定义").ifEmpty { "自定义" },
                isCustom = true,
            )
        }
    }
}

/**
 * 实践环节 / 线上课程（来自正方 `sjkList`，无固定上课节次）。
 */
data class PracticalCourse(
    val name: String,
    val teacher: String? = null,
    val rawWeeks: String? = null,
    val weeks: Set<Int> = emptySet(),
    val credits: String? = null,
    val category: String? = null,
    val note: String? = null,
) {
    companion object {
        fun fromSjk(m: JSONObject): PracticalCourse? {
            val name = m.pick("kcmc", "sjkcgs") ?: return null
            val rawWeeks = m.pick("qsjsz", "zcd")
            return PracticalCourse(
                name = name,
                teacher = m.pick("jsxm", "xm"),
                rawWeeks = rawWeeks,
                weeks = Course.parseWeeks(rawWeeks),
                credits = m.pick("xf"),
                category = m.pick("kclb", "kclbmc"),
                note = m.pick("qtkcgs")?.substringAfterLast('/')?.takeIf { it != "无" && it.isNotBlank() },
            )
        }
    }
}

data class ScheduleData(
    val student: StudentInfo,
    val courses: List<Course>,
    val practicalCourses: List<PracticalCourse> = emptyList(),
    val term: Term? = null,
) {
    fun coursesInWeek(week: Int?): List<Course> =
        if (week == null) courses else courses.filter { it.activeIn(week) }
}

data class ExamItem(
    val name: String,
    val time: String? = null,
    val room: String? = null,
    val seat: String? = null,
    val mode: String? = null,
    val courseCode: String? = null,
    val examName: String? = null,
    val startAtMillis: Long? = null,
) {
    val timeRangeText: String
        get() {
            val m = TIME_RANGE_RE.find(time.orEmpty())
            if (m != null) {
                val h1 = m.groupValues[1].padStart(2, '0')
                val m1 = m.groupValues[2]
                val h2 = m.groupValues[3].padStart(2, '0')
                val m2 = m.groupValues[4]
                return "$h1:$m1 - $h2:$m2"
            }
            val start = startAtMillis ?: return time ?: "时间待定"
            val ldt = LocalDateTime.ofInstant(
                java.time.Instant.ofEpochMilli(start),
                ZoneId.systemDefault(),
            )
            return "${ldt.hour.toString().padStart(2, '0')}:${ldt.minute.toString().padStart(2, '0')}"
        }

    companion object {
        private val DATE_RE = Regex("""(\d{4})[-/年](\d{1,2})[-/月](\d{1,2})""")
        private val TIME_RE = Regex("""(\d{1,2}):(\d{2})""")
        private val TIME_RANGE_RE = Regex("""(\d{1,2}):(\d{2})\s*[-~至]\s*(\d{1,2}):(\d{2})""")

        fun fromJson(m: JSONObject): ExamItem {
            val t = m.pick("kssj", "ksrq", "kssjms", "KSSJ")
            var millis: Long? = null
            if (t != null) {
                val dm = DATE_RE.find(t)
                if (dm != null) {
                    val y = dm.groupValues[1].toInt()
                    val mon = dm.groupValues[2].toInt()
                    val day = dm.groupValues[3].toInt()
                    val tm = TIME_RE.find(t)
                    val hh = tm?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    val mm = tm?.groupValues?.get(2)?.toIntOrNull() ?: 0
                    millis = runCatching {
                        LocalDateTime.of(y, mon, day, hh, mm)
                            .atZone(ZoneId.systemDefault())
                            .toInstant()
                            .toEpochMilli()
                    }.getOrNull()
                }
            }
            return ExamItem(
                name = m.pick("kcmc", "kcmc_display", "kc") ?: "未知考试",
                time = t,
                room = m.pick("cdmc", "kscd", "jxdd", "JXDD"),
                seat = m.pick("zwh", "cwh", "seat"),
                mode = m.pick("ksfs", "ksfsmc", "khfs", "ksxz"),
                courseCode = m.pick("kch", "kch_id"),
                examName = m.pick("ksmc"),
                startAtMillis = millis,
            )
        }
    }
}

data class GradeItem(
    val name: String,
    val score: String? = null,
    val numericScore: Double? = null,
    val credit: Double? = null,
    val gpa: Double? = null,
    val nature: String? = null,
    val category: String? = null,
    val teacher: String? = null,
    val courseCode: String? = null,
    val examType: String? = null,
    val termKey: String? = null,
    val termLabel: String? = null,
    val isPass: Boolean? = null,
) {
    val creditValue: Double get() = credit ?: 0.0

    companion object {
        fun fromJson(m: JSONObject, termKey: String? = null, termLabel: String? = null): GradeItem {
            val score = m.pick("cj", "zf", "cjjd")
            val bfz = m.pickDouble("bfzcj")
            val parsedScore = score?.toDoubleOrNull() ?: bfz
            val pass = when (score) {
                null -> null
                "通过", "合格", "优秀", "优", "良好", "良", "中等", "中", "及格" -> true
                "不通过", "不合格", "不及格", "缺考", "缓考" -> false
                else -> score.toDoubleOrNull()?.let { it >= 60.0 }
            }
            val xnm = m.pick("xnm")
            val xqm = m.pick("xqm")
            val resolvedKey = termKey ?: if (xnm != null && xqm != null) "$xnm-$xqm" else null
            val resolvedLabel = termLabel ?: if (xnm != null && xqm != null) Term(xnm, xqm).displayLabel else null

            return GradeItem(
                name = m.pick("kcmc", "kcbm_display") ?: "未知课程",
                score = score,
                numericScore = parsedScore,
                credit = m.pickDouble("xf", "xs"),
                gpa = m.pickDouble("jd", "zfjd"),
                nature = m.pick("kcxzmc", "kcxz", "kclbmc"),
                category = m.pick("kclbmc", "kclb"),
                teacher = m.pick("jsxm", "xm"),
                courseCode = m.pick("kch", "kch_id"),
                examType = m.pick("ksxz", "khfsmc"),
                termKey = resolvedKey,
                termLabel = resolvedLabel,
                isPass = pass,
            )
        }
    }
}

/**
 * 成绩统计（使用 BigDecimal 进行高精度加权 GPA 运算，并支持重修去重）。
 */
data class GradeSummary(
    val items: List<GradeItem>,
    val gpa: Double,
    val credits: Double,
    val averageScore: Double?,
    val count: Int,
    val passCount: Int,
) {
    companion object {
        fun of(list: List<GradeItem>, deduplicateRetakes: Boolean = true): GradeSummary {
            val effective = if (deduplicateRetakes) deduplicate(list) else list

            var gpaCreditSum = BigDecimal.ZERO
            var gpaWeightedSum = BigDecimal.ZERO
            var totalCredit = BigDecimal.ZERO
            var scoreCreditSum = BigDecimal.ZERO
            var scoreWeightedSum = BigDecimal.ZERO
            var passCount = 0

            for (g in effective) {
                val cr = g.credit?.let { BigDecimal.valueOf(it) }
                if (cr != null && cr > BigDecimal.ZERO) {
                    totalCredit = totalCredit.add(cr)
                }
                if (g.isPass == true) passCount++

                if (cr != null && cr > BigDecimal.ZERO && g.gpa != null) {
                    val gp = BigDecimal.valueOf(g.gpa)
                    gpaCreditSum = gpaCreditSum.add(cr)
                    gpaWeightedSum = gpaWeightedSum.add(cr.multiply(gp))
                }
                if (cr != null && cr > BigDecimal.ZERO && g.numericScore != null) {
                    val sc = BigDecimal.valueOf(g.numericScore)
                    scoreCreditSum = scoreCreditSum.add(cr)
                    scoreWeightedSum = scoreWeightedSum.add(cr.multiply(sc))
                }
            }

            val gpaVal = if (gpaCreditSum > BigDecimal.ZERO) {
                gpaWeightedSum.divide(gpaCreditSum, 2, RoundingMode.HALF_UP).toDouble()
            } else 0.0

            val avgScore = if (scoreCreditSum > BigDecimal.ZERO) {
                scoreWeightedSum.divide(scoreCreditSum, 1, RoundingMode.HALF_UP).toDouble()
            } else null

            return GradeSummary(
                items = list,
                gpa = gpaVal,
                credits = totalCredit.setScale(1, RoundingMode.HALF_UP).toDouble(),
                averageScore = avgScore,
                count = effective.size,
                passCount = passCount,
            )
        }

        /** 按课程代码或课程名去重，保留最高绩点/最高分记录 */
        fun deduplicate(list: List<GradeItem>): List<GradeItem> {
            val map = LinkedHashMap<String, GradeItem>()
            for (item in list) {
                val key = (item.courseCode?.takeIf { it.isNotBlank() } ?: item.name).trim()
                val existing = map[key]
                if (existing == null || rankOf(item) > rankOf(existing)) {
                    map[key] = item
                }
            }
            return map.values.toList()
        }

        private fun rankOf(g: GradeItem): Double =
            (g.gpa ?: -1.0) * 1000.0 + (g.numericScore ?: -1.0)
    }
}
