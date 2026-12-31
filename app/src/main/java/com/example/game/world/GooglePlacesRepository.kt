package com.example.game.world

import com.example.BuildConfig
import com.example.game.model.CityDistrict
import com.example.game.model.RoadSurfaceType
import com.example.game.model.SearchedLocation
import com.example.game.model.ShopPoi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.cos

data class DistrictShopsResult(
    val shops: List<ShopPoi>,
    val isLiveFromGoogle: Boolean,
    val surfaceType: RoadSurfaceType = RoadSurfaceType.ASPHALT,
    val message: String,
)

/**
 * Fetches live nearby real-world businesses, restaurants, hotels, petrol pumps,
 * malls, and railway stations from Google Places API (New) using BuildConfig.MAPS_API_KEY
 * configured via AI Studio Secrets. Falls back gracefully to authentic curated district
 * directories when no API key is configured or offline.
 */
class GooglePlacesRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    val isMapsKeyConfigured: Boolean
        get() = try {
            val key = BuildConfig.MAPS_API_KEY
            key.isNotBlank() && key != "MY_MAPS_API_KEY"
        } catch (_: Throwable) {
            false
        }

    suspend fun fetchShopsForDistrict(
        district: CityDistrict,
        lat: Double,
        lng: Double,
        storefrontSlots: List<Triple<Float, Float, Float>>, // x, z, facingYaw
        requestedSurface: RoadSurfaceType = RoadSurfaceType.ASPHALT,
    ): DistrictShopsResult {
        if (isMapsKeyConfigured) {
            val live = fetchFromGooglePlaces(lat, lng, storefrontSlots)
            if (live != null && live.isNotEmpty()) {
                val inferred = if (live.size >= 8) requestedSurface else RoadSurfaceType.CONCRETE
                return DistrictShopsResult(
                    shops = live,
                    isLiveFromGoogle = true,
                    surfaceType = inferred,
                    message = "Live Google Maps POIs loaded (${live.size} places)",
                )
            }
        }
        // OpenStreetMap Overpass fallback for sparse rural areas or when no MAPS_API_KEY is set
        val osm = fetchFromOsmOverpass(lat, lng, storefrontSlots)
        if (osm != null && osm.isNotEmpty()) {
            val inferred = when {
                osm.size >= 8 -> requestedSurface
                osm.size >= 4 -> RoadSurfaceType.CONCRETE
                else -> RoadSurfaceType.GRAVEL_RURAL
            }
            return DistrictShopsResult(
                shops = osm,
                isLiveFromGoogle = true,
                surfaceType = inferred,
                message = "OpenStreetMap live POIs loaded (${osm.size} places)",
            )
        }
        val preset = buildDistrictPresets(district, storefrontSlots)
        val note = if (isMapsKeyConfigured) {
            "Offline fallback — ${district.shortName} directory"
        } else {
            "${district.shortName} ready (add MAPS_API_KEY for Google Places)"
        }
        return DistrictShopsResult(
            shops = preset,
            isLiveFromGoogle = false,
            surfaceType = requestedSurface,
            message = note,
        )
    }

    /**
     * Global "Search Anywhere" geocoder via OpenStreetMap Nominatim.
     */
    suspend fun searchLocationByQuery(query: String): SearchedLocation? = withContext(Dispatchers.IO) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return@withContext null
        try {
            val encoded = URLEncoder.encode(cleaned, "UTF-8")
            val req = Request.Builder()
                .url("https://nominatim.openstreetmap.org/search?q=$encoded&format=jsonv2&limit=1&accept-language=en")
                .addHeader("User-Agent", "MetroDriveAndroid/1.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string() ?: return@withContext null
                val arr = JSONArray(raw)
                if (arr.length() == 0) return@withContext null
                val item = arr.getJSONObject(0)
                val lat = item.optDouble("lat", Double.NaN)
                val lon = item.optDouble("lon", Double.NaN)
                if (lat.isNaN() || lon.isNaN()) return@withContext null
                val display = item.optString("display_name", cleaned)
                val short = display.substringBefore(",").trim().ifEmpty { cleaned }.take(22)
                val kind = item.optString("addresstype", item.optString("type", "")).lowercase()
                val surface = when {
                    kind in setOf("village", "hamlet", "farm", "rural", "locality") -> RoadSurfaceType.GRAVEL_RURAL
                    kind in setOf("town", "suburb", "neighbourhood", "municipality") -> RoadSurfaceType.CONCRETE
                    else -> RoadSurfaceType.ASPHALT
                }
                SearchedLocation(
                    displayName = display.take(64),
                    shortName = short,
                    lat = lat,
                    lng = lon,
                    surfaceType = surface,
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchFromOsmOverpass(
        lat: Double,
        lng: Double,
        slots: List<Triple<Float, Float, Float>>,
    ): List<ShopPoi>? = withContext(Dispatchers.IO) {
        try {
            val query = "[out:json][timeout:6];(node(around:750,$lat,$lng)[\"name\"][\"amenity\"];node(around:750,$lat,$lng)[\"name\"][\"shop\"];);out 18;"
            val encoded = URLEncoder.encode(query, "UTF-8")
            val req = Request.Builder()
                .url("https://overpass-api.de/api/interpreter?data=$encoded")
                .addHeader("User-Agent", "MetroDriveAndroid/1.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string() ?: return@withContext null
                val elements = JSONObject(raw).optJSONArray("elements") ?: return@withContext null
                val results = ArrayList<ShopPoi>()
                var slotIdx = 0
                for (i in 0 until elements.length()) {
                    if (slotIdx >= slots.size) break
                    val tags = elements.getJSONObject(i).optJSONObject("tags") ?: continue
                    val name = tags.optString("name", "").trim()
                    if (name.isEmpty()) continue
                    val rawType = tags.optString("amenity", tags.optString("shop", "store"))
                    val slot = slots[slotIdx++]
                    results.add(
                        ShopPoi(
                            id = "osm_${elements.getJSONObject(i).optLong("id", i.toLong())}",
                            name = name.take(22).uppercase(),
                            category = formatCategory(rawType),
                            x = slot.first,
                            z = slot.second,
                            facingYaw = slot.third,
                            accentColor = accentForCategory(rawType),
                            isLiveFromGoogle = true,
                        ),
                    )
                }
                if (results.isEmpty()) null else results
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchFromGooglePlaces(
        lat: Double,
        lng: Double,
        slots: List<Triple<Float, Float, Float>>,
    ): List<ShopPoi>? = withContext(Dispatchers.IO) {
        try {
            val apiKey = BuildConfig.MAPS_API_KEY
            val bodyJson = JSONObject().apply {
                put(
                    "includedTypes",
                    org.json.JSONArray(
                        listOf("restaurant", "cafe", "hotel", "gas_station", "shopping_mall", "train_station", "store"),
                    ),
                )
                put("maxResultCount", slots.size.coerceAtMost(20))
                put(
                    "locationRestriction",
                    JSONObject().apply {
                        put(
                            "circle",
                            JSONObject().apply {
                                put("center", JSONObject().put("latitude", lat).put("longitude", lng))
                                put("radius", 650.0)
                            },
                        )
                    },
                )
            }
            val req = Request.Builder()
                .url("https://places.googleapis.com/v1/places:searchNearby")
                .addHeader("X-Goog-Api-Key", apiKey)
                .addHeader("X-Goog-FieldMask", "places.id,places.displayName,places.primaryType,places.location")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val raw = resp.body?.string() ?: return@withContext null
                val places = JSONObject(raw).optJSONArray("places") ?: return@withContext null
                val results = ArrayList<ShopPoi>()
                for (i in 0 until minOf(places.length(), slots.size)) {
                    val p = places.getJSONObject(i)
                    val name = p.optJSONObject("displayName")?.optString("text")?.trim().orEmpty()
                    if (name.isEmpty()) continue
                    val rawType = p.optString("primaryType", "store")
                    val category = formatCategory(rawType)
                    val slot = slots[i]
                    results.add(
                        ShopPoi(
                            id = p.optString("id", "live_$i"),
                            name = name.take(22),
                            category = category,
                            x = slot.first,
                            z = slot.second,
                            facingYaw = slot.third,
                            accentColor = accentForCategory(rawType),
                            isLiveFromGoogle = true,
                        ),
                    )
                }
                if (results.isEmpty()) null else results
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatCategory(raw: String): String = when {
        raw.contains("restaurant") -> "RESTAURANT"
        raw.contains("cafe") -> "CAFE"
        raw.contains("hotel") -> "HOTEL"
        raw.contains("gas") -> "PETROL PUMP"
        raw.contains("mall") -> "SHOPPING MALL"
        raw.contains("train") || raw.contains("station") -> "RAILWAY STN"
        else -> "PLAZA STORE"
    }

    private fun accentForCategory(raw: String): Int = when {
        raw.contains("restaurant") -> 0xFFFF6D00.toInt()
        raw.contains("cafe") -> 0xFF8D6E63.toInt()
        raw.contains("hotel") -> 0xFF00B8D4.toInt()
        raw.contains("gas") -> 0xFF00C853.toInt()
        raw.contains("mall") -> 0xFFD500F9.toInt()
        raw.contains("train") -> 0xFF2979FF.toInt()
        else -> 0xFFFFC107.toInt()
    }

    private fun buildDistrictPresets(
        district: CityDistrict,
        slots: List<Triple<Float, Float, Float>>,
    ): List<ShopPoi> {
        val entries: List<Triple<String, String, Int>> = when (district) {
            CityDistrict.MUMBAI_MARINE, CityDistrict.LIVE_GPS -> listOf(
                Triple("SEA BREEZE CAFE", "CAFE", 0xFF00E5FF.toInt()),
                Triple("TRIDENT GRAND", "HOTEL", 0xFFFFB300.toInt()),
                Triple("BHARAT FUEL", "PETROL PUMP", 0xFF00E676.toInt()),
                Triple("MARINE PLAZA", "SHOPPING MALL", 0xFFFF4081.toInt()),
                Triple("CHURCHGATE STN", "RAILWAY STN", 0xFF2979FF.toInt()),
                Triple("SPICE DECK", "RESTAURANT", 0xFFFF6D00.toInt()),
                Triple("COLABA MOTORS", "SHOWROOM", 0xFF00B0FF.toInt()),
                Triple("DAIRY KING", "BAKERY", 0xFFFFC400.toInt()),
                Triple("METRO MART", "SUPERMARKET", 0xFF69F0AE.toInt()),
                Triple("APEX FITNESS", "GYM CLUB", 0xFFFF5252.toInt()),
                Triple("COASTAL LOUNGE", "RESTAURANT", 0xFFFF9100.toInt()),
                Triple("BAY PHARMACY", "MEDICAL", 0xFF00BFA5.toInt()),
            )
            CityDistrict.DELHI_CP -> listOf(
                Triple("CP COFFEE HOUSE", "CAFE", 0xFFFFB300.toInt()),
                Triple("IMPERIAL INN", "HOTEL", 0xFF00E5FF.toInt()),
                Triple("INDIAN OIL HP", "PETROL PUMP", 0xFF00E676.toInt()),
                Triple("PALIKA BAZAAR", "SHOPPING MALL", 0xFFFF4081.toInt()),
                Triple("RAJIV CHOWK", "METRO STN", 0xFF2979FF.toInt()),
                Triple("PUNJAB GRILL", "RESTAURANT", 0xFFFF6D00.toInt()),
                Triple("CAPITAL AUTOS", "SHOWROOM", 0xFF40C4FF.toInt()),
                Triple("KARIM EXPRESS", "RESTAURANT", 0xFFFFAB00.toInt()),
                Triple("DELHI TECH HUB", "ELECTRONICS", 0xFF64FFDA.toInt()),
                Triple("INNER CIRCLE", "PLAZA STORE", 0xFFFF5252.toInt()),
                Triple("ROYAL SWEETS", "BAKERY", 0xFFFFD740.toInt()),
                Triple("NORTH PHARMA", "MEDICAL", 0xFF00E676.toInt()),
            )
            CityDistrict.TOKYO_SHIBUYA -> listOf(
                Triple("SHIBUYA SKY", "SHOPPING MALL", 0xFFFF4081.toInt()),
                Triple("RAMEN KURO", "RESTAURANT", 0xFFFF6D00.toInt()),
                Triple("ENEOS STATION", "PETROL PUMP", 0xFF00E676.toInt()),
                Triple("SHIBUYA STN", "RAILWAY STN", 0xFF2979FF.toInt()),
                Triple("CERULEAN HOTEL", "HOTEL", 0xFF00E5FF.toInt()),
                Triple("KISSA ROAST", "CAFE", 0xFFFFB300.toInt()),
                Triple("JDM GARAGE", "SHOWROOM", 0xFFFF5252.toInt()),
                Triple("AKIBA TECH", "ELECTRONICS", 0xFF40C4FF.toInt()),
                Triple("DONKI PLAZA", "SUPERMARKET", 0xFFFFD740.toInt()),
                Triple("NEON ARCADE", "ENTERTAIN", 0xFFE040FB.toInt()),
                Triple("MATCHA LAB", "BAKERY", 0xFF69F0AE.toInt()),
                Triple("TOKYO CLINIC", "MEDICAL", 0xFF00BFA5.toInt()),
            )
            CityDistrict.NEW_YORK_SOHO -> listOf(
                Triple("SOHO GALLERIA", "SHOPPING MALL", 0xFFFF4081.toInt()),
                Triple("BROADWAY DINER", "RESTAURANT", 0xFFFF6D00.toInt()),
                Triple("SHELL EXPRESS", "PETROL PUMP", 0xFF00E676.toInt()),
                Triple("CANAL ST STN", "SUBWAY STN", 0xFF2979FF.toInt()),
                Triple("MERCER HOTEL", "HOTEL", 0xFF00E5FF.toInt()),
                Triple("BLUE BOTTLE", "CAFE", 0xFF40C4FF.toInt()),
                Triple("MANHATTAN GT", "SHOWROOM", 0xFFFF5252.toInt()),
                Triple("APPLE SOHO", "ELECTRONICS", 0xFFECEFF1.toInt()),
                Triple("WHOLE MARKET", "SUPERMARKET", 0xFF69F0AE.toInt()),
                Triple("IRON GYM NYC", "GYM CLUB", 0xFFFFAB00.toInt()),
                Triple("JOE PIZZA", "RESTAURANT", 0xFFFF9100.toInt()),
                Triple("CVS EXPRESS", "MEDICAL", 0xFFFF5252.toInt()),
            )
        }
        return slots.mapIndexed { idx, slot ->
            val e = entries[idx % entries.size]
            ShopPoi(
                id = "${district.name}_$idx",
                name = e.first,
                category = e.second,
                x = slot.first,
                z = slot.second,
                facingYaw = slot.third,
                accentColor = e.third,
                isLiveFromGoogle = false,
            )
        }
    }

    /**
     * Converts a small GPS delta into local world meters around origin.
     */
    fun latLngToLocalMeters(originLat: Double, originLng: Double, lat: Double, lng: Double): Pair<Float, Float> {
        val mPerDegLat = 111_132.0
        val mPerDegLng = 111_320.0 * cos(Math.toRadians(originLat))
        val z = -((lat - originLat) * mPerDegLat).toFloat()
        val x = ((lng - originLng) * mPerDegLng).toFloat()
        return Pair(x, z)
    }
}
