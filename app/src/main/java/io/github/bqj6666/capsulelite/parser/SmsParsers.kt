package io.github.bqj6666.capsulelite.parser

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import io.github.bqj6666.capsulelite.data.CapsuleStore
import io.github.bqj6666.capsulelite.data.OtpItem
import io.github.bqj6666.capsulelite.data.ParcelItem
import java.util.UUID

object SmsParsers {

    private val brandRegex = Regex("""(?:【([^】]{2,16})】|\[([^\]]{2,16})\])""")

    // 验证码默认关键词与排除词
    val defaultOtpKeywords = listOf(
        "验证码", "校验码", "动态码", "动态密码", "确认码", "安全码", "登录码",
        "短信码", "认证码", "随机码", "交易码", "授权码", "短信密码", "口令",
        "verification code", "security code", "auth code", "login code",
        "one-time", "OTP", "passcode", "2FA", "pin code"
    )
    val defaultOtpExclusions = listOf(
        "取件码", "取货码", "提货码", "快递", "驿站", "丰巢", "菜鸟", "货架", "包裹已到", "快件已到"
    )

    // 优先上下文提取：关键词紧跟验证码（如 "验证码为：567890" / "code is 849201"）
    private val otpAfterKeywordRegex = Regex(
        """(?:验证码|校验码|动态码|动态密码|确认码|安全码|登录码|短信码|认证码|随机码|交易码|授权码|短信密码|口令|verification\s*code|security\s*code|auth\s*code|login\s*code|passcode|otp|pin\s*code|code)\s*(?:为|是|:|：|is|：|\s){0,3}[【\["'“]?([A-Za-z0-9]{4,8})[】\]"'”]?""",
        RegexOption.IGNORE_CASE
    )
    // 其次反向提取：验证码在前（如 "567890是您的验证码" / "849201 is your verification code"）
    private val otpBeforeKeywordRegex = Regex(
        """(?<![A-Za-z0-9])([A-Za-z0-9]{4,8})\s*(?:是|为)?(?:您的|你的)?(?:登录|注册|短信|动态|安全)?(?:验证码|校验码|动态码|安全码|is\s+your\s+(?:verification|security|login|one-time)?\s*code)""",
        RegexOption.IGNORE_CASE
    )
    // 兜底提取：避开尾号/卡号/金额/客服热线/签名括号内的数字，优先 6 位或 4 位纯数字
    private val otpFallbackRegex = Regex(
        """(?<!尾号)(?<!卡号)(?<!订单号)(?<!客服)(?<!热线)(?<!致电)(?<!拨打)(?<!满)(?<!减)(?<!￥)(?<!¥)(?<!\d)(\d{4,8})(?!\d)(?![年月日元块万千百])"""
    )

    // 快递取件码默认关键词与排除词
    val defaultParcelKeywords = listOf(
        "取件码", "取货码", "提货码", "凭取件码", "包裹已到", "快件已到",
        "菜鸟驿站", "丰巢", "妈妈驿站", "兔喜", "驿站", "快递柜", "代收点", "货架", "近邻宝", "速递易", "熊猫快收"
    )
    val defaultParcelExclusions = listOf("寄件码", "上门取件", "来收件", "已签收", "已放家门口", "尾号")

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
        val custom = CapsuleStore.prefs.value.customRules
        val exclusions = defaultOtpExclusions + custom.otpExclusions
        val keywords = defaultOtpKeywords + custom.otpKeywords

        if (exclusions.any { it.isNotBlank() && body.contains(it, ignoreCase = true) }) return null
        if (keywords.none { it.isNotBlank() && body.contains(it, ignoreCase = true) }) return null

        val code = extractOtpCode(body) ?: return null
        val brand = extractBrand(body) ?: sender.ifBlank { "短信验证码" }
        val now = System.currentTimeMillis()
        return OtpItem(
            code = code,
            sender = brand,
            rawSnippet = body.replace('\n', ' ').take(80),
            receivedAt = now,
            expiresAt = now + timeoutMinutes * 60_000L
        )
    }

    private fun extractOtpCode(body: String): String? {
        fun isValidCode(c: String): Boolean = c.count { it.isDigit() } >= 3

        otpAfterKeywordRegex.find(body)?.groupValues?.get(1)?.takeIf(::isValidCode)?.let { return it }
        otpBeforeKeywordRegex.find(body)?.groupValues?.get(1)?.takeIf(::isValidCode)?.let { return it }

        // 兜底时先剔除【签名】/[签名]，避免误提取【12306】或【95588】
        val stripped = brandRegex.replace(body, " ")
        val candidates = otpFallbackRegex.findAll(stripped).map { it.groupValues[1] }.toList()
        if (candidates.isEmpty()) return null
        return candidates.firstOrNull { it.length == 6 }
            ?: candidates.firstOrNull { it.length == 4 }
            ?: candidates.first()
    }

    private fun extractBrand(body: String): String? {
        val m = brandRegex.find(body) ?: return null
        return m.groupValues[1].ifBlank { m.groupValues[2] }.trim().ifBlank { null }
    }

    fun parseParcel(body: String, sender: String, receivedAt: Long = System.currentTimeMillis()): ParcelItem? {
        val custom = CapsuleStore.prefs.value.customRules
        val exclusions = defaultParcelExclusions + custom.parcelExclusions
        val keywords = defaultParcelKeywords + custom.parcelKeywords

        if (exclusions.any { it.isNotBlank() && body.contains(it, ignoreCase = true) }) return null
        if (keywords.none { it.isNotBlank() && body.contains(it, ignoreCase = true) }) return null
        val code = parcelCodeRegexes.firstNotNullOfOrNull { it.find(body)?.groupValues?.get(1) } ?: return null
        // 避免误把 11 位手机号当取件码
        if (code.length >= 11 && code.all { it.isDigit() }) return null
        val station = stationRegexes.firstNotNullOfOrNull { it.find(body)?.groupValues?.get(1)?.trim() }
            ?: extractBrand(body)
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
