package cn.edu.haut.hautbox.data.api

import cn.edu.haut.hautbox.core.net.ZfException
import cn.edu.haut.hautbox.core.net.ZfHttp
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.ExamItem
import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.PracticalCourse
import cn.edu.haut.hautbox.data.model.ScheduleData
import cn.edu.haut.hautbox.data.model.StudentInfo
import cn.edu.haut.hautbox.data.model.Term
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

data class ApiResult<T>(
    val data: T,
    val raw: String,
)

/**
 * 河南工业大学正方教务数据接口层。
 * 保留原始 JSON 报文用于本地离线缓存与字段升级排查，同时宽松解析避免缺字段崩溃。
 */
class ZfApi(private val http: ZfHttp) {

    fun fetchSchedule(xnm: String = "", xqm: String = ""): ApiResult<ScheduleData> {
        val resp = http.postForm(
            "/kbcx/xskbcx_cxXsKb.html",
            form = mapOf("xnm" to xnm, "xqm" to xqm, "kzlx" to "ck"),
            query = mapOf("gnmkdm" to "N2151"),
        )
        if (!resp.isJson) {
            throw ZfException("课表接口返回的不是 JSON（可能是登录会话已失效）", code = "session")
        }
        return ApiResult(parseSchedule(resp.body, xnm = xnm, xqm = xqm), resp.body)
    }

    fun fetchExams(xnm: String = "", xqm: String = ""): ApiResult<List<ExamItem>> {
        val resp = http.postForm(
            "/kwgl/kscx_cxXsksxxIndex.html",
            form = mapOf(
                "xnm" to xnm,
                "xqm" to xqm,
                "ksmcdmb_id" to "",
                "kc" to "",
                "ksrq" to "",
                "kkbm_id" to "",
                "_search" to "false",
                "nd" to ms(),
                "queryModel.showCount" to "100",
                "queryModel.currentPage" to "1",
                "queryModel.sortName" to "",
                "queryModel.sortOrder" to "asc",
            ),
            query = mapOf("doType" to "query", "gnmkdm" to "N358105"),
        )
        if (!resp.isJson) {
            throw ZfException("考试接口返回异常（会话可能已过期）", code = "session")
        }
        return ApiResult(parseExams(resp.body), resp.body)
    }

    fun fetchGrades(xnm: String = "", xqm: String = ""): ApiResult<List<GradeItem>> {
        val resp = http.postForm(
            "/cjcx/cjcx_cxDgXscj.html",
            form = mapOf(
                "xnm" to xnm,
                "xqm" to xqm,
                "_search" to "false",
                "nd" to ms(),
                "queryModel.showCount" to "200",
                "queryModel.currentPage" to "1",
                "queryModel.sortName" to "",
                "queryModel.sortOrder" to "asc",
                "sfzcjx" to "0",
            ),
            query = mapOf("doType" to "query", "gnmkdm" to "N305005"),
        )
        if (!resp.isJson) {
            throw ZfException("成绩接口返回异常（会话可能已过期）", code = "session")
        }
        val termKey = if (xnm.isNotEmpty() && xqm.isNotEmpty()) "$xnm-$xqm" else null
        val termLabel = if (xnm.isNotEmpty() && xqm.isNotEmpty()) Term(xnm, xqm).displayLabel else null
        return ApiResult(parseGrades(resp.body, termKey = termKey, termLabel = termLabel), resp.body)
    }

    fun fetchTerms(): List<Term> {
        val resp = http.get("/cjcx/cjcx_cxDgXscj.html", query = mapOf("gnmkdm" to "N305005"))
        if (resp.finalPath.contains("login_slogin", ignoreCase = true) || resp.body.contains("id=\"csrftoken\"")) {
            throw ZfException("学期列表会话已过期", code = "session")
        }
        val years = parseOptions(resp.body, "xnm")
        val qms = parseOptions(resp.body, "xqm")
        val thisYear = LocalDate.now().year + 1
        val out = ArrayList<Term>()
        val usedQms = qms.ifEmpty { listOf("3" to "第一学期", "12" to "第二学期") }

        for ((yVal, yLabel) in years) {
            val yi = yVal.toIntOrNull()
            if (yi != null && yi > thisYear) continue
            for ((qVal, _) in usedQms) {
                out.add(Term(xnm = yVal, xqm = qVal, label = "$yLabel ${Term.termName(qVal)}"))
            }
        }
        if (out.isEmpty()) {
            val y = LocalDate.now().year
            for (i in 0 until 4) {
                val yr = y - i
                for (q in listOf("3", "12")) {
                    out.add(Term(xnm = yr.toString(), xqm = q, label = "$yr-${yr + 1} ${Term.termName(q)}"))
                }
            }
        }
        return out
    }

    companion object {
        fun parseSchedule(raw: String, xnm: String = "", xqm: String = ""): ScheduleData {
            val j = JSONObject(raw)
            val xsxx = j.optJSONObject("xsxx") ?: JSONObject()
            val kb = j.optJSONArray("kbList") ?: JSONArray()
            val courses = ArrayList<Course>(kb.length())
            for (i in 0 until kb.length()) {
                val obj = kb.optJSONObject(i) ?: continue
                Course.fromKb(obj, i)?.let { courses.add(it) }
            }

            val sjk = j.optJSONArray("sjkList") ?: JSONArray()
            val practicals = ArrayList<PracticalCourse>(sjk.length())
            for (i in 0 until sjk.length()) {
                val obj = sjk.optJSONObject(i) ?: continue
                PracticalCourse.fromSjk(obj)?.let { practicals.add(it) }
            }

            val resolvedXnm = xnm.ifEmpty { xsxx.optString("XNM", "") }
            val resolvedXqm = xqm.ifEmpty { xsxx.optString("XQM", "") }

            return ScheduleData(
                student = StudentInfo.fromXsxx(xsxx),
                courses = courses,
                practicalCourses = practicals,
                term = Term(
                    xnm = resolvedXnm,
                    xqm = resolvedXqm,
                    label = xsxx.optString("XQMMC", ""),
                ),
            )
        }

        fun parseExams(raw: String): List<ExamItem> {
            val trimmed = raw.trimStart()
            val items: JSONArray = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                JSONObject(trimmed).optJSONArray("items") ?: JSONArray()
            }
            return buildList {
                for (i in 0 until items.length()) {
                    items.optJSONObject(i)?.let { add(ExamItem.fromJson(it)) }
                }
            }
        }

        fun parseGrades(
            raw: String,
            termKey: String? = null,
            termLabel: String? = null,
        ): List<GradeItem> {
            val trimmed = raw.trimStart()
            val items: JSONArray = if (trimmed.startsWith("[")) {
                JSONArray(trimmed)
            } else {
                JSONObject(trimmed).optJSONArray("items") ?: JSONArray()
            }
            return buildList {
                for (i in 0 until items.length()) {
                    items.optJSONObject(i)?.let {
                        add(GradeItem.fromJson(it, termKey = termKey, termLabel = termLabel))
                    }
                }
            }
        }

        fun parseOptions(html: String, id: String): List<Pair<String, String>> {
            val selMatch = Regex("""<select[^>]*id="$id"[^>]*>([\s\S]*?)</select>""").find(html)
                ?: return emptyList()
            val body = selMatch.groupValues[1]
            val out = ArrayList<Pair<String, String>>()
            val optRe = Regex("""<option[^>]*value="([^"]*)"[^>]*>([^<]*)</option>""")
            for (m in optRe.findAll(body)) {
                val v = m.groupValues[1].trim()
                if (v.isEmpty()) continue
                out.add(v to m.groupValues[2].trim())
            }
            return out
        }

        private fun ms(): String = System.currentTimeMillis().toString()
    }
}
