package cn.edu.haut.hautbox.data.campus

import cn.edu.haut.hautbox.data.model.GradeSummary
import java.math.BigDecimal
import java.math.RoundingMode

data class PlannedCourse(
    val id: String,
    val name: String,
    val credits: Double,
    val expectedScore: Int,
) {
    val expectedGpa: Double get() = GpaSimulator.scoreToGpa(expectedScore)
}

data class GpaProjection(
    val currentGpa: Double,
    val projectedGpa: Double,
    val delta: Double,
    val totalCreditsAfter: Double,
)

/**
 * 河南工业大学 5.0 绩点模拟器：
 * 支持新修课程成绩预估投影 + 目标 GPA 反推所需平均分。
 */
object GpaSimulator {

    /** 正方常见 5.0 制映射：<60 -> 0.0，60..100 -> (score - 50) / 10.0 */
    fun scoreToGpa(score: Int): Double {
        if (score < 60) return 0.0
        val clamped = score.coerceIn(60, 100)
        return BigDecimal.valueOf(clamped - 50L)
            .divide(BigDecimal.TEN, 1, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun project(summary: GradeSummary, planned: List<PlannedCourse>): GpaProjection {
        val curCredits = BigDecimal.valueOf(summary.credits)
        val curGpa = BigDecimal.valueOf(summary.gpa)
        var weighted = curCredits.multiply(curGpa)
        var totalCredits = curCredits

        for (p in planned) {
            if (p.credits <= 0) continue
            val cr = BigDecimal.valueOf(p.credits)
            val gp = BigDecimal.valueOf(p.expectedGpa)
            weighted = weighted.add(cr.multiply(gp))
            totalCredits = totalCredits.add(cr)
        }

        val proj = if (totalCredits > BigDecimal.ZERO) {
            weighted.divide(totalCredits, 2, RoundingMode.HALF_UP).toDouble()
        } else 0.0

        val delta = BigDecimal.valueOf(proj)
            .subtract(BigDecimal.valueOf(summary.gpa))
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()

        return GpaProjection(
            currentGpa = summary.gpa,
            projectedGpa = proj,
            delta = delta,
            totalCreditsAfter = totalCredits.setScale(1, RoundingMode.HALF_UP).toDouble(),
        )
    }

    /** 反推：若想把总 GPA 拉到 targetGpa，新修 remainingCredits 学分平均需达到多少绩点（与对应百分制） */
    fun requiredForTarget(
        currentGpa: Double,
        currentCredits: Double,
        remainingCredits: Double,
        targetGpa: Double,
    ): Pair<Double, Int?>? {
        if (remainingCredits <= 0.0 || targetGpa <= 0.0) return null
        val cCr = BigDecimal.valueOf(currentCredits)
        val cGpa = BigDecimal.valueOf(currentGpa)
        val rCr = BigDecimal.valueOf(remainingCredits)
        val tGpa = BigDecimal.valueOf(targetGpa)

        val totalNeeded = cCr.add(rCr).multiply(tGpa)
        val remainingNeeded = totalNeeded.subtract(cCr.multiply(cGpa))
        val reqGpa = remainingNeeded.divide(rCr, 2, RoundingMode.HALF_UP).toDouble()
        val reqScore = if (reqGpa in 1.0..5.0) {
            (reqGpa * 10.0 + 50.0).toInt().coerceIn(60, 100)
        } else null
        return reqGpa to reqScore
    }
}
