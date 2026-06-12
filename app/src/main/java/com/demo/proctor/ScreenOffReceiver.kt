package com.demo.proctor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 监听屏幕亮灭状态的 BroadcastReceiver
 *
 * 演示原理：
 * 监考系统通过注册 ACTION_SCREEN_OFF / ACTION_SCREEN_ON /
 * ACTION_USER_PRESENT 广播，实时感知屏幕状态变化。
 * 如果考生在考试期间关闭屏幕，系统可以记录违规。
 *
 * 仅用于学习和演示用途。
 */
class ScreenOffReceiver(
    private val onScreenOff: () -> Unit
) : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_SCREEN_OFF -> {
                android.util.Log.i("ProctorDemo", "[Power] 屏幕关闭")
                onScreenOff()
            }
            Intent.ACTION_SCREEN_ON -> {
                android.util.Log.i("ProctorDemo", "[Power] 屏幕亮起")
            }
            Intent.ACTION_USER_PRESENT -> {
                android.util.Log.i("ProctorDemo", "[Power] 用户解锁屏幕")
            }
        }
    }
}
