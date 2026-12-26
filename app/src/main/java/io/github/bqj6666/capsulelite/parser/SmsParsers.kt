package io.github.bqj6666.capsulelite.parser

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import io.github.bqj6666.capsulelite.data.OtpItem
import io.github.bqj6666.capsulelite.data.ParcelItem
import java.util.UUID

object SmsParsers {

    private val brandRegex = Regex("""【([^】]{2,14})】""")

    // 验证码识别
    private val otpKeywords = listOf("验证码", "校验码", "动态码", "确认码", "安全码", "verification code", "OTP", "passcode")
    private val otpExclusion = listOf("取件码", "取货码", "提货码", "快递", "驿站", "丰巢", "菜鸟", "货架", "包裹已到")
    private val otpCodeRegex = Regex("""(?<!\d)(\d{4,8})(?!\d)""")

    // 快递取件码识别（覆盖 菜鸟/兔喜/丰巢/申通/中通/圆通/韵达/驿站 等常见格式）
    private val parcelKeywords = listOf(
        "取件码", "取货码", "提货码", "凭取件码", "包裹已到", "快件已到",
        "菜鸟驿站", "丰巢", "妈妈驿站", "兔喜", "驿站", "快递柜", "代收点", "货架"
    )
    private val parcelExclusions = listOf("寄件码", "上门取件", "来收件", "已签收", "已放家门口", "尾号")
    private val parcelCodeRegexes = listOf(
        Regex("""(?:取件码|取货码|提货码|取件凭|凭码|请凭|凭)[:：为是\s]*([A-Za-z0-9]{1,4}(?:-[A-Za-z0-9]{1,5}){1,3})"""),
        Regex("""(?:取件码|取货码|提货码|取件凭|凭码|请凭|凭)[:：为是\s]*([A-Za-z]?\d{4,8})"""),
        Regex("""(?<![A-Za-z0-9-])(\d{1,3}-\d{1,3}-\d{2,5})(?![A-Za-z0-9-])""")
    )
    private val stationRegexes = listOf(
        Regex("""(?:已到达|已存至|已放入|请到)\s*([\u4e00-\u9fa5A-Za-z0-9()（）]{2,24}(?:驿站|快递柜|丰巢|代收点|快递房|服务站|便利店|门卫|超市))"""),
        Regex("""(?:包裹已到|快件已到|已到达|已存至|已放入)\s*([\u4e00-\u9fa5A-Za-z0-9()（）]{2,24})(?=[，,。\s]|请凭|凭|取件)""")
    )

    fun parseOtp(body: String, sender: String, timeoutMinutes: Int): OtpItem? {
        if (otpExclusion.any { body.contains(it) }) return null
        if (otpKeywords.none { body.contains(it, ignoreCase = true) }) return null
        val code = otpCodeRegex.find(body)?.groupValues?.get(1) ?: return null
        val brand = brandRegex.find(body)?.groupValues?.get(1)?.trim() ?: sender.ifBlank { "短信验证码" }
        val now = System.currentTimeMillis()
        return OtpItem(
            code = code,
            sender = brand,
            rawSnippet = body.replace('\n', ' ').take(80),
            receivedAt = now,
            expiresAt = now + timeoutMinutes * 60_000L
        )
    }

    fun parseParcel(body: String, sender: String, receivedAt: Long = System.currentTimeMillis()): ParcelItem? {
        if (parcelExclusions.any { body.contains(it) }) return null
        if (parcelKeywords.none { body.contains(it) }) return null
        val code = parcelCodeRegexes.firstNotNullOfOrNull { it.find(body)?.groupValues?.get(1) } ?: return null
        // 避免误把 11 位手机号当取件码
        if (code.length >= 11 && code.all { it.isDigit() }) return null
        val station = stationRegexes.firstNotNullOfOrNull { it.find(body)?.groupValues?.get(1)?.trim() }
            ?: brandRegex.find(body)?.groupValues?.get(1)?.trim()
            ?: sender.ifBlank { "快递驿站" }
        return ParcelItem(
            id = UUID.randomUUID().toString(),
            code = code.trim(),
            station = station,
            rawSnippet = body.replace('\n', ' ').take(90),
            receivedAt = receivedAt
        )
    }

    fun hasSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /**
     * 扫描最近 48 小时收件箱里的快递取件码短信。
     */
    fun scanRecentParcels(context: Context, hours: Int = 48): List<ParcelItem> {
        if (!hasSmsPermission(context)) return emptyList()
        val since = System.currentTimeMillis() - hours * 3600_000L
        val found = mutableListOf<ParcelItem>()
        runCatching {
            context.contentResolver.query(
                Uri.parse("content://sms/inbox"),
                arrayOf("address", "date", "body"),
                "date >= ?",
                arrayOf(since.toString()),
                "date DESC"
            )?.use { c ->
                var scanned = 0
                while (c.moveToNext() && scanned < 200) {
                    scanned++
                    val addr = c.getString(0).orEmpty()
                    val date = c.getLong(1)
                    val body = c.getString(2).orEmpty()
                    val p = parseParcel(body, addr, date)
                    if (p != null) found.add(p)
                }
            }
        }
        return found.distinctBy { it.code }
    }
}
