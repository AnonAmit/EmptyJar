package com.anonamit.emptyjar.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import com.anonamit.emptyjar.diagnostics.AppLog
import com.anonamit.emptyjar.ui.moment.WeatherMood
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Live weather (v4.0.4), strictly opt-in: only ever called after the
 * user turned on "Use my location weather" and granted coarse
 * location. Reads one approximate location, asks Open-Meteo (free,
 * no API key) for the current WMO weather code, and returns just
 * the mood. The location itself is never stored, logged, synced or
 * sent anywhere else. Any failure returns null and the caller falls
 * back to manual/automatic weather — never an error screen.
 */
object WeatherFetcher {

    private val http = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    fun hasLocationPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    /** Current mood, or null on any failure (no permission, no fix, offline…). */
    suspend fun fetchMood(context: Context): WeatherMood? {
        if (!hasLocationPermission(context)) return null
        val location = currentLocation(context) ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=${location.latitude}" +
                    "&longitude=${location.longitude}" +
                    "&current=weather_code,is_day"
                val request = Request.Builder().url(url).build()
                http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use null
                    val body = response.body?.string() ?: return@use null
                    val current = JSONObject(body).optJSONObject("current")
                        ?: return@use null
                    if (!current.has("weather_code")) return@use null
                    WeatherMood.fromWmoCode(current.optInt("weather_code", 3))
                }
            }.onFailure {
                AppLog.log("Weather", "Fetch failed: ${it.message}")
            }.getOrNull()
        }
    }

    private suspend fun currentLocation(context: Context): Location? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE)
            as? LocationManager ?: return null
        if (!hasLocationPermission(context)) return null
        // A recent last-known fix is plenty for weather.
        val lastKnown = runCatching {
            listOf(
                LocationManager.NETWORK_PROVIDER,
                LocationManager.GPS_PROVIDER,
                LocationManager.PASSIVE_PROVIDER
            ).mapNotNull { provider ->
                runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            }.maxByOrNull { it.time }
        }.getOrNull()
        val freshEnough = lastKnown != null &&
            System.currentTimeMillis() - lastKnown.time < 30 * 60 * 1000L
        if (freshEnough) return lastKnown
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return lastKnown
        val provider = when {
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ->
                LocationManager.NETWORK_PROVIDER
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ->
                LocationManager.GPS_PROVIDER
            else -> return lastKnown
        }
        val fix = withTimeoutOrNull(10_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                runCatching {
                    manager.getCurrentLocation(
                        provider, signal, context.mainExecutor
                    ) { location ->
                        if (cont.isActive) cont.resume(location)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(null)
                }
            }
        }
        return fix ?: lastKnown
    }
}
