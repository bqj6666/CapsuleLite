package io.github.bqj6666.capsulelite.root

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

data class RootResult(
    val ok: Boolean,
    val output: String
)

object RootHelper {

    suspend fun runSu(command: String): RootResult = withContext(Dispatchers.IO) {
        runCatching {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val exitCode = process.waitFor()
            RootResult(exitCode == 0, out.trim())
        }.getOrElse { e ->
            RootResult(false, e.message ?: "su failed")
        }
    }

    suspend fun checkRoot(): Boolean = runSu("id").let { it.ok && it.output.contains("uid=0") }

    suspend fun setNotificationListenerEnabled(context: Context, enabled: Boolean): RootResult {
        val pkg = context.packageName
        val component = "$pkg/$pkg.service.SmsNotifListenerService"
        val verb = if (enabled) "allow_listener" else "disallow_listener"
        return runSu("cmd notification $verb $component")
    }

    /**
     * 使用 Root 权限一键授予全部运行权限、Android 16 实况通知权限、敏感通知权限、通知监听与电池白名单。
     */
    suspend fun grantAllPrivileges(context: Context): RootResult {
        val pkg = context.packageName
        val listener = "$pkg/$pkg.service.SmsNotifListenerService"
        val cmds = listOf(
            "pm grant $pkg android.permission.POST_NOTIFICATIONS",
            "pm grant $pkg android.permission.READ_CALENDAR",
            "pm grant $pkg android.permission.RECEIVE_SMS",
            "pm grant $pkg android.permission.READ_SMS",
            "appops set $pkg POST_PROMOTED_NOTIFICATIONS allow",
            "appops set $pkg RECEIVE_SENSITIVE_NOTIFICATIONS allow",
            "appops set $pkg RUN_IN_BACKGROUND allow",
            "appops set $pkg RUN_ANY_IN_BACKGROUND allow",
            "appops set $pkg SCHEDULE_EXACT_ALARM allow",
            "dumpsys deviceidle whitelist +$pkg",
            "cmd notification allow_listener $listener"
        ).joinToString(" ; ")
        return runSu(cmds)
    }
}
