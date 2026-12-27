package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BroadcastDensity
import com.example.model.GeoPoint
import com.example.model.MapStyleOption
import com.example.model.ParkingMarkSource
import com.example.model.ParkingSpot
import com.example.model.SavedPlace
import com.example.model.ThemeMode
import com.example.model.VehicleIconStyle
import com.example.model.VoicePack
import com.example.model.VoicePersona
import com.example.model.VoiceSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.voiceNavDataStore by preferencesDataStore(name = "voice_nav_prefs")

class VoiceSettingsRepository(private val context: Context) {

    private object Keys {
        val PERSONA = stringPreferencesKey("persona")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val ENABLE_TRAFFIC_LIGHT = booleanPreferencesKey("enable_traffic_light")
        val TRAFFIC_LIGHT_WARN_SEC = intPreferencesKey("traffic_light_warn_sec")
        val ENABLE_GREEN_GO = booleanPreferencesKey("enable_green_go")
        val ENABLE_LANE_GUIDANCE = booleanPreferencesKey("enable_lane_guidance")
        val ENABLE_ADVANCE_PREVIEW = booleanPreferencesKey("enable_advance_preview")
        val ADVANCE_DISTANCE = intPreferencesKey("advance_distance")
        val ENABLE_CAMERA_ALERT = booleanPreferencesKey("enable_camera_alert")
        val ENABLE_CHIME = booleanPreferencesKey("enable_chime")
        val IS_MUTED = booleanPreferencesKey("is_muted")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val MAP_STYLE = stringPreferencesKey("map_style")
        val SHOW_TRAFFIC = booleanPreferencesKey("show_traffic")
        val ENABLE_AUTO_CAR_LANDSCAPE = booleanPreferencesKey("enable_auto_car_landscape")
        val VEHICLE_ICON = stringPreferencesKey("vehicle_icon")
        val VOICE_PACK = stringPreferencesKey("voice_pack")
        val ENABLE_CARE_MODE = booleanPreferencesKey("enable_care_mode")
        val ENABLE_AUTO_PARKING_MARK = booleanPreferencesKey("enable_auto_parking_mark")
        val SHOW_QUICK_DEST_CHIPS = booleanPreferencesKey("show_quick_dest_chips")
        val SHOW_ROUTE_PREVIEW_CARDS = booleanPreferencesKey("show_route_preview_cards")
        val BROADCAST_DENSITY = stringPreferencesKey("broadcast_density")
        val MIN_BROADCAST_INTERVAL_SEC = intPreferencesKey("min_broadcast_interval_sec")
        val SHOW_MAP_COMPASS = booleanPreferencesKey("show_map_compass")
        val ENABLE_WAKE_WORD = booleanPreferencesKey("enable_wake_word")
        val SAVED_PLACES_JSON = stringPreferencesKey("saved_places_json")
        val PARKING_SPOT_JSON = stringPreferencesKey("parking_spot_json")
    }

    val settingsFlow: Flow<VoiceSettings> = context.voiceNavDataStore.data.map { prefs ->
        val personaName = prefs[Keys.PERSONA] ?: VoicePersona.AMAP_DETAILED.name
        val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val mapStyleName = prefs[Keys.MAP_STYLE] ?: MapStyleOption.STANDARD.name
        val vehicleIconName = prefs[Keys.VEHICLE_ICON] ?: VehicleIconStyle.ASURADA.name
        val voicePackName = prefs[Keys.VOICE_PACK] ?: VoicePack.ASURADA_MECH.name

        VoiceSettings(
            persona = runCatching { VoicePersona.valueOf(personaName) }
                .getOrDefault(VoicePersona.AMAP_DETAILED),
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.04f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.05f,
            enableTrafficLightVoice = prefs[Keys.ENABLE_TRAFFIC_LIGHT] ?: true,
            trafficLightWarnSeconds = prefs[Keys.TRAFFIC_LIGHT_WARN_SEC] ?: 10,
            enableGreenGoAlert = prefs[Keys.ENABLE_GREEN_GO] ?: true,
            enableLaneGuidanceVoice = prefs[Keys.ENABLE_LANE_GUIDANCE] ?: true,
            enableAdvancePreview = prefs[Keys.ENABLE_ADVANCE_PREVIEW] ?: true,
            advanceDistanceMeters = prefs[Keys.ADVANCE_DISTANCE] ?: 500,
            enableCameraAlert = prefs[Keys.ENABLE_CAMERA_ALERT] ?: true,
            enableChimeTone = prefs[Keys.ENABLE_CHIME] ?: true,
            isMuted = prefs[Keys.IS_MUTED] ?: false,
            themeMode = runCatching { ThemeMode.valueOf(themeName) }
                .getOrDefault(ThemeMode.SYSTEM),
            mapStyle = runCatching { MapStyleOption.valueOf(mapStyleName) }
                .getOrDefault(MapStyleOption.STANDARD),
            showTrafficOverlay = prefs[Keys.SHOW_TRAFFIC] ?: true,
            enableAutoCarLandscape = prefs[Keys.ENABLE_AUTO_CAR_LANDSCAPE] ?: true,
            vehicleIconStyle = runCatching { VehicleIconStyle.valueOf(vehicleIconName) }
                .getOrDefault(VehicleIconStyle.ASURADA),
            voicePack = runCatching { VoicePack.valueOf(voicePackName) }
                .getOrDefault(VoicePack.ASURADA_MECH),
            enableCareMode = prefs[Keys.ENABLE_CARE_MODE] ?: false,
            enableAutoParkingMark = prefs[Keys.ENABLE_AUTO_PARKING_MARK] ?: true,
            showQuickDestinationChips = prefs[Keys.SHOW_QUICK_DEST_CHIPS] ?: true,
            showRoutePreviewCards = prefs[Keys.SHOW_ROUTE_PREVIEW_CARDS] ?: true,
            broadcastDensity = runCatching {
                BroadcastDensity.valueOf(prefs[Keys.BROADCAST_DENSITY] ?: BroadcastDensity.BALANCED.name)
            }.getOrDefault(BroadcastDensity.BALANCED),
            minBroadcastIntervalSec = prefs[Keys.MIN_BROADCAST_INTERVAL_SEC] ?: 15,
            showMapCompass = prefs[Keys.SHOW_MAP_COMPASS] ?: true,
            enableWakeWord = prefs[Keys.ENABLE_WAKE_WORD] ?: false,
        )
    }

    suspend fun updateSettings(transform: (VoiceSettings) -> VoiceSettings) {
        context.voiceNavDataStore.edit { prefs ->
            val current = VoiceSettings(
                persona = runCatching {
                    VoicePersona.valueOf(prefs[Keys.PERSONA] ?: VoicePersona.AMAP_DETAILED.name)
                }.getOrDefault(VoicePersona.AMAP_DETAILED),
                speechRate = prefs[Keys.SPEECH_RATE] ?: 1.04f,
                speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.05f,
                enableTrafficLightVoice = prefs[Keys.ENABLE_TRAFFIC_LIGHT] ?: true,
                trafficLightWarnSeconds = prefs[Keys.TRAFFIC_LIGHT_WARN_SEC] ?: 10,
                enableGreenGoAlert = prefs[Keys.ENABLE_GREEN_GO] ?: true,
                enableLaneGuidanceVoice = prefs[Keys.ENABLE_LANE_GUIDANCE] ?: true,
                enableAdvancePreview = prefs[Keys.ENABLE_ADVANCE_PREVIEW] ?: true,
                advanceDistanceMeters = prefs[Keys.ADVANCE_DISTANCE] ?: 500,
                enableCameraAlert = prefs[Keys.ENABLE_CAMERA_ALERT] ?: true,
                enableChimeTone = prefs[Keys.ENABLE_CHIME] ?: true,
                isMuted = prefs[Keys.IS_MUTED] ?: false,
                themeMode = runCatching {
                    ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
                }.getOrDefault(ThemeMode.SYSTEM),
                mapStyle = runCatching {
                    MapStyleOption.valueOf(prefs[Keys.MAP_STYLE] ?: MapStyleOption.STANDARD.name)
                }.getOrDefault(MapStyleOption.STANDARD),
                showTrafficOverlay = prefs[Keys.SHOW_TRAFFIC] ?: true,
                enableAutoCarLandscape = prefs[Keys.ENABLE_AUTO_CAR_LANDSCAPE] ?: true,
                vehicleIconStyle = runCatching {
                    VehicleIconStyle.valueOf(prefs[Keys.VEHICLE_ICON] ?: VehicleIconStyle.ASURADA.name)
                }.getOrDefault(VehicleIconStyle.ASURADA),
                voicePack = runCatching {
                    VoicePack.valueOf(prefs[Keys.VOICE_PACK] ?: VoicePack.ASURADA_MECH.name)
                }.getOrDefault(VoicePack.ASURADA_MECH),
                enableCareMode = prefs[Keys.ENABLE_CARE_MODE] ?: false,
                enableAutoParkingMark = prefs[Keys.ENABLE_AUTO_PARKING_MARK] ?: true,
                showQuickDestinationChips = prefs[Keys.SHOW_QUICK_DEST_CHIPS] ?: true,
                showRoutePreviewCards = prefs[Keys.SHOW_ROUTE_PREVIEW_CARDS] ?: true,
                broadcastDensity = runCatching {
                    BroadcastDensity.valueOf(prefs[Keys.BROADCAST_DENSITY] ?: BroadcastDensity.BALANCED.name)
                }.getOrDefault(BroadcastDensity.BALANCED),
                minBroadcastIntervalSec = prefs[Keys.MIN_BROADCAST_INTERVAL_SEC] ?: 15,
                showMapCompass = prefs[Keys.SHOW_MAP_COMPASS] ?: true,
                enableWakeWord = prefs[Keys.ENABLE_WAKE_WORD] ?: false,
            )
            val updated = transform(current)
            prefs[Keys.PERSONA] = updated.persona.name
            prefs[Keys.SPEECH_RATE] = updated.speechRate
            prefs[Keys.SPEECH_PITCH] = updated.speechPitch
            prefs[Keys.ENABLE_TRAFFIC_LIGHT] = updated.enableTrafficLightVoice
            prefs[Keys.TRAFFIC_LIGHT_WARN_SEC] = updated.trafficLightWarnSeconds
            prefs[Keys.ENABLE_GREEN_GO] = updated.enableGreenGoAlert
            prefs[Keys.ENABLE_LANE_GUIDANCE] = updated.enableLaneGuidanceVoice
            prefs[Keys.ENABLE_ADVANCE_PREVIEW] = updated.enableAdvancePreview
            prefs[Keys.ADVANCE_DISTANCE] = updated.advanceDistanceMeters
            prefs[Keys.ENABLE_CAMERA_ALERT] = updated.enableCameraAlert
            prefs[Keys.ENABLE_CHIME] = updated.enableChimeTone
            prefs[Keys.IS_MUTED] = updated.isMuted
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.MAP_STYLE] = updated.mapStyle.name
            prefs[Keys.SHOW_TRAFFIC] = updated.showTrafficOverlay
            prefs[Keys.ENABLE_AUTO_CAR_LANDSCAPE] = updated.enableAutoCarLandscape
            prefs[Keys.VEHICLE_ICON] = updated.vehicleIconStyle.name
            prefs[Keys.VOICE_PACK] = updated.voicePack.name
            prefs[Keys.ENABLE_CARE_MODE] = updated.enableCareMode
            prefs[Keys.ENABLE_AUTO_PARKING_MARK] = updated.enableAutoParkingMark
            prefs[Keys.SHOW_QUICK_DEST_CHIPS] = updated.showQuickDestinationChips
            prefs[Keys.SHOW_ROUTE_PREVIEW_CARDS] = updated.showRoutePreviewCards
            prefs[Keys.BROADCAST_DENSITY] = updated.broadcastDensity.name
            prefs[Keys.MIN_BROADCAST_INTERVAL_SEC] = updated.minBroadcastIntervalSec
            prefs[Keys.SHOW_MAP_COMPASS] = updated.showMapCompass
            prefs[Keys.ENABLE_WAKE_WORD] = updated.enableWakeWord
        }
    }

    val parkingSpotFlow: Flow<ParkingSpot?> = context.voiceNavDataStore.data.map { prefs ->
        val raw = prefs[Keys.PARKING_SPOT_JSON] ?: return@map null
        decodeParkingSpot(raw)
    }

    suspend fun saveParkingSpot(spot: ParkingSpot) {
        context.voiceNavDataStore.edit { prefs ->
            prefs[Keys.PARKING_SPOT_JSON] = encodeParkingSpot(spot)
        }
    }

    suspend fun updateParkingNote(note: String) {
        context.voiceNavDataStore.edit { prefs ->
            val current = prefs[Keys.PARKING_SPOT_JSON]?.let(::decodeParkingSpot) ?: return@edit
            prefs[Keys.PARKING_SPOT_JSON] = encodeParkingSpot(current.copy(floorOrNote = note.trim()))
        }
    }

    suspend fun clearParkingSpot() {
        context.voiceNavDataStore.edit { prefs ->
            prefs.remove(Keys.PARKING_SPOT_JSON)
        }
    }

    private fun encodeParkingSpot(spot: ParkingSpot): String {
        return JSONObject().apply {
            put("lat", spot.position.lat)
            put("lng", spot.position.lng)
            put("addressLabel", spot.addressLabel)
            put("floorOrNote", spot.floorOrNote)
            put("timestampEpochMs", spot.timestampEpochMs)
            put("source", spot.source.name)
            spot.accuracyMeters?.let { put("accuracyMeters", it.toDouble()) }
        }.toString()
    }

    private fun decodeParkingSpot(raw: String): ParkingSpot? {
        return runCatching {
            val obj = JSONObject(raw)
            if (!obj.has("lat") || !obj.has("lng")) return null
            val sourceName = obj.optString("source", ParkingMarkSource.AUTO_ARRIVAL.name)
            ParkingSpot(
                position = GeoPoint(obj.getDouble("lat"), obj.getDouble("lng")),
                addressLabel = obj.optString("addressLabel", "已标记停车位").ifBlank { "已标记停车位" },
                floorOrNote = obj.optString("floorOrNote", ""),
                timestampEpochMs = obj.optLong("timestampEpochMs", System.currentTimeMillis()),
                source = runCatching { ParkingMarkSource.valueOf(sourceName) }
                    .getOrDefault(ParkingMarkSource.AUTO_ARRIVAL),
                accuracyMeters = if (obj.has("accuracyMeters") && !obj.isNull("accuracyMeters")) {
                    obj.optDouble("accuracyMeters").toFloat()
                } else {
                    null
                },
            )
        }.getOrNull()
    }

    val savedPlacesFlow: Flow<List<SavedPlace>> = context.voiceNavDataStore.data.map { prefs ->
        val rawJson = prefs[Keys.SAVED_PLACES_JSON]
        if (rawJson == null) {
            DEFAULT_FREQUENT_PLACES
        } else {
            decodePlaces(rawJson)
        }
    }

    suspend fun recordDestinationVisit(
        name: String,
        subtitle: String = "",
        point: GeoPoint? = null,
    ) {
        val cleanedName = name.trim()
        if (cleanedName.isBlank()) return
        val now = System.currentTimeMillis()
        context.voiceNavDataStore.edit { prefs ->
            val existing = prefs[Keys.SAVED_PLACES_JSON]?.let(::decodePlaces) ?: DEFAULT_FREQUENT_PLACES
            val mutable = existing.toMutableList()
            val idx = mutable.indexOfFirst { it.name.equals(cleanedName, ignoreCase = true) }
            if (idx >= 0) {
                val old = mutable[idx]
                mutable[idx] = old.copy(
                    name = cleanedName,
                    subtitle = subtitle.trim().ifBlank { old.subtitle },
                    lat = point?.lat ?: old.lat,
                    lng = point?.lng ?: old.lng,
                    visitCount = old.visitCount + 1,
                    lastUsedEpochMs = now,
                )
            } else {
                mutable.add(
                    SavedPlace(
                        name = cleanedName,
                        subtitle = subtitle.trim(),
                        lat = point?.lat,
                        lng = point?.lng,
                        visitCount = 1,
                        lastUsedEpochMs = now,
                        isPinned = false,
                    )
                )
            }
            val sorted = sortPlaces(mutable).take(MAX_SAVED_PLACES)
            prefs[Keys.SAVED_PLACES_JSON] = encodePlaces(sorted)
        }
    }

    suspend fun togglePinSavedPlace(name: String) {
        context.voiceNavDataStore.edit { prefs ->
            val existing = prefs[Keys.SAVED_PLACES_JSON]?.let(::decodePlaces) ?: DEFAULT_FREQUENT_PLACES
            val updated = existing.map { place ->
                if (place.name.equals(name, ignoreCase = true)) {
                    place.copy(isPinned = !place.isPinned)
                } else {
                    place
                }
            }
            prefs[Keys.SAVED_PLACES_JSON] = encodePlaces(sortPlaces(updated))
        }
    }

    suspend fun removeSavedPlace(name: String) {
        context.voiceNavDataStore.edit { prefs ->
            val existing = prefs[Keys.SAVED_PLACES_JSON]?.let(::decodePlaces) ?: DEFAULT_FREQUENT_PLACES
            val updated = existing.filterNot { it.name.equals(name, ignoreCase = true) }
            prefs[Keys.SAVED_PLACES_JSON] = encodePlaces(sortPlaces(updated))
        }
    }

    suspend fun clearNonPinnedHistory() {
        context.voiceNavDataStore.edit { prefs ->
            val existing = prefs[Keys.SAVED_PLACES_JSON]?.let(::decodePlaces) ?: DEFAULT_FREQUENT_PLACES
            val updated = existing.filter { it.isPinned }
            prefs[Keys.SAVED_PLACES_JSON] = encodePlaces(sortPlaces(updated))
        }
    }

    private fun sortPlaces(places: List<SavedPlace>): List<SavedPlace> {
        return places.sortedWith(
            compareByDescending<SavedPlace> { it.isPinned }
                .thenByDescending { it.visitCount >= 2 }
                .thenByDescending { it.lastUsedEpochMs }
                .thenByDescending { it.visitCount }
        )
    }

    private fun encodePlaces(places: List<SavedPlace>): String {
        val arr = JSONArray()
        places.forEach { p ->
            val obj = JSONObject()
            obj.put("name", p.name)
            obj.put("subtitle", p.subtitle)
            if (p.lat != null) obj.put("lat", p.lat)
            if (p.lng != null) obj.put("lng", p.lng)
            obj.put("visitCount", p.visitCount)
            obj.put("lastUsedEpochMs", p.lastUsedEpochMs)
            obj.put("isPinned", p.isPinned)
            arr.put(obj)
        }
        return arr.toString()
    }

    private fun decodePlaces(raw: String): List<SavedPlace> {
        return runCatching {
            val arr = JSONArray(raw)
            val list = ArrayList<SavedPlace>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue
                list.add(
                    SavedPlace(
                        name = name,
                        subtitle = obj.optString("subtitle", ""),
                        lat = if (obj.has("lat") && !obj.isNull("lat")) obj.optDouble("lat") else null,
                        lng = if (obj.has("lng") && !obj.isNull("lng")) obj.optDouble("lng") else null,
                        visitCount = obj.optInt("visitCount", 1).coerceAtLeast(1),
                        lastUsedEpochMs = obj.optLong("lastUsedEpochMs", 0L),
                        isPinned = obj.optBoolean("isPinned", false),
                    )
                )
            }
            sortPlaces(list)
        }.getOrDefault(DEFAULT_FREQUENT_PLACES)
    }

    companion object {
        private const val MAX_SAVED_PLACES = 20

        val DEFAULT_FREQUENT_PLACES: List<SavedPlace> = listOf(
            SavedPlace(
                name = "Utrecht Centraal",
                subtitle = "乌得勒支中央车站 · 常去",
                lat = 52.0894,
                lng = 5.1100,
                visitCount = 3,
                lastUsedEpochMs = 4_000L,
                isPinned = true,
            ),
            SavedPlace(
                name = "Domtoren, Utrecht",
                subtitle = "乌得勒支主教塔 · 市中心",
                lat = 52.0907,
                lng = 5.1213,
                visitCount = 2,
                lastUsedEpochMs = 3_000L,
                isPinned = false,
            ),
            SavedPlace(
                name = "Utrecht Science Park",
                subtitle = "乌得勒支科学园",
                lat = 52.0856,
                lng = 5.1725,
                visitCount = 2,
                lastUsedEpochMs = 2_000L,
                isPinned = false,
            ),
            SavedPlace(
                name = "Vredenburg, Utrecht",
                subtitle = "弗雷登堡广场",
                lat = 52.0919,
                lng = 5.1135,
                visitCount = 1,
                lastUsedEpochMs = 1_000L,
                isPinned = false,
            ),
        )
    }
}
