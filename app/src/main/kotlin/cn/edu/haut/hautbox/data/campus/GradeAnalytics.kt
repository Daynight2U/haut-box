package cn.edu.haut.hautbox.data.campus

import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.GradeSummary

data class ScoreBand(
    val label: String,
    val count: Int,
    val ratio: Float,
)

data class CreditBucket(
    val label: String,
    val credits: Double,
    val ratio: Float,
)

data class GradeAnalyticsSummary(
    val bands: List<ScoreBand>,
    val buckets: List<CreditBucket>,
    val totalNumeric: Int,
    val excellentRate: Int,
)

/**
 * 成绩分数段分布与学分结构分析（自动按课程去重重修记录，保留最高成绩）。
 */
object GradeAnalytics {

    fun compute(items: List<GradeItem>): GradeAnalyticsSummary {
        val deduped = GradeSummary.deduplicate(items)
        var c90 = 0
        var c80 = 0
        var c70 = 0
        var c60 = 0
        var cFail = 0

        var crRequired = 0.0
        var crElective = 0.0
        var crOther = 0.0

        for (g in deduped) {
            val score = g.numericScore
            if (score != null) {
                when {
                    score >= 90.0 -> c90++
                    score >= 80.0 -> c80++
                    score >= 70.0 -> c70++
                    score >= 60.0 -> c60++
                    else -> cFail++
                }
            }
            val cr = g.credit ?: 0.0
            if (cr > 0.0) {
                val nature = g.nature.orEmpty()
                when {
                    nature.contains("必") -> crRequired += cr
                    nature.contains("选") -> crElective += cr
                    else -> crOther += cr
                }
            }
        }

        val totalNum = c90 + c80 + c70 + c60 + cFail
        val maxBand = maxOf(c90, c80, c70, c60, cFail, 1)
        val bands = listOf(
            ScoreBand("90+", c90, c90.toFloat() / maxBand.toFloat()),
            ScoreBand("80-89", c80, c80.toFloat() / maxBand.toFloat()),
            ScoreBand("70-79", c70, c70.toFloat() / maxBand.toFloat()),
            ScoreBand("60-69", c60, c60.toFloat() / maxBand.toFloat()),
            ScoreBand("<60", cFail, cFail.toFloat() / maxBand.toFloat()),
        )

        val totalCredits = (crRequired + crElective + crOther).coerceAtLeast(0.0)
        val buckets = buildList {
            if (crRequired > 0.0) add(CreditBucket("必修", crRequired, if (totalCredits > 0) (crRequired / totalCredits).toFloat() else 0f))
            if (crElective > 0.0) add(CreditBucket("选修", crElective, if (totalCredits > 0) (crElective / totalCredits).toFloat() else 0f))
            if (crOther > 0.0) add(CreditBucket("实践/其他", crOther, if (totalCredits > 0) (crOther / totalCredits).toFloat() else 0f))
        }

        val excellentRate = if (totalNum > 0) ((c90 * 100.0) / totalNum).toInt() else 0
        return GradeAnalyticsSummary(
            bands = bands,
            buckets = buckets,
            totalNumeric = totalNum,
            excellentRate = excellentRate,
        )
    }

    /**
     * 成绩出分雷达：对比旧缓存与新拉取的成绩列表，找出新出分或分数发生更新的课程唯一键。
     */
    fun stableKey(item: GradeItem): String =
        (item.courseCode?.takeIf { it.isNotBlank() } ?: item.name.trim()) + "::" + (item.termLabel.orEmpty())

    fun findNewlyPublished(previous: List<GradeItem>, current: List<GradeItem>): List<GradeItem> {
        if (previous.isEmpty() || current.isEmpty()) return emptyList()
        val prevMap = previous.associateBy { stableKey(it) }
        return current.filter { item ->
            val old = prevMap[stableKey(item)]
            old == null || (old.score != item.score && !item.score.isNullOrBlank())
        }
    }

    /** 计算毕业学分完成百分比（0..100） */
    fun graduationProgressPercent(earnedCredits: Double, targetCredits: Double): Int {
        if (targetCredits <= 0.0) return 0
        return ((earnedCredits / targetCredits) * 100.0).toInt().coerceIn(0, 100)
    }
}
