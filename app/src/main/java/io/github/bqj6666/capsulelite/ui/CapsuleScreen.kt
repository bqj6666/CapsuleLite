package io.github.bqj6666.capsulelite.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.bqj6666.capsulelite.data.AppPrefs
import io.github.bqj6666.capsulelite.data.CapsuleStore
import io.github.bqj6666.capsulelite.data.NotifHistoryItem
import io.github.bqj6666.capsulelite.data.TripHistoryItem
import io.github.bqj6666.capsulelite.data.OtpItem
import io.github.bqj6666.capsulelite.data.ParcelItem
import io.github.bqj6666.capsulelite.data.TripItem
import io.github.bqj6666.capsulelite.data.TripType
import io.github.bqj6666.capsulelite.notify.CapsuleNotificationEngine
import io.github.bqj6666.capsulelite.parser.CalendarTripScanner
import io.github.bqj6666.capsulelite.parser.SmsParsers
import io.github.bqj6666.capsulelite.root.RootHelper
import io.github.bqj6666.capsulelite.service.CapsuleKeepAliveService
import io.github.bqj6666.capsulelite.service.SmsNotifListenerService
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CapsuleLiteTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapsuleHomeScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs by CapsuleStore.prefs.collectAsState()
    val trips by CapsuleStore.trips.collectAsState()
    val parcels by CapsuleStore.parcels.collectAsState()
    val otp by CapsuleStore.otp.collectAsState()
    val lastSyncAt by CapsuleStore.lastSyncAt.collectAsState()
    val tripHistory by CapsuleStore.tripHistory.collectAsState()
    val notifHistory by CapsuleStore.notifHistory.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var rootAvailable by remember { mutableStateOf<Boolean?>(null) }
    var rootStatusMsg by remember { mutableStateOf("") }
    var permTick by remember { mutableIntStateOf(0) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        permTick++
        CapsuleKeepAliveService.start(context, CapsuleKeepAliveService.ACTION_SYNC_NOW)
    }

    LaunchedEffect(Unit) {
        rootAvailable = RootHelper.checkRoot()
        if (prefs.keepAliveEnabled) {
            CapsuleKeepAliveService.start(context, CapsuleKeepAliveService.ACTION_SYNC_NOW)
        }
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    Column {
                        Text(
                            text = when (selectedTab) {
                                0 -> "行程胶囊"
                                1 -> "取件与验证码"
                                2 -> "历史记录"
                                else -> "控制与接口"
                            },
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Android 16 原生实况 · Wear OS 桥接就绪",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            val scanned = CalendarTripScanner.scan(context)
                            CapsuleStore.replaceCalendarTrips(scanned)
                            val smsParcels = SmsParsers.scanRecentParcels(context)
                            smsParcels.forEach { CapsuleStore.addParcel(it) }
                            CapsuleNotificationEngine.refreshAll(context, force = true)
                            permTick++
                            Toast.makeText(context, "已同步 ${scanned.size} 条行程 / ${smsParcels.size} 条取件码", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "立即同步")
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Train, contentDescription = null) },
                    label = { Text("行程 (${trips.size})") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
                    label = { Text("取件/码 (${parcels.size})") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Rounded.History, contentDescription = null) },
                    label = { Text("历史") }
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                    label = { Text("控制") }
                )
            }
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            label = "tab_content"
        ) { tab ->
            when (tab) {
                0 -> TripsTab(
                    context = context,
                    trips = trips,
                    lastSyncAt = lastSyncAt,
                    prefs = prefs
                )
                1 -> ParcelsAndOtpTab(
                    context = context,
                    parcels = parcels,
                    otp = otp
                )
                2 -> HistoryTab(
                    tripHistory = tripHistory,
                    notifHistory = notifHistory
                )
                else -> ControlTab(
                    context = context,
                    prefs = prefs,
                    permTick = permTick,
                    rootAvailable = rootAvailable,
                    rootStatusMsg = rootStatusMsg,
                    onRefreshStatus = { permTick++ },
                    onRequestPerms = {
                        val list = mutableListOf(
                            Manifest.permission.READ_CALENDAR,
                            Manifest.permission.RECEIVE_SMS,
                            Manifest.permission.READ_SMS
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            list.add(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        permLauncher.launch(list.toTypedArray())
                    },
                    onRootGrant = {
                        scope.launch {
                            val res = RootHelper.grantAllPrivileges(context)
                            rootAvailable = RootHelper.checkRoot()
                            rootStatusMsg = if (res.ok) "Root 授权与电池白名单已生效" else "执行返回: ${res.output.take(120)}"
                            permTick++
                            CapsuleKeepAliveService.start(context, CapsuleKeepAliveService.ACTION_SYNC_NOW)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun TripsTab(
    context: Context,
    trips: List<TripItem>,
    lastSyncAt: Long,
    prefs: AppPrefs
) {
    val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "自动读取 Google 日历火车 / 航班",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    val syncLabel = if (lastSyncAt > 0L) "上次同步 ${timeFmt.format(Date(lastSyncAt))}" else "尚未同步"
                    Text(
                        text = "提前 ${prefs.leadMinutes} 分钟自动拉起实况胶囊 · $syncLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val now = System.currentTimeMillis()
                            CapsuleStore.addManualTrip(
                                TripItem(
                                    id = "demo_train_$now",
                                    type = TripType.TRAIN,
                                    code = "G1234",
                                    title = "G1234 测试列车",
                                    route = "北京南 → 上海虹桥",
                                    detail = "05车08A · 检票口12A",
                                    startMillis = now + 20 * 60_000L,
                                    endMillis = now + 150 * 60_000L,
                                    fromCalendar = false
                                )
                            )
                            CapsuleNotificationEngine.refreshAll(context, force = true)
                            Toast.makeText(context, "已触发测试列车胶囊（手表同步生效）", Toast.LENGTH_SHORT).show()
                        }) {
                            Text("测试高铁胶囊")
                        }
                        FilledTonalButton(onClick = {
                            CapsuleStore.clearAllManualTrips()
                            CapsuleNotificationEngine.refreshAll(context, force = true)
                        }) {
                            Text("清除测试")
                        }
                    }
                }
            }
        }

        if (trips.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Rounded.Train,
                            contentDescription = null,
                            modifier = Modifier.size(36.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(8.dp))
                        Text("未来 72 小时日历中暂无火车或航班行程", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "同步到 Google 日历的 12306/航班日程会自动出现于此",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(trips, key = { it.id }) { trip ->
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (trip.dismissed) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (trip.type == TripType.FLIGHT) Icons.Rounded.Flight else Icons.Rounded.Train,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${trip.code} · ${trip.route}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${timeFmt.format(Date(trip.startMillis))} → ${timeFmt.format(Date(trip.endMillis))}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (trip.detail.isNotBlank()) {
                                Text(
                                    text = trip.detail,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (trip.dismissed) {
                            OutlinedButton(onClick = {
                                CapsuleStore.restoreTrip(trip.id)
                                CapsuleNotificationEngine.refreshAll(context, force = true)
                            }) { Text("恢复") }
                        } else {
                            IconButton(onClick = {
                                CapsuleStore.dismissTrip(trip.id)
                                CapsuleNotificationEngine.refreshAll(context, force = true)
                            }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "隐藏行程")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParcelsAndOtpTab(
    context: Context,
    parcels: List<ParcelItem>,
    otp: OtpItem?
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (otp != null) "当前验证码：${otp.code}（${otp.sender}）" else "当前无活跃验证码",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            val now = System.currentTimeMillis()
                            CapsuleStore.setOtp(
                                OtpItem(
                                    code = "482913",
                                    sender = "12306 测试",
                                    rawSnippet = "【铁路12306】验证码 482913，5 分钟内有效",
                                    receivedAt = now,
                                    expiresAt = now + CapsuleStore.prefs.value.otpTimeoutMinutes * 60_000L
                                )
                            )
                            CapsuleNotificationEngine.refreshAll(context, force = true)
                        }) { Text("测试验证码胶囊") }
                        if (otp != null) {
                            OutlinedButton(onClick = {
                                CapsuleStore.setOtp(null)
                                CapsuleNotificationEngine.cancelOtp(context)
                            }) { Text("清除") }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("待取快递 (${parcels.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = {
                            val list = SmsParsers.scanRecentParcels(context)
                            var added = 0
                            list.forEach { if (CapsuleStore.addParcel(it)) added++ }
                            CapsuleNotificationEngine.refreshAll(context, force = true)
                            Toast.makeText(context, "扫描最近 48h 短信，新增 $added 条", Toast.LENGTH_SHORT).show()
                        },
                        label = { Text("扫描短信") }
                    )
                    if (parcels.isNotEmpty()) {
                        AssistChip(
                            onClick = {
                                CapsuleStore.clearParcels()
                                CapsuleNotificationEngine.cancelParcels(context)
                            },
                            label = { Text("全部已取") }
                        )
                    }
                }
            }
        }

        if (parcels.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "暂无待取件。收到快递短信时会自动提取并上胶囊，也可点击上方“扫描短信”。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(parcels, key = { it.id }) { p ->
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.code, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(p.station, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                p.rawSnippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(onClick = {
                            CapsuleStore.removeParcel(p.id)
                            CapsuleNotificationEngine.refreshAll(context, force = true)
                        }) { Text("已取") }
                    }
                }
            }
        }
    }
}

@Composable
private fun ControlTab(
    context: Context,
    prefs: AppPrefs,
    permTick: Int,
    rootAvailable: Boolean?,
    rootStatusMsg: String,
    onRefreshStatus: () -> Unit,
    onRequestPerms: () -> Unit,
    onRootGrant: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val hasNotifListener = remember(permTick) { SmsNotifListenerService.isListenerEnabled(context) }
    // permTick forces recomposition after permission change
    val hasCalendar = remember(permTick) { CalendarTripScanner.hasPermission(context) }
    val hasSms = remember(permTick) { SmsParsers.hasSmsPermission(context) }
    val hasPromoted = remember(permTick) { CapsuleNotificationEngine.canPostPromoted(context) }
    val ignoringBattery = remember(permTick) {
        context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when (rootAvailable) {
                                true -> "Root 已就绪（一键授权 & 敏感通知放行）"
                                false -> "未检测到 Root（可手动授权）"
                                null -> "正在检测 Root…"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    StatusRow("日历读取权限", hasCalendar)
                    StatusRow("短信读取权限", hasSms)
                    StatusRow("Android 16 实况通知权限", hasPromoted)
                    StatusRow("通知使用权（拦截原短信通知）", hasNotifListener)
                    StatusRow("忽略电池优化（防自毁保活）", ignoringBattery)

                    if (rootStatusMsg.isNotBlank()) {
                        Text(rootStatusMsg, style = MaterialTheme.typography.bodySmall)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onRootGrant) { Text("Root 一键全权") }
                        FilledTonalButton(onClick = onRequestPerms) { Text("常规授权") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                )
                            }
                        }) { Text("电池白名单") }
                        OutlinedButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    }
                                )
                            }
                        }) { Text("实况通知设置") }
                        OutlinedButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }
                        }) { Text("通知使用权") }
                    }
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("功能开关与保活", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ToggleRow("日历行程实况胶囊", prefs.calendarEnabled) {
                        CapsuleStore.updatePrefs { p -> p.copy(calendarEnabled = it) }
                        CapsuleNotificationEngine.refreshAll(context, force = true)
                    }
                    ToggleRow("快递取件码实况胶囊", prefs.parcelEnabled) {
                        CapsuleStore.updatePrefs { p -> p.copy(parcelEnabled = it) }
                        CapsuleNotificationEngine.refreshAll(context, force = true)
                    }
                    ToggleRow("短信验证码一键复制胶囊", prefs.otpEnabled) {
                        CapsuleStore.updatePrefs { p -> p.copy(otpEnabled = it) }
                        CapsuleNotificationEngine.refreshAll(context, force = true)
                    }
                    ToggleRow("拦截已识别短信原通知", prefs.suppressSmsNotif) { enabled ->
                        CapsuleStore.updatePrefs { p -> p.copy(suppressSmsNotif = enabled) }
                        if (enabled && !SmsNotifListenerService.isListenerEnabled(context)) {
                            if (rootAvailable == true) {
                                scope.launch {
                                    val res = RootHelper.setNotificationListenerEnabled(context, true)
                                    onRefreshStatus()
                                    Toast.makeText(
                                        context,
                                        if (res.ok) "已通过 Root 启用短信通知拦截" else "请在系统设置中授予通知使用权",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            } else {
                                Toast.makeText(context, "请点击上方「通知使用权」授权后生效", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    ToggleRow("前台保活与划卡自恢复", prefs.keepAliveEnabled) {
                        CapsuleStore.updatePrefs { p -> p.copy(keepAliveEnabled = it) }
                        if (it) CapsuleKeepAliveService.start(context)
                    }

                    Text("发车/起飞提前拉起胶囊：${prefs.leadMinutes} 分钟", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = prefs.leadMinutes.toFloat(),
                        onValueChange = { v ->
                            CapsuleStore.updatePrefs { p -> p.copy(leadMinutes = v.roundToInt()) }
                        },
                        onValueChangeFinished = {
                            CapsuleNotificationEngine.refreshAll(context, force = true)
                        },
                        valueRange = 15f..180f,
                        steps = 10
                    )
                }
            }
        }

        item {
            Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("Shell / DroidBridge 控制接口", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        text = """
                        # 强制同步日历
                        am broadcast -a io.github.bqj6666.capsulelite.CONTROL -n io.github.bqj6666.capsulelite/.receiver.ShellControlReceiver --es cmd sync_calendar

                        # 推送列车/航班胶囊
                        am broadcast -a io.github.bqj6666.capsulelite.CONTROL -n io.github.bqj6666.capsulelite/.receiver.ShellControlReceiver --es cmd push_trip --es type train --es code G1234 --es route "北京南 → 上海虹桥" --es detail "05车08A" --es start "2026-12-26 20:30" --es end "2026-12-26 23:00"

                        # 导出状态 JSON (status.json)
                        am broadcast -a io.github.bqj6666.capsulelite.CONTROL -n io.github.bqj6666.capsulelite/.receiver.ShellControlReceiver --es cmd status
                        """.trimIndent(),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryTab(
    tripHistory: List<TripHistoryItem>,
    notifHistory: List<NotifHistoryItem>
) {
    val context = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    var filter by remember { mutableIntStateOf(0) } // 0: 全部, 1: 行程, 2: 通知, 3: 拦截

    val filteredNotifs = remember(notifHistory, filter) {
        when (filter) {
            2 -> notifHistory.filter { it.category != "SUPPRESSED" }
            3 -> notifHistory.filter { it.category == "SUPPRESSED" }
            else -> notifHistory
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = filter == 0, onClick = { filter = 0 }, label = { Text("全部") })
                    FilterChip(selected = filter == 1, onClick = { filter = 1 }, label = { Text("行程 (${tripHistory.size})") })
                    FilterChip(selected = filter == 2, onClick = { filter = 2 }, label = { Text("通知") })
                    FilterChip(selected = filter == 3, onClick = { filter = 3 }, label = { Text("拦截") })
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (filter == 1) "行程历史" else "记录列表（验证码自动脱敏）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                AssistChip(
                    onClick = {
                        when (filter) {
                            1 -> CapsuleStore.clearTripHistory()
                            else -> {
                                if (filter == 0) CapsuleStore.clearTripHistory()
                                CapsuleStore.clearNotifHistory()
                            }
                        }
                        Toast.makeText(context, "已清空历史记录", Toast.LENGTH_SHORT).show()
                    },
                    label = { Text("清空") }
                )
            }
        }

        if (filter == 0 || filter == 1) {
            if (tripHistory.isNotEmpty()) {
                items(tripHistory, key = { "trip_${it.id}" }) { t ->
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (t.type == TripType.FLIGHT) Icons.Rounded.Flight else Icons.Rounded.Train,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${t.code} · ${t.route}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${timeFmt.format(Date(t.startMillis))} → ${timeFmt.format(Date(t.endMillis))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (t.detail.isNotBlank()) {
                                    Text(
                                        text = t.detail,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filter != 1) {
            items(filteredNotifs, key = { "notif_${it.id}" }) { n ->
                val icon = when (n.category) {
                    "SUPPRESSED" -> Icons.Rounded.NotificationsOff
                    "PARCEL" -> Icons.Rounded.Inventory2
                    "OTP" -> Icons.Rounded.Key
                    "TRIP" -> Icons.Rounded.Train
                    else -> Icons.Rounded.Block
                }
                val tint = when (n.category) {
                    "SUPPRESSED" -> MaterialTheme.colorScheme.tertiary
                    "OTP" -> MaterialTheme.colorScheme.secondary
                    else -> MaterialTheme.colorScheme.primary
                }
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = n.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = n.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = timeFmt.format(Date(n.timestamp)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        val isEmpty = when (filter) {
            1 -> tripHistory.isEmpty()
            0 -> tripHistory.isEmpty() && filteredNotifs.isEmpty()
            else -> filteredNotifs.isEmpty()
        }
        if (isEmpty) {
            item {
                Card(shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "暂无历史记录。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
