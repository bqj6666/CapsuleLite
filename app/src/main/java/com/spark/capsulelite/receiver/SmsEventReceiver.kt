package com.spark.capsulelite.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.spark.capsulelite.data.CapsuleStore
import com.spark.capsulelite.notify.CapsuleNotificationEngine
import com.spark.capsulelite.parser.SmsParsers
import com.spark.capsulelite.service.CapsuleKeepAliveService

class SmsEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        CapsuleStore.init(context)
        val prefs = CapsuleStore.prefs.value
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (msgs.isEmpty()) return

        val sender = msgs[0].displayOriginatingAddress.orEmpty()
        val body = msgs.joinToString("") { it.displayMessageBody.orEmpty() }
        var changed = false

        if (prefs.parcelEnabled) {
            val parcel = SmsParsers.parseParcel(body, sender)
            if (parcel != null) {
                CapsuleStore.addParcel(parcel)
                changed = true
            }
        }

        if (prefs.otpEnabled) {
            val otp = SmsParsers.parseOtp(body, sender, prefs.otpTimeoutMinutes)
            if (otp != null) {
                CapsuleStore.setOtp(otp)
                changed = true
            }
        }

        if (changed) {
            CapsuleNotificationEngine.refreshAll(context, force = true)
            if (prefs.keepAliveEnabled) {
                CapsuleKeepAliveService.start(context)
            }
        }
    }
}
