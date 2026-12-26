package io.github.bqj6666.capsulelite.parser

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import io.github.bqj6666.capsulelite.data.TripItem
import io.github.bqj6666.capsulelite.data.TripType

object CalendarTripScanner {

    private val trainCodeRegex = Regex("""\b([GDCZTKSY]\d{1,4})\b""", RegexOption.IGNORE_CASE)
    private val flightCodeRegex = Regex(
        """\b((?:CA|MU|CZ|HU|3U|MF|ZH|SC|HO|FM|9C|GS|PN|EU|KN|TV|AQ|GJ|JD|UQ|JR|QW|BK|DR|DZ|FU|GT|GX|GY|KY|LT|NS|OQ|RY|Y8|CX|HX|UO|BR|CI|JX|SQ|NH|JL|KE|OZ|TG|UA|AA|DL|LH|AF|BA)\d{3,4})\b""",
        RegexOption.IGNORE_CASE
    )
    private val trainKeywords = listOf("12306", "火车", "高铁", "动车", "铁路", "检票口", "车厢", "次列车")
    private val flightKeywords = listOf("航班", "机票", "登机口", "航站楼", "值机", "起飞", "航空", "机场")
    private val routeArrowRegex = Regex("""([\u4e00-\u9fa5A-Za-z0-9]{2,12})\s*(?:→|->|至|到|—|-)\s*([\u4e00-\u9fa5A-Za-z0-9]{2,12})""")
    private val seatOrGateRegex = Regex("""(\d{1,2}车\d{1,3}[A-Fa-f]?号?(?:上|中|下)?铺?|检票口\s*[A-Za-z0-9]+|登机口\s*[A-Za-z0-9]+|T[1-4]航站楼)""")

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /**
     * 扫描本地系统日历（含同步下来的 Google 日历）未来 72 小时及过去 6 小时内的火车/航班行程。
     */
    fun scan(context: Context): List<TripItem> {
        if (!hasPermission(context)) return emptyList()

        val now = System.currentTimeMillis()
        val windowStart = now - 6 * 3600_000L
        val windowEnd = now + 72 * 3600_000L

        val uriBuilder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(uriBuilder, windowStart)
        ContentUris.appendId(uriBuilder, windowEnd)

        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )

        val results = mutableListOf<TripItem>()
        runCatching {
            context.contentResolver.query(
                uriBuilder.build(),
                projection,
                null,
                null,
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { c ->
                while (c.moveToNext()) {
                    val allDay = c.getInt(6) == 1
                    if (allDay) continue
                    val eventId = c.getLong(0)
                    val title = c.getString(1)?.trim().orEmpty()
                    val desc = c.getString(2)?.trim().orEmpty()
                    val location = c.getString(3)?.trim().orEmpty()
                    val begin = c.getLong(4)
                    val rawEnd = c.getLong(5)
                    val end = if (rawEnd > begin) rawEnd else begin + 2 * 3600_000L

                    val combined = "$title\n$location\n$desc"
                    val parsed = classify(eventId, title, location, desc, combined, begin, end)
                    if (parsed != null) {
                        results.add(parsed)
                    }
                }
            }
        }
        return results.distinctBy { it.id }
    }

    private fun classify(
        eventId: Long,
        title: String,
        location: String,
        desc: String,
        combined: String,
        begin: Long,
        end: Long
    ): TripItem? {
        val flightCode = flightCodeRegex.find(combined)?.groupValues?.get(1)?.uppercase()
        val trainCode = trainCodeRegex.find(combined)?.groupValues?.get(1)?.uppercase()
        val hasFlightKw = flightKeywords.any { combined.contains(it, ignoreCase = true) }
        val hasTrainKw = trainKeywords.any { combined.contains(it, ignoreCase = true) }

        val type: TripType
        val code: String
        when {
            flightCode != null && (hasFlightKw || trainCode == null) -> {
                type = TripType.FLIGHT
                code = flightCode
            }
            trainCode != null && (hasTrainKw || combined.contains("站") || title.startsWith(trainCode, ignoreCase = true)) -> {
                type = TripType.TRAIN
                code = trainCode
            }
            hasFlightKw -> {
                type = TripType.FLIGHT
                code = "FLIGHT"
            }
            hasTrainKw -> {
                type = TripType.TRAIN
                code = "TRAIN"
            }
            else -> return null
        }

        val routeMatch = routeArrowRegex.find(title) ?: routeArrowRegex.find(combined)
        val route = if (routeMatch != null) {
            "${routeMatch.groupValues[1]} → ${routeMatch.groupValues[2]}"
        } else if (location.isNotBlank()) {
            location.take(28)
        } else {
            title.take(28)
        }

        val detailParts = seatOrGateRegex.findAll(combined)
            .map { it.value.trim() }
            .distinct()
            .take(3)
            .toList()
        val detail = when {
            detailParts.isNotEmpty() -> detailParts.joinToString(" · ")
            desc.isNotBlank() -> desc.lineSequence().firstOrNull { it.isNotBlank() }?.take(36).orEmpty()
            else -> ""
        }

        return TripItem(
            id = "cal_${eventId}_$begin",
            type = type,
            code = code,
            title = title.ifBlank { code },
            route = route,
            detail = detail,
            startMillis = begin,
            endMillis = end,
            fromCalendar = true
        )
    }
}
