package com.spark.capsulelite.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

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

data class AppPrefs(
    val calendarEnabled: Boolean = true,
    val parcelEnabled: Boolean = true,
    val otpEnabled: Boolean = true,
    val leadMinutes: Int = 60,
    val otpTimeoutMinutes: Int = 5,
    val keepAliveEnabled: Boolean = true
)

object CapsuleStore {
    private const val PREF_NAME = "capsule_lite_store"
    private const val KEY_PREFS = "prefs_json"
    private const val KEY_PARCELS = "parcels_json"
    private const val KEY_MANUAL_TRIPS = "manual_trips_json"
    private const val KEY_DISMISSED_IDS = "dismissed_trip_ids"

    private val _prefs = MutableStateFlow(AppPrefs())
    val prefs: StateFlow<AppPrefs> = _prefs.asStateFlow()

    private val _trips = MutableStateFlow<List<TripItem>>(emptyList())
    val trips: StateFlow<List<TripItem>> = _trips.asStateFlow()

    private val _parcels = MutableStateFlow<List<ParcelItem>>(emptyList())
    val parcels: StateFlow<List<ParcelItem>> = _parcels.asStateFlow()

    private val _otp = MutableStateFlow<OtpItem?>(null)
    val otp: StateFlow<OtpItem?> = _otp.asStateFlow()

    private val _lastSyncAt = MutableStateFlow(0L)
    val lastSyncAt: StateFlow<Long> = _lastSyncAt.asStateFlow()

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
                    keepAliveEnabled = o.optBoolean("keepAliveEnabled", true)
                )
            }
        }
        runCatching {
            val arr = JSONArray(sp().getString(KEY_PARCELS, "[]"))
            val list = buildList {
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
            _parcels.value = list
        }
        runCatching {
            _trips.value = loadManualTrips()
        }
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
        }
        sp().edit().putString(KEY_PREFS, o.toString()).apply()
    }

    fun getDismissedTripIds(): Set<String> =
        sp().getStringSet(KEY_DISMISSED_IDS, emptySet()) ?: emptySet()

    fun dismissTrip(tripId: String) {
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
        val manual = loadManualTrips().filter { it.endMillis > now - 3600_000L }
        saveManualTrips(manual)
        val merged = (manual + calendarTrips.map { it.copy(dismissed = it.id in dismissed) })
            .sortedBy { it.startMillis }
        _trips.value = merged
        _lastSyncAt.value = now
    }

    fun addManualTrip(item: TripItem) {
        val manual = loadManualTrips().filterNot { it.id == item.id } + item.copy(fromCalendar = false)
        saveManualTrips(manual)
        val cal = _trips.value.filter { it.fromCalendar }
        _trips.value = (manual + cal).sortedBy { it.startMillis }
    }

    fun clearAllManualTrips() {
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
            put("tripCount", _trips.value.size)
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
                    put("code", it.code)
                    put("sender", it.sender)
                    put("expiresAt", it.expiresAt)
                }
            } ?: JSONObject.NULL)
        }.toString(2)
    }
}
