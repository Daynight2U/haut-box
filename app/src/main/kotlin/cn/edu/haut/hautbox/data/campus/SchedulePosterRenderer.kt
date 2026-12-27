package cn.edu.haut.hautbox.data.campus

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import cn.edu.haut.hautbox.core.calendar.PeriodTimes
import cn.edu.haut.hautbox.core.calendar.TermCalendar
import cn.edu.haut.hautbox.data.model.Course
import cn.edu.haut.hautbox.data.model.ScheduleData
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/**
 * 纯原生 Android Canvas 高清周课表海报渲染器（1080×1920，无导航栏，适配深浅双色）。
 */
object SchedulePosterRenderer {

    private val PALETTE_DARK = intArrayOf(
        0xFF3B82F6.toInt(),
        0xFF8B5CF6.toInt(),
        0xFF06B6D4.toInt(),
        0xFF10B981.toInt(),
        0xFFF59E0B.toInt(),
        0xFFEC4899.toInt(),
        0xFF6366F1.toInt(),
    )

    private val PALETTE_LIGHT = intArrayOf(
        0xFF2563EB.toInt(),
        0xFF7C3AED.toInt(),
        0xFF0891B2.toInt(),
        0xFF059669.toInt(),
        0xFFD97706.toInt(),
        0xFFDB2777.toInt(),
        0xFF4F46E5.toInt(),
    )

    fun renderToPngFile(
        data: ScheduleData,
        week: Int,
        periods: List<Pair<String, String>>,
        termStartOverride: LocalDate?,
        isDark: Boolean,
        outputFile: File,
    ): File {
        val width = 1080
        val height = 1920
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bmp)
            drawPoster(canvas, width.toFloat(), height.toFloat(), data, week, periods, termStartOverride, isDark)
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            return outputFile
        } finally {
            bmp.recycle()
        }
    }

    private fun drawPoster(
        canvas: Canvas,
        w: Float,
        h: Float,
        data: ScheduleData,
        week: Int,
        periods: List<Pair<String, String>>,
        termStartOverride: LocalDate?,
        isDark: Boolean,
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        bgPaint.shader = LinearGradient(
            0f, 0f, w, h,
            if (isDark) intArrayOf(0xFF070D1D.toInt(), 0xFF0D1B38.toInt(), 0xFF091226.toInt())
            else intArrayOf(0xFFF3F7FF.toInt(), 0xFFEDF3FF.toInt(), 0xFFF7FAFF.toInt()),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val textPrimary = if (isDark) 0xFFF8FAFC.toInt() else 0xFF0F172A.toInt()
        val textSecondary = if (isDark) 0xFF94A3B8.toInt() else 0xFF475569.toInt()
        val gridLine = if (isDark) 0x26FFFFFF else 0x1F0F172A
        val bandFill = if (isDark) 0x10FFFFFF else 0x0A0F172A

        val courses = data.coursesInWeek(week)
        val dayCount = if (courses.any { it.day >= 6 }) 7 else 5
        val term = data.term ?: TermCalendar.currentTerm()
        val startMonday = data.student.termStart?.let {
            runCatching { LocalDate.parse(it.replace('/', '-')) }.getOrNull()
        } ?: TermCalendar.startOf(term, override = termStartOverride).first

        // 顶部标题栏
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 28f
        }
        val termLabel = data.student.termName ?: term.displayLabel
        canvas.drawText("第 $week 周课表", 52f, 110f, titlePaint)
        val studentSub = listOfNotNull(
            termLabel,
            data.student.name,
            data.student.className,
        ).joinToString(" · ")
        canvas.drawText(studentSub, 52f, 155f, subPaint)

        // 网格区域
        val padX = 32f
        val timeColW = 74f
        val headerTop = 205f
        val headerH = 66f
        val gridTop = headerTop + headerH + 8f
        val footerH = 88f
        val gridBottom = h - footerH
        val bandH = 30f
        val totalPeriods = PeriodTimes.count
        val rowH = (gridBottom - gridTop - bandH * 2) / totalPeriods
        val dayW = (w - padX * 2 - timeColW) / dayCount

        fun periodTop(period: Int): Float {
            var bands = 0
            if (period > 4) bands++
            if (period > 8) bands++
            return gridTop + (period - 1) * rowH + bands * bandH
        }

        // 星期头
        val dayHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 26f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val dateHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 20f
            textAlign = Paint.Align.CENTER
        }
        for (d in 1..dayCount) {
            val cx = padX + timeColW + (d - 0.5f) * dayW
            val date = startMonday.plusDays(((week - 1) * 7 + (d - 1)).toLong())
            canvas.drawText("周${PeriodTimes.weekLabels[d - 1]}", cx, headerTop + 28f, dayHeadPaint)
            canvas.drawText("${date.monthValue}/${date.dayOfMonth}", cx, headerTop + 56f, dateHeadPaint)
        }

        // 网格线与节次
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gridLine
            strokeWidth = 1.5f
        }
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 24f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val timeSmallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 15f
            textAlign = Paint.Align.CENTER
        }
        for (p in 1..totalPeriods) {
            val y = periodTop(p)
            canvas.drawLine(padX + timeColW, y, w - padX, y, linePaint)
            val cx = padX + timeColW / 2f
            canvas.drawText("$p", cx, y + rowH * 0.44f, numPaint)
            periods.getOrNull(p - 1)?.first?.let { st ->
                canvas.drawText(st, cx, y + rowH * 0.72f, timeSmallPaint)
            }
        }

        // 午休/傍晚分隔带
        val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bandFill }
        val bandLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 17f
            textAlign = Paint.Align.CENTER
        }
        for ((afterPeriod, label) in listOf(4 to "午 休", 8 to "傍 晚")) {
            val top = periodTop(afterPeriod) + rowH
            canvas.drawRect(padX + timeColW, top, w - padX, top + bandH, bandPaint)
            canvas.drawText(label, (w + timeColW) / 2f, top + bandH * 0.72f, bandLabelPaint)
        }

        // 课程卡片
        val palette = if (isDark) PALETTE_DARK else PALETTE_LIGHT
        val colorMap = data.courses.map { it.name }.distinct().mapIndexed { idx, name ->
            name to palette[idx % palette.size]
        }.toMap()

        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val courseTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) Color.WHITE else 0xFF0F172A.toInt()
            textSize = if (dayCount == 7) 20f else 24f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val courseRoomPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isDark) 0xCCFFFFFF.toInt() else 0xFF334155.toInt()
            textSize = if (dayCount == 7) 16f else 19f
        }

        for (c in courses.filter { it.day in 1..dayCount }) {
            val accent = colorMap[c.name] ?: palette[0]
            val left = padX + timeColW + (c.day - 1) * dayW + 5f
            val right = left + dayW - 10f
            val top = periodTop(c.startPeriod) + 5f
            val bottom = periodTop(c.endPeriod) + rowH - 5f
            val rect = RectF(left, top, right, bottom)

            cardFillPaint.color = withAlpha(accent, if (isDark) 58 else 36)
            canvas.drawRoundRect(rect, 18f, 18f, cardFillPaint)

            cardStrokePaint.color = withAlpha(accent, if (isDark) 140 else 110)
            canvas.drawRoundRect(rect, 18f, 18f, cardStrokePaint)

            // 左侧色条
            cardFillPaint.color = accent
            canvas.drawRoundRect(RectF(left + 7f, top + 12f, left + 13f, bottom - 12f), 4f, 4f, cardFillPaint)

            val textX = left + 22f
            val maxTextW = (right - textX - 10f).coerceAtLeast(36f)
            val lines = wrapText(c.name, courseTitlePaint, maxTextW, maxLines = 3)
            var ty = top + 34f
            val lineStep = courseTitlePaint.textSize + 6f
            for (ln in lines) {
                if (ty > bottom - 28f) break
                canvas.drawText(ln, textX, ty, courseTitlePaint)
                ty += lineStep
            }
            val room = c.shortRoom ?: c.room
            if (!room.isNullOrBlank() && ty <= bottom - 10f) {
                val roomLine = wrapText(room, courseRoomPaint, maxTextW, maxLines = 1).firstOrNull().orEmpty()
                canvas.drawText(roomLine, textX, (ty + 6f).coerceAtMost(bottom - 14f), courseRoomPaint)
            }
        }

        // 底部水印
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textSecondary
            textSize = 22f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("HAUT BOX · 河南工业大学轻量校园助手", w / 2f, h - 34f, footerPaint)
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val out = ArrayList<String>(maxLines)
        var start = 0
        while (start < text.length && out.size < maxLines) {
            val count = paint.breakText(text, start, text.length, true, maxWidth, null)
            if (count <= 0) break
            var end = start + count
            if (out.size == maxLines - 1 && end < text.length && count > 1) {
                out.add(text.substring(start, end - 1) + "…")
                break
            }
            out.add(text.substring(start, end))
            start = end
        }
        return out
    }
}
