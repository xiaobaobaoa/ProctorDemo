package com.demo.proctor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlin.concurrent.thread

/**
 * 前台服务 — 辅助监控
 *
 * 演示原理：
 * 1. 通过前台服务维持进程优先级，防止被系统回收
 * 2. 定期轮询 UsageStatsManager 获取前台应用（作为 AccessibilityService 的备份方案）
 *
 * 仅用于学习和演示用途。
 */
class MonitorService : Service() {

    private var pollingActive = false
    private var lastForegroundApp = ""

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!pollingActive) {
            pollingActive = true
            startPolling()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        pollingActive = false
        super.onDestroy()
    }

    private fun startPolling() {
        thread {
            while (pollingActive) {
                try {
                    val currentPackage = getForegroundPackage()
                    if (currentPackage != null && currentPackage != lastForegroundApp) {
                        lastForegroundApp = currentPackage
                        android.util.Log.i("ProctorDemo", "[UsageStats] 前台应用: $currentPackage")
                    }
                } catch (_: Exception) {}

                // 每 2 秒轮询一次（实际监考系统间隔更短）
                Thread.sleep(2000)
            }
        }
    }

    private fun getForegroundPackage(): String? {
        val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val currentTime = System.currentTimeMillis()

        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            currentTime - 1000 * 60,
            currentTime
        )

        if (stats.isEmpty()) return null

        var topPackage: String? = null
        var lastUsedTime = 0L

        for (usageStats in stats) {
            if (usageStats.lastTimeUsed > lastUsedTime) {
                lastUsedTime = usageStats.lastTimeUsed
                topPackage = usageStats.packageName
            }
        }

        return topPackage
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "监控服务",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Proctor 演示监控服务"
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Proctor 演示")
            .setContentText("监控服务运行中 — 仅用于学习演示")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "proctor_demo_channel"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            val intent = Intent(context, MonitorService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, MonitorService::class.java))
        }
    }
}
