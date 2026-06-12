package com.demo.proctor

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ProctorTheme {
                MainScreen()
            }
        }
    }
}

@Composable
fun ProctorTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF6C63FF),
            secondary = Color(0xFF03DAC6),
            background = Color(0xFF121212),
            surface = Color(0xFF1E1E2E),
            onBackground = Color.White,
            onSurface = Color.White,
        ),
        content = content
    )
}

data class LogEntry(
    val time: String,
    val packageName: String,
    val appName: String,
    val eventType: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen() {
    val context = LocalContext.current
    val pm = context.packageManager

    var logs by remember { mutableStateOf(listOf<LogEntry>()) }
    var serviceRunning by remember { mutableStateOf(false) }
    var overlayPermission by remember { mutableStateOf(false) }
    var usageStatsPermission by remember { mutableStateOf(false) }
    var screenOffWarning by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        overlayPermission = Settings.canDrawOverlays(context)
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
        val currentStats = usageStatsManager.queryUsageStats(
            android.app.usage.UsageStatsManager.INTERVAL_DAILY,
            System.currentTimeMillis() - 1000 * 60 * 5,
            System.currentTimeMillis()
        )
        usageStatsPermission = currentStats.isNotEmpty()
    }

    LaunchedEffect(Unit) {
        ProctorEventBus.events.collect { event ->
            logs = listOf(event) + logs.take(99)
        }
    }

    LaunchedEffect(Unit) {
        ProctorEventBus.serviceState.collect { running ->
            serviceRunning = running
        }
    }

    DisposableEffect(Unit) {
        val receiver = ScreenOffReceiver { screenOffWarning = true }
        registerScreenOffReceiver(context, receiver)
        onDispose { context.unregisterReceiver(receiver) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Proctor 演示", fontWeight = FontWeight.Bold)
                        Text("监考系统技术原理演示", fontSize = 12.sp, color = Color.Gray)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item { DisclaimerCard() }
            item { PermissionCards(context, overlayPermission, usageStatsPermission) }
            item { ServiceControlCard(context, serviceRunning) }
            item { DetectionMethodCard() }
            item { LogSection(logs) }
        }
    }

    if (screenOffWarning) {
        AlertDialog(
            onDismissRequest = { screenOffWarning = false },
            title = { Text("屏幕关闭检测") },
            text = {
                Text("监考系统可以通过 PowerManager 监听屏幕亮灭状态。\n\n" +
                     "原理：注册 ACTION_SCREEN_OFF / ACTION_SCREEN_ON 广播，检测考生是否尝试关闭屏幕作弊。")
            },
            confirmButton = {
                TextButton(onClick = { screenOffWarning = false }) { Text("知道了") }
            }
        )
    }
}

@Composable
fun DisclaimerCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2D1B1B)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                "\u26A0\uFE0F 学习演示用途",
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFF6B6B),
                fontSize = 16.sp
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "此应用仅用于演示在线监考系统的技术实现原理。展示 AccessibilityService、" +
                "UsageStats、悬浮窗等 Android 系统能力如何被用于应用切换检测。\n\n" +
                "请勿将此类技术用于任何形式的考试作弊或规避监考系统。",
                color = Color(0xFFFFB3B3),
                fontSize = 13.sp,
                lineHeight = 20.sp
            )
        }
    }
}

@Composable
fun PermissionCards(context: Context, overlay: Boolean, usageStats: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("权限状态", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(12.dp))

            PermissionRow(
                title = "无障碍服务",
                desc = "检测前台应用切换（核心）",
                granted = isAccessibilityServiceEnabled(context),
                action = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            )

            Spacer(Modifier.height(8.dp))

            PermissionRow(
                title = "悬浮窗",
                desc = "显示覆盖层警告",
                granted = overlay,
                action = { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) }
            )

            Spacer(Modifier.height(8.dp))

            PermissionRow(
                title = "使用情况统计",
                desc = "备用前台应用检测",
                granted = usageStats,
                action = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
            )
        }
    }
}

@Composable
fun PermissionRow(
    title: String,
    desc: String,
    granted: Boolean,
    action: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(if (granted) Color(0xFF4CAF50) else Color(0xFF757575))
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(desc, fontSize = 12.sp, color = Color.Gray)
        }
        if (!granted) {
            TextButton(onClick = action) { Text("去开启", fontSize = 12.sp) }
        }
    }
}

@Composable
fun ServiceControlCard(context: Context, running: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(if (running) Color(0xFF4CAF50) else Color(0xFF757575))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (running) "监控服务运行中" else "监控服务未启动",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "开启无障碍服务后，服务会自动启动并监听窗口切换",
                fontSize = 12.sp,
                color = Color.Gray,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun DetectionMethodCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("检测原理解析", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(12.dp))

            DetectionMethod(
                "方法一：AccessibilityService",
                "系统服务层监听窗口变化（TYPE_WINDOW_STATE_CHANGED）。" +
                "当用户切换到其他应用时立即触发回调，获取当前顶层应用的包名。" +
                "这是监考系统最常用的实时检测手段。"
            )
            Spacer(Modifier.height(8.dp))
            DetectionMethod(
                "方法二：UsageStatsManager",
                "查询应用使用统计，定期轮询当前前台应用。" +
                "无需无障碍权限但实时性较差，作为辅助检测手段。"
            )
            Spacer(Modifier.height(8.dp))
            DetectionMethod(
                "方法三：PowerManager 广播",
                "监听 ACTION_SCREEN_OFF / ACTION_USER_PRESENT。" +
                "检测屏幕关闭和亮起，防止通过息屏切应用。"
            )
        }
    }
}

@Composable
fun DetectionMethod(title: String, desc: String) {
    Column {
        Text(title, fontSize = 14.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Text(desc, fontSize = 12.sp, color = Color.Gray, lineHeight = 18.sp)
    }
}

@Composable
fun LogSection(logs: List<LogEntry>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("检测日志", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                if (logs.isNotEmpty()) {
                    Text("${logs.size} 条", fontSize = 12.sp, color = Color.Gray)
                }
            }
            Spacer(Modifier.height(8.dp))
            if (logs.isEmpty()) {
                Text(
                    "暂无记录 — 切换应用到其他界面试试",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                logs.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            entry.time,
                            fontSize = 11.sp,
                            color = Color.Gray,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(64.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    when (entry.eventType) {
                                        AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> Color(0xFFFF6B6B)
                                        else -> Color(0xFF6C63FF)
                                    }
                                )
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(entry.appName, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                            Text(entry.packageName, fontSize = 11.sp, color = Color.Gray)
                        }
                    }
                }
            }
        }
    }
}

fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val service = "${context.packageName}/.ProctorAccessibilityService"
    try {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
        return enabledServices?.contains(service) == true
    } catch (_: Exception) {
        return false
    }
}

fun registerScreenOffReceiver(context: Context, receiver: ScreenOffReceiver) {
    val filter = android.content.IntentFilter().apply {
        addAction(android.content.Intent.ACTION_SCREEN_OFF)
        addAction(android.content.Intent.ACTION_SCREEN_ON)
        addAction(android.content.Intent.ACTION_USER_PRESENT)
    }
    context.registerReceiver(receiver, filter)
}
