package io.github.bqj6666.capsulelite.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Train
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bqj6666.capsulelite.BuildConfig
import io.github.bqj6666.capsulelite.data.AppPrefs
import io.github.bqj6666.capsulelite.data.CapsuleStore
import io.github.bqj6666.capsulelite.data.NotifHistoryItem
import io.github.bqj6666.capsulelite.data.OtpItem
import io.github.bqj6666.capsulelite.data.ParcelItem
import io.github.bqj6666.capsulelite.data.TripHistoryItem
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

private data class ConfirmDialogState(
    val title: String,
    val message: String,
    val confirmLabel: String = "确认删除",
    val destructive: Boolean = true,
    val onConfirm: () -> Unit
)

/**
 * Material 3 Expressive 分组列表圆角规范：
 * 单项 24dp；首项上 24dp 下 6dp；中项 6dp；尾项上 6dp 下 24dp。
 */
private fun expressiveGroupShape(index: Int, count: Int): Shape {
    if (count <= 1) return RoundedCornerShape(24.dp)
    return when (index) {
        0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 6.dp, bottomEnd = 6.dp)
        count - 1 -> RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        else -> RoundedCornerShape(6.dp)
    }
}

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
    var showAboutPage by remember { mutableStateOf(false) }
    var rootAvailable by remember { mutableStateOf<Boolean?>(null) }
    var rootStatusMsg by remember { mutableStateOf("") }
    var permTick by remember { mutableIntStateOf(0) }
    var pendingDialog by remember { mutableStateOf<ConfirmDialogState?>(null) }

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

    if (showAboutPage) {
        BackHandler { showAboutPage = false }
        AboutScreen(
            context = context,
            onBack = { showAboutPage = false }
        )
        return
    }

    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeTopAppBar(
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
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
                    FilledTonalIconButton(onClick = { showAboutPage = true }) {
                        Icon(Icons.Rounded.Info, contentDescription = "关于")
                    }
                    Spacer(Modifier.width(4.dp))
                    FilledTonalIconButton(onClick = {
                        scope.launch {
                            val scanned = CalendarTripScanner.scan(context)
                            CapsuleStore.replaceCalendarTrips(scanned)
                            val smsParcels = SmsParsers.scanRecentParcels(context)
                            smsParcels.forEach { CapsuleStore.addParcel(it) }
                            CapsuleNotificationEngine.refreshAll(context, force = true)
                            permTick++
                            Toast.makeText(
                                context,
                                "已同步 ${scanned.size} 条行程 / ${smsParcels.size} 条取件码",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "立即同步")
                    }
                    Spacer(Modifier.width(8.dp))
                },
                scrollBehavior = scrollBehavior
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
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
                    prefs = prefs,
                    onRequestConfirm = { pendingDialog = it }
                )
                1 -> ParcelsAndOtpTab(
                    context = context,
                    parcels = parcels,
                    otp = otp,
                    onRequestConfirm = { pendingDialog = it }
                )
                2 -> HistoryTab(
                    tripHistory = tripHistory,
                    notifHistory = notifHistory,
                    onRequestConfirm = { pendingDialog = it }
                )
                else -> ControlTab(
                    context = context,
                    prefs = prefs,
                    permTick = permTick,
                    rootAvailable = rootAvailable,
                    rootStatusMsg = rootStatusMsg,
                    onOpenAbout = { showAboutPage = true },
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
                            rootStatusMsg = if (res.ok) "Root 授权、通知监听与电池白名单已生效" else "执行返回: ${res.output.take(120)}"
                            permTick++
                            CapsuleKeepAliveService.start(context, CapsuleKeepAliveService.ACTION_SYNC_NOW)
                        }
                    }
                )
            }
        }
    }

    pendingDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { pendingDialog = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            icon = {
                Icon(
                    imageVector = if (dialog.destructive) Icons.Rounded.DeleteForever else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (dialog.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = dialog.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = dialog.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val action = dialog.onConfirm
                        pendingDialog = null
                        action()
                    },
                    colors = if (dialog.destructive) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Text(dialog.confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDialog = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun TripsTab(
    context: Context,
    trips: List<TripItem>,
    lastSyncAt: Long,
    prefs: AppPrefs,
    onRequestConfirm: (ConfirmDialogState) -> Unit
) {
    val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "自动读取 Google 日历火车 / 航班",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(4.dp))
                    val syncLabel = if (lastSyncAt > 0L) "上次同步 ${timeFmt.format(Date(lastSyncAt))}" else "尚未同步"
                    Text(
                        text = "提前 ${prefs.leadMinutes} 分钟自动拉起实况胶囊 · $syncLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(14.dp))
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
                            onRequestConfirm(
                                ConfirmDialogState(
                                    title = "清除测试行程",
                                    message = "确定要清除所有手动测试行程并关闭对应的实况胶囊吗？",
                                    confirmLabel = "确认清除",
                                    onConfirm = {
                                        CapsuleStore.clearAllManualTrips()
                                        CapsuleNotificationEngine.refreshAll(context, force = true)
                                        Toast.makeText(context, "已清除测试行程", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            )
                        }) {
                            Text("清除测试")
                        }
                    }
                }
            }
        }

        if (trips.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.Train,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("未来 72 小时日历中暂无火车或航班行程", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "同步到 Google 日历的 12306/航班日程会自动出现于此",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                SectionLabel("近期行程 (${trips.size})")
            }
            itemsIndexed(trips, key = { _, it -> it.id }) { idx, trip ->
                Surface(
                    shape = expressiveGroupShape(idx, trips.size),
                    color = if (trip.dismissed) {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLowest
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveIconBadge(
                            icon = if (trip.type == TripType.FLIGHT) Icons.Rounded.Flight else Icons.Rounded.Train,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
                                onRequestConfirm(
                                    ConfirmDialogState(
                                        title = "隐藏这条行程？",
                                        message = "确认隐藏 ${trip.code}（${trip.route}）并归档至行程历史吗？",
                                        confirmLabel = "确认隐藏",
                                        onConfirm = {
                                            CapsuleStore.dismissTrip(trip.id)
                                            CapsuleNotificationEngine.refreshAll(context, force = true)
                                        }
                                    )
                                )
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
    otp: OtpItem?,
    onRequestConfirm: (ConfirmDialogState) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (otp != null) "当前验证码：${otp.code}（${otp.sender}）" else "当前无活跃验证码",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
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
                            FilledTonalButton(onClick = {
                                onRequestConfirm(
                                    ConfirmDialogState(
                                        title = "清除当前验证码？",
                                        message = "确认清除当前活跃验证码并关闭验证码通知胶囊吗？",
                                        confirmLabel = "确认清除",
                                        onConfirm = {
                                            CapsuleStore.setOtp(null)
                                            CapsuleNotificationEngine.cancelOtp(context)
                                        }
                                    )
                                )
                            }) { Text("清除") }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "待取快递 (${parcels.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp)
                )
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
                                onRequestConfirm(
                                    ConfirmDialogState(
                                        title = "清空全部待取快递？",
                                        message = "确认将当前 ${parcels.size} 件待取快递全部标记为已取并关闭胶囊吗？",
                                        confirmLabel = "确认清空",
                                        onConfirm = {
                                            CapsuleStore.clearParcels()
                                            CapsuleNotificationEngine.cancelParcels(context)
                                        }
                                    )
                                )
                            },
                            label = { Text("全部已取") }
                        )
                    }
                }
            }
        }

        if (parcels.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "暂无待取件。收到快递短信时会自动提取并上胶囊，也可点击上方“扫描短信”。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            itemsIndexed(parcels, key = { _, it -> it.id }) { idx, p ->
                Surface(
                    shape = expressiveGroupShape(idx, parcels.size),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.Inventory2,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.code, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(p.station, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                            Text(
                                p.rawSnippet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(onClick = {
                            onRequestConfirm(
                                ConfirmDialogState(
                                    title = "标记已取件？",
                                    message = "确认移除取件码 ${p.code}（${p.station}）吗？",
                                    confirmLabel = "确认移除",
                                    destructive = false,
                                    onConfirm = {
                                        CapsuleStore.removeParcel(p.id)
                                        CapsuleNotificationEngine.refreshAll(context, force = true)
                                    }
                                )
                            )
                        }) { Text("已取") }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryTab(
    tripHistory: List<TripHistoryItem>,
    notifHistory: List<NotifHistoryItem>,
    onRequestConfirm: (ConfirmDialogState) -> Unit
) {
    val context = LocalContext.current
    val timeFmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    var filter by remember { mutableIntStateOf(0) } // 0: 全部, 1: 行程, 2: 通知, 3: 拦截

    val filterLabels = listOf("全部", "行程", "通知", "拦截")
    val filteredNotifs = remember(notifHistory, filter) {
        when (filter) {
            2 -> notifHistory.filter { it.category != "SUPPRESSED" }
            3 -> notifHistory.filter { it.category == "SUPPRESSED" }
            else -> notifHistory
        }
    }

    val hasAnyToClear = when (filter) {
        1 -> tripHistory.isNotEmpty()
        0 -> tripHistory.isNotEmpty() || notifHistory.isNotEmpty()
        else -> filteredNotifs.isNotEmpty()
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                filterLabels.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = filter == index,
                        onClick = { filter = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = filterLabels.size),
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (filter) {
                        1 -> "行程历史 (${tripHistory.size})"
                        2 -> "通知记录 (${filteredNotifs.size})"
                        3 -> "拦截记录 (${filteredNotifs.size})"
                        else -> "全部历史（验证码自动脱敏）"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 4.dp)
                )
                if (hasAnyToClear) {
                    AssistChip(
                        onClick = {
                            val scopeDesc = when (filter) {
                                1 -> "全部 ${tripHistory.size} 条行程历史"
                                2 -> "全部 ${filteredNotifs.size} 条通知记录"
                                3 -> "全部 ${filteredNotifs.size} 条拦截记录"
                                else -> "全部行程历史与通知记录"
                            }
                            onRequestConfirm(
                                ConfirmDialogState(
                                    title = "清空历史记录？",
                                    message = "确定要清空${scopeDesc}吗？此操作无法撤销。",
                                    confirmLabel = "确认清空",
                                    onConfirm = {
                                        when (filter) {
                                            1 -> CapsuleStore.clearTripHistory()
                                            2 -> CapsuleStore.clearNotifHistoryFiltered(suppressedOnly = false)
                                            3 -> CapsuleStore.clearNotifHistoryFiltered(suppressedOnly = true)
                                            else -> {
                                                CapsuleStore.clearTripHistory()
                                                CapsuleStore.clearNotifHistory()
                                            }
                                        }
                                        Toast.makeText(context, "已清空历史记录", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        label = { Text("清空") }
                    )
                }
            }
        }

        if ((filter == 0 || filter == 1) && tripHistory.isNotEmpty()) {
            if (filter == 0) {
                item { SectionLabel("行程历史") }
            }
            itemsIndexed(tripHistory, key = { _, it -> "trip_${it.id}" }) { idx, t ->
                Surface(
                    shape = expressiveGroupShape(idx, tripHistory.size),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveIconBadge(
                            icon = if (t.type == TripType.FLIGHT) Icons.Rounded.Flight else Icons.Rounded.Train,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
                        IconButton(onClick = {
                            onRequestConfirm(
                                ConfirmDialogState(
                                    title = "删除这条行程历史？",
                                    message = "确定要删除 ${t.code}（${t.route}）的行程记录吗？",
                                    confirmLabel = "确认删除",
                                    onConfirm = {
                                        CapsuleStore.removeTripHistory(t.id)
                                        Toast.makeText(context, "已删除该条行程历史", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            )
                        }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "删除单条行程历史",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (filter == 0 && filteredNotifs.isNotEmpty()) {
                item { Spacer(Modifier.height(12.dp)) }
            }
        }

        if (filter != 1 && filteredNotifs.isNotEmpty()) {
            if (filter == 0) {
                item { SectionLabel("通知与拦截记录") }
            }
            itemsIndexed(filteredNotifs, key = { _, it -> "notif_${it.id}" }) { idx, n ->
                val icon = when (n.category) {
                    "SUPPRESSED" -> Icons.Rounded.NotificationsOff
                    "PARCEL" -> Icons.Rounded.Inventory2
                    "OTP" -> Icons.Rounded.Key
                    "TRIP" -> Icons.Rounded.Train
                    else -> Icons.Rounded.Block
                }
                val badgeBg = when (n.category) {
                    "SUPPRESSED" -> MaterialTheme.colorScheme.tertiaryContainer
                    "OTP" -> MaterialTheme.colorScheme.secondaryContainer
                    else -> MaterialTheme.colorScheme.primaryContainer
                }
                val badgeFg = when (n.category) {
                    "SUPPRESSED" -> MaterialTheme.colorScheme.onTertiaryContainer
                    "OTP" -> MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                }
                Surface(
                    shape = expressiveGroupShape(idx, filteredNotifs.size),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveIconBadge(icon = icon, containerColor = badgeBg, contentColor = badgeFg)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = n.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = timeFmt.format(Date(n.timestamp)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = n.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = {
                            onRequestConfirm(
                                ConfirmDialogState(
                                    title = "删除这条历史记录？",
                                    message = "确定要删除「${n.title}」这条记录吗？",
                                    confirmLabel = "确认删除",
                                    onConfirm = {
                                        CapsuleStore.removeNotifHistory(n.id)
                                        Toast.makeText(context, "已删除该条记录", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            )
                        }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "删除单条记录",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (!hasAnyToClear) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.History,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "暂无历史记录",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
    onOpenAbout: () -> Unit,
    onRefreshStatus: () -> Unit,
    onRequestPerms: () -> Unit,
    onRootGrant: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val hasNotifListener = remember(permTick) { SmsNotifListenerService.isListenerEnabled(context) }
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
                                true -> "Root 已就绪（一键授权 & 拦截放行）"
                                false -> "未检测到 Root（可手动授权）"
                                null -> "正在检测 Root…"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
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
                        }) { Text("实况通知") }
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionLabel("功能开关与保活")
                val toggles = listOf<Triple<String, Boolean, (Boolean) -> Unit>>(
                    Triple("日历行程实况胶囊", prefs.calendarEnabled) {
                        CapsuleStore.updatePrefs { p -> p.copy(calendarEnabled = it) }
                        CapsuleNotificationEngine.refreshAll(context, force = true)
                    },
                    Triple("快递取件码实况胶囊", prefs.parcelEnabled) {
                        CapsuleStore.updatePrefs { p -> p.copy(parcelEnabled = it) }
                        CapsuleNotificationEngine.refreshAll(context, force = true)
                    },
                    Triple("短信验证码一键复制胶囊", prefs.otpEnabled) {
                        CapsuleStore.updatePrefs { p -> p.copy(otpEnabled = it) }
                        CapsuleNotificationEngine.refreshAll(context, force = true)
                    },
                    Triple("拦截已识别短信原通知", prefs.suppressSmsNotif) { enabled ->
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
                    },
                    Triple("前台保活与划卡自恢复", prefs.keepAliveEnabled) {
                        CapsuleStore.updatePrefs { p -> p.copy(keepAliveEnabled = it) }
                        if (it) CapsuleKeepAliveService.start(context)
                    }
                )
                val totalCount = toggles.size + 1
                toggles.forEachIndexed { idx, (label, checked, onChange) ->
                    Surface(
                        shape = expressiveGroupShape(idx, totalCount),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            ToggleRow(label, checked, onChange)
                        }
                    }
                }
                Surface(
                    shape = expressiveGroupShape(totalCount - 1, totalCount),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            "发车/起飞提前拉起胶囊：${prefs.leadMinutes} 分钟",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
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
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionLabel("接口与关于")
                Surface(
                    shape = expressiveGroupShape(0, 2),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Terminal, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Shell / DroidBridge 控制接口", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = """
                            # 强制同步日历
                            am broadcast -a io.github.bqj6666.capsulelite.CONTROL -n io.github.bqj6666.capsulelite/.receiver.ShellControlReceiver --es cmd sync_calendar

                            # 导出状态 JSON (status.json)
                            am broadcast -a io.github.bqj6666.capsulelite.CONTROL -n io.github.bqj6666.capsulelite/.receiver.ShellControlReceiver --es cmd status
                            """.trimIndent(),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = expressiveGroupShape(1, 2),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAbout() }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ExpressiveIconBadge(
                            icon = Icons.Rounded.Info,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("关于 CapsuleLite", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(
                                "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · ${BuildConfig.APPLICATION_ID}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutScreen(
    context: Context,
    onBack: () -> Unit
) {
    val repoUrl = "https://github.com/bqj6666/CapsuleLite"
    val releasesUrl = "https://github.com/bqj6666/CapsuleLite/releases"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                title = { Text("关于 CapsuleLite", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(32.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "CapsuleLite",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "版本 v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "面向 Android 16+ 与 Wear OS 7 的轻量级原生 Live Updates 胶囊工具，采用 Material 3 Expressive 构建。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SectionLabel("应用信息")
                    val infoRows = listOf(
                        Triple(Icons.Rounded.Code, "应用包名", BuildConfig.APPLICATION_ID),
                        Triple(Icons.Rounded.Watch, "适配规范", "Android 16+ Live Updates · Wear OS 7 Status Chip"),
                        Triple(Icons.Rounded.PrivacyTip, "隐私策略", "零 INTERNET 联网权限，纯本地解析，历史验证码自动脱敏")
                    )
                    infoRows.forEachIndexed { idx, (icon, title, subtitle) ->
                        Surface(
                            shape = expressiveGroupShape(idx, infoRows.size),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExpressiveIconBadge(
                                    icon = icon,
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    SectionLabel("开源与更新")
                    val links = listOf(
                        Triple(Icons.Rounded.Code, "GitHub 仓库", repoUrl),
                        Triple(Icons.Rounded.Update, "查看 Releases 版本", releasesUrl)
                    )
                    links.forEachIndexed { idx, (icon, title, url) ->
                        Surface(
                            shape = expressiveGroupShape(idx, links.size),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }.onFailure {
                                        Toast.makeText(context, "无法打开浏览器", Toast.LENGTH_SHORT).show()
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ExpressiveIconBadge(
                                    icon = icon,
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 6.dp)
    )
}

@Composable
private fun ExpressiveIconBadge(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = CircleShape,
        color = containerColor,
        modifier = Modifier.size(40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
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
