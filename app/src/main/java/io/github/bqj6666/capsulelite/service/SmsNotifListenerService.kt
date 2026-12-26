package io.github.bqj6666.capsulelite.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import io.github.bqj6666.capsulelite.data.CapsuleStore
import io.github.bqj6666.capsulelite.parser.SmsParsers

/**
 * 监听系统短信应用通知，在 CapsuleLite 已识别到取件码/验证码时自动撤回原短信通知，
 * 避免状态栏和手表上出现重复通知（不删除短信本身）。
 * 可通过系统「通知使用权」手动开启，也可通过 Root 一键启用。
 */
class SmsNotifListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotif = sbn ?: return
        if (statusBarNotif.packageName == packageName) return

        CapsuleStore.init(applicationContext)
        val prefs = CapsuleStore.prefs.value
        if (!prefs.suppressSmsNotif) return
        if (!isSmsAppPackage(statusBarNotif.packageName)) return

        val extras = statusBarNotif.notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val combined = listOf(title, text, bigText).filter { it.isNotBlank() }.joinToString(" ")
        if (combined.isBlank()) return

        val matchedParcel = prefs.parcelEnabled && SmsParsers.parseParcel(combined, title) != null
        val matchedOtp = prefs.otpEnabled && SmsParsers.parseOtp(combined, title, prefs.otpTimeoutMinutes) != null
        val matchedRecent = CapsuleStore.isRecentlyRecognizedSms(combined)

        if (matchedParcel || matchedOtp || matchedRecent) {
            cancelNotification(statusBarNotif.key)
            val reason = when {
                matchedParcel -> "取件码短信"
                matchedOtp -> "验证码短信"
                else -> "已识别短信"
            }
            CapsuleStore.recordNotifHistory(
                category = "SUPPRESSED",
                title = "已拦截原短信通知",
                content = "$reason · 来源：${title.ifBlank { statusBarNotif.packageName }}"
            )
        }
    }

    private fun isSmsAppPackage(pkg: String): Boolean {
        val defaultSms = runCatching { Telephony.Sms.getDefaultSmsPackage(this) }.getOrNull()
        if (!defaultSms.isNullOrBlank() && pkg == defaultSms) return true
        return pkg in KNOWN_SMS_PACKAGES
    }

    companion object {
        private val KNOWN_SMS_PACKAGES = setOf(
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.oneplus.mms",
            "com.oplus.mms",
            "com.samsung.android.messaging",
            "com.android.messaging"
        )

        fun isListenerEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(
                context.contentResolver,
                "enabled_notification_listeners"
            ) ?: return false
            val target = ComponentName(context, SmsNotifListenerService::class.java).flattenToString()
            return flat.split(":").any { it.equals(target, ignoreCase = true) }
        }
    }
}
