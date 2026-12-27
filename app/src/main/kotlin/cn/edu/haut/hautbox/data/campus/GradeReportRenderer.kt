package cn.edu.haut.hautbox.data.campus

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import cn.edu.haut.hautbox.data.model.GradeItem
import cn.edu.haut.hautbox.data.model.GradeSummary
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * 1080P 高清成绩单与学业概览长图海报渲染器（纯 Android Canvas，零外部依赖）。
 */
object GradeReportRenderer {

    private const val WIDTH = 1080

    fun renderToPngFile(
        studentName: String,
        termTitle: String,
        items: List<GradeItem>,
        summary: GradeSummary,
        gpaScale4: Boolean,
        privacyMask: Boolean,
        isDark: Boolean,
        outputFile: File,
    ): File {
        val visibleItems = items.take(36)
        val headerH = 320
        val rowH = 74
        val footerH = 110
        val height = (headerH + visibleItems.size * rowH + footerH).coerceAtLeast(620)

        val bmp = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgTop = if (isDark) Color.parseColor("#0B1120") else Color.parseColor("#F5F8FF")
        val bgBot = if (isDark) Color.parseColor("#111B33") else Color.parseColor("#EBF2FF")
        val cardBg = if (isDark) Color.parseColor("#16223C") else Color.WHITE
        val borderCol = if (isDark) Color.parseColor("#2A3A5E") else Color.parseColor("#DCE5F4")
        val textPrimary = if (isDark) Color.parseColor("#F3F6FF") else Color.parseColor("#0F172A")
        val textSecondary = if (isDark) Color.parseColor("#94A3B8") else Color.parseColor("#475569")
        val accent = Color.parseColor("#2563EB")
        val success = Color.parseColor("#10B981")
        val danger = Color.parseColor("#EF4444")

        val bgPaint = Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, height.toFloat(), bgTop, bgBot, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(0f, 0f, WIDTH.toFloat(), height.toFloat(), bgPaint)

        val pTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 26f
        }
        val pGpa = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            textSize = 68f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pCourse = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 27f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val pMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 21f
        }
        val pScore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 30f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // 顶部标题
        canvas.drawText("HAUT BOX · 学业成绩单", 56f, 88f, pTitle)
        canvas.drawText("$studentName · $termTitle", 56f, 132f, pSub)

        // GPA 概览卡
        val heroRect = RectF(48f, 162f, WIDTH - 48f, 294f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderCol
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawRoundRect(heroRect, 28f, 28f, cardPaint)
        canvas.drawRoundRect(heroRect, 28f, 28f, strokePaint)

        val shownGpa = if (gpaScale4) (summary.gpa / 5.0 * 4.0).coerceIn(0.0, 4.0) else summary.gpa
        val gpaText = if (privacyMask) "•.••" else String.format(Locale.US, "%.2f", shownGpa)
        canvas.drawText(gpaText, 82f, 248f, pGpa)
        canvas.drawText(if (gpaScale4) "/ 4.0 换算" else "/ 5.0 绩点", 84f, 278f, pMeta)

        val avgText = if (privacyMask) "••.•" else summary.averageScore?.let { String.format(Locale.US, "%.1f", it) } ?: "—"
        val rightColX = 560f
        canvas.drawText("已修学分：${String.format(Locale.US, "%.1f", summary.credits)}", rightColX, 214f, pSub)
        canvas.drawText("加权均分：$avgText  ·  共 ${summary.count} 门", rightColX, 258f, pSub)

        // 课程行
        var y = headerH.toFloat()
        for (item in visibleItems) {
            val rowRect = RectF(48f, y, WIDTH - 48f, y + rowH - 12f)
            canvas.drawRoundRect(rowRect, 18f, 18f, cardPaint)
            canvas.drawRoundRect(rowRect, 18f, 18f, strokePaint)

            val title = if (item.name.length > 19) item.name.take(18) + "…" else item.name
            canvas.drawText(title, 76f, y + 32f, pCourse)

            val metaParts = buildList {
                item.nature?.takeIf { it.isNotBlank() }?.let { add(it) }
                item.credit?.let { add("${String.format(Locale.US, "%.1f", it)} 学分") }
                item.gpa?.let { add("绩点 $it") }
            }
            canvas.drawText(metaParts.joinToString(" · "), 76f, y + 54f, pMeta)

            val num = item.score?.toDoubleOrNull()
            pScore.color = when {
                privacyMask -> textSecondary
                num == null -> if (item.isPass == false) danger else success
                num >= 90 -> success
                num >= 60 -> accent
                else -> danger
            }
            val scoreStr = if (privacyMask) "••" else (item.score ?: "—")
            canvas.drawText(scoreStr, WIDTH - 76f, y + 42f, pScore)
            y += rowH
        }

        // 页脚
        val footerText = if (items.size > visibleItems.size) {
            "仅展示前 ${visibleItems.size} 门 · Generated by HAUT BOX"
        } else {
            "Generated by HAUT BOX · 河南工业大学轻量校园助手"
        }
        canvas.drawText(footerText, 56f, height - 42f, pMeta)

        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bmp.recycle()
        return outputFile
    }
}
