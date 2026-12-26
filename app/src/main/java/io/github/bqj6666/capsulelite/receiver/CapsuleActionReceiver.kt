package io.github.bqj6666.capsulelite.receiver

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import io.github.bqj6666.capsulelite.data.CapsuleStore
import io.github.bqj6666.capsulelite.notify.CapsuleNotificationEngine

class CapsuleActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        CapsuleStore.init(context)
        when (intent.action) {
            ACTION_DISMISS_TRIP -> {
                val id = intent.getStringExtra(EXTRA_TRIP_ID).orEmpty()
                if (id.isNotBlank()) CapsuleStore.dismissTrip(id)
                CapsuleNotificationEngine.refreshAll(context, force = true)
            }
            ACTION_CLEAR_PARCELS -> {
                CapsuleStore.clearParcels()
                CapsuleNotificationEngine.cancelParcels(context)
                Toast.makeText(context, "已标记全部快递已取", Toast.LENGTH_SHORT).show()
            }
            ACTION_COPY_OTP -> {
                val code = intent.getStringExtra(EXTRA_OTP_CODE).orEmpty()
                if (code.isNotBlank()) {
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    val clip = ClipData.newPlainText("OTP", code).apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            description.extras = PersistableBundle().apply {
                                putBoolean("android.content.extra.IS_SENSITIVE", true)
                            }
                        }
                    }
                    cm.setPrimaryClip(clip)
                    Toast.makeText(context, "已复制验证码 $code", Toast.LENGTH_SHORT).show()
                }
                CapsuleStore.setOtp(null)
                CapsuleNotificationEngine.cancelOtp(context)
            }
            ACTION_CLEAR_OTP -> {
                CapsuleStore.setOtp(null)
                CapsuleNotificationEngine.cancelOtp(context)
            }
        }
    }

    companion object {
        const val ACTION_DISMISS_TRIP = "io.github.bqj6666.capsulelite.action.DISMISS_TRIP"
        const val ACTION_CLEAR_PARCELS = "io.github.bqj6666.capsulelite.action.CLEAR_PARCELS"
        const val ACTION_COPY_OTP = "io.github.bqj6666.capsulelite.action.COPY_OTP"
        const val ACTION_CLEAR_OTP = "io.github.bqj6666.capsulelite.action.CLEAR_OTP"
        const val EXTRA_TRIP_ID = "trip_id"
        const val EXTRA_OTP_CODE = "otp_code"
    }
}
