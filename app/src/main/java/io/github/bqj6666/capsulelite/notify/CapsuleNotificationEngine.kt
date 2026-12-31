package io.github.bqj6666.capsulelite.notify

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Icon
import android.os.Build
import io.github.bqj6666.capsulelite.MainActivity
import io.github.bqj6666.capsulelite.R
import io.github.bqj6666.capsulelite.data.CapsuleStore
import io.github.bqj6666.capsulelite.data.OtpItem
import io.github.bqj6666.capsulelite.data.ParcelItem
import io.github.bqj6666.capsulelite.data.TripItem
import io.github.bqj6666.capsulelite.data.TripType
import io.github.bqj6666.capsulelite.receiver.CapsuleActionReceiver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CapsuleNotificationEngine {

    const val CHANNEL_KEEPALIVE = "capsule_keepalive"
    const val CHANNEL_TRIP = "capsule_live_trip"
    const val CHANNEL_PARCEL = "capsule_live_parcel"
    const val CHANNEL_OTP = "capsule_live_otp"

    const val ID_KEEPALIVE = 100
    const val ID_TRIP = 201
    const val ID_PARCEL = 202
    const val ID_OTP = 203

    private const val PKG_12306 = "com.MobileTicket"
    private const val PKG_UMETRIP = "com.umetrip.android.msky.app"

    private var lastTripHash = 0
    private var lastParcelHash = 0
    private var lastOtpHash = 0

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_KEEPALIVE, "后台保活服务", NotificationManager.IMPORTANCE_MIN).apply {
                description = "保持日历与短信监听常驻（静音低优先级）"
                setShowBadge(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_TRIP, "列车与航班实况", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Android 16 原生实时胶囊（支持同步至 Pixel Watch）"
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PARCEL, "快递取件码实况", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "待取快递实时胶囊"
                setSound(null, null)
                enableVibration(false)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_OTP, "短信验证码实况", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "短信验证码一键复制胶囊"
            }
        )
    }

    fun canPostPromoted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        val nm = context.getSystemService(NotificationManager::class.java)
        return runCatching { nm.canPostPromotedNotifications() }.getOrDefault(false)
    }

    fun buildKeepAliveNotification(context: Context): Notification {
        ensureChannels(context)
        val openPi = PendingIntent.getActivity(
            context, 10,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(context, CHANNEL_KEEPALIVE)
            .setSmallIcon(R.drawable.ic_notif_service)
            .setContentTitle("CapsuleLite 运行中")
            .setContentText("监听本地日历行程与短信取件码/验证码")
            .setContentIntent(openPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setLocalOnly(true)
            .build()
    }

    fun refreshAll(context: Context, force: Boolean = false) {
        ensureChannels(context)
        CapsuleStore.init(context)
        val prefs = CapsuleStore.prefs.value
        val now = System.currentTimeMillis()

        CapsuleStore.clearExpiredOtp(now)
        val activeOtp = if (prefs.otpEnabled) CapsuleStore.otp.value else null
        val activeTrip = if (prefs.calendarEnabled) CapsuleStore.activeTrip(now) else null
        val activeParcels = if (prefs.parcelEnabled) CapsuleStore.parcels.value else emptyList()

        // 多实况胶囊并发优先级仲裁：
        // Android 16 状态栏 / Wear OS 7 表盘底部仅提供单一主胶囊槽位。
        // 开启仲裁时按「验证码 > 列车/航班行程 > 快递取件码」仅让最高优先级项占用实况胶囊，
        // 其余项保留在通知栏中（按 sortKey 排序），待高优先级项结束后自动无缝接管胶囊槽位。
        val arbitrate = prefs.smartCapsuleArbitration
        val promoteOtp = activeOtp != null
        val promoteTrip = activeTrip != null && (!arbitrate || !promoteOtp)
        val promoteParcel = activeParcels.isNotEmpty() && (!arbitrate || (!promoteOtp && !promoteTrip))

        if (activeTrip != null) {
            showTrip(context, activeTrip, now, prefs.leadMinutes, promoteTrip, force)
        } else {
            cancelTrip(context)
        }

        if (activeParcels.isNotEmpty()) {
            showParcels(context, activeParcels, promoteParcel, force)
        } else {
            cancelParcels(context)
        }

        if (activeOtp != null) {
            showOtp(context, activeOtp, promoteOtp, force)
        } else {
            cancelOtp(context)
        }
    }

    @SuppressLint("NewApi")
    private fun showTrip(context: Context, trip: TripItem, now: Long, leadMinutes: Int, promoted: Boolean, force: Boolean) {
        val inProgress = now >= trip.startMillis
        val leadMs = (leadMinutes * 60_000L).coerceAtLeast(60_000L)
        val progress = when {
            !inProgress -> {
                // 未发车/未起飞前：按提前窗口计算距发车倒计时进度（从 1% 推进到 99%）
                val windowStart = trip.startMillis - leadMs
                val elapsed = (now - windowStart).coerceIn(0L, leadMs)
                ((elapsed * 100L) / leadMs).toInt().coerceIn(1, 99)
            }
            now >= trip.endMillis -> 100
            else -> {
                val total = (trip.endMillis - trip.startMillis).coerceAtLeast(1L)
                (((now - trip.startMillis) * 100L) / total).toInt().coerceIn(1, 99)
            }
        }
        // 分钟级/阶段级哈希去重，防止高频刷通知导致 Wear OS 节流隐藏
        val bucket = progress / 2
        val hash = "${trip.id}|$inProgress|$bucket|${trip.detail}|$promoted".hashCode()
        if (!force && hash == lastTripHash) return
        lastTripHash = hash

        val startStr = timeFmt.format(Date(trip.startMillis))
        val endStr = timeFmt.format(Date(trip.endMillis))
        val stageText = when {
            !inProgress -> {
                val actionWord = if (trip.type == TripType.FLIGHT) "起飞" else "发车"
                "距$actionWord · $startStr $actionWord"
            }
            now < trip.endMillis -> "行程中 · 预计 $endStr 到达"
            else -> "已到达 · $endStr"
        }

        // 标题不放 emoji，直接由原生矢量小图标与进度条滑块区分列车/航班
        val title = "${trip.code} ${trip.route}"
        val content = buildString {
            append(stageText)
            if (trip.detail.isNotBlank()) {
                append(" · ")
                append(trip.detail)
            }
        }

        val openPi = PendingIntent.getActivity(
            context, 21,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val dismissPi = PendingIntent.getBroadcast(
            context, 22,
            Intent(context, CapsuleActionReceiver::class.java).apply {
                action = CapsuleActionReceiver.ACTION_DISMISS_TRIP
                putExtra(CapsuleActionReceiver.EXTRA_TRIP_ID, trip.id)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val targetPkg = if (trip.type == TripType.FLIGHT) PKG_UMETRIP else PKG_12306
        val openAppLabel = if (trip.type == TripType.FLIGHT) "打开航旅纵横" else "打开 12306"
        val launchIntent = context.packageManager.getLaunchIntentForPackage(targetPkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val openAppPi = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                if (trip.type == TripType.FLIGHT) 24 else 23,
                it,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
        }

        val smallIconRes = if (trip.type == TripType.FLIGHT) R.drawable.ic_notif_flight else R.drawable.ic_notif_train
        val targetWhen = if (!inProgress) trip.startMillis else trip.endMillis

        val builder = Notification.Builder(context, CHANNEL_TRIP)
            .setSmallIcon(smallIconRes)
            .setContentTitle(title)
            .setContentText(content)
            .setContentIntent(openPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setCategory(Notification.CATEGORY_PROGRESS)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setSortKey("02_trip")
            .setWhen(targetWhen)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setShowWhen(true)

        if (openAppPi != null) {
            builder.addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, smallIconRes),
                    openAppLabel,
                    openAppPi
                ).build()
            )
        }
        builder.addAction(
            Notification.Action.Builder(
                Icon.createWithResource(context, smallIconRes),
                "结束行程",
                dismissPi
            ).build()
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            val completedLen = progress.coerceIn(1, 99)
            val remainingLen = 100 - completedLen
            val accentColor = when {
                !inProgress -> Color.parseColor("#E37400") // 未发车前：琥珀色倒计时进度
                trip.type == TripType.FLIGHT -> Color.parseColor("#1A73E8")
                else -> Color.parseColor("#0B8043")
            }
            val trackColor = Color.parseColor("#44888888")

            val progressStyle = Notification.ProgressStyle()
                .setStyledByProgress(false)
                .setProgress(progress)
                .setProgressTrackerIcon(Icon.createWithResource(context, smallIconRes))
                .setProgressSegments(
                    listOf(
                        Notification.ProgressStyle.Segment(completedLen).setColor(accentColor),
                        Notification.ProgressStyle.Segment(remainingLen).setColor(trackColor)
                    )
                )
            builder.setStyle(progressStyle)
            builder.setRequestPromotedOngoing(promoted)
            if (promoted) builder.setShortCriticalText(trip.code.take(6))
        }

        context.getSystemService(NotificationManager::class.java).notify(ID_TRIP, builder.build())
    }

    @SuppressLint("NewApi")
    private fun showParcels(context: Context, parcels: List<ParcelItem>, promoted: Boolean, force: Boolean) {
        val hash = (parcels.joinToString("|") { "${it.code}@${it.station}" } + "|$promoted").hashCode()
        if (!force && hash == lastParcelHash) return
        lastParcelHash = hash

        val top = parcels.first()
        val title = if (parcels.size == 1) "取件码 ${top.code}" else "${parcels.size} 件快递待取"
        val summaryLine = parcels.take(5).joinToString("\n") { "${it.station} · ${it.code}" }

        val openPi = PendingIntent.getActivity(
            context, 31,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val clearPi = PendingIntent.getBroadcast(
            context, 32,
            Intent(context, CapsuleActionReceiver::class.java).apply {
                action = CapsuleActionReceiver.ACTION_CLEAR_PARCELS
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = Notification.Builder(context, CHANNEL_PARCEL)
            .setSmallIcon(R.drawable.ic_notif_parcel)
            .setContentTitle(title)
            .setContentText("${top.station} · ${top.code}")
            .setStyle(Notification.BigTextStyle().bigText(summaryLine))
            .setContentIntent(openPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(false)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setSortKey("03_parcel")
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_notif_parcel),
                    "全部已取",
                    clearPi
                ).build()
            )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.setRequestPromotedOngoing(promoted)
            if (promoted) {
                val chip = if (parcels.size == 1 && top.code.length <= 6) top.code else "${parcels.size}件待取"
                builder.setShortCriticalText(chip)
            }
        }

        context.getSystemService(NotificationManager::class.java).notify(ID_PARCEL, builder.build())
    }

    @SuppressLint("NewApi")
    private fun showOtp(context: Context, otp: OtpItem, promoted: Boolean, force: Boolean) {
        val hash = "${otp.code}|${otp.sender}|${otp.receivedAt}|$promoted".hashCode()
        if (!force && hash == lastOtpHash) return
        lastOtpHash = hash

        val copyPi = PendingIntent.getBroadcast(
            context, 41,
            Intent(context, CapsuleActionReceiver::class.java).apply {
                action = CapsuleActionReceiver.ACTION_COPY_OTP
                putExtra(CapsuleActionReceiver.EXTRA_OTP_CODE, otp.code)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val dismissPi = PendingIntent.getBroadcast(
            context, 42,
            Intent(context, CapsuleActionReceiver::class.java).apply {
                action = CapsuleActionReceiver.ACTION_CLEAR_OTP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val builder = Notification.Builder(context, CHANNEL_OTP)
            .setSmallIcon(R.drawable.ic_notif_otp)
            .setContentTitle("${otp.sender} 验证码 ${otp.code}")
            .setContentText(otp.rawSnippet)
            .setContentIntent(copyPi)
            .setOngoing(true)
            .setOnlyAlertOnce(false)
            .setWhen(otp.expiresAt)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setSortKey("01_otp")
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_notif_otp),
                    "复制 ${otp.code}",
                    copyPi
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(context, R.drawable.ic_notif_otp),
                    "关闭",
                    dismissPi
                ).build()
            )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            builder.setRequestPromotedOngoing(promoted)
            if (promoted) builder.setShortCriticalText(otp.code.take(6))
        }

        context.getSystemService(NotificationManager::class.java).notify(ID_OTP, builder.build())
    }

    fun cancelTrip(context: Context) {
        lastTripHash = 0
        context.getSystemService(NotificationManager::class.java).cancel(ID_TRIP)
    }

    fun cancelParcels(context: Context) {
        lastParcelHash = 0
        context.getSystemService(NotificationManager::class.java).cancel(ID_PARCEL)
    }

    fun cancelOtp(context: Context) {
        lastOtpHash = 0
        context.getSystemService(NotificationManager::class.java).cancel(ID_OTP)
    }
}
