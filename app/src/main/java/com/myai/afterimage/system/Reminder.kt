/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.system

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.myai.afterimage.AppGraph
import com.myai.afterimage.MainActivity
import com.myai.afterimage.R
import java.util.Calendar

/**
 * 每日提醒。
 *
 * 用 AlarmManager 而不是 WorkManager：这是"到点提醒"，需要准时；
 * WorkManager 的约束调度允许延迟几十分钟，用户会以为提醒坏了。
 *
 * 重排策略：每次触发后立刻排下一天 —— 不用 `setRepeating`，
 * 因为重复闹钟在省电模式下会被系统打散，反而更不准。
 */
object Reminder {

    private const val CHANNEL_ID = "daily_reminder"
    private const val NOTIFY_ID = 1001
    private const val REQUEST_CODE = 2001

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "每日提醒", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "提醒你记下今天"
                setShowBadge(true)
            }
        )
    }

    /** 按当前设置排下一次（关闭时取消已有闹钟） */
    fun schedule(context: Context) {
        val prefs = AppGraph.prefs
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val pi = pendingIntent(context)

        if (!prefs.reminderEnabled()) {
            am.cancel(pi)
            return
        }
        ensureChannel(context)

        val next = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, prefs.reminderHour())
            set(Calendar.MINUTE, prefs.reminderMinute())
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }

        // 不需要精确到秒，允许系统在 10 分钟内调度（省电友好，也不至于偏到看不见）
        am.setWindow(AlarmManager.RTC_WAKEUP, next.timeInMillis, 10 * 60_000L, pi)
    }

    fun cancel(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(pendingIntent(context))
    }

    private fun pendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun notifyNow(context: Context) {
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(R.string.reminder_notification_title))
            .setContentText(context.getString(R.string.reminder_notification_text))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        context.getSystemService(NotificationManager::class.java)?.notify(NOTIFY_ID, n)
    }
}

/** 闹钟到点 + 开机重排，共用这一个接收器 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Reminder.schedule(context)
            return
        }
        Reminder.notifyNow(context)
        Reminder.schedule(context)   // 排下一天
    }
}
