package io.github.bqj6666.capsulelite.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import io.github.bqj6666.capsulelite.data.CapsuleStore
import io.github.bqj6666.capsulelite.data.OtpItem
import io.github.bqj6666.capsulelite.data.ParcelItem
import io.github.bqj6666.capsulelite.data.TripItem
import io.github.bqj6666.capsulelite.data.TripType
import io.github.bqj6666.capsulelite.notify.CapsuleNotificationEngine
import io.github.bqj6666.capsulelite.parser.CalendarTripScanner
import io.github.bqj6666.capsulelite.parser.SmsParsers
import io.github.bqj6666.capsulelite.service.CapsuleKeepAliveService
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

/**
 * Shell / DroidBridge 控制接口：
 * 示例：
 *   am broadcast -a io.github.bqj6666.capsulelite.CONTROL -n io.github.bqj6666.capsulelite/.receiver.ShellControlReceiver --es cmd sync_calendar
 *   am broadcast -a io.github.bqj6666.capsulelite.CONTROL -n io.github.bqj6666.capsulelite/.receiver.ShellControlReceiver \
 *     --es cmd push_trip --es type train --es code G1234 --es route "北京南 → 上海虹桥" --es detail "05车08A" --es start "2026-12-26 20:30" --es end "2026-12-26 23:00"
 */
class ShellControlReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CONTROL) return
        CapsuleStore.init(context)
        val cmd = intent.getStringExtra("cmd")?.trim()?.lowercase(Locale.ROOT).orEmpty()
        Log.i(TAG, "Received shell command: $cmd")

        when (cmd) {
            "sync_calendar" -> {
                val trips = CalendarTripScanner.scan(context)
                CapsuleStore.replaceCalendarTrips(trips)
                CapsuleNotificationEngine.refreshAll(context, force = true)
                writeStatus(context, "synced ${trips.size} calendar trips")
            }
            "scan_sms" -> {
                val parcels = SmsParsers.scanRecentParcels(context)
                var added = 0
                parcels.forEach { if (CapsuleStore.addParcel(it)) added++ }
                CapsuleNotificationEngine.refreshAll(context, force = true)
                writeStatus(context, "scanned sms, added $added parcels")
            }
            "push_trip" -> {
                val typeStr = intent.getStringExtra("type")?.lowercase(Locale.ROOT) ?: "train"
                val type = if (typeStr == "flight") TripType.FLIGHT else TripType.TRAIN
                val code = intent.getStringExtra("code")?.ifBlank { null } ?: if (type == TripType.FLIGHT) "CA1234" else "G1234"
                val route = intent.getStringExtra("route")?.ifBlank { null } ?: "出发地 → 目的地"
                val detail = intent.getStringExtra("detail").orEmpty()
                val now = System.currentTimeMillis()
                val startMs = parseTime(intent.getStringExtra("start")) ?: (now + 15 * 60_000L)
                val endMs = parseTime(intent.getStringExtra("end")) ?: (startMs + 2 * 3600_000L)

                val item = TripItem(
                    id = "cli_${code}_$startMs",
                    type = type,
                    code = code.uppercase(Locale.ROOT),
                    title = "$code $route",
                    route = route,
                    detail = detail,
                    startMillis = startMs,
                    endMillis = endMs,
                    fromCalendar = false
                )
                CapsuleStore.addManualTrip(item)
                CapsuleNotificationEngine.refreshAll(context, force = true)
                CapsuleKeepAliveService.start(context)
                writeStatus(context, "pushed trip $code")
            }
            "clear_trip" -> {
                CapsuleStore.clearAllManualTrips()
                CapsuleStore.activeTrip()?.let { CapsuleStore.dismissTrip(it.id) }
                CapsuleNotificationEngine.refreshAll(context, force = true)
                writeStatus(context, "cleared active trip")
            }
            "push_parcel" -> {
                val code = intent.getStringExtra("code")?.trim().orEmpty()
                val station = intent.getStringExtra("station")?.trim().orEmpty().ifBlank { "快递驿站" }
                if (code.isNotBlank()) {
                    CapsuleStore.addParcel(
                        ParcelItem(
                            id = UUID.randomUUID().toString(),
                            code = code,
                            station = station,
                            rawSnippet = "CLI 推送取件码 $code ($station)",
                            receivedAt = System.currentTimeMillis()
                        )
                    )
                    CapsuleNotificationEngine.refreshAll(context, force = true)
                    writeStatus(context, "pushed parcel $code")
                }
            }
            "clear_parcels" -> {
                CapsuleStore.clearParcels()
                CapsuleNotificationEngine.cancelParcels(context)
                writeStatus(context, "cleared parcels")
            }
            "push_otp" -> {
                val code = intent.getStringExtra("code")?.trim().orEmpty().ifBlank { "482913" }
                val sender = intent.getStringExtra("sender")?.trim().orEmpty().ifBlank { "Shell测试" }
                val now = System.currentTimeMillis()
                val mins = CapsuleStore.prefs.value.otpTimeoutMinutes
                CapsuleStore.setOtp(
                    OtpItem(
                        code = code,
                        sender = sender,
                        rawSnippet = "[$sender] 验证码 $code",
                        receivedAt = now,
                        expiresAt = now + mins * 60_000L
                    )
                )
                CapsuleNotificationEngine.refreshAll(context, force = true)
                writeStatus(context, "pushed otp $code")
            }
            "clear_otp" -> {
                CapsuleStore.setOtp(null)
                CapsuleNotificationEngine.cancelOtp(context)
                writeStatus(context, "cleared otp")
            }
            "status" -> {
                writeStatus(context, "ok")
            }
            else -> {
                writeStatus(context, "unknown cmd: $cmd")
            }
        }
    }

    private fun parseTime(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        raw.toLongOrNull()?.let { return it }
        val formats = listOf("yyyy-MM-dd HH:mm", "yyyy-MM-dd'T'HH:mm", "yyyy/MM/dd HH:mm")
        for (pattern in formats) {
            runCatching {
                SimpleDateFormat(pattern, Locale.getDefault()).parse(raw.trim())?.time
            }.getOrNull()?.let { return it }
        }
        return null
    }

    private fun writeStatus(context: Context, note: String) {
        val json = CapsuleStore.exportStatusJson()
        Log.i(TAG, "[$note]\n$json")
        runCatching {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            File(dir, "status.json").writeText(json)
        }
    }

    companion object {
        const val TAG = "CapsuleLiteCLI"
        const val ACTION_CONTROL = "io.github.bqj6666.capsulelite.CONTROL"
    }
}
