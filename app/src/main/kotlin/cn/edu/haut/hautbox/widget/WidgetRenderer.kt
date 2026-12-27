package cn.edu.haut.hautbox.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import cn.edu.haut.hautbox.MainActivity
import cn.edu.haut.hautbox.R
import cn.edu.haut.hautbox.data.campus.DeadlineStore
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object WidgetRenderer {

    const val ACTION_TICK = "cn.edu.haut.hautbox.WIDGET_TICK"
    private const val REQ_TICK = 9001
    private val WEEK_CN = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val next = ComponentName(ctx, NextClassWidget::class.java)
        for (id in mgr.getAppWidgetIds(next)) {
            mgr.updateAppWidget(id, buildNext(ctx, id))
        }
        val today = ComponentName(ctx, TodayWidget::class.java)
        for (id in mgr.getAppWidgetIds(today)) {
            mgr.updateAppWidget(id, buildToday(ctx, id))
        }
        val ddl = ComponentName(ctx, DdlWidget::class.java)
        for (id in mgr.getAppWidgetIds(ddl)) {
            mgr.updateAppWidget(id, buildDdl(ctx))
        }
        val dorm = ComponentName(ctx, DormWidget::class.java)
        for (id in mgr.getAppWidgetIds(dorm)) {
            mgr.updateAppWidget(id, buildDorm(ctx))
        }
        scheduleTick(ctx)
    }

    fun buildNext(ctx: Context, widgetId: Int): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_next)
        val night = isNight(ctx)
        applySkin(
            rv, night,
            primary = intArrayOf(R.id.tvName),
            secondary = intArrayOf(R.id.tvTime, R.id.tvStatus),
            tertiary = intArrayOf(R.id.tvRoom),
        )

        val (w, h) = sizeOf(ctx, widgetId)
        val compact = h < 120 || w < 120
        rv.setTextViewTextSize(
            R.id.tvName, TypedValue.COMPLEX_UNIT_SP, if (compact) 14.5f else 16f,
        )

        val data = WidgetData.load(ctx)
        if (data == null) {
            rv.setTextViewText(R.id.tvStatus, "尚未同步")
            rv.setTextViewText(R.id.tvName, "打开 HAUT BOX 同步课表")
            rv.setTextViewText(R.id.tvTime, "")
            rv.setTextViewText(R.id.tvRoom, "")
            bindClick(ctx, rv)
            return rv
        }

        val now = Calendar.getInstance()
        val ups = data.upcoming(now)
        val ongoing = ups.firstOrNull { !it.start.after(now) }
        val occ = ongoing ?: ups.firstOrNull()

        if (occ == null) {
            val week = data.weekOf(now)
            rv.setTextViewText(R.id.tvStatus, if (week in 1..30) "第 $week 周" else "假期中")
            rv.setTextViewText(R.id.tvName, "最近没有课")
            rv.setTextViewText(R.id.tvTime, "")
            rv.setTextViewText(R.id.tvRoom, "")
            bindClick(ctx, rv)
            return rv
        }

        val sameDay = occ.start.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR) &&
            occ.start.get(Calendar.YEAR) == now.get(Calendar.YEAR)
        val dayPrefix = when {
            occ.dayOffset == 0 -> ""
            occ.dayOffset == 1 -> "明天 "
            else -> "周" + "一二三四五六日"[occ.start.get(Calendar.DAY_OF_WEEK).let {
                if (it == Calendar.SUNDAY) 6 else it - 2
            }] + " "
        }

        val status = when {
            occ.start.after(now) && sameDay -> {
                val m = occ.minutesTo(now)
                if (m >= 60) "下一节 · ${m / 60} 小时 ${m % 60} 分后" else "下一节 · $m 分钟后"
            }
            occ.start.after(now) -> "下一节 · $dayPrefix"
            else -> {
                val m = occ.remainMinutes(now)
                if (m <= 0) "刚刚下课" else "正在上课 · 还剩 $m 分钟"
            }
        }

        rv.setTextViewText(R.id.tvStatus, status)
        rv.setTextViewText(R.id.tvName, occ.name)
        rv.setTextViewText(
            R.id.tvTime,
            (if (occ.dayOffset == 1) "明天 " else "") + hm(occ.start) + " - " + hm(occ.end),
        )
        rv.setTextViewText(R.id.tvRoom, occ.room)
        rv.setViewVisibility(R.id.tvRoom, if (occ.room.isBlank()) View.GONE else View.VISIBLE)
        bindClick(ctx, rv)
        return rv
    }

    fun buildToday(ctx: Context, widgetId: Int): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_today)
        val night = isNight(ctx)
        applySkin(
            rv, night,
            primary = intArrayOf(R.id.tvHeader),
            secondary = intArrayOf(),
            tertiary = intArrayOf(R.id.tvWeek, R.id.tvEmpty),
        )
        rv.removeAllViews(R.id.llRows)

        val data = WidgetData.load(ctx)
        val now = Calendar.getInstance()
        val weekday = (now.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val header = "今天 · ${WEEK_CN[weekday]}"

        if (data == null) {
            rv.setTextViewText(R.id.tvHeader, header)
            rv.setTextViewText(R.id.tvWeek, "")
            rv.setViewVisibility(R.id.tvEmpty, View.VISIBLE)
            rv.setTextViewText(R.id.tvEmpty, "打开 HAUT BOX 同步课表")
            bindClick(ctx, rv)
            return rv
        }

        val week = data.weekOf(now)
        rv.setTextViewText(R.id.tvHeader, header)
        rv.setTextViewText(R.id.tvWeek, if (week in 1..30) "第 $week 周" else "假期")

        val all = data.today(now)
        val left = all.filter { it.end.after(now) }

        val (_, h) = sizeOf(ctx, widgetId)
        val maxRows = when {
            h < 120 -> 3
            h < 170 -> 5
            else -> all.size
        }

        if (left.isEmpty()) {
            rv.setViewVisibility(R.id.tvEmpty, View.VISIBLE)
            rv.setTextViewText(
                R.id.tvEmpty,
                if (all.isEmpty()) "今天没课，休息一下" else "今天的课上完了",
            )
        } else {
            rv.setViewVisibility(R.id.tvEmpty, View.GONE)
            for (o in left.take(maxRows)) {
                val row = RemoteViews(ctx.packageName, R.layout.widget_row)
                row.setTextViewText(R.id.rowTime, hm(o.start))
                row.setTextViewText(R.id.rowName, o.name)
                row.setTextViewText(R.id.rowRoom, o.room)
                row.setTextColor(R.id.rowName, if (night) 0xFFF4F7FF.toInt() else 0xFF0F172A.toInt())
                row.setTextColor(R.id.rowTime, if (night) 0xFF94A3B8.toInt() else 0xFF64748B.toInt())
                row.setTextColor(R.id.rowRoom, if (night) 0xFF94A3B8.toInt() else 0xFF64748B.toInt())
                rv.addView(R.id.llRows, row)
            }
        }
        bindClick(ctx, rv)
        return rv
    }

    fun buildDdl(ctx: Context): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_ddl)
        val night = isNight(ctx)
        applySkin(
            rv, night,
            primary = intArrayOf(R.id.tvDdlHeader, R.id.tvDdlRow1),
            secondary = intArrayOf(R.id.tvDdlRow2),
            tertiary = intArrayOf(R.id.tvDdlRow3),
        )
        val (ddls, _) = WidgetData.loadCampusExtras(ctx)
        val nowMs = System.currentTimeMillis()
        val rows = intArrayOf(R.id.tvDdlRow1, R.id.tvDdlRow2, R.id.tvDdlRow3)
        if (ddls.isEmpty()) {
            rv.setTextViewText(R.id.tvDdlHeader, "DDL 倒计时")
            rv.setTextViewText(R.id.tvDdlRow1, "近期无待交事项")
            rv.setViewVisibility(R.id.tvDdlRow2, View.GONE)
            rv.setViewVisibility(R.id.tvDdlRow3, View.GONE)
        } else {
            rv.setTextViewText(R.id.tvDdlHeader, "待完成 DDL (${ddls.size})")
            for (i in rows.indices) {
                val item = ddls.getOrNull(i)
                if (item == null) {
                    rv.setViewVisibility(rows[i], View.GONE)
                } else {
                    rv.setViewVisibility(rows[i], View.VISIBLE)
                    val cd = DeadlineStore.formatCountdown(item.second, nowMs)
                    rv.setTextViewText(rows[i], "${item.first} · $cd")
                }
            }
        }
        bindClick(ctx, rv, shortcut = "deadlines", reqCode = 11)
        return rv
    }

    fun buildDorm(ctx: Context): RemoteViews {
        val rv = RemoteViews(ctx.packageName, R.layout.widget_dorm)
        val night = isNight(ctx)
        applySkin(
            rv, night,
            primary = intArrayOf(R.id.tvDormKwh),
            secondary = intArrayOf(R.id.tvDormMeta),
            tertiary = intArrayOf(R.id.tvDormRoom),
        )
        val (_, dorm) = WidgetData.loadCampusExtras(ctx)
        if (dorm == null) {
            rv.setTextViewText(R.id.tvDormRoom, "宿舍电费")
            rv.setTextViewText(R.id.tvDormKwh, "未记录")
            rv.setTextViewText(R.id.tvDormMeta, "点击同步或录入读数")
        } else {
            rv.setTextViewText(R.id.tvDormRoom, dorm.roomName)
            rv.setTextViewText(R.id.tvDormKwh, String.format(Locale.US, "%.1f 度", dorm.electricKwh))
            if (dorm.isLow) {
                rv.setTextColor(R.id.tvDormKwh, if (night) 0xFFFBBF24.toInt() else 0xFFD97706.toInt())
            }
            val meta = when {
                dorm.isLow -> "电量偏低 · 建议尽快充值"
                dorm.daysLeft != null -> "预计可用约 ${dorm.daysLeft} 天"
                else -> "点击查看用电曲线"
            }
            rv.setTextViewText(R.id.tvDormMeta, meta)
        }
        bindClick(ctx, rv, shortcut = "dorm", reqCode = 12)
        return rv
    }

    private fun applySkin(
        rv: RemoteViews,
        night: Boolean,
        primary: IntArray,
        secondary: IntArray,
        tertiary: IntArray,
    ) {
        rv.setInt(
            R.id.root, "setBackgroundResource",
            if (night) R.drawable.widget_bg_dark else R.drawable.widget_bg_light,
        )
        val cPrimary = if (night) 0xFFF4F7FF.toInt() else 0xFF0F172A.toInt()
        val cSecondary = if (night) 0xFFCBD5E1.toInt() else 0xFF475569.toInt()
        val cTertiary = if (night) 0xFF94A3B8.toInt() else 0xFF64748B.toInt()
        for (id in primary) rv.setTextColor(id, cPrimary)
        for (id in secondary) rv.setTextColor(id, cSecondary)
        for (id in tertiary) rv.setTextColor(id, cTertiary)
    }

    private fun bindClick(ctx: Context, rv: RemoteViews, shortcut: String? = null, reqCode: Int = 0) {
        val i = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (shortcut != null) putExtra("haut_shortcut", shortcut)
        }
        val pi = PendingIntent.getActivity(
            ctx, reqCode, i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        rv.setOnClickPendingIntent(R.id.root, pi)
    }

    private fun sizeOf(ctx: Context, widgetId: Int): Pair<Int, Int> {
        val opts: Bundle = runCatching {
            AppWidgetManager.getInstance(ctx).getAppWidgetOptions(widgetId)
        }.getOrNull() ?: Bundle()
        val w = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val h = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        return (if (w == 0) 110 else w) to (if (h == 0) 110 else h)
    }

    private fun isNight(ctx: Context): Boolean =
        (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

    private fun hm(c: Calendar): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(c.time)

    fun scheduleTick(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val target = nextBoundary(ctx)
        val i = Intent(ctx, WidgetTickReceiver::class.java).setAction(ACTION_TICK)
        val pi = PendingIntent.getBroadcast(
            ctx, REQ_TICK, i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        runCatching { am.cancel(pi) }
        runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, target, pi) }
    }

    private fun nextBoundary(ctx: Context): Long {
        val now = Calendar.getInstance()
        val data = WidgetData.load(ctx)
        val nextMidnight = WidgetData.atMidnight(now).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.MINUTE, 5)
        }.timeInMillis

        if (data != null) {
            val ups = data.upcoming(now)
            val candidates = ArrayList<Long>()
            ups.firstOrNull()?.let { candidates.add(it.start.timeInMillis) }
            ups.firstOrNull { !it.start.after(now) }?.let { candidates.add(it.end.timeInMillis) }
            val soonest = candidates.filter { it > now.timeInMillis }.minOrNull()
            if (soonest != null) return minOf(soonest + 1000, nextMidnight)
        }
        return nextMidnight
    }
}
