package io.github.bqj6666.capsulelite.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import io.github.bqj6666.capsulelite.data.CapsuleStore
import io.github.bqj6666.capsulelite.notify.CapsuleNotificationEngine
import io.github.bqj6666.capsulelite.parser.SmsParsers
import io.github.bqj6666.capsulelite.service.CapsuleKeepAliveService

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
                CapsuleStore.recordRecognizedSms(parcel.code, sender)
                changed = true
            }
        }

        if (prefs.otpEnabled) {
            val otp = SmsParsers.parseOtp(body, sender, prefs.otpTimeoutMinutes)
            if (otp != null) {
                CapsuleStore.setOtp(otp)
                CapsuleStore.recordRecognizedSms(otp.code, sender)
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
