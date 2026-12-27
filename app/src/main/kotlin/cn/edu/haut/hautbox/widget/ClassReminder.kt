package cn.edu.haut.hautbox.widget

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import cn.edu.haut.hautbox.MainActivity
import cn.edu.haut.hautbox.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * 课前 12 分钟提醒 + 出分通知 + 上课自动勿扰/下课恢复。完全原生调度，复用桌面小组件的本地日程快照。
 */
object ClassReminder {

    private const val PREFS = "haut_widget"
    private const val KEY_IDS = "reminder_ids"
    private const val KEY_DND_IDS = "dnd_alarm_ids"
    private const val KEY_ENABLED = "reminders_enabled"
    private const val KEY_AUTO_DND = "auto_dnd_enabled"
    private const val KEY_PREV_FILTER = "dnd_prev_filter"
    const val CH_CLASS = "haut_class_remind"
    const val CH_GRADE = "haut_grade_news"
    private const val LEAD_MINUTES = 12
    private const val DND_LEAD_MINUTES = 1

    fun enabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ENABLED, on).apply()
        reschedule(ctx)
    }

    fun isAutoDndEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO_DND, false)

    fun hasDndPolicyAccess(ctx: Context): Boolean {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
        return nm.isNotificationPolicyAccessGranted
    }

    fun openDndPolicySettings(ctx: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { ctx.startActivity(intent) }
    }

    fun setAutoDndEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_DND, on).apply()
        reschedule(ctx)
    }

    fun reschedule(ctx: Context) {
        cancelAll(ctx)
        val remindOn = enabled(ctx)
        val dndOn = isAutoDndEnabled(ctx) && hasDndPolicyAccess(ctx)
        if (!remindOn && !dndOn) return

        val data = WidgetData.load(ctx) ?: return
        val now = Calendar.getInstance()
        val occ = data.upcoming(now).take(20)
        if (occ.isEmpty()) return

        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val nowMs = System.currentTimeMillis()
        val ids = ArrayList<Int>()
        val dndIds = ArrayList<Int>()

        for (o in occ) {
            if (remindOn) {
                val at = o.start.timeInMillis - LEAD_MINUTES * 60_000L
                if (at > nowMs + 30_000L) {
                    val id = (o.start.timeInMillis / 60_000L).toInt()
                    val i = Intent(ctx, ReminderReceiver::class.java).apply {
                        action = ReminderReceiver.ACTION_CLASS
                        putExtra("id", id)
                        putExtra("name", o.name)
                        putExtra("room", o.room)
                        putExtra("time", hm(o.start))
                    }
                    val pi = PendingIntent.getBroadcast(
                        ctx, id, i,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                    runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) }
                    ids.add(id)
                }
            }

            if (dndOn) {
                val onAt = o.start.timeInMillis - DND_LEAD_MINUTES * 60_000L
                val offAt = o.end.timeInMillis
                if (onAt > nowMs + 15_000L) {
                    val onId = ((o.start.timeInMillis / 60_000L).toInt() xor 0x3A11)
                    val onIntent = Intent(ctx, ReminderReceiver::class.java).apply {
                        action = ReminderReceiver.ACTION_DND_ON
                    }
                    val piOn = PendingIntent.getBroadcast(
                        ctx, onId, onIntent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                    runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, onAt, piOn) }
                    dndIds.add(onId)
                }
                if (offAt > nowMs + 15_000L) {
                    val offId = ((o.end.timeInMillis / 60_000L).toInt() xor 0x5B22)
                    val offIntent = Intent(ctx, ReminderReceiver::class.java).apply {
                        action = ReminderReceiver.ACTION_DND_OFF
                    }
                    val piOff = PendingIntent.getBroadcast(
                        ctx, offId, offIntent,
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                    runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, offAt, piOff) }
                    dndIds.add(offId)
                }
            }
        }

        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_IDS, ids.joinToString(","))
            .putString(KEY_DND_IDS, dndIds.joinToString(","))
            .apply()
    }

    fun cancelAll(ctx: Context) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

        val raw = prefs.getString(KEY_IDS, "") ?: ""
        for (s in raw.split(",")) {
            val id = s.toIntOrNull() ?: continue
            val i = Intent(ctx, ReminderReceiver::class.java).setAction(ReminderReceiver.ACTION_CLASS)
            val pi = PendingIntent.getBroadcast(
                ctx, id, i,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            runCatching { am?.cancel(pi) }
        }

        val dndRaw = prefs.getString(KEY_DND_IDS, "") ?: ""
        for (s in dndRaw.split(",")) {
            val id = s.toIntOrNull() ?: continue
            for (act in listOf(ReminderReceiver.ACTION_DND_ON, ReminderReceiver.ACTION_DND_OFF)) {
                val i = Intent(ctx, ReminderReceiver::class.java).setAction(act)
                val pi = PendingIntent.getBroadcast(
                    ctx, id, i,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                runCatching { am?.cancel(pi) }
            }
        }

        prefs.edit().putString(KEY_IDS, "").putString(KEY_DND_IDS, "").apply()
    }

    internal fun applyClassDnd(ctx: Context, enable: Boolean) {
        if (!hasDndPolicyAccess(ctx)) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (enable) {
            val cur = nm.currentInterruptionFilter
            if (cur == NotificationManager.INTERRUPTION_FILTER_ALL ||
                cur == NotificationManager.INTERRUPTION_FILTER_UNKNOWN
            ) {
                prefs.edit().putInt(KEY_PREV_FILTER, cur).apply()
            }
            runCatching { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) }
        } else {
            val prev = prefs.getInt(KEY_PREV_FILTER, NotificationManager.INTERRUPTION_FILTER_ALL)
            val target = if (prev == NotificationManager.INTERRUPTION_FILTER_UNKNOWN) {
                NotificationManager.INTERRUPTION_FILTER_ALL
            } else prev
            runCatching { nm.setInterruptionFilter(target) }
        }
    }

    private fun channel(ctx: Context, id: String, name: String, importance: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(id) != null) return
        nm.createNotificationChannel(
            NotificationChannel(id, name, importance).apply {
                description = if (id == CH_CLASS) "上课前 12 分钟通知" else "新成绩发布提醒"
            },
        )
    }

    fun notifyClass(ctx: Context, name: String, room: String, time: String, id: Int) {
        channel(ctx, CH_CLASS, "课程提醒", NotificationManager.IMPORTANCE_HIGH)
        val body = buildString {
            append(time).append(" 上课")
            if (room.isNotBlank()) append(" · ").append(room)
        }
        post(ctx, id, "还有 12 分钟 · $name", body, CH_CLASS)
    }

    fun notifyGrade(ctx: Context, title: String, text: String) {
        channel(ctx, CH_GRADE, "成绩更新", NotificationManager.IMPORTANCE_DEFAULT)
        post(ctx, 7801, title, text, CH_GRADE)
    }

    private fun post(ctx: Context, id: Int, title: String, text: String, ch: String) {
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(ctx, ch)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_haut)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        runCatching {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(id, n)
        }
    }

    private fun hm(c: Calendar): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(c.time)
}

class ReminderReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_CLASS = "cn.edu.haut.hautbox.CLASS_REMIND"
        const val ACTION_DND_ON = "cn.edu.haut.hautbox.CLASS_DND_ON"
        const val ACTION_DND_OFF = "cn.edu.haut.hautbox.CLASS_DND_OFF"
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_CLASS -> {
                val name = intent.getStringExtra("name") ?: return
                val room = intent.getStringExtra("room") ?: ""
                val time = intent.getStringExtra("time") ?: ""
                val id = intent.getIntExtra("id", 7000)
                ClassReminder.notifyClass(context, name, room, time, id)
            }
            ACTION_DND_ON -> ClassReminder.applyClassDnd(context, enable = true)
            ACTION_DND_OFF -> ClassReminder.applyClassDnd(context, enable = false)
        }
    }
}
