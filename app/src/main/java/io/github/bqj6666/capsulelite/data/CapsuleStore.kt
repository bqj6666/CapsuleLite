package io.github.bqj6666.capsulelite.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class TripType { TRAIN, FLIGHT }

data class TripItem(
    val id: String,
    val type: TripType,
    val code: String,          // e.g. G1234, CA1234
    val title: String,         // full event title
    val route: String,         // e.g. 北京南 → 上海虹桥
    val detail: String,        // seat / gate / description summary
    val startMillis: Long,
    val endMillis: Long,
    val fromCalendar: Boolean = true,
    val dismissed: Boolean = false
)

data class ParcelItem(
    val id: String,
    val code: String,
    val station: String,
    val rawSnippet: String,
    val receivedAt: Long
)

data class OtpItem(
    val code: String,
    val sender: String,
    val rawSnippet: String,
    val receivedAt: Long,
    val expiresAt: Long
)

data class TripHistoryItem(
    val id: String,
    val type: TripType,
    val code: String,
    val route: String,
    val detail: String,
    val startMillis: Long,
    val endMillis: Long,
    val archivedAt: Long
)

data class NotifHistoryItem(
    val id: String,
    val category: String,      // "TRIP", "PARCEL", "OTP", "SUPPRESSED"
    val title: String,
    val content: String,
    val timestamp: Long
)

data class CustomRules(
    val trainKeywords: List<String> = emptyList(),
    val flightKeywords: List<String> = emptyList(),
    val otpKeywords: List<String> = emptyList(),
    val otpExclusions: List<String> = emptyList(),
    val parcelKeywords: List<String> = emptyList(),
    val parcelExclusions: List<String> = emptyList()
)

data class AppPrefs(
    val calendarEnabled: Boolean = true,
    val parcelEnabled: Boolean = true,
    val otpEnabled: Boolean = true,
    val leadMinutes: Int = 60,
    val otpTimeoutMinutes: Int = 5,
    val keepAliveEnabled: Boolean = true,
    val suppressSmsNotif: Boolean = false,
    val smartCapsuleArbitration: Boolean = true,
    val customRules: CustomRules = CustomRules()
)

object CapsuleStore {
    private const val PREF_NAME = "capsule_lite_store"
    private const val KEY_PREFS = "prefs_json"
    private const val KEY_PARCELS = "parcels_json"
    private const val KEY_MANUAL_TRIPS = "manual_trips_json"
    private const val KEY_DISMISSED_IDS = "dismissed_trip_ids"
    private const val KEY_TRIP_HISTORY = "trip_history_json"
    private const val KEY_NOTIF_HISTORY = "notif_history_json"

    private const val MAX_TRIP_HISTORY = 50
    private const val MAX_NOTIF_HISTORY = 100
    private const val RECENT_SMS_WINDOW_MS = 25_000L

    private val _prefs = MutableStateFlow(AppPrefs())
    val prefs: StateFlow<AppPrefs> = _prefs.asStateFlow()

    private val _trips = MutableStateFlow<List<TripItem>>(emptyList())
    val trips: StateFlow<List<TripItem>> = _trips.asStateFlow()

    private val _parcels = MutableStateFlow<List<ParcelItem>>(emptyList())
    val parcels: StateFlow<List<ParcelItem>> = _parcels.asStateFlow()

    private val _otp = MutableStateFlow<OtpItem?>(null)
    val otp: StateFlow<OtpItem?> = _otp.asStateFlow()

    private val _tripHistory = MutableStateFlow<List<TripHistoryItem>>(emptyList())
    val tripHistory: StateFlow<List<TripHistoryItem>> = _tripHistory.asStateFlow()

    private val _notifHistory = MutableStateFlow<List<NotifHistoryItem>>(emptyList())
    val notifHistory: StateFlow<List<NotifHistoryItem>> = _notifHistory.asStateFlow()

    private val _lastSyncAt = MutableStateFlow(0L)
    val lastSyncAt: StateFlow<Long> = _lastSyncAt.asStateFlow()

    // 内存缓存最近已识别短信的关键信息（仅用于短时间窗口内匹配并拦截原短信通知）
    private data class RecentSmsMatch(val code: String, val sender: String, val at: Long)
    private val recentSmsMatches = mutableListOf<RecentSmsMatch>()

    @Volatile
    private var initialized = false
    private lateinit var appContext: Context

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            loadAll()
            initialized = true
        }
    }


    private fun parseCustomRules(obj: JSONObject?): CustomRules {
        if (obj == null) return CustomRules()
        fun arr(key: String): List<String> {
            val a = obj.optJSONArray(key) ?: return emptyList()
            return buildList {
                for (i in 0 until a.length()) {
                    val v = a.optString(i).trim()
                    if (v.isNotEmpty()) add(v)
                }
            }
        }
        return CustomRules(
            trainKeywords = arr("trainKeywords"),
            flightKeywords = arr("flightKeywords"),
            otpKeywords = arr("otpKeywords"),
            otpExclusions = arr("otpExclusions"),
            parcelKeywords = arr("parcelKeywords"),
            parcelExclusions = arr("parcelExclusions")
        )
    }

    private fun serializeCustomRules(r: CustomRules): JSONObject {
        fun toArr(list: List<String>) = JSONArray().apply { list.forEach { put(it) } }
        return JSONObject().apply {
            put("trainKeywords", toArr(r.trainKeywords))
            put("flightKeywords", toArr(r.flightKeywords))
            put("otpKeywords", toArr(r.otpKeywords))
            put("otpExclusions", toArr(r.otpExclusions))
            put("parcelKeywords", toArr(r.parcelKeywords))
            put("parcelExclusions", toArr(r.parcelExclusions))
        }
    }

    private fun sp() = appContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private fun loadAll() {
        runCatching {
            val p = sp().getString(KEY_PREFS, null)
            if (p != null) {
                val o = JSONObject(p)
                _prefs.value = AppPrefs(
                    calendarEnabled = o.optBoolean("calendarEnabled", true),
                    parcelEnabled = o.optBoolean("parcelEnabled", true),
                    otpEnabled = o.optBoolean("otpEnabled", true),
                    leadMinutes = o.optInt("leadMinutes", 60).coerceIn(10, 360),
                    otpTimeoutMinutes = o.optInt("otpTimeoutMinutes", 5).coerceIn(1, 30),
                    keepAliveEnabled = o.optBoolean("keepAliveEnabled", true),
                    suppressSmsNotif = o.optBoolean("suppressSmsNotif", false),
                    smartCapsuleArbitration = o.optBoolean("smartCapsuleArbitration", true),
                    customRules = parseCustomRules(o.optJSONObject("customRules"))
                )
            }
        }
        runCatching {
            val arr = JSONArray(sp().getString(KEY_PARCELS, "[]"))
            _parcels.value = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        ParcelItem(
                            id = o.optString("id"),
                            code = o.optString("code"),
                            station = o.optString("station"),
                            rawSnippet = o.optString("rawSnippet"),
                            receivedAt = o.optLong("receivedAt")
                        )
                    )
                }
            }
        }
        runCatching { _trips.value = loadManualTrips() }
        runCatching { _tripHistory.value = loadTripHistory() }
        runCatching { _notifHistory.value = loadNotifHistory() }
    }

    private fun loadManualTrips(): List<TripItem> {
        val arr = JSONArray(sp().getString(KEY_MANUAL_TRIPS, "[]"))
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    TripItem(
                        id = o.optString("id"),
                        type = if (o.optString("type") == "FLIGHT") TripType.FLIGHT else TripType.TRAIN,
                        code = o.optString("code"),
                        title = o.optString("title"),
                        route = o.optString("route"),
                        detail = o.optString("detail"),
                        startMillis = o.optLong("startMillis"),
                        endMillis = o.optLong("endMillis"),
                        fromCalendar = false,
                        dismissed = o.optBoolean("dismissed", false)
                    )
                )
            }
        }
    }

    private fun saveManualTrips(manual: List<TripItem>) {
        val arr = JSONArray()
        manual.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type.name)
                    put("code", t.code)
                    put("title", t.title)
                    put("route", t.route)
                    put("detail", t.detail)
                    put("startMillis", t.startMillis)
                    put("endMillis", t.endMillis)
                    put("dismissed", t.dismissed)
                }
            )
        }
        sp().edit().putString(KEY_MANUAL_TRIPS, arr.toString()).apply()
    }

    private fun loadTripHistory(): List<TripHistoryItem> {
        val arr = JSONArray(sp().getString(KEY_TRIP_HISTORY, "[]"))
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    TripHistoryItem(
                        id = o.optString("id"),
                        type = if (o.optString("type") == "FLIGHT") TripType.FLIGHT else TripType.TRAIN,
                        code = o.optString("code"),
                        route = o.optString("route"),
                        detail = o.optString("detail"),
                        startMillis = o.optLong("startMillis"),
                        endMillis = o.optLong("endMillis"),
                        archivedAt = o.optLong("archivedAt")
                    )
                )
            }
        }
    }

    private fun persistTripHistory(list: List<TripHistoryItem>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("type", t.type.name)
                    put("code", t.code)
                    put("route", t.route)
                    put("detail", t.detail)
                    put("startMillis", t.startMillis)
                    put("endMillis", t.endMillis)
                    put("archivedAt", t.archivedAt)
                }
            )
        }
        sp().edit().putString(KEY_TRIP_HISTORY, arr.toString()).apply()
    }

    private fun loadNotifHistory(): List<NotifHistoryItem> {
        val arr = JSONArray(sp().getString(KEY_NOTIF_HISTORY, "[]"))
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                add(
                    NotifHistoryItem(
                        id = o.optString("id"),
                        category = o.optString("category"),
                        title = o.optString("title"),
                        content = o.optString("content"),
                        timestamp = o.optLong("timestamp")
                    )
                )
            }
        }
    }

    private fun persistNotifHistory(list: List<NotifHistoryItem>) {
        val arr = JSONArray()
        list.forEach { n ->
            arr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("category", n.category)
                    put("title", n.title)
                    put("content", n.content)
                    put("timestamp", n.timestamp)
                }
            )
        }
        sp().edit().putString(KEY_NOTIF_HISTORY, arr.toString()).apply()
    }

    fun recordTripHistory(trip: TripItem) {
        val current = _tripHistory.value
        val existingIdx = current.indexOfFirst { it.id == trip.id }
        val entry = TripHistoryItem(
            id = trip.id,
            type = trip.type,
            code = trip.code,
            route = trip.route,
            detail = trip.detail,
            startMillis = trip.startMillis,
            endMillis = trip.endMillis,
            archivedAt = System.currentTimeMillis()
        )
        val next = if (existingIdx >= 0) {
            listOf(entry) + current.filterNot { it.id == trip.id }
        } else {
            listOf(entry) + current
        }.take(MAX_TRIP_HISTORY)
        _tripHistory.value = next
        persistTripHistory(next)
    }

    fun recordNotifHistory(category: String, title: String, content: String) {
        val entry = NotifHistoryItem(
            id = UUID.randomUUID().toString(),
            category = category,
            title = title,
            content = content,
            timestamp = System.currentTimeMillis()
        )
        val next = (listOf(entry) + _notifHistory.value).take(MAX_NOTIF_HISTORY)
        _notifHistory.value = next
        persistNotifHistory(next)
    }

    fun removeTripHistory(id: String) {
        val next = _tripHistory.value.filterNot { it.id == id }
        _tripHistory.value = next
        persistTripHistory(next)
    }

    fun removeNotifHistory(id: String) {
        val next = _notifHistory.value.filterNot { it.id == id }
        _notifHistory.value = next
        persistNotifHistory(next)
    }

    fun clearTripHistory() {
        _tripHistory.value = emptyList()
        persistTripHistory(emptyList())
    }

    fun clearNotifHistory() {
        _notifHistory.value = emptyList()
        persistNotifHistory(emptyList())
    }

    fun clearNotifHistoryFiltered(suppressedOnly: Boolean) {
        val next = _notifHistory.value.filter {
            if (suppressedOnly) it.category != "SUPPRESSED" else it.category == "SUPPRESSED"
        }
        _notifHistory.value = next
        persistNotifHistory(next)
    }

    fun recordRecognizedSms(code: String, sender: String) {
        val now = System.currentTimeMillis()
        synchronized(recentSmsMatches) {
            recentSmsMatches.removeAll { now - it.at > RECENT_SMS_WINDOW_MS }
            recentSmsMatches.add(RecentSmsMatch(code = code, sender = sender, at = now))
        }
    }

    fun isRecentlyRecognizedSms(text: String): Boolean {
        val now = System.currentTimeMillis()
        synchronized(recentSmsMatches) {
            recentSmsMatches.removeAll { now - it.at > RECENT_SMS_WINDOW_MS }
            return recentSmsMatches.any { m ->
                (m.code.isNotBlank() && text.contains(m.code, ignoreCase = true)) ||
                    (m.sender.length >= 4 && text.contains(m.sender, ignoreCase = true))
            }
        }
    }

    fun updatePrefs(transform: (AppPrefs) -> AppPrefs) {
        val next = transform(_prefs.value)
        _prefs.value = next
        val o = JSONObject().apply {
            put("calendarEnabled", next.calendarEnabled)
            put("parcelEnabled", next.parcelEnabled)
            put("otpEnabled", next.otpEnabled)
            put("leadMinutes", next.leadMinutes)
            put("otpTimeoutMinutes", next.otpTimeoutMinutes)
            put("keepAliveEnabled", next.keepAliveEnabled)
            put("suppressSmsNotif", next.suppressSmsNotif)
            put("smartCapsuleArbitration", next.smartCapsuleArbitration)
            put("customRules", serializeCustomRules(next.customRules))
        }
        sp().edit().putString(KEY_PREFS, o.toString()).apply()
    }

    fun getDismissedTripIds(): Set<String> =
        sp().getStringSet(KEY_DISMISSED_IDS, emptySet()) ?: emptySet()

    fun dismissTrip(tripId: String) {
        _trips.value.firstOrNull { it.id == tripId }?.let { recordTripHistory(it) }
        val set = getDismissedTripIds().toMutableSet()
        set.add(tripId)
        sp().edit().putStringSet(KEY_DISMISSED_IDS, set).apply()

        val manual = loadManualTrips().filterNot { it.id == tripId }
        saveManualTrips(manual)
        _trips.value = _trips.value.map {
            if (it.id == tripId) it.copy(dismissed = true) else it
        }.filter { it.fromCalendar || it.id != tripId }
    }

    fun restoreTrip(tripId: String) {
        val set = getDismissedTripIds().toMutableSet()
        set.remove(tripId)
        sp().edit().putStringSet(KEY_DISMISSED_IDS, set).apply()
        _trips.value = _trips.value.map {
            if (it.id == tripId) it.copy(dismissed = false) else it
        }
    }

    fun replaceCalendarTrips(calendarTrips: List<TripItem>) {
        val dismissed = getDismissedTripIds()
        val now = System.currentTimeMillis()
        val manual = loadManualTrips()
        manual.filter { it.endMillis <= now - 3600_000L }.forEach { recordTripHistory(it) }
        val activeManual = manual.filter { it.endMillis > now - 3600_000L }
        saveManualTrips(activeManual)
        val merged = (activeManual + calendarTrips.map { it.copy(dismissed = it.id in dismissed) })
            .sortedBy { it.startMillis }
        _trips.value = merged
        _lastSyncAt.value = now
    }

    fun addManualTrip(item: TripItem) {
        val manual = loadManualTrips().filterNot { it.id == item.id } + item.copy(fromCalendar = false)
        saveManualTrips(manual)
        val cal = _trips.value.filter { it.fromCalendar }
        _trips.value = (manual + cal).sortedBy { it.startMillis }
        recordTripHistory(item)
        recordNotifHistory(
            category = "TRIP",
            title = "${item.code} ${if (item.type == TripType.FLIGHT) "航班" else "列车"}",
            content = "${item.route}${if (item.detail.isNotBlank()) " · ${item.detail}" else ""}"
        )
    }

    fun clearAllManualTrips() {
        loadManualTrips().forEach { recordTripHistory(it) }
        saveManualTrips(emptyList())
        _trips.value = _trips.value.filter { it.fromCalendar }
    }

    fun addParcel(item: ParcelItem): Boolean {
        val current = _parcels.value
        if (current.any { it.code.equals(item.code, ignoreCase = true) }) {
            return false
        }
        val next = (listOf(item) + current).take(30)
        _parcels.value = next
        persistParcels(next)
        recordNotifHistory(
            category = "PARCEL",
            title = "取件码 ${item.code}",
            content = item.station
        )
        return true
    }

    fun removeParcel(id: String) {
        val next = _parcels.value.filterNot { it.id == id }
        _parcels.value = next
        persistParcels(next)
    }

    fun clearParcels() {
        _parcels.value = emptyList()
        persistParcels(emptyList())
    }

    private fun persistParcels(list: List<ParcelItem>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("code", p.code)
                    put("station", p.station)
                    put("rawSnippet", p.rawSnippet)
                    put("receivedAt", p.receivedAt)
                }
            )
        }
        sp().edit().putString(KEY_PARCELS, arr.toString()).apply()
    }

    fun setOtp(item: OtpItem?) {
        _otp.value = item
        if (item != null) {
            // 历史记录中对验证码脱敏，避免持久存储明文敏感码
            recordNotifHistory(
                category = "OTP",
                title = "验证码（已脱敏）",
                content = "来源：${item.sender.ifBlank { "未知号码" }}"
            )
        }
    }

    fun clearExpiredOtp(now: Long = System.currentTimeMillis()): Boolean {
        val cur = _otp.value ?: return false
        if (now >= cur.expiresAt) {
            _otp.value = null
            return true
        }
        return false
    }

    fun activeTrip(now: Long = System.currentTimeMillis()): TripItem? {
        val leadMs = _prefs.value.leadMinutes * 60_000L
        return _trips.value.firstOrNull { t ->
            !t.dismissed && now >= (t.startMillis - leadMs) && now <= (t.endMillis + 15 * 60_000L)
        }
    }

    fun exportStatusJson(): String {
        val now = System.currentTimeMillis()
        val active = activeTrip(now)
        return JSONObject().apply {
            put("timestamp", now)
            put("lastCalendarSyncAt", _lastSyncAt.value)
            put("suppressSmsNotif", _prefs.value.suppressSmsNotif)
            put("tripCount", _trips.value.size)
            put("tripHistoryCount", _tripHistory.value.size)
            put("notifHistoryCount", _notifHistory.value.size)
            put("activeTrip", active?.let {
                JSONObject().apply {
                    put("id", it.id)
                    put("type", it.type.name)
                    put("code", it.code)
                    put("route", it.route)
                    put("detail", it.detail)
                    put("startMillis", it.startMillis)
                    put("endMillis", it.endMillis)
                }
            } ?: JSONObject.NULL)
            put("parcelCount", _parcels.value.size)
            put("parcels", JSONArray().apply {
                _parcels.value.forEach { p ->
                    put(JSONObject().apply {
                        put("code", p.code)
                        put("station", p.station)
                    })
                }
            })
            put("activeOtp", _otp.value?.let {
                JSONObject().apply {
                    put("sender", it.sender)
                    put("expiresAt", it.expiresAt)
                }
            } ?: JSONObject.NULL)
        }.toString(2)
    }
}
