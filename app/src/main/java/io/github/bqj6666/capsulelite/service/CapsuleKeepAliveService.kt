package io.github.bqj6666.capsulelite.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.CalendarContract
import io.github.bqj6666.capsulelite.data.CapsuleStore
import io.github.bqj6666.capsulelite.notify.CapsuleNotificationEngine
import io.github.bqj6666.capsulelite.parser.CalendarTripScanner
import io.github.bqj6666.capsulelite.parser.SmsParsers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class CapsuleKeepAliveService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var calendarObserver: ContentObserver? = null

    override fun onCreate() {
        super.onCreate()
        CapsuleStore.init(this)
        CapsuleNotificationEngine.ensureChannels(this)

        val notif = CapsuleNotificationEngine.buildKeepAliveNotification(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                CapsuleNotificationEngine.ID_KEEPALIVE,
                notif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(CapsuleNotificationEngine.ID_KEEPALIVE, notif)
        }

        registerCalendarObserver()

        // 轻量保活与低频轮询：每 2 分钟同步日历并刷新一次胶囊状态（内有 hash 去重，不浪费电量）
        scope.launch {
            syncCalendarAndRefresh(force = true)
            while (isActive) {
                delay(120_000L)
                syncCalendarAndRefresh(force = false)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SYNC_NOW -> {
                scope.launch { syncCalendarAndRefresh(force = true) }
            }
            ACTION_SCAN_SMS -> {
                scope.launch {
                    val found = SmsParsers.scanRecentParcels(this@CapsuleKeepAliveService)
                    found.forEach { CapsuleStore.addParcel(it) }
                    CapsuleNotificationEngine.refreshAll(this@CapsuleKeepAliveService, force = true)
                }
            }
            ACTION_REFRESH_UI -> {
                CapsuleNotificationEngine.refreshAll(this, force = true)
            }
        }
        return START_STICKY
    }

    private fun registerCalendarObserver() {
        if (!CalendarTripScanner.hasPermission(this)) return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scope.launch { syncCalendarAndRefresh(force = true) }
            }
        }
        runCatching {
            contentResolver.registerContentObserver(
                CalendarContract.Events.CONTENT_URI,
                true,
                observer
            )
            calendarObserver = observer
        }
    }

    private fun syncCalendarAndRefresh(force: Boolean) {
        if (CapsuleStore.prefs.value.calendarEnabled && CalendarTripScanner.hasPermission(this)) {
            val scanned = CalendarTripScanner.scan(this)
            CapsuleStore.replaceCalendarTrips(scanned)
        }
        CapsuleNotificationEngine.refreshAll(this, force = force)
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        // 基本防自毁：用户划掉最近任务卡片后 3 秒通过 AlarmManager 拉回服务
        if (CapsuleStore.prefs.value.keepAliveEnabled) {
            scheduleRestart(this, 3_000L)
        }
    }

    override fun onDestroy() {
        calendarObserver?.let {
            runCatching { contentResolver.unregisterContentObserver(it) }
        }
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_SYNC_NOW = "io.github.bqj6666.capsulelite.action.SYNC_NOW"
        const val ACTION_SCAN_SMS = "io.github.bqj6666.capsulelite.action.SCAN_SMS"
        const val ACTION_REFRESH_UI = "io.github.bqj6666.capsulelite.action.REFRESH_UI"

        fun start(context: Context, action: String? = null) {
            val intent = Intent(context, CapsuleKeepAliveService::class.java).apply {
                if (action != null) this.action = action
            }
            runCatching { context.startForegroundService(intent) }
        }

        fun scheduleRestart(context: Context, delayMs: Long) {
            runCatching {
                val am = context.getSystemService(AlarmManager::class.java)
                val intent = Intent(context, CapsuleKeepAliveService::class.java).apply {
                    action = ACTION_SYNC_NOW
                }
                val pi = PendingIntent.getForegroundService(
                    context,
                    99,
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                am.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    SystemClock.elapsedRealtime() + delayMs,
                    pi
                )
            }
        }
    }
}
