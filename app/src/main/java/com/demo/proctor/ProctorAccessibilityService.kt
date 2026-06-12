package com.demo.proctor

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.pm.PackageManager
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 监考系统的核心检测组件 — AccessibilityService
 *
 * 演示原理：
 * 当用户切换应用或打开新窗口时，系统会通过 AccessibilityEvent 通知此服务。
 * 监考系统利用此机制实时检测考生是否离开了考试应用。
 *
 * 仅用于学习和演示用途。
 */
class ProctorAccessibilityService : AccessibilityService() {

    private var lastPackage = ""
    private val scope = CoroutineScope(Dispatchers.Main)

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.packageName == null) return

        val currentPackage = event.packageName.toString()

        if (currentPackage == lastPackage) return

        // 过滤掉系统界面和启动器自身的切换噪声
        if (currentPackage.startsWith("com.android.systemui") ||
            currentPackage.startsWith("com.google.android") ||
            currentPackage == "android"
        ) return

        lastPackage = currentPackage

        val appName = getAppName(currentPackage)
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

        val entry = LogEntry(
            time = time,
            packageName = currentPackage,
            appName = appName,
            eventType = event.eventType
        )

        scope.launch {
            ProctorEventBus.emit(entry)
        }
        android.util.Log.i(
            "ProctorDemo",
            "应用切换检测 | 包名: $currentPackage | 应用: $appName | 事件: 0x${Integer.toHexString(event.eventType)}"
        )
    }

    override fun onInterrupt() {
        android.util.Log.w("ProctorDemo", "无障碍服务被中断")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        ProctorEventBus.setServiceState(true)
        android.util.Log.i("ProctorDemo", "======================================")
        android.util.Log.i("ProctorDemo", "Proctor 监控服务已启动 (教育演示)")
        android.util.Log.i("ProctorDemo", "将开始监听窗口切换事件...")
        android.util.Log.i("ProctorDemo", "======================================")
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
        android.util.Log.i("ProctorDemo", "监控服务已停止")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        ProctorEventBus.setServiceState(false)
        return super.onUnbind(intent)
    }

    private fun getAppName(packageName: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }
}
