package cn.edu.haut.hautbox.data.campus

import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.store.CourseOverride
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * 换机无损本地 JSON 备份与恢复（严格排除任何账号密码、Cookie 与水电绑定账号）。
 */
data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val periods: List<Pair<String, String>>,
    val termStartOverride: LocalDate?,
    val customCourses: List<Course>,
    val courseOverrides: Map<String, CourseOverride>,
    val skippedClassKeys: Set<String>,
    val deadlines: List<DeadlineItem>,
    val utilityRecords: List<UtilityMeterRecord>,
    val focusSessions: List<FocusSession>,
    val savedBooks: List<CatalogBook>,
    val librarySearchHistory: List<String>,
    val dateRemaps: List<DateRemap> = emptyList(),
)

object LocalBackupManager {

    const val SCHEMA_VERSION = 1

    fun exportJson(payload: BackupPayload): String {
        val root = JSONObject()
            .put("app", "HAUT BOX")
            .put("schemaVersion", SCHEMA_VERSION)
            .put("exportedAtMillis", payload.exportedAtMillis)
            .put("periods", PeriodTimes.encode(payload.periods))
            .put("termStartOverride", payload.termStartOverride?.toString() ?: "")
            .put("customCourses", JSONArray().apply { payload.customCourses.forEach { put(it.toCustomJson()) } })
            .put("courseOverrides", JSONArray().apply { payload.courseOverrides.values.forEach { put(it.toJson()) } })
            .put("skippedClassKeys", JSONArray(payload.skippedClassKeys.sorted()))
            .put("deadlines", JSONArray().apply { payload.deadlines.forEach { put(it.toJson()) } })
            .put("utilityRecords", JSONArray().apply { payload.utilityRecords.forEach { put(it.toJson()) } })
            .put("focusSessions", JSONArray().apply { payload.focusSessions.forEach { put(it.toJson()) } })
            .put("librarySearchHistory", JSONArray(payload.librarySearchHistory))
            .put("savedBooks", encodeBooks(payload.savedBooks))
            .put("dateRemaps", JSONArray().apply { payload.dateRemaps.forEach { put(it.toJson()) } })
        return root.toString(2)
    }

    fun importJson(raw: String): Result<BackupPayload> = runCatching {
        val root = JSONObject(raw)
        require(root.has("schemaVersion")) { "不是有效的 HAUT BOX 备份文件（缺少 schemaVersion）" }
        val version = root.optInt("schemaVersion", 0)
        require(version in 1..SCHEMA_VERSION) { "不支持的备份格式版本：v$version" }

        val periods = PeriodTimes.decode(root.optString("periods", "").ifBlank { null })
        val termStartOverride = root.optString("termStartOverride", "").takeIf { it.isNotBlank() }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }

        val customCourses = buildList {
            val arr = root.optJSONArray("customCourses") ?: JSONArray()
            for (i in 0 until arr.length()) {
                Course.fromCustomJson(arr.getJSONObject(i))?.let { add(it) }
            }
        }
        val overrides = buildMap {
            val arr = root.optJSONArray("courseOverrides") ?: JSONArray()
            for (i in 0 until arr.length()) {
                CourseOverride.fromJson(arr.getJSONObject(i))?.let { put(it.courseId, it) }
            }
        }
        val skipped = buildSet {
            val arr = root.optJSONArray("skippedClassKeys") ?: JSONArray()
            for (i in 0 until arr.length()) {
                arr.optString(i, "").takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
        val deadlines = buildList {
            val arr = root.optJSONArray("deadlines") ?: JSONArray()
            for (i in 0 until arr.length()) {
                DeadlineItem.fromJson(arr.getJSONObject(i))?.let { add(it) }
            }
        }
        val utilities = buildList {
            val arr = root.optJSONArray("utilityRecords") ?: JSONArray()
            for (i in 0 until arr.length()) {
                UtilityMeterRecord.fromJson(arr.getJSONObject(i))?.let { add(it) }
            }
        }
        val focuses = buildList {
            val arr = root.optJSONArray("focusSessions") ?: JSONArray()
            for (i in 0 until arr.length()) {
                FocusSession.fromJson(arr.getJSONObject(i))?.let { add(it) }
            }
        }
        val history = buildList {
            val arr = root.optJSONArray("librarySearchHistory") ?: JSONArray()
            for (i in 0 until arr.length()) {
                arr.optString(i, "").takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }
        val books = decodeBooks(root.optJSONArray("savedBooks"))
        val remaps = buildList {
            val arr = root.optJSONArray("dateRemaps") ?: JSONArray()
            for (i in 0 until arr.length()) {
                DateRemap.fromJson(arr.getJSONObject(i))?.let { add(it) }
            }
        }

        BackupPayload(
            schemaVersion = version,
            exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
            periods = periods,
            termStartOverride = termStartOverride,
            customCourses = customCourses,
            courseOverrides = overrides,
            skippedClassKeys = skipped,
            deadlines = deadlines,
            utilityRecords = utilities,
            focusSessions = focuses,
            savedBooks = books,
            librarySearchHistory = history,
            dateRemaps = remaps,
        )
    }

    fun encodeBooks(list: List<CatalogBook>): JSONArray = JSONArray().apply {
        for (b in list) {
            val ha = JSONArray().apply {
                for (h in b.inlineHoldings.take(8)) {
                    put(
                        JSONObject()
                            .put("loc", h.location)
                            .put("call", h.callNo)
                            .put("bar", h.barcode)
                            .put("st", h.status)
                            .put("av", h.isAvailable),
                    )
                }
            }
            put(
                JSONObject()
                    .put("bibId", b.bibId)
                    .put("title", b.title)
                    .put("author", b.author)
                    .put("pub", b.publisher)
                    .put("year", b.pubYear)
                    .put("callNo", b.callNo)
                    .put("isbn", b.isbn)
                    .put("avail", b.availableCount)
                    .put("total", b.totalCount)
                    .put("type", b.docType)
                    .put("sum", b.summary)
                    .put("holdings", ha),
            )
        }
    }

    fun decodeBooks(arr: JSONArray?): List<CatalogBook> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val title = o.optString("title", "")
                if (title.isNotBlank()) {
                    val ha = o.optJSONArray("holdings")
                    val holdings = if (ha != null) {
                        buildList {
                            for (k in 0 until ha.length()) {
                                val h = ha.optJSONObject(k) ?: continue
                                add(
                                    BookHolding(
                                        location = h.optString("loc", "总馆"),
                                        callNo = h.optString("call", ""),
                                        barcode = h.optString("bar", ""),
                                        status = h.optString("st", "在馆"),
                                        isAvailable = h.optBoolean("av", false),
                                    ),
                                )
                            }
                        }
                    } else emptyList()
                    add(
                        CatalogBook(
                            bibId = o.optString("bibId", ""),
                            title = title,
                            author = o.optString("author", ""),
                            publisher = o.optString("pub", ""),
                            pubYear = o.optString("year", ""),
                            callNo = o.optString("callNo", ""),
                            isbn = o.optString("isbn", ""),
                            availableCount = o.optInt("avail", 0),
                            totalCount = o.optInt("total", 0),
                            docType = o.optString("type", "图书"),
                            summary = o.optString("sum", ""),
                            inlineHoldings = holdings,
                        ),
                    )
                }
            }
        }
    }
}
