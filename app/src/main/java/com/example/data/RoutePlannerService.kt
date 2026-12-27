package com.example.data

import android.content.Context
import android.location.Geocoder
import android.os.Build
import com.example.model.CameraAlert
import com.example.model.DemoRoute
import com.example.model.GeoPoint
import com.example.model.LaneDirection
import com.example.model.LaneGuidance
import com.example.model.LaneInfo
import com.example.model.NavStep
import com.example.model.TrafficLevel
import com.example.model.TrafficLightNode
import com.example.model.TurnType
import com.example.util.MapsConfig
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

data class ResolvedPlace(
    val displayName: String,
    val point: GeoPoint,
)

data class PlaceSuggestion(
    val id: String,
    val name: String,
    val address: String,
    val point: GeoPoint?,
    val googlePlaceId: String? = null,
    val distanceMeters: Int? = null,
    val categoryLabel: String? = null,
)

sealed interface RoutePlanResult {
    data class Success(
        val route: DemoRoute,
        val providerLabel: String,
    ) : RoutePlanResult

    data class Failure(
        val message: String,
    ) : RoutePlanResult
}

/**
 * Real geocoding & turn-by-turn driving route planner:
 * - Geocoding: Google Geocoding API -> OpenStreetMap Nominatim -> Android Geocoder
 * - Driving directions: Google Directions API -> OSRM public driving router
 * - Enriches every real road step with Amap-style lane guidance & intersection markers
 */
object RoutePlannerService {

    /** Friendly reverse geocoding of a map or GPS coordinate. */
    suspend fun reverseGeocode(context: Context, point: GeoPoint): String = withContext(Dispatchers.IO) {
        // 1. Prefer Google Reverse Geocoding when MAPS_API_KEY is configured
        if (MapsConfig.isGoogleMapsConfigured) {
            reverseGeocodeViaGoogle(point)?.let { return@withContext it }
        }

        // 2. Android system Geocoder
        if (Geocoder.isPresent()) {
            val geocoder = Geocoder(context, Locale.getDefault())
            val addressText = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<String?> { cont ->
                        geocoder.getFromLocation(point.lat, point.lng, 1) { addresses ->
                            val label = formatAndroidAddress(addresses.firstOrNull())
                            if (cont.isActive) cont.resume(label)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val addr = geocoder.getFromLocation(point.lat, point.lng, 1)?.firstOrNull()
                    formatAndroidAddress(addr)
                }
            }.getOrNull()
            if (!addressText.isNullOrBlank()) return@withContext addressText
        }

        // 3. Fallback to OpenStreetMap Nominatim reverse geocode
        runCatching {
            val url = "https://nominatim.openstreetmap.org/reverse?format=jsonv2&lat=${point.lat}&lon=${point.lng}"
            val body = httpGet(url) ?: return@runCatching null
            val json = JSONObject(body)
            val poiName = json.optString("name").takeIf { it.isNotBlank() }
            val addr = json.optJSONObject("address")
            val road = addr?.optString("road")?.takeIf { it.isNotBlank() }
            val houseNumber = addr?.optString("house_number")?.takeIf { it.isNotBlank() }
            val streetLine = listOfNotNull(road, houseNumber).joinToString(" ").ifBlank { null }
            val city = addr?.optString("city")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("town")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("village")?.takeIf { it.isNotBlank() }
                ?: addr?.optString("suburb")?.takeIf { it.isNotBlank() }
            listOfNotNull(poiName ?: streetLine, city).distinct().joinToString(" · ").ifBlank { null }
        }.getOrNull()
            ?: String.format(Locale.US, "%.4f, %.4f", point.lat, point.lng)
    }

    private fun reverseGeocodeViaGoogle(point: GeoPoint): String? = runCatching {
        val url = "https://maps.googleapis.com/maps/api/geocode/json" +
            "?latlng=${point.lat},${point.lng}&language=zh-CN&key=${MapsConfig.apiKey}"
        val body = httpGet(url) ?: return@runCatching null
        val json = JSONObject(body)
        if (json.optString("status") != "OK") return@runCatching null
        val results = json.optJSONArray("results") ?: return@runCatching null
        if (results.length() == 0) return@runCatching null
        val first = results.getJSONObject(0)
        val components = first.optJSONArray("address_components")
        var route: String? = null
        var streetNumber: String? = null
        var locality: String? = null
        var poi: String? = null
        if (components != null) {
            for (i in 0 until components.length()) {
                val comp = components.getJSONObject(i)
                val shortName = comp.optString("short_name")
                val longName = comp.optString("long_name")
                val types = comp.optJSONArray("types") ?: continue
                val typeList = (0 until types.length()).map { types.optString(it) }
                when {
                    "point_of_interest" in typeList || "establishment" in typeList -> if (poi == null) poi = longName
                    "route" in typeList -> if (route == null) route = shortName.ifBlank { longName }
                    "street_number" in typeList -> if (streetNumber == null) streetNumber = shortName
                    "locality" in typeList || "postal_town" in typeList -> if (locality == null) locality = longName
                }
            }
        }
        val street = listOfNotNull(route, streetNumber).joinToString(" ").ifBlank { null }
        val built = listOfNotNull(poi ?: street, locality).distinct().joinToString(" · ")
        built.ifBlank {
            first.optString("formatted_address").substringBefore(",").takeIf { it.isNotBlank() }
        }
    }.getOrNull()

    private fun formatAndroidAddress(addr: android.location.Address?): String? {
        if (addr == null) return null
        val street = listOfNotNull(
            addr.thoroughfare?.takeIf { it.isNotBlank() },
            addr.subThoroughfare?.takeIf { it.isNotBlank() },
        ).joinToString(" ").ifBlank { null }
        val feature = addr.featureName?.takeIf {
            it.isNotBlank() && it != addr.subThoroughfare && !it.matches(Regex("^\\d+[a-zA-Z]?$"))
        }
        val city = addr.locality?.takeIf { it.isNotBlank() }
            ?: addr.subAdminArea?.takeIf { it.isNotBlank() }
        return listOfNotNull(street ?: feature, city).distinct().joinToString(" · ").ifBlank { null }
    }

    /** Resolves a user-entered destination name (e.g. "utrecht central") to real coordinates. */
    suspend fun geocodeDestination(
        context: Context,
        rawQuery: String,
    ): ResolvedPlace? = withContext(Dispatchers.IO) {
        val normalizedQuery = normalizeCommonDestination(rawQuery.trim())
        if (normalizedQuery.isBlank()) return@withContext null

        // 1. Try Google Geocoding API when MAPS_API_KEY is configured
        if (MapsConfig.isGoogleMapsConfigured) {
            geocodeViaGoogle(normalizedQuery)?.let { return@withContext it }
        }

        // 2. Try OpenStreetMap Nominatim (no key required, great coverage in Netherlands/Europe & globally)
        geocodeViaNominatim(normalizedQuery)?.let { return@withContext it }

        // 3. Fallback to Android system Geocoder
        if (Geocoder.isPresent()) {
            val geocoder = Geocoder(context, Locale.getDefault())
            val place = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    suspendCancellableCoroutine<ResolvedPlace?> { cont ->
                        geocoder.getFromLocationName(normalizedQuery, 1) { list ->
                            val a = list.firstOrNull()
                            val res = a?.let {
                                ResolvedPlace(
                                    displayName = it.featureName?.takeIf { n -> n.isNotBlank() } ?: rawQuery.trim(),
                                    point = GeoPoint(it.latitude, it.longitude),
                                )
                            }
                            if (cont.isActive) cont.resume(res)
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    val a = geocoder.getFromLocationName(normalizedQuery, 1)?.firstOrNull()
                    a?.let {
                        ResolvedPlace(
                            displayName = it.featureName?.takeIf { n -> n.isNotBlank() } ?: rawQuery.trim(),
                            point = GeoPoint(it.latitude, it.longitude),
                        )
                    }
                }
            }.getOrNull()
            if (place != null) return@withContext place
        }

        null
    }

    /**
     * Google Maps-style live POI & address autocomplete biased near the user's current location.
     * Example: typing "ups" returns nearby UPS Access Points / UPS Stores with street address and distance.
     * Chain: Google Places Autocomplete (if key enabled) -> Photon OSM POI Search -> Nominatim viewbox search.
     */
    suspend fun searchPlaceSuggestions(
        rawQuery: String,
        biasPoint: GeoPoint?,
    ): List<PlaceSuggestion> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.length < 2) return@withContext emptyList()

        val results = mutableListOf<PlaceSuggestion>()

        // 1. Google Places Autocomplete (if MAPS_API_KEY is configured and Places API is enabled)
        if (MapsConfig.isGoogleMapsConfigured) {
            val googleHits = autocompleteViaGooglePlaces(query, biasPoint)
            if (googleHits.isNotEmpty()) {
                results.addAll(googleHits)
            }
        }

        // 2. Photon (Komoot OpenStreetMap real-time POI & address search, location-biased)
        if (results.size < 5) {
            val photonHits = autocompleteViaPhoton(query, biasPoint)
            for (hit in photonHits) {
                val duplicate = results.any { existing ->
                    existing.name.equals(hit.name, ignoreCase = true) &&
                        existing.address.equals(hit.address, ignoreCase = true)
                }
                if (!duplicate) results.add(hit)
            }
        }

        // 3. Nominatim local viewbox fallback if still sparse (great for specific street numbers / brands)
        if (results.size < 3) {
            val nomHits = autocompleteViaNominatim(query, biasPoint)
            for (hit in nomHits) {
                val duplicate = results.any { existing ->
                    existing.name.equals(hit.name, ignoreCase = true) &&
                        (existing.point == null || hit.point == null ||
                            DemoRoutesCatalog.haversineMeters(existing.point, hit.point) < 60.0)
                }
                if (!duplicate) results.add(hit)
            }
        }

        results
            .sortedWith(
                compareBy<PlaceSuggestion>(
                    { it.distanceMeters ?: Int.MAX_VALUE },
                )
            )
            .take(8)
    }

    /** Resolves exact LatLng for a Google Places prediction selected from autocomplete. */
    suspend fun resolveGooglePlaceDetails(
        placeId: String,
        fallbackName: String,
    ): ResolvedPlace? = withContext(Dispatchers.IO) {
        if (!MapsConfig.isGoogleMapsConfigured || placeId.isBlank()) return@withContext null
        runCatching {
            val encodedId = URLEncoder.encode(placeId, "UTF-8")
            val url = "https://maps.googleapis.com/maps/api/place/details/json" +
                "?place_id=$encodedId&fields=name,geometry,formatted_address&key=${MapsConfig.apiKey}"
            val body = httpGet(url, timeoutMs = 6000) ?: return@runCatching null
            val json = JSONObject(body)
            if (json.optString("status") != "OK") return@runCatching null
            val res = json.optJSONObject("result") ?: return@runCatching null
            val loc = res.optJSONObject("geometry")?.optJSONObject("location") ?: return@runCatching null
            val name = res.optString("name").ifBlank { fallbackName }
            ResolvedPlace(
                displayName = name,
                point = GeoPoint(loc.getDouble("lat"), loc.getDouble("lng")),
            )
        }.getOrNull()
    }

    private fun autocompleteViaGooglePlaces(
        query: String,
        biasPoint: GeoPoint?,
    ): List<PlaceSuggestion> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val biasParams = if (biasPoint != null) {
            "&location=${biasPoint.lat},${biasPoint.lng}&radius=25000&origin=${biasPoint.lat},${biasPoint.lng}"
        } else {
            ""
        }
        val url = "https://maps.googleapis.com/maps/api/place/autocomplete/json" +
            "?input=$encoded$biasParams&key=${MapsConfig.apiKey}"
        val body = httpGet(url, timeoutMs = 4500) ?: return@runCatching emptyList()
        val json = JSONObject(body)
        if (json.optString("status") != "OK") return@runCatching emptyList()
        val preds = json.optJSONArray("predictions") ?: return@runCatching emptyList()
        val out = ArrayList<PlaceSuggestion>(preds.length())
        for (i in 0 until preds.length().coerceAtMost(8)) {
            val p = preds.getJSONObject(i)
            val placeId = p.optString("place_id").ifBlank { continue }
            val structured = p.optJSONObject("structured_formatting")
            val main = structured?.optString("main_text")?.takeIf { it.isNotBlank() }
                ?: p.optString("description").substringBefore(",")
            val secondary = structured?.optString("secondary_text")?.takeIf { it.isNotBlank() }
                ?: p.optString("description").substringAfter(",", "").trim()
            val dist = if (p.has("distance_meters")) p.optInt("distance_meters", -1).takeIf { it >= 0 } else null
            out.add(
                PlaceSuggestion(
                    id = "gp_$placeId",
                    name = main,
                    address = secondary.ifBlank { p.optString("description") },
                    point = null,
                    googlePlaceId = placeId,
                    distanceMeters = dist,
                )
            )
        }
        out
    }.getOrDefault(emptyList())

    private fun autocompleteViaPhoton(
        query: String,
        biasPoint: GeoPoint?,
    ): List<PlaceSuggestion> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val bias = if (biasPoint != null) {
            "&lat=${biasPoint.lat}&lon=${biasPoint.lng}&location_bias_scale=0.35"
        } else {
            ""
        }
        val url = "https://photon.komoot.io/api/?q=$encoded&limit=8$bias"
        val body = httpGet(url, timeoutMs = 4500) ?: return@runCatching emptyList()
        val json = JSONObject(body)
        val features = json.optJSONArray("features") ?: return@runCatching emptyList()
        val out = ArrayList<PlaceSuggestion>(features.length())
        for (i in 0 until features.length()) {
            val f = features.getJSONObject(i)
            val coords = f.optJSONObject("geometry")?.optJSONArray("coordinates") ?: continue
            if (coords.length() < 2) continue
            val lon = coords.optDouble(0, Double.NaN)
            val lat = coords.optDouble(1, Double.NaN)
            if (lat.isNaN() || lon.isNaN()) continue
            val pt = GeoPoint(lat, lon)

            val props = f.optJSONObject("properties") ?: continue
            val street = props.optString("street").takeIf { it.isNotBlank() }
            val house = props.optString("housenumber").takeIf { it.isNotBlank() }
            val streetLine = listOfNotNull(street, house).joinToString(" ").ifBlank { null }
            val city = props.optString("city").takeIf { it.isNotBlank() }
                ?: props.optString("town").takeIf { it.isNotBlank() }
                ?: props.optString("locality").takeIf { it.isNotBlank() }
                ?: props.optString("county").takeIf { it.isNotBlank() }
            val postcode = props.optString("postcode").takeIf { it.isNotBlank() }
            val country = props.optString("country").takeIf { it.isNotBlank() }
            val rawName = props.optString("name").takeIf { it.isNotBlank() }
                ?: streetLine
                ?: city
                ?: continue
            val addressParts = listOfNotNull(
                streetLine?.takeUnless { it.equals(rawName, ignoreCase = true) },
                listOfNotNull(postcode, city).joinToString(" ").ifBlank { null },
                country,
            ).distinct()
            val address = addressParts.joinToString(", ").ifBlank { city ?: rawName }
            val dist = biasPoint?.let { DemoRoutesCatalog.haversineMeters(it, pt).roundToInt() }
            val osmVal = props.optString("osm_value").takeIf { it.isNotBlank() }

            out.add(
                PlaceSuggestion(
                    id = "ph_${props.optLong("osm_id", i.toLong())}_${lat.hashCode()}",
                    name = rawName,
                    address = address,
                    point = pt,
                    distanceMeters = dist,
                    categoryLabel = formatOsmCategoryZh(osmVal),
                )
            )
        }
        out
    }.getOrDefault(emptyList())

    private fun autocompleteViaNominatim(
        query: String,
        biasPoint: GeoPoint?,
    ): List<PlaceSuggestion> = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val viewbox = if (biasPoint != null) {
            val dLat = 0.25
            val dLng = 0.35
            "&viewbox=${biasPoint.lng - dLng},${biasPoint.lat + dLat},${biasPoint.lng + dLng},${biasPoint.lat - dLat}&bounded=0"
        } else {
            ""
        }
        val url = "https://nominatim.openstreetmap.org/search?q=$encoded&format=jsonv2&addressdetails=1&limit=6$viewbox"
        val body = httpGet(url, timeoutMs = 4500) ?: return@runCatching emptyList()
        val arr = JSONArray(body)
        val out = ArrayList<PlaceSuggestion>(arr.length())
        for (i in 0 until arr.length()) {
            val item = arr.getJSONObject(i)
            val lat = item.optString("lat").toDoubleOrNull() ?: continue
            val lon = item.optString("lon").toDoubleOrNull() ?: continue
            val pt = GeoPoint(lat, lon)
            val displayFull = item.optString("display_name")
            val name = item.optString("name").takeIf { it.isNotBlank() }
                ?: displayFull.substringBefore(",").trim().ifBlank { query }
            val addrObj = item.optJSONObject("address")
            val road = addrObj?.optString("road")?.takeIf { it.isNotBlank() }
            val house = addrObj?.optString("house_number")?.takeIf { it.isNotBlank() }
            val city = addrObj?.optString("city")?.takeIf { it.isNotBlank() }
                ?: addrObj?.optString("town")?.takeIf { it.isNotBlank() }
                ?: addrObj?.optString("village")?.takeIf { it.isNotBlank() }
            val streetLine = listOfNotNull(road, house).joinToString(" ").ifBlank { null }
            val address = listOfNotNull(streetLine, city).distinct().joinToString(", ")
                .ifBlank { displayFull.substringAfter(",", "").trim().take(72) }
            val dist = biasPoint?.let { DemoRoutesCatalog.haversineMeters(it, pt).roundToInt() }
            out.add(
                PlaceSuggestion(
                    id = "nom_${item.optLong("place_id", i.toLong())}",
                    name = name,
                    address = address.ifBlank { displayFull.take(64) },
                    point = pt,
                    distanceMeters = dist,
                    categoryLabel = formatOsmCategoryZh(item.optString("type").takeIf { it.isNotBlank() }),
                )
            )
        }
        out
    }.getOrDefault(emptyList())

    private fun formatOsmCategoryZh(osmValue: String?): String? = when (osmValue?.lowercase(Locale.ROOT)) {
        "parcel_locker", "post_office", "courier", "logistics" -> "快递点"
        "supermarket", "convenience", "mall" -> "商超"
        "fuel", "charging_station" -> "加油/充电"
        "parking" -> "停车场"
        "station", "halt", "tram_stop", "bus_station" -> "交通枢纽"
        "hospital", "clinic", "pharmacy" -> "医疗"
        "restaurant", "cafe", "fast_food" -> "餐饮"
        "hotel" -> "酒店"
        else -> null
    }

    /** Plans a real turn-by-turn driving route from origin -> destination. */
    suspend fun planDrivingRoute(
        origin: GeoPoint,
        originName: String,
        destination: ResolvedPlace,
    ): RoutePlanResult = withContext(Dispatchers.IO) {
        val straightMeters = DemoRoutesCatalog.haversineMeters(origin, destination.point)
        if (straightMeters < 35.0) {
            return@withContext RoutePlanResult.Failure("您当前已在「${destination.displayName}」附近（距离不足 40 米）")
        }
        if (straightMeters > 2_500_000.0) {
            val km = (straightMeters / 1000.0).roundToInt()
            return@withContext RoutePlanResult.Failure(
                "当前定位距「${destination.displayName}」约 $km 公里（跨洲/过远无法驾车直达）。请在设备/模拟器定位设置中将位置调至荷兰附近，或输入您当前所在城市的目的地。"
            )
        }

        // 1. Try Google Directions API first if MAPS_API_KEY is available
        if (MapsConfig.isGoogleMapsConfigured) {
            planViaGoogleDirections(origin, originName, destination)?.let {
                return@withContext RoutePlanResult.Success(it, "Google Directions")
            }
        }

        // 2. Fallback to real OSRM driving route API (real road geometry + real maneuvers)
        planViaOsrm(origin, originName, destination)?.let {
            return@withContext RoutePlanResult.Success(it, "OSRM 真实路网")
        }

        RoutePlanResult.Failure("未能规划从「$originName」到「${destination.displayName}」的驾车路线，请检查网络连接或确认两点之间存在可通行道路。")
    }

    private fun normalizeCommonDestination(input: String): String {
        val lower = input.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ").trim()
        return when {
            lower == "utrecht central" || lower == "utrecht centraal" ||
                lower == "utrecht station" || lower == "乌得勒支中央车站" || lower == "乌得勒支车站" ->
                "Utrecht Centraal, Utrecht, Netherlands"
            lower == "dom tower" || lower == "domtoren" || lower == "乌得勒支大教堂" ->
                "Domtoren, Domplein, Utrecht, Netherlands"
            lower == "utrecht science park" || lower == "de uithof" ->
                "Utrecht Science Park, Utrecht, Netherlands"
            lower == "vredenburg" ->
                "Vredenburg, Utrecht, Netherlands"
            lower.contains("ruiterstede 12") ->
                "Ruiterstede 12, 3431 XL Nieuwegein, Netherlands"
            else -> input
        }
    }

    private fun geocodeViaGoogle(query: String): ResolvedPlace? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://maps.googleapis.com/maps/api/geocode/json?address=$encoded&key=${MapsConfig.apiKey}"
        val body = httpGet(url) ?: return@runCatching null
        val json = JSONObject(body)
        if (json.optString("status") != "OK") return@runCatching null
        val first = json.optJSONArray("results")?.optJSONObject(0) ?: return@runCatching null
        val loc = first.getJSONObject("geometry").getJSONObject("location")
        val formatted = first.optString("formatted_address").substringBefore(",").ifBlank { query }
        ResolvedPlace(
            displayName = formatted,
            point = GeoPoint(loc.getDouble("lat"), loc.getDouble("lng")),
        )
    }.getOrNull()

    private fun geocodeViaNominatim(query: String): ResolvedPlace? = runCatching {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://nominatim.openstreetmap.org/search?format=jsonv2&limit=1&q=$encoded"
        val body = httpGet(url) ?: return@runCatching null
        val arr = JSONArray(body)
        if (arr.length() == 0) return@runCatching null
        val first = arr.getJSONObject(0)
        val lat = first.getString("lat").toDouble()
        val lon = first.getString("lon").toDouble()
        val name = first.optString("name").takeIf { it.isNotBlank() }
            ?: first.optString("display_name").substringBefore(",").ifBlank { query }
        ResolvedPlace(displayName = name, point = GeoPoint(lat, lon))
    }.getOrNull()

    private fun planViaGoogleDirections(
        origin: GeoPoint,
        originName: String,
        destination: ResolvedPlace,
    ): DemoRoute? = runCatching {
        val url = "https://maps.googleapis.com/maps/api/directions/json" +
            "?origin=${origin.lat},${origin.lng}" +
            "&destination=${destination.point.lat},${destination.point.lng}" +
            "&mode=driving&language=zh-CN&key=${MapsConfig.apiKey}"
        val body = httpGet(url) ?: return@runCatching null
        val json = JSONObject(body)
        if (json.optString("status") != "OK") return@runCatching null

        val routeObj = json.getJSONArray("routes").getJSONObject(0)
        val overviewPolyline = routeObj.getJSONObject("overview_polyline").getString("points")
        val rawPoints = decodePolyline(overviewPolyline)
        if (rawPoints.size < 2) return@runCatching null
        val sampledPoints = downsamplePoints(rawPoints, maxPoints = 90)

        val leg = routeObj.getJSONArray("legs").getJSONObject(0)
        val totalDistMeters = leg.getJSONObject("distance").getInt("value").coerceAtLeast(100)
        val totalDurationSec = leg.getJSONObject("duration").getInt("value").coerceAtLeast(60)
        val stepsJson = leg.getJSONArray("steps")

        val navSteps = mutableListOf<NavStep>()
        val trafficLights = mutableListOf<TrafficLightNode>()
        val stepCount = stepsJson.length()
        val totalStepDist = (0 until stepCount)
            .sumOf { stepsJson.getJSONObject(it).getJSONObject("distance").optInt("value", 0).coerceAtLeast(1) }
            .coerceAtLeast(totalDistMeters)
            .toFloat()
        var cumulativeDist = 0f

        // Google Directions attaches `maneuver` to the START of each step (the turn taken to enter
        // step[k]). Our NavStep HUD represents the UPCOMING turn at the END of segment `i`, so
        // segment `i` must read its upcoming maneuver & target road from `stepsJson[i + 1]`.
        for (i in 0 until stepCount) {
            val s = stepsJson.getJSONObject(i)
            val rawStepDist = s.getJSONObject("distance").optInt("value", 0).coerceAtLeast(1)
            val startP = if (i == 0) 0f else (cumulativeDist / totalStepDist).coerceIn(0f, 0.995f)
            cumulativeDist += rawStepDist
            val isLast = i == stepCount - 1
            val endP = if (isLast) {
                1f
            } else {
                (cumulativeDist / totalStepDist).coerceIn((startP + 0.001f).coerceAtMost(0.999f), 0.999f)
            }

            val currentRawHtml = s.optString("html_instructions", "")
            val currentRoad = if (i == 0) {
                originName
            } else {
                extractRoadNameFromGoogleHtml(currentRawHtml, "当前路段")
            }

            val nextStepObj = if (!isLast) stepsJson.getJSONObject(i + 1) else null
            val nextRawHtml = nextStepObj?.optString("html_instructions", "").orEmpty()
            val nextPlainInstr = stripHtmlTags(nextRawHtml)
            val nextManeuverStr = nextStepObj?.optString("maneuver", "").orEmpty()
            val turnAngleDeg = if (nextStepObj != null) computeGoogleStepTurnAngle(s, nextStepObj) else null

            val turnType = if (isLast) {
                TurnType.ARRIVE
            } else {
                mapGoogleManeuver(nextManeuverStr, nextPlainInstr, turnAngleDeg)
            }
            val nextRoadTitle = if (isLast) {
                "目的地 · ${destination.displayName}"
            } else {
                extractRoadNameFromGoogleHtml(
                    rawHtml = nextRawHtml,
                    fallback = nextPlainInstr.take(22).ifBlank { destination.displayName },
                )
            }
            val detailInstr = if (isLast) {
                "到达目的地 ${destination.displayName}"
            } else {
                nextPlainInstr.ifBlank { "${turnType.label}进入 $nextRoadTitle" }
            }

            navSteps.add(
                NavStep(
                    index = i,
                    startProgress = startP,
                    endProgress = endP,
                    turnType = turnType,
                    roadName = currentRoad,
                    nextRoadName = nextRoadTitle,
                    distanceMeters = rawStepDist,
                    speedLimitKmh = inferSpeedLimit(rawStepDist),
                    // Start with side-only guidance (never fabricate 4 lanes); Overpass enriches with real OSM lane count
                    laneGuidance = buildSideOnlyLaneGuidance(turnType),
                    detailInstruction = detailInstr,
                )
            )

            // Fallback intersection markers at the end of segment `i` (up to 6) if Overpass is empty
            if (!isLast && trafficLights.size < 6 && turnType != TurnType.STRAIGHT) {
                val endLoc = s.getJSONObject("end_location")
                trafficLights.add(
                    TrafficLightNode(
                        id = "live_tl_$i",
                        name = nextRoadTitle.take(16).ifBlank { "前方路口" },
                        position = GeoPoint(endLoc.getDouble("lat"), endLoc.getDouble("lng")),
                        routeProgress = endP.coerceIn(0.05f, 0.96f),
                        redSeconds = 0,
                        greenSeconds = 0,
                        hasLiveCountdown = false,
                    )
                )
            }
        }

        buildFinalRoute(
            id = "live_${destination.displayName.hashCode()}_${System.currentTimeMillis()}",
            originName = originName,
            destName = destination.displayName,
            totalDistMeters = totalDistMeters,
            totalDurationSec = totalDurationSec,
            waypoints = sampledPoints,
            steps = navSteps,
            lights = trafficLights,
            providerBadge = "实时路线",
        )
    }.getOrNull()

    private fun planViaOsrm(
        origin: GeoPoint,
        originName: String,
        destination: ResolvedPlace,
    ): DemoRoute? = runCatching {
        val url = "https://router.project-osrm.org/route/v1/driving/" +
            "${origin.lng},${origin.lat};${destination.point.lng},${destination.point.lat}" +
            "?overview=full&geometries=polyline&steps=true"
        val body = httpGet(url) ?: return@runCatching null
        val json = JSONObject(body)
        if (json.optString("code") != "Ok") return@runCatching null

        val routeObj = json.getJSONArray("routes").getJSONObject(0)
        val rawPoints = decodePolyline(routeObj.getString("geometry"))
        if (rawPoints.size < 2) return@runCatching null
        val sampledPoints = downsamplePoints(rawPoints, maxPoints = 90)

        val totalDistMeters = routeObj.getDouble("distance").roundToInt().coerceAtLeast(100)
        val totalDurationSec = routeObj.getDouble("duration").roundToInt().coerceAtLeast(60)
        val leg = routeObj.getJSONArray("legs").getJSONObject(0)
        val stepsJson = leg.getJSONArray("steps")

        val navSteps = mutableListOf<NavStep>()
        val trafficLights = mutableListOf<TrafficLightNode>()
        val verifiedLaneStepIndices = mutableSetOf<Int>()
        val rawCount = stepsJson.length()
        val hasTrailingArrive = rawCount >= 2 &&
            stepsJson.getJSONObject(rawCount - 1)
                .optJSONObject("maneuver")
                ?.optString("type", "")
                .equals("arrive", ignoreCase = true)
        val drivingStepCount = if (hasTrailingArrive) rawCount - 1 else rawCount
        val totalStepDist = (0 until drivingStepCount)
            .sumOf { stepsJson.getJSONObject(it).optDouble("distance", 0.0).coerceAtLeast(0.0) }
            .coerceAtLeast(1.0)
        var cumulativeDist = 0.0

        // OSRM attaches `maneuver` to the START of each step:
        // - steps[0].maneuver is `depart` (its modifier is computed relative to bearing_before=0,
        //   NOT the upcoming turn!).
        // - steps[i + 1].maneuver is the REAL intersection turn executed at the END of steps[i].
        // - steps[i + 1].intersections[0].lanes contains the REAL approach turn lanes when OSM has turn:lanes.
        // - steps[rawCount - 1] is the 0-meter `arrive` maneuver at the end of the final segment.
        for (i in 0 until drivingStepCount) {
            val s = stepsJson.getJSONObject(i)
            val rawStepDist = s.optDouble("distance", 0.0).coerceAtLeast(0.0)
            val startP = if (i == 0) 0f else (cumulativeDist / totalStepDist).toFloat().coerceIn(0f, 0.995f)
            cumulativeDist += rawStepDist
            val isLastDriving = i == drivingStepCount - 1
            val endP = if (isLastDriving) {
                1f
            } else {
                (cumulativeDist / totalStepDist).toFloat().coerceIn((startP + 0.001f).coerceAtMost(0.999f), 0.999f)
            }

            val nextStepObj = if (i + 1 < rawCount) stepsJson.getJSONObject(i + 1) else null
            val nextManeuver = nextStepObj?.optJSONObject("maneuver")
            val nextMType = nextManeuver?.optString("type", "").orEmpty()
            val nextModifier = nextManeuver?.optString("modifier", "").orEmpty()
            val nextBearingBefore = nextManeuver?.optInt("bearing_before", -1) ?: -1
            val nextBearingAfter = nextManeuver?.optInt("bearing_after", -1) ?: -1

            val isArrivalAtEnd = isLastDriving || nextMType.equals("arrive", ignoreCase = true)
            val turnType = if (isArrivalAtEnd) {
                TurnType.ARRIVE
            } else {
                mapOsrmManeuver(
                    type = nextMType,
                    modifier = nextModifier,
                    bearingBefore = nextBearingBefore,
                    bearingAfter = nextBearingAfter,
                )
            }

            val currentRoad = s.optString("name", "").ifBlank { if (i == 0) originName else "当前道路" }
            val nextRoad = if (isArrivalAtEnd) {
                "目的地 · ${destination.displayName}"
            } else {
                nextStepObj?.optString("name", "")?.takeIf { it.isNotBlank() } ?: destination.displayName
            }
            val displayDistMeters = rawStepDist.roundToInt().coerceAtLeast(1)

            val osrmLaneResult = if (isArrivalAtEnd) {
                OsmLaneLookupResult(hasRealData = true, guidance = null)
            } else {
                parseOsrmIntersectionLanes(nextStepObj, turnType)
            }
            if (osrmLaneResult.hasRealData) {
                verifiedLaneStepIndices.add(i)
            }
            val initialLaneGuidance = if (osrmLaneResult.hasRealData) {
                osrmLaneResult.guidance
            } else {
                buildSideOnlyLaneGuidance(turnType)
            }

            navSteps.add(
                NavStep(
                    index = i,
                    startProgress = startP,
                    endProgress = endP,
                    turnType = turnType,
                    roadName = currentRoad,
                    nextRoadName = nextRoad,
                    distanceMeters = displayDistMeters,
                    speedLimitKmh = inferSpeedLimit(displayDistMeters),
                    laneGuidance = initialLaneGuidance,
                    detailInstruction = if (isArrivalAtEnd) {
                        "到达目的地 ${destination.displayName}"
                    } else {
                        "${turnType.label}进入 $nextRoad"
                    },
                )
            )

            // Fallback intersection marker at the END of segment `i` (= nextManeuver.location)
            if (!isArrivalAtEnd && trafficLights.size < 6 && turnType != TurnType.STRAIGHT) {
                val loc = nextManeuver?.optJSONArray("location")
                if (loc != null && loc.length() >= 2) {
                    trafficLights.add(
                        TrafficLightNode(
                            id = "osrm_tl_$i",
                            name = nextRoad.take(18),
                            position = GeoPoint(loc.getDouble(1), loc.getDouble(0)),
                            routeProgress = endP.coerceIn(0.05f, 0.96f),
                            redSeconds = 0,
                            greenSeconds = 0,
                            hasLiveCountdown = false,
                        )
                    )
                }
            }
        }

        buildFinalRoute(
            id = "osrm_${destination.displayName.hashCode()}_${System.currentTimeMillis()}",
            originName = originName,
            destName = destination.displayName,
            totalDistMeters = totalDistMeters,
            totalDurationSec = totalDurationSec,
            waypoints = sampledPoints,
            steps = navSteps,
            lights = trafficLights,
            providerBadge = "实时路线",
            verifiedLaneStepIndices = verifiedLaneStepIndices,
        )
    }.getOrNull()

    private data class OsmLaneLookupResult(
        val hasRealData: Boolean,
        val guidance: LaneGuidance?,
    )

    private data class StepLaneProbe(
        val stepIndex: Int,
        val turnType: TurnType,
        val approachPoint: GeoPoint,
        val approachBearingDeg: Double,
    )

    private data class OsmRoadFeaturesResult(
        val lights: List<TrafficLightNode>,
        val cameras: List<CameraAlert>,
        val laneOverrides: Map<Int, LaneGuidance?>,
    )

    private fun buildFinalRoute(
        id: String,
        originName: String,
        destName: String,
        totalDistMeters: Int,
        totalDurationSec: Int,
        waypoints: List<GeoPoint>,
        steps: List<NavStep>,
        lights: List<TrafficLightNode>,
        providerBadge: String,
        verifiedLaneStepIndices: Set<Int> = emptySet(),
    ): DemoRoute {
        val baseSteps = if (steps.isEmpty()) {
            listOf(
                NavStep(
                    index = 0,
                    startProgress = 0f,
                    endProgress = 1f,
                    turnType = TurnType.ARRIVE,
                    roadName = originName,
                    nextRoadName = "目的地 · $destName",
                    distanceMeters = totalDistMeters,
                    speedLimitKmh = 50,
                    laneGuidance = null,
                )
            )
        } else {
            steps
        }

        // Build approach probes (~20m before each turning intersection) for steps lacking OSRM lane data
        val safeTotalF = totalDistMeters.coerceAtLeast(100).toFloat()
        val laneProbes = baseSteps
            .filter {
                it.index !in verifiedLaneStepIndices &&
                    it.turnType != TurnType.ARRIVE &&
                    it.turnType != TurnType.STRAIGHT
            }
            .take(12)
            .map { step ->
                val backOffset = (22f / safeTotalF).coerceAtMost((step.endProgress - step.startProgress) * 0.45f)
                val probeP = (step.endProgress - backOffset).coerceIn(step.startProgress, step.endProgress)
                val (pt, bearing) = DemoRoutesCatalog.interpolate(waypoints, probeP)
                StepLaneProbe(
                    stepIndex = step.index,
                    turnType = step.turnType,
                    approachPoint = pt,
                    approachBearingDeg = bearing.toDouble(),
                )
            }

        // Fetch real-world traffic signals, speed cameras, and actual road lane counts/turn:lanes in one Overpass query
        val osmFeatures = fetchRealRoadFeatures(waypoints, totalDistMeters, laneProbes)
        val safeSteps = if (osmFeatures.laneOverrides.isNotEmpty()) {
            baseSteps.map { step ->
                if (osmFeatures.laneOverrides.containsKey(step.index)) {
                    step.copy(laneGuidance = osmFeatures.laneOverrides[step.index])
                } else {
                    step
                }
            }
        } else {
            baseSteps
        }

        // Prefer real OSM traffic signal nodes; if Overpass is unreachable/empty, fall back to
        // real turn intersections from the routing steps (still marked hasLiveCountdown = false).
        val safeLights = if (osmFeatures.lights.isNotEmpty()) {
            osmFeatures.lights
        } else {
            lights.map { it.copy(hasLiveCountdown = false) }
        }

        // Only include verified speed cameras returned by map data — never fabricate fake cameras.
        val cameras = osmFeatures.cameras

        val segCount = (waypoints.size - 1).coerceAtLeast(1)
        val segLevels = List(segCount) { idx ->
            when {
                idx % 9 == 4 -> TrafficLevel.SLOW
                else -> TrafficLevel.SMOOTH
            }
        }

        val laneChanges = safeSteps.count {
            it.turnType != TurnType.STRAIGHT && it.turnType != TurnType.ARRIVE
        }.coerceAtLeast(1)

        val subtitleParts = buildList {
            add("实时路网规划")
            if (safeLights.isNotEmpty()) add("地图红绿灯 ${safeLights.size} 处")
            if (cameras.isNotEmpty()) add("测速探头 ${cameras.size} 处")
        }

        return DemoRoute(
            id = id,
            title = "$originName → $destName",
            subtitle = subtitleParts.joinToString(" · "),
            originName = originName,
            destName = destName,
            distanceKm = (totalDistMeters / 1000f).coerceAtLeast(0.1f),
            durationMinutes = (totalDurationSec / 60f).roundToInt().coerceAtLeast(1),
            trafficLightCount = safeLights.size,
            laneChangeCount = laneChanges,
            congestionTag = providerBadge,
            waypoints = waypoints,
            trafficLights = safeLights,
            cameras = cameras,
            steps = safeSteps,
            segmentLevels = segLevels,
        )
    }

    /**
     * Queries OpenStreetMap Overpass API in one request for:
     * 1) Real traffic signals (`highway=traffic_signals`)
     * 2) Real speed cameras (`highway=speed_camera` / `enforcement=maxspeed`)
     * 3) Real road lane counts & turn lanes (`lanes`, `lanes:forward/backward`, `turn:lanes*`) at maneuver approaches.
     */
    private fun fetchRealRoadFeatures(
        waypoints: List<GeoPoint>,
        totalDistMeters: Int,
        laneProbes: List<StepLaneProbe> = emptyList(),
    ): OsmRoadFeaturesResult {
        val emptyResult = OsmRoadFeaturesResult(emptyList(), emptyList(), emptyMap())
        if (waypoints.size < 2) return emptyResult

        // Cap query window on very long trips to the first ~25km segment so Overpass responds rapidly.
        val queryPoints = run {
            var acc = 0.0
            val out = mutableListOf(waypoints.first())
            for (i in 1 until waypoints.size) {
                acc += DemoRoutesCatalog.haversineMeters(waypoints[i - 1], waypoints[i])
                out.add(waypoints[i])
                if (acc >= 25_000.0) break
            }
            out
        }

        var minLat = Double.MAX_VALUE
        var maxLat = -Double.MAX_VALUE
        var minLng = Double.MAX_VALUE
        var maxLng = -Double.MAX_VALUE
        for (p in queryPoints) {
            if (p.lat < minLat) minLat = p.lat
            if (p.lat > maxLat) maxLat = p.lat
            if (p.lng < minLng) minLng = p.lng
            if (p.lng > maxLng) maxLng = p.lng
        }
        val margin = 0.0018
        val s = minLat - margin
        val w = minLng - margin
        val n = maxLat + margin
        val e = maxLng + margin
        if ((n - s) > 0.65 || (e - w) > 0.65) {
            return emptyResult
        }

        val bbox = String.format(Locale.US, "%.5f,%.5f,%.5f,%.5f", s, w, n, e)
        val wayQueryBlock = if (laneProbes.isNotEmpty()) {
            val roadFilter = "^(motorway|trunk|primary|secondary|tertiary|unclassified|residential|living_street|service|motorway_link|trunk_link|primary_link|secondary_link|tertiary_link)$"
            val aroundClauses = laneProbes.joinToString("") { probe ->
                val latStr = String.format(Locale.US, "%.5f", probe.approachPoint.lat)
                val lngStr = String.format(Locale.US, "%.5f", probe.approachPoint.lng)
                "way(around:24,$latStr,$lngStr)[\"highway\"~\"$roadFilter\"];"
            }
            "($aroundClauses);out tags geom;"
        } else {
            ""
        }
        val ql = "[out:json][timeout:6];(" +
            "node[\"highway\"=\"traffic_signals\"]($bbox);" +
            "node[\"highway\"=\"speed_camera\"]($bbox);" +
            "node[\"enforcement\"=\"maxspeed\"]($bbox);" +
            ");out body;$wayQueryBlock"
        val encoded = URLEncoder.encode(ql, "UTF-8")

        val endpoints = listOf(
            "https://overpass-api.de/api/interpreter?data=$encoded",
            "https://overpass.kumi.systems/api/interpreter?data=$encoded",
        )
        val body = endpoints.firstNotNullOfOrNull { httpGet(it, timeoutMs = 6000) }
            ?: return emptyResult

        val rawLights = mutableListOf<TrafficLightNode>()
        val rawCameras = mutableListOf<CameraAlert>()
        val candidateWays = mutableListOf<Pair<List<GeoPoint>, JSONObject>>()

        runCatching {
            val elements = JSONObject(body).optJSONArray("elements") ?: return@runCatching
            val safeTotal = totalDistMeters.coerceAtLeast(100).toFloat()

            for (i in 0 until elements.length()) {
                val el = elements.optJSONObject(i) ?: continue
                val elType = el.optString("type")
                val tags = el.optJSONObject("tags") ?: continue

                if (elType == "way") {
                    val geomArr = el.optJSONArray("geometry") ?: continue
                    if (geomArr.length() < 2) continue
                    val wayPts = ArrayList<GeoPoint>(geomArr.length())
                    for (g in 0 until geomArr.length()) {
                        val gp = geomArr.optJSONObject(g) ?: continue
                        val gLat = gp.optDouble("lat", Double.NaN)
                        val gLon = gp.optDouble("lon", Double.NaN)
                        if (!gLat.isNaN() && !gLon.isNaN()) {
                            wayPts.add(GeoPoint(gLat, gLon))
                        }
                    }
                    if (wayPts.size >= 2) {
                        candidateWays.add(wayPts to tags)
                    }
                    continue
                }

                if (elType != "node") continue
                val lat = el.optDouble("lat", Double.NaN)
                val lon = el.optDouble("lon", Double.NaN)
                if (lat.isNaN() || lon.isNaN()) continue
                val nodeId = el.optLong("id", i.toLong())
                val pt = GeoPoint(lat, lon)
                val proj = DemoRoutesCatalog.projectPointOnPolyline(pt, waypoints)
                if (proj.progress <= 0.01f || proj.progress >= 0.99f) continue

                val highway = tags.optString("highway")
                val enforcement = tags.optString("enforcement")

                if (highway == "speed_camera" || enforcement == "maxspeed") {
                    if (proj.distanceFromRouteMeters <= 35.0) {
                        val maxSpeedRaw = tags.optString("maxspeed")
                        val parsedLimit = Regex("\\d+").find(maxSpeedRaw)?.value?.toIntOrNull()
                        val limitKmh = (parsedLimit ?: inferSpeedLimit(totalDistMeters / 4)).coerceIn(20, 130)
                        val camName = tags.optString("name").ifBlank { "实景测速探头" }
                        rawCameras.add(
                            CameraAlert(
                                id = "osm_cam_$nodeId",
                                routeProgress = proj.progress,
                                title = if (parsedLimit != null) "测速探头 · 限速$limitKmh" else camName,
                                speedLimitKmh = limitKmh,
                                description = if (parsedLimit != null) {
                                    "地图实测测速点，限速 ${limitKmh} km/h"
                                } else {
                                    "地图标注测速探头，请注意控制车速"
                                },
                                position = pt,
                            )
                        )
                    }
                } else if (highway == "traffic_signals") {
                    if (proj.distanceFromRouteMeters <= 28.0) {
                        val intersectionName = tags.optString("name").ifBlank { "前方信号灯路口" }
                        rawLights.add(
                            TrafficLightNode(
                                id = "osm_tl_$nodeId",
                                name = intersectionName,
                                position = pt,
                                routeProgress = proj.progress,
                                redSeconds = 0,
                                greenSeconds = 0,
                                hasLiveCountdown = false,
                            )
                        )
                    }
                }
            }

            // Sort along route and deduplicate nearby nodes belonging to the same intersection / gantry
            rawLights.sortBy { it.routeProgress }
            rawCameras.sortBy { it.routeProgress }

            val dedupedLights = mutableListOf<TrafficLightNode>()
            for (light in rawLights) {
                val prev = dedupedLights.lastOrNull()
                if (prev == null || (light.routeProgress - prev.routeProgress) * safeTotal >= 48f) {
                    dedupedLights.add(light)
                }
            }

            val dedupedCameras = mutableListOf<CameraAlert>()
            for (cam in rawCameras) {
                val prev = dedupedCameras.lastOrNull()
                if (prev == null || (cam.routeProgress - prev.routeProgress) * safeTotal >= 65f) {
                    dedupedCameras.add(cam)
                }
            }

            // Resolve actual OSM lane guidance for each probed maneuver approach
            val laneOverrides = mutableMapOf<Int, LaneGuidance?>()
            if (candidateWays.isNotEmpty() && laneProbes.isNotEmpty()) {
                for (probe in laneProbes) {
                    val matched = matchBestOsmWayForProbe(probe, candidateWays) ?: continue
                    val (tags, isForward) = matched
                    val resolved = buildLaneGuidanceFromOsmWayTags(tags, probe.turnType, isForward)
                    if (resolved.hasRealData) {
                        laneOverrides[probe.stepIndex] = resolved.guidance
                    }
                }
            }

            return OsmRoadFeaturesResult(
                lights = dedupedLights.take(24),
                cameras = dedupedCameras.take(16),
                laneOverrides = laneOverrides,
            )
        }

        return emptyResult
    }

    private fun mapGoogleManeuver(
        maneuver: String,
        plainInstruction: String = "",
        turnAngleDeg: Double? = null,
    ): TurnType = when (maneuver.lowercase(Locale.ROOT)) {
        "turn-left", "turn-sharp-left" -> TurnType.LEFT
        "turn-right", "turn-sharp-right" -> TurnType.RIGHT
        "turn-slight-left", "keep-left", "fork-left" -> TurnType.SLIGHT_LEFT
        "turn-slight-right", "keep-right", "fork-right" -> TurnType.SLIGHT_RIGHT
        "uturn-left", "uturn-right" -> TurnType.U_TURN
        "ramp-right", "roundabout-right" -> TurnType.EXIT_RIGHT
        "ramp-left" -> TurnType.MERGE_LEFT
        "roundabout-left" -> TurnType.LEFT
        "merge" -> {
            val lower = plainInstruction.lowercase(Locale.ROOT)
            when {
                lower.contains("右") || lower.contains("right") -> TurnType.MERGE_RIGHT
                lower.contains("左") || lower.contains("left") -> TurnType.MERGE_LEFT
                turnAngleDeg != null && turnAngleDeg > 12.0 -> TurnType.MERGE_RIGHT
                turnAngleDeg != null && turnAngleDeg < -12.0 -> TurnType.MERGE_LEFT
                else -> TurnType.MERGE_RIGHT
            }
        }
        "straight" -> TurnType.STRAIGHT
        else -> {
            val lower = plainInstruction.lowercase(Locale.ROOT)
            when {
                lower.contains("掉头") || lower.contains("u-turn") -> TurnType.U_TURN
                lower.contains("向右微转") || lower.contains("稍向右") || lower.contains("靠右") ||
                    lower.contains("slight right") || lower.contains("keep right") -> TurnType.SLIGHT_RIGHT
                lower.contains("向左微转") || lower.contains("稍向左") || lower.contains("靠左") ||
                    lower.contains("slight left") || lower.contains("keep left") -> TurnType.SLIGHT_LEFT
                lower.contains("右转") || lower.contains("turn right") -> TurnType.RIGHT
                lower.contains("左转") || lower.contains("turn left") -> TurnType.LEFT
                turnAngleDeg != null -> classifyTurnFromSignedAngle(turnAngleDeg)
                else -> TurnType.STRAIGHT
            }
        }
    }

    private fun mapOsrmManeuver(
        type: String,
        modifier: String,
        bearingBefore: Int = -1,
        bearingAfter: Int = -1,
    ): TurnType {
        val t = type.lowercase(Locale.ROOT)
        val m = modifier.lowercase(Locale.ROOT)
        val angleDelta = if (bearingBefore in 0..359 && bearingAfter in 0..359) {
            signedAngleDeltaDeg(bearingBefore.toDouble(), bearingAfter.toDouble())
        } else {
            null
        }
        return when (t) {
            "arrive" -> TurnType.ARRIVE
            "depart" -> TurnType.STRAIGHT
            "off ramp" -> when {
                m.contains("left") -> TurnType.SLIGHT_LEFT
                m.contains("right") -> TurnType.EXIT_RIGHT
                angleDelta != null && angleDelta < -12.0 -> TurnType.SLIGHT_LEFT
                else -> TurnType.EXIT_RIGHT
            }
            "roundabout", "rotary", "roundabout turn", "exit roundabout", "exit rotary" -> when {
                m == "uturn" -> TurnType.U_TURN
                m == "left" || m == "sharp left" -> TurnType.LEFT
                m == "slight left" -> TurnType.SLIGHT_LEFT
                m == "straight" -> TurnType.STRAIGHT
                else -> TurnType.EXIT_RIGHT
            }
            "merge", "on ramp" -> when {
                m.contains("left") -> TurnType.MERGE_LEFT
                m.contains("right") -> TurnType.MERGE_RIGHT
                angleDelta != null && angleDelta < -12.0 -> TurnType.MERGE_LEFT
                angleDelta != null && angleDelta > 12.0 -> TurnType.MERGE_RIGHT
                else -> TurnType.MERGE_RIGHT
            }
            else -> when {
                m == "uturn" -> TurnType.U_TURN
                m == "left" || m == "sharp left" -> TurnType.LEFT
                m == "right" || m == "sharp right" -> TurnType.RIGHT
                m == "slight left" -> TurnType.SLIGHT_LEFT
                m == "slight right" -> TurnType.SLIGHT_RIGHT
                m == "straight" -> TurnType.STRAIGHT
                angleDelta != null -> classifyTurnFromSignedAngle(angleDelta)
                else -> TurnType.STRAIGHT
            }
        }
    }

    private fun signedAngleDeltaDeg(bearingBefore: Double, bearingAfter: Double): Double {
        return (((bearingAfter - bearingBefore) % 360.0) + 540.0) % 360.0 - 180.0
    }

    private fun classifyTurnFromSignedAngle(signedDeltaDeg: Double): TurnType = when {
        abs(signedDeltaDeg) >= 155.0 -> TurnType.U_TURN
        signedDeltaDeg >= 42.0 -> TurnType.RIGHT
        signedDeltaDeg <= -42.0 -> TurnType.LEFT
        signedDeltaDeg >= 16.0 -> TurnType.SLIGHT_RIGHT
        signedDeltaDeg <= -16.0 -> TurnType.SLIGHT_LEFT
        else -> TurnType.STRAIGHT
    }

    private fun computeGoogleStepTurnAngle(currentStep: JSONObject, nextStep: JSONObject): Double? {
        val prevPts = currentStep.optJSONObject("polyline")?.optString("points")
            ?.takeIf { it.isNotBlank() }?.let { decodePolyline(it) }
        val nextPts = nextStep.optJSONObject("polyline")?.optString("points")
            ?.takeIf { it.isNotBlank() }?.let { decodePolyline(it) }
        if (prevPts == null || prevPts.size < 2 || nextPts == null || nextPts.size < 2) return null
        val bBefore = bearingDegreesBetween(prevPts[prevPts.lastIndex - 1], prevPts.last())
        val bAfter = bearingDegreesBetween(nextPts.first(), nextPts[1])
        return signedAngleDeltaDeg(bBefore, bAfter)
    }

    private fun bearingDegreesBetween(from: GeoPoint, to: GeoPoint): Double {
        val lat1 = from.lat * PI / 180.0
        val lat2 = to.lat * PI / 180.0
        val dLng = (to.lng - from.lng) * PI / 180.0
        val y = sin(dLng) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLng)
        return ((atan2(y, x) * 180.0 / PI) + 360.0) % 360.0
    }

    private fun stripHtmlTags(rawHtml: String): String = rawHtml
        .replace(Regex("<[^>]*>"), " ")
        .replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun extractRoadNameFromGoogleHtml(rawHtml: String, fallback: String): String {
        val boldMatches = Regex("<b>(.*?)</b>", RegexOption.IGNORE_CASE)
            .findAll(rawHtml)
            .map { stripHtmlTags(it.groupValues[1]) }
            .filter { token ->
                val lower = token.lowercase(Locale.ROOT)
                token.isNotBlank() &&
                    lower !in setOf("左", "右", "东", "南", "西", "北", "东北", "东南", "西北", "西南",
                        "left", "right", "north", "south", "east", "west", "northeast", "northwest",
                        "southeast", "southwest")
            }
            .toList()
        return boldMatches.lastOrNull()?.take(24) ?: fallback
    }

    /**
     * Extracts real turn-lane data from OSRM `nextStep.intersections[0].lanes` (sourced from OSM `turn:lanes`).
     */
    private fun parseOsrmIntersectionLanes(
        nextStepObj: JSONObject?,
        turnType: TurnType,
    ): OsmLaneLookupResult {
        val intersections = nextStepObj?.optJSONArray("intersections")
            ?: return OsmLaneLookupResult(hasRealData = false, guidance = null)
        val firstInter = intersections.optJSONObject(0)
            ?: return OsmLaneLookupResult(hasRealData = false, guidance = null)
        val lanesArr = firstInter.optJSONArray("lanes")
            ?: return OsmLaneLookupResult(hasRealData = false, guidance = null)
        val laneCount = lanesArr.length()
        if (laneCount == 0) return OsmLaneLookupResult(hasRealData = false, guidance = null)

        val cappedCount = laneCount.coerceAtMost(6)
        val lanes = ArrayList<LaneInfo>(cappedCount)
        for (idx in 0 until cappedCount) {
            val lObj = lanesArr.optJSONObject(idx) ?: continue
            val valid = lObj.optBoolean("valid", false)
            val indArr = lObj.optJSONArray("indications")
            val indications = buildList {
                if (indArr != null) {
                    for (j in 0 until indArr.length()) {
                        add(indArr.optString(j, "").lowercase(Locale.ROOT))
                    }
                }
            }
            val dirs = mapIndicationsToLaneDirections(indications)
            val recDir = if (valid) pickRecommendedDirection(dirs, turnType) else null
            lanes.add(
                LaneInfo(
                    index = idx + 1,
                    directions = dirs,
                    isRecommended = valid,
                    recommendedDirection = recDir,
                )
            )
        }
        return OsmLaneLookupResult(
            hasRealData = true,
            guidance = createLaneGuidanceFromLanes(lanes, turnType),
        )
    }

    private fun matchBestOsmWayForProbe(
        probe: StepLaneProbe,
        ways: List<Pair<List<GeoPoint>, JSONObject>>,
    ): Pair<JSONObject, Boolean>? {
        var bestScore = Double.MAX_VALUE
        var bestTags: JSONObject? = null
        var bestIsForward = true

        for ((pts, tags) in ways) {
            val proj = DemoRoutesCatalog.projectPointOnPolyline(probe.approachPoint, pts)
            if (proj.distanceFromRouteMeters > 26.0) continue

            val diffForward = abs(signedAngleDeltaDeg(probe.approachBearingDeg, proj.segmentBearing.toDouble()))
            val diffBackward = abs(180.0 - diffForward)
            val alignmentDeg = minOf(diffForward, diffBackward)
            if (alignmentDeg > 55.0) continue

            val isForward = diffForward <= 90.0
            val oneway = tags.optString("oneway").lowercase(Locale.ROOT)
            val highway = tags.optString("highway").lowercase(Locale.ROOT)
            val isOnewayForward = oneway == "yes" || oneway == "true" || oneway == "1" ||
                highway == "motorway" || highway.endsWith("_link")
            val onewayPenalty = when {
                isOnewayForward && !isForward -> 80.0
                oneway == "-1" && isForward -> 80.0
                else -> 0.0
            }
            val hasLaneTagBonus = if (
                tags.has("turn:lanes") || tags.has("turn:lanes:forward") || tags.has("turn:lanes:backward") ||
                tags.has("lanes") || tags.has("lanes:forward") || tags.has("lanes:backward")
            ) -4.0 else 0.0

            val score = proj.distanceFromRouteMeters + alignmentDeg * 0.4 + onewayPenalty + hasLaneTagBonus
            if (score < bestScore) {
                bestScore = score
                bestTags = tags
                bestIsForward = isForward
            }
        }
        return bestTags?.let { it to bestIsForward }
    }

    private fun buildLaneGuidanceFromOsmWayTags(
        tags: JSONObject,
        turnType: TurnType,
        isForward: Boolean,
    ): OsmLaneLookupResult {
        val oneway = tags.optString("oneway").lowercase(Locale.ROOT)
        val highway = tags.optString("highway").lowercase(Locale.ROOT)
        val isOneWay = oneway == "yes" || oneway == "true" || oneway == "1" || oneway == "-1" ||
            highway == "motorway" || highway.endsWith("_link")

        // Priority 1: Explicit OSM turn:lanes tag (exact lane count + per-lane arrows)
        val turnLanesRaw = if (isOneWay) {
            tags.optString("turn:lanes").ifBlank { tags.optString("turn:lanes:forward") }
        } else {
            if (isForward) tags.optString("turn:lanes:forward") else tags.optString("turn:lanes:backward")
        }.trim()
        if (turnLanesRaw.isNotBlank()) {
            val parsed = parseOsmTurnLanesString(turnLanesRaw, turnType)
            if (parsed != null) {
                return OsmLaneLookupResult(hasRealData = true, guidance = parsed)
            }
        }

        // Priority 2: Explicit directional lane count (lanes:forward / lanes:backward / lanes)
        val directionalCount = if (isOneWay) {
            parsePositiveLaneInt(tags.optString("lanes"))
                ?: parsePositiveLaneInt(tags.optString("lanes:forward"))
        } else {
            val dirTag = if (isForward) tags.optString("lanes:forward") else tags.optString("lanes:backward")
            parsePositiveLaneInt(dirTag) ?: parsePositiveLaneInt(tags.optString("lanes"))?.let { total ->
                if (total <= 1) 1 else (total / 2).coerceAtLeast(1)
            }
        }
        if (directionalCount != null) {
            return OsmLaneLookupResult(
                hasRealData = true,
                guidance = buildLaneGuidanceForCount(turnType, directionalCount),
            )
        }

        // Priority 3: Narrow single-lane road classes (service/living_street/track)
        if (highway in setOf("service", "living_street", "track")) {
            return OsmLaneLookupResult(hasRealData = true, guidance = null)
        }

        return OsmLaneLookupResult(hasRealData = false, guidance = null)
    }

    private fun parseOsmTurnLanesString(raw: String, turnType: TurnType): LaneGuidance? {
        val parts = raw.split('|').take(6)
        if (parts.isEmpty()) return null
        if (parts.size == 1) return null // single lane

        val lanes = parts.mapIndexed { idx, slot ->
            val indications = slot.split(';')
                .map { it.trim().lowercase(Locale.ROOT).replace('_', ' ') }
                .filter { it.isNotBlank() }
            val dirs = mapIndicationsToLaneDirections(indications)
            val matches = laneIndicationsMatchTurn(indications, turnType)
            LaneInfo(
                index = idx + 1,
                directions = dirs,
                isRecommended = matches,
                recommendedDirection = if (matches) pickRecommendedDirection(dirs, turnType) else null,
            )
        }
        return createLaneGuidanceFromLanes(lanes, turnType)
    }

    private fun parsePositiveLaneInt(raw: String): Int? =
        Regex("\\d+").find(raw)?.value?.toIntOrNull()?.takeIf { it in 1..12 }

    private fun mapIndicationsToLaneDirections(indications: List<String>): List<LaneDirection> {
        val hasLeft = indications.any { it.contains("left") }
        val hasRight = indications.any { it.contains("right") }
        val hasStraight = indications.any { it == "straight" || it == "through" || it == "none" }
        val hasUTurn = indications.any { it.contains("uturn") || it == "reverse" }

        if (hasStraight && hasLeft && !hasRight && !hasUTurn) return listOf(LaneDirection.STRAIGHT_LEFT)
        if (hasStraight && hasRight && !hasLeft && !hasUTurn) return listOf(LaneDirection.STRAIGHT_RIGHT)

        val out = mutableListOf<LaneDirection>()
        if (hasUTurn) out.add(LaneDirection.U_TURN)
        if (hasLeft) out.add(LaneDirection.LEFT)
        if (hasStraight) out.add(LaneDirection.STRAIGHT)
        if (hasRight) out.add(LaneDirection.RIGHT)
        return out.ifEmpty { listOf(LaneDirection.STRAIGHT) }
    }

    private fun laneIndicationsMatchTurn(indications: List<String>, turnType: TurnType): Boolean = when (turnType) {
        TurnType.RIGHT, TurnType.SLIGHT_RIGHT, TurnType.EXIT_RIGHT, TurnType.MERGE_RIGHT ->
            indications.any { it.contains("right") || it == "merge to right" }
        TurnType.LEFT, TurnType.SLIGHT_LEFT, TurnType.MERGE_LEFT ->
            indications.any { it.contains("left") || it == "merge to left" }
        TurnType.U_TURN ->
            indications.any { it.contains("uturn") || it == "reverse" || it == "left" }
        TurnType.STRAIGHT, TurnType.ARRIVE ->
            indications.isEmpty() || indications.any { it == "straight" || it == "through" || it == "none" }
    }

    private fun pickRecommendedDirection(dirs: List<LaneDirection>, turnType: TurnType): LaneDirection? {
        if (dirs.size <= 1) return null
        val target = when (turnType) {
            TurnType.LEFT, TurnType.SLIGHT_LEFT, TurnType.MERGE_LEFT -> LaneDirection.LEFT
            TurnType.RIGHT, TurnType.SLIGHT_RIGHT, TurnType.EXIT_RIGHT, TurnType.MERGE_RIGHT -> LaneDirection.RIGHT
            TurnType.U_TURN -> LaneDirection.U_TURN
            TurnType.STRAIGHT, TurnType.ARRIVE -> LaneDirection.STRAIGHT
        }
        return dirs.firstOrNull { it == target }
    }

    /**
     * Converts actual per-lane info into natural Chinese lane guidance scaled to the real lane count:
     * - 1 lane: null (no lane change needed)
     * - 2 lanes: "右侧车道" / "左侧车道" (speaks "走右侧车道" / "走左侧车道")
     * - 3 lanes: "最右侧车道" / "中间车道" / "最左侧车道" or "右侧第2、3车道"
     * - 4+ lanes: "靠右侧第3、4车道" / "靠左侧第1、2车道" etc.
     */
    private fun createLaneGuidanceFromLanes(lanes: List<LaneInfo>, turnType: TurnType): LaneGuidance? {
        val n = lanes.size
        if (n <= 1) return null

        val rec = lanes.filter { it.isRecommended }.map { it.index }
        if (rec.isEmpty()) {
            return buildLaneGuidanceForCount(turnType, n)
        }
        if (rec.size == n) {
            if (turnType == TurnType.STRAIGHT || turnType == TurnType.ARRIVE) return null
            return LaneGuidance(
                lanes = lanes,
                sideHint = "任意车道",
                laneNumbersText = "",
                actionSummary = turnType.label,
            )
        }

        val (sideHint, numbersText) = when (n) {
            2 -> when (rec.first()) {
                1 -> "左侧车道" to ""
                else -> "右侧车道" to ""
            }

            3 -> when (rec) {
                listOf(1) -> "最左侧车道" to ""
                listOf(2) -> "中间车道" to ""
                listOf(3) -> "最右侧车道" to ""
                listOf(1, 2) -> "左侧" to "第1、2车道"
                listOf(2, 3) -> "右侧" to "第2、3车道"
                else -> "" to "第${rec.joinToString("、")}车道"
            }

            else -> {
                val nums = "第${rec.joinToString("、")}车道"
                when {
                    rec == listOf(1) -> "靠最左侧" to nums
                    rec == listOf(n) -> "靠最右侧" to nums
                    rec.first() == 1 -> "靠左侧" to nums
                    rec.last() == n -> "靠右侧" to nums
                    else -> "保持中间" to nums
                }
            }
        }

        return LaneGuidance(
            lanes = lanes,
            sideHint = sideHint,
            laneNumbersText = numbersText,
            actionSummary = if (turnType == TurnType.ARRIVE) "直行到达" else turnType.label,
        )
    }

    /**
     * Builds lane guidance accurately matching a known directional lane count (1..6+).
     */
    private fun buildLaneGuidanceForCount(turnType: TurnType, laneCount: Int): LaneGuidance? {
        if (laneCount <= 1) return null
        if (laneCount == 2) {
            return when (turnType) {
                TurnType.RIGHT, TurnType.SLIGHT_RIGHT, TurnType.EXIT_RIGHT, TurnType.MERGE_RIGHT -> LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.STRAIGHT_LEFT), false),
                        LaneInfo(2, listOf(LaneDirection.RIGHT), true, LaneDirection.RIGHT),
                    ),
                    sideHint = "右侧车道",
                    laneNumbersText = "",
                    actionSummary = turnType.label,
                )

                TurnType.LEFT, TurnType.SLIGHT_LEFT, TurnType.MERGE_LEFT -> LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.LEFT), true, LaneDirection.LEFT),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT_RIGHT), false),
                    ),
                    sideHint = "左侧车道",
                    laneNumbersText = "",
                    actionSummary = turnType.label,
                )

                TurnType.U_TURN -> LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.U_TURN, LaneDirection.LEFT), true, LaneDirection.U_TURN),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), false),
                    ),
                    sideHint = "左侧车道",
                    laneNumbersText = "",
                    actionSummary = "掉头",
                )

                TurnType.STRAIGHT, TurnType.ARRIVE -> null
            }
        }

        if (laneCount == 3) {
            return when (turnType) {
                TurnType.RIGHT, TurnType.SLIGHT_RIGHT, TurnType.EXIT_RIGHT, TurnType.MERGE_RIGHT -> LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.LEFT), false),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(3, listOf(LaneDirection.RIGHT), true, LaneDirection.RIGHT),
                    ),
                    sideHint = "最右侧车道",
                    laneNumbersText = "",
                    actionSummary = turnType.label,
                )

                TurnType.LEFT, TurnType.SLIGHT_LEFT, TurnType.MERGE_LEFT -> LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.LEFT), true, LaneDirection.LEFT),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(3, listOf(LaneDirection.RIGHT), false),
                    ),
                    sideHint = "最左侧车道",
                    laneNumbersText = "",
                    actionSummary = turnType.label,
                )

                TurnType.U_TURN -> LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.U_TURN, LaneDirection.LEFT), true, LaneDirection.U_TURN),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), false),
                        LaneInfo(3, listOf(LaneDirection.RIGHT), false),
                    ),
                    sideHint = "最左侧车道",
                    laneNumbersText = "",
                    actionSummary = "掉头",
                )

                TurnType.STRAIGHT, TurnType.ARRIVE -> LaneGuidance(
                    lanes = listOf(
                        LaneInfo(1, listOf(LaneDirection.LEFT), false),
                        LaneInfo(2, listOf(LaneDirection.STRAIGHT), true, LaneDirection.STRAIGHT),
                        LaneInfo(3, listOf(LaneDirection.RIGHT), false),
                    ),
                    sideHint = "中间车道",
                    laneNumbersText = "",
                    actionSummary = if (turnType == TurnType.ARRIVE) "直行到达" else "直行",
                )
            }
        }

        // 4..6 lanes: multi-lane road with numbered lanes
        val n = laneCount.coerceIn(4, 6)
        val lanes = (1..n).map { idx ->
            when (turnType) {
                TurnType.LEFT, TurnType.SLIGHT_LEFT, TurnType.MERGE_LEFT -> when (idx) {
                    1 -> LaneInfo(1, listOf(LaneDirection.LEFT), true, LaneDirection.LEFT)
                    2 -> LaneInfo(2, listOf(LaneDirection.STRAIGHT_LEFT), true, LaneDirection.LEFT)
                    n -> LaneInfo(n, listOf(LaneDirection.RIGHT), false)
                    else -> LaneInfo(idx, listOf(LaneDirection.STRAIGHT), false)
                }

                TurnType.U_TURN -> when (idx) {
                    1 -> LaneInfo(1, listOf(LaneDirection.U_TURN, LaneDirection.LEFT), true, LaneDirection.U_TURN)
                    n -> LaneInfo(n, listOf(LaneDirection.RIGHT), false)
                    else -> LaneInfo(idx, listOf(LaneDirection.STRAIGHT), false)
                }

                TurnType.RIGHT, TurnType.SLIGHT_RIGHT, TurnType.EXIT_RIGHT, TurnType.MERGE_RIGHT -> when (idx) {
                    1 -> LaneInfo(1, listOf(LaneDirection.LEFT), false)
                    n - 1 -> LaneInfo(n - 1, listOf(LaneDirection.STRAIGHT_RIGHT), true, LaneDirection.RIGHT)
                    n -> LaneInfo(n, listOf(LaneDirection.RIGHT), true, LaneDirection.RIGHT)
                    else -> LaneInfo(idx, listOf(LaneDirection.STRAIGHT), false)
                }

                TurnType.STRAIGHT, TurnType.ARRIVE -> when (idx) {
                    1 -> LaneInfo(1, listOf(LaneDirection.LEFT), false)
                    n -> LaneInfo(n, listOf(LaneDirection.RIGHT), false)
                    else -> LaneInfo(idx, listOf(LaneDirection.STRAIGHT), true, LaneDirection.STRAIGHT)
                }
            }
        }
        return createLaneGuidanceFromLanes(lanes, turnType)
    }

    /**
     * Safe side-only fallback when the map does not report exact lane count:
     * displays a clean 2-lane side indicator and speaks "走右侧车道" / "走左侧车道",
     * never fabricating "第3、4车道".
     */
    private fun buildSideOnlyLaneGuidance(turnType: TurnType): LaneGuidance? = when (turnType) {
        TurnType.STRAIGHT, TurnType.ARRIVE -> null
        else -> buildLaneGuidanceForCount(turnType, laneCount = 2)
    }

    private fun inferSpeedLimit(stepDistMeters: Int): Int = when {
        stepDistMeters >= 2000 -> 80
        stepDistMeters >= 900 -> 70
        stepDistMeters >= 300 -> 50
        else -> 30
    }

    private fun decodePolyline(encoded: String): List<GeoPoint> {
        val poly = ArrayList<GeoPoint>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0
        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
            } while (b >= 0x20 && index < len)
            val dLat = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lat += dLat

            shift = 0
            result = 0
            while (index < len) {
                b = encoded[index++].code - 63
                result = result or ((b and 0x1f) shl shift)
                shift += 5
                if (b < 0x20) break
            }
            val dLng = if ((result and 1) != 0) (result shr 1).inv() else (result shr 1)
            lng += dLng

            poly.add(GeoPoint(lat / 1e5, lng / 1e5))
        }
        return poly
    }

    private fun downsamplePoints(points: List<GeoPoint>, maxPoints: Int): List<GeoPoint> {
        if (points.size <= maxPoints) return points
        val out = ArrayList<GeoPoint>(maxPoints)
        val step = (points.size - 1).toDouble() / (maxPoints - 1)
        for (i in 0 until maxPoints) {
            out.add(points[(i * step).roundToInt().coerceIn(0, points.lastIndex)])
        }
        return out
    }

    private fun httpGet(urlStr: String, timeoutMs: Int = 8000): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("User-Agent", "ASRDNavAndroid/1.0 (contact: nav-app)")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
