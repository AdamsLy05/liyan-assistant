/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.myai.afterimage.AppGraph
import com.myai.afterimage.MainActivity
import com.myai.afterimage.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** 长任务前台服务：只负责保活与通知，任务本身仍在 ChatTaskRuntime。 */
class ChatTaskService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(NOTIFY_ID, buildNotification(getString(R.string.chat_task_notification_running)))
        scope.launch {
            combine(
                AppGraph.taskRuntime.snapshot,
                AppGraph.enginePackages.operation
            ) { task, engine -> task to engine }
                .collectLatest { (task, engine) ->
                    val engineRunning = engine is com.myai.afterimage.linux.EngineOperation.Running
                    if (!task.running && !engineRunning) {
                        stopForegroundCompat()
                        stopSelf()
                    } else {
                        val nm = getSystemService(NotificationManager::class.java)
                        val detail = when {
                            engineRunning ->
                                (engine as com.myai.afterimage.linux.EngineOperation.Running).label
                            task.steps.isNotEmpty() ->
                                getString(R.string.chat_task_notification_steps, task.steps.size)
                            else -> getString(R.string.chat_task_notification_running)
                        }
                        nm?.notify(NOTIFY_ID, buildNotification(detail))
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AppGraph.taskRuntime.stop()
            AppGraph.enginePackages.cancel()
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun buildNotification(detail: String): Notification {
        val open = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this,
            2,
            Intent(this, ChatTaskService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(getString(R.string.chat_task_notification_title))
            .setContentText(detail)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, getString(R.string.chat_task_notification_stop), stop)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                getString(R.string.chat_task_notification_channel),
                NotificationManager.IMPORTANCE_LOW
            )
        )
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        private const val CHANNEL = "liyan_chat_task"
        private const val NOTIFY_ID = 4202
        private const val ACTION_STOP = "com.myai.afterimage.action.STOP_CHAT_TASK"

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, ChatTaskService::class.java)
            )
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, ChatTaskService::class.java)) }
        }
    }
}

