package cn.edu.haut.hautbox.data.campus

import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * 作业、实验报告与校园待办 DDL 数据模型（本地持久化，支持 .ics 导出与首页置顶提醒）。
 */
data class DeadlineItem(
    val id: String,
    val title: String,
    val courseName: String? = null,
    val dueMillis: Long,
    val done: Boolean = false,
    val note: String? = null,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("title", title)
        .put("course", courseName ?: "")
        .put("due", dueMillis)
        .put("done", done)
        .put("note", note ?: "")

    companion object {
        fun fromJson(o: JSONObject): DeadlineItem? {
            val id = o.optString("id", "").ifBlank { return null }
            val title = o.optString("title", "").ifBlank { return null }
            return DeadlineItem(
                id = id,
                title = title,
                courseName = o.optString("course", "").ifBlank { null },
                dueMillis = o.optLong("due", System.currentTimeMillis()),
                done = o.optBoolean("done", false),
                note = o.optString("note", "").ifBlank { null },
            )
        }
    }
}

enum class DeadlineUrgency {
    DONE,
    OVERDUE,
    CRITICAL, // < 24h
    SOON,     // < 72h
    NORMAL,
}

object DeadlineStore {
    private const val PREF_KEY = "deadlineItems_v1"
    private val HM_FMT = DateTimeFormatter.ofPattern("HH:mm")
    private val MD_FMT = DateTimeFormatter.ofPattern("M月d日 HH:mm")

    fun urgencyOf(item: DeadlineItem, nowMillis: Long = System.currentTimeMillis()): DeadlineUrgency {
        if (item.done) return DeadlineUrgency.DONE
        val diffMs = item.dueMillis - nowMillis
        return when {
            diffMs < 0L -> DeadlineUrgency.OVERDUE
            diffMs < 24L * 3_600_000L -> DeadlineUrgency.CRITICAL
            diffMs < 72L * 3_600_000L -> DeadlineUrgency.SOON
            else -> DeadlineUrgency.NORMAL
        }
    }

    fun formatCountdown(dueMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val zone = ZoneId.systemDefault()
        val nowDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), zone)
        val dueDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(dueMillis), zone)
        val diffHours = ChronoUnit.HOURS.between(nowDt, dueDt)
        val diffMins = ChronoUnit.MINUTES.between(nowDt, dueDt)
        val diffDays = ChronoUnit.DAYS.between(nowDt.toLocalDate(), dueDt.toLocalDate())

        return when {
            diffMins < -60 -> "已逾期 ${(-diffHours).coerceAtLeast(1)} 小时"
            diffMins < 0 -> "已逾期 ${(-diffMins).coerceAtLeast(1)} 分钟"
            diffMins < 60 -> "剩 ${diffMins.coerceAtLeast(1)} 分钟"
            diffHours < 24 -> "剩 $diffHours 小时"
            diffDays == 1L -> "明天 ${dueDt.format(HM_FMT)}"
            diffDays <= 14L -> "${diffDays} 天后"
            else -> dueDt.format(MD_FMT)
        }
    }

    fun demoDeadlines(nowMillis: Long = System.currentTimeMillis()): List<DeadlineItem> {
        val zone = ZoneId.systemDefault()
        val today: LocalDate = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        fun endOf(plusDays: Long, hour: Int = 23, minute: Int = 59): Long =
            today.plusDays(plusDays).atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

        return listOf(
            DeadlineItem(
                id = "demo-ddl-1",
                title = "实验三：红黑树插入与删除实现",
                courseName = "数据结构与算法",
                dueMillis = endOf(0, 23, 59),
                done = false,
                note = "提交源码压缩包与测试截图至学习通",
            ),
            DeadlineItem(
                id = "demo-ddl-2",
                title = "进程调度模拟实验报告",
                courseName = "操作系统原理",
                dueMillis = endOf(2, 18, 0),
                done = false,
                note = "对比 FCFS、SJF 与时间片轮转周转时间",
            ),
            DeadlineItem(
                id = "demo-ddl-3",
                title = "Unit 4 听力与写作在线提交",
                courseName = "大学英语（三）",
                dueMillis = endOf(5, 22, 0),
                done = false,
            ),
        )
    }

    fun encode(list: List<DeadlineItem>): String =
        JSONArray().apply { list.take(200).forEach { put(it.toJson()) } }.toString()

    fun decode(raw: String?): List<DeadlineItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    DeadlineItem.fromJson(arr.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun loadFromPrefs(prefs: SharedPreferences): List<DeadlineItem> =
        decode(prefs.getString(PREF_KEY, null))

    fun saveToPrefs(prefs: SharedPreferences, list: List<DeadlineItem>) {
        prefs.edit().putString(PREF_KEY, encode(list)).apply()
    }
}
