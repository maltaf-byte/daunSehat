package com.example.data.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.catalog.PlantCatalogRepository
import com.example.data.local.DaunSehatDao
import com.example.data.local.LocalWeatherCacheEntity
import com.example.data.model.IndonesianCity
import com.example.data.model.OutbreakAlert
import com.example.data.model.WeatherTelemetry
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

private const val TAG = "TelemetryService"

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    val timezone: String? = null,
    @Json(name = "utc_offset_seconds") val utcOffsetSeconds: Int? = null,
    val current: OpenMeteoCurrent? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoCurrent(
    @Json(name = "temperature_2m") val temperature2m: Double? = null,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int? = null,
    val precipitation: Double? = null,
    @Json(name = "weather_code") val weatherCode: Int? = null,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingSearchResponse(
    val results: List<GeocodingResultItem>? = null
)

@JsonClass(generateAdapter = true)
data class GeocodingResultItem(
    val name: String? = null,
    val admin1: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @Json(name = "country_code") val countryCode: String? = null
)

@JsonClass(generateAdapter = true)
data class IpGeoResponse(
    val success: Boolean? = null,
    val city: String? = null,
    val region: String? = null,
    @Json(name = "country_code") val countryCode: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

@JsonClass(generateAdapter = true)
data class NominatimReverseResponse(
    val address: NominatimAddress? = null
)

@JsonClass(generateAdapter = true)
data class NominatimAddress(
    val city: String? = null,
    val town: String? = null,
    val county: String? = null,
    val state: String? = null,
    @Json(name = "country_code") val countryCode: String? = null
)

interface OpenMeteoWeatherApi {
    @GET("v1/forecast")
    suspend fun getCurrentWeather(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,precipitation,weather_code,wind_speed_10m",
        @Query("timezone") timezone: String = "auto"
    ): OpenMeteoResponse
}

interface OpenMeteoGeocodingApi {
    @GET("v1/search")
    suspend fun searchIndonesianCities(
        @Query("name") query: String,
        @Query("count") count: Int = 10,
        @Query("language") language: String = "id",
        @Query("countryCode") countryCode: String = "ID"
    ): GeocodingSearchResponse
}

interface IpGeoApi {
    @GET(".")
    suspend fun lookupIpLocation(): IpGeoResponse
}

interface NominatimApi {
    @GET("reverse")
    suspend fun reverseGeocode(
        @Query("lat") latitude: Double,
        @Query("lon") longitude: Double,
        @Query("format") format: String = "json",
        @Header("User-Agent") userAgent: String = "DaunSehatAndroid/1.0"
    ): NominatimReverseResponse
}

class TelemetryService(
    private val context: Context,
    private val dao: DaunSehatDao
) {
    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val weatherApi: OpenMeteoWeatherApi = Retrofit.Builder()
        .baseUrl("https://api.open-meteo.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoWeatherApi::class.java)

    private val geocodingApi: OpenMeteoGeocodingApi = Retrofit.Builder()
        .baseUrl("https://geocoding-api.open-meteo.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(OpenMeteoGeocodingApi::class.java)

    private val ipGeoApi: IpGeoApi = Retrofit.Builder()
        .baseUrl("https://ipwho.is/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(IpGeoApi::class.java)

    private val nominatimApi: NominatimApi = Retrofit.Builder()
        .baseUrl("https://nominatim.openstreetmap.org/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(NominatimApi::class.java)

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /**
     * Detects GPS coordinates (when permitted), falls back to Indonesian IP geolocation,
     * and preserves default Padang, Sumatera Barat (-0.9471, 100.4172) if outside Indonesia or offline.
     */
    @SuppressLint("MissingPermission")
    suspend fun detectIndonesianLocation(hasLocationPermission: Boolean): IndonesianCity =
        withContext(Dispatchers.IO) {
            if (hasLocationPermission) {
                val gpsCoords = getDeviceGpsCoordinates()
                if (gpsCoords != null && isInsideIndonesia(gpsCoords.first, gpsCoords.second)) {
                    val resolvedName = resolveCityNameFromCoords(gpsCoords.first, gpsCoords.second)
                    return@withContext resolvedName
                }
            }

            if (isNetworkAvailable()) {
                try {
                    val ipRes = withTimeoutOrNull(4500L) { ipGeoApi.lookupIpLocation() }
                    val lat = ipRes?.latitude
                    val lon = ipRes?.longitude
                    if (ipRes?.success == true &&
                        ipRes.countryCode.equals("ID", ignoreCase = true) &&
                        lat != null && lon != null
                    ) {
                        val nearest = PlantCatalogRepository.findNearestCity(lat, lon)
                        val cityLabel = ipRes.city?.takeIf { it.isNotBlank() } ?: nearest.name
                        val provinceLabel = ipRes.region?.takeIf { it.isNotBlank() } ?: nearest.province
                        return@withContext IndonesianCity(
                            name = cityLabel,
                            province = provinceLabel,
                            latitude = lat,
                            longitude = lon,
                            regionGroup = nearest.regionGroup
                        )
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "IP geolocation fallback failed: ${e.message}")
                }
            }

            PlantCatalogRepository.defaultCity
        }

    @SuppressLint("MissingPermission")
    private suspend fun getDeviceGpsCoordinates(): Pair<Double, Double>? {
        val client = LocationServices.getFusedLocationProviderClient(context)
        return withTimeoutOrNull(5000L) {
            suspendCancellableCoroutine { cont ->
                val cts = CancellationTokenSource()
                cont.invokeOnCancellation { cts.cancel() }
                client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
                    .addOnSuccessListener { location ->
                        if (location != null) {
                            cont.resume(location.latitude to location.longitude)
                        } else {
                            client.lastLocation
                                .addOnSuccessListener { last ->
                                    if (last != null) cont.resume(last.latitude to last.longitude)
                                    else cont.resume(null)
                                }
                                .addOnFailureListener { cont.resume(null) }
                        }
                    }
                    .addOnFailureListener {
                        cont.resume(null)
                    }
            }
        }
    }

    private suspend fun resolveCityNameFromCoords(lat: Double, lon: Double): IndonesianCity {
        val nearest = PlantCatalogRepository.findNearestCity(lat, lon)
        if (!isNetworkAvailable()) {
            return nearest.copy(latitude = lat, longitude = lon)
        }
        return try {
            val res = withTimeoutOrNull(4500L) { nominatimApi.reverseGeocode(lat, lon) }
            val addr = res?.address
            val city = addr?.city ?: addr?.town ?: addr?.county ?: nearest.name
            val prov = addr?.state ?: nearest.province
            IndonesianCity(
                name = city,
                province = prov,
                latitude = lat,
                longitude = lon,
                regionGroup = nearest.regionGroup
            )
        } catch (_: Exception) {
            nearest.copy(latitude = lat, longitude = lon)
        }
    }

    private fun isInsideIndonesia(lat: Double, lon: Double): Boolean {
        return lat in -11.5..6.5 && lon in 94.5..141.5
    }

    suspend fun searchIndonesianCities(query: String): List<IndonesianCity> =
        withContext(Dispatchers.IO) {
            val offlineMatches = PlantCatalogRepository.searchCitiesOffline(query)
            if (query.trim().length < 2 || !isNetworkAvailable()) {
                return@withContext offlineMatches
            }
            try {
                val remote = withTimeoutOrNull(5000L) {
                    geocodingApi.searchIndonesianCities(query.trim())
                }?.results.orEmpty()
                    .filter { it.latitude != null && it.longitude != null && !it.name.isNullOrBlank() }
                    .map { item ->
                        val lat = item.latitude!!
                        val lon = item.longitude!!
                        val nearest = PlantCatalogRepository.findNearestCity(lat, lon)
                        IndonesianCity(
                            name = item.name!!,
                            province = item.admin1 ?: nearest.province,
                            latitude = lat,
                            longitude = lon,
                            regionGroup = nearest.regionGroup
                        )
                    }
                (remote + offlineMatches).distinctBy { "${it.name.lowercase()}_${it.province.lowercase()}" }
            } catch (e: Exception) {
                Log.w(TAG, "City search API fallback to offline directory: ${e.message}")
                offlineMatches
            }
        }

    suspend fun fetchWeatherTelemetry(
        locationName: String,
        latitude: Double,
        longitude: Double,
        forceOffline: Boolean
    ): WeatherTelemetry = withContext(Dispatchers.IO) {
        if (!forceOffline && isNetworkAvailable()) {
            try {
                val response = withTimeoutOrNull(7000L) {
                    weatherApi.getCurrentWeather(latitude = latitude, longitude = longitude)
                }
                val current = response?.current
                if (current != null && current.temperature2m != null) {
                    val temp = current.temperature2m
                    val humidity = current.relativeHumidity2m ?: 76
                    val rain = current.precipitation ?: 0.0
                    val wind = current.windSpeed10m ?: 8.0
                    val condition = decodeWeatherCode(current.weatherCode ?: 0)
                    val tzId = response.timezone ?: "Asia/Jakarta"
                    val offsetSec = response.utcOffsetSeconds ?: 25200
                    val localTimeStr = formatLocalTimeForZone(tzId, offsetSec)
                    val tzShort = formatTimezoneLabel(tzId, offsetSec)

                    dao.upsertWeatherCache(
                        LocalWeatherCacheEntity(
                            locationName = locationName,
                            latitude = latitude,
                            longitude = longitude,
                            temperatureC = temp,
                            humidityPercent = humidity,
                            rainfallMm = rain,
                            windSpeedKmh = wind,
                            weatherCondition = condition,
                            timezoneLabel = tzShort,
                            localTimeFormatted = localTimeStr,
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )

                    return@withContext WeatherTelemetry(
                        locationName = locationName,
                        latitude = latitude,
                        longitude = longitude,
                        temperatureC = temp,
                        humidityPercent = humidity,
                        rainfallMm = rain,
                        windSpeedKmh = wind,
                        weatherCondition = condition,
                        timezoneLabel = tzShort,
                        localTimeFormatted = localTimeStr,
                        isLiveConnection = true,
                        sourceStatus = "Daring • Data Cuaca Real-Time",
                        outbreakAlerts = computeOutbreakAlerts(temp, humidity, rain)
                    )
                }
            } catch (e: Exception) {
                Log.w(TAG, "Weather API request failed, using cache/baseline: ${e.message}")
            }
        }

        val cached = dao.getLatestWeatherCache()
        if (cached != null && cached.locationName == locationName) {
            return@withContext WeatherTelemetry(
                locationName = cached.locationName,
                latitude = cached.latitude,
                longitude = cached.longitude,
                temperatureC = cached.temperatureC,
                humidityPercent = cached.humidityPercent,
                rainfallMm = cached.rainfallMm,
                windSpeedKmh = cached.windSpeedKmh,
                weatherCondition = cached.weatherCondition,
                timezoneLabel = cached.timezoneLabel,
                localTimeFormatted = cached.localTimeFormatted,
                isLiveConnection = false,
                sourceStatus = if (forceOffline) "Mode Luring • Cache Tersimpan" else "Luring • Menggunakan Cache Terakhir",
                outbreakAlerts = computeOutbreakAlerts(
                    cached.temperatureC,
                    cached.humidityPercent,
                    cached.rainfallMm
                )
            )
        }

        // Regional climatology baseline for offline mode when no cache exists yet
        val defaultTz = when {
            longitude >= 134.0 -> "WIT (UTC+9)"
            longitude >= 115.0 -> "WITA (UTC+8)"
            else -> "WIB (UTC+7)"
        }
        val baselineTemp = 27.4
        val baselineHumidity = 81
        val baselineRain = 1.2
        WeatherTelemetry(
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            temperatureC = baselineTemp,
            humidityPercent = baselineHumidity,
            rainfallMm = baselineRain,
            windSpeedKmh = 9.5,
            weatherCondition = "Berawan Lembap",
            timezoneLabel = defaultTz,
            localTimeFormatted = formatLocalTimeForZone("Asia/Jakarta", 25200),
            isLiveConnection = false,
            sourceStatus = if (forceOffline) "Mode Luring Aktif" else "Luring • Koneksi Terputus",
            outbreakAlerts = computeOutbreakAlerts(baselineTemp, baselineHumidity, baselineRain)
        )
    }

    fun computeOutbreakAlerts(
        tempC: Double,
        humidity: Int,
        rainfallMm: Double
    ): List<OutbreakAlert> {
        val alerts = mutableListOf<OutbreakAlert>()
        if (humidity >= 78 && tempC in 20.0..31.0) {
            alerts.add(
                OutbreakAlert(
                    title = "Waspada Spora Jamur & Antraknosa",
                    riskLevel = if (humidity >= 85 || rainfallMm > 2.0) "TINGGI" else "SEDANG",
                    targetCrops = "Cabai, Padi, Pisang, Kentang",
                    recommendation = "Kelembapan $humidity% memicu Sigatoka, Blas, dan Patek. Pangkas daun bawah & siapkan agens hayati Trichoderma."
                )
            )
        }
        if (rainfallMm >= 1.5) {
            alerts.add(
                OutbreakAlert(
                    title = "Risiko Hawar & Layu Bakteri Pasca Hujan",
                    riskLevel = "SEDANG",
                    targetCrops = "Tomat, Pisang, Tanaman Hias",
                    recommendation = "Curah hujan ${rainfallMm} mm meningkatkan percikan spora. Pastikan drainase bedengan lancar."
                )
            )
        }
        if (humidity < 60 && tempC > 30.0) {
            alerts.add(
                OutbreakAlert(
                    title = "Risiko Embun Tepung & Vektor Kutu",
                    riskLevel = "SEDANG",
                    targetCrops = "Pepaya, Tomat, Cabai",
                    recommendation = "Udara kering & hangat mempercepat populasi kutu kebul/aphid. Gunakan perangkap likat kuning."
                )
            )
        }
        if (alerts.isEmpty()) {
            alerts.add(
                OutbreakAlert(
                    title = "Kondisi Mikroklimat Relatif Stabil",
                    riskLevel = "RENDAH",
                    targetCrops = "Semua Komoditas",
                    recommendation = "Suhu ${tempC}°C dan kelembapan $humidity% ideal untuk pemupukan berimbang di pagi hari."
                )
            )
        }
        return alerts
    }

    private fun decodeWeatherCode(code: Int): String = when (code) {
        0 -> "Cerah"
        1, 2 -> "Cerah Berawan"
        3 -> "Berawan"
        45, 48 -> "Berkabut Lembap"
        51, 53, 55 -> "Gerimis"
        61, 63, 65 -> "Hujan"
        80, 81, 82 -> "Hujan Lebat"
        95, 96, 99 -> "Hujan Petir"
        else -> "Berawan Tropis"
    }

    private fun formatTimezoneLabel(tzId: String, offsetSec: Int): String {
        val hours = offsetSec / 3600
        return when (hours) {
            7 -> "WIB (UTC+7)"
            8 -> "WITA (UTC+8)"
            9 -> "WIT (UTC+9)"
            else -> "$tzId (UTC+$hours)"
        }
    }

    private fun formatLocalTimeForZone(tzId: String, offsetSec: Int): String {
        return try {
            val tz = TimeZone.getTimeZone(tzId).takeIf { it.id == tzId }
                ?: TimeZone.getTimeZone("GMT+${offsetSec / 3600}")
            val fmt = SimpleDateFormat("HH:mm", Locale("id", "ID")).apply {
                timeZone = tz
            }
            fmt.format(Date())
        } catch (_: Exception) {
            "08:00"
        }
    }
}
