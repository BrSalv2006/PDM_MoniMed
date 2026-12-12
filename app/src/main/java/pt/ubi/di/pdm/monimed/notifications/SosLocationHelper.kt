package pt.ubi.di.pdm.monimed.notifications

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.net.toUri
import co.touchlab.kermit.Logger
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.time.Duration.Companion.milliseconds

data class GeoCoordinates(
    val latitude: Double,
    val longitude: Double
)

private val locationLogger = Logger.withTag("SosLocation")
private const val RECENT_LOCATION_MAX_AGE_MS = 120_000L

/** Checks whether the app holds either fine or coarse location permission right now. */
fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED

/** Returns `true` if device location services are enabled and permission is granted. */
fun canUseBackgroundLocationFgs(context: Context): Boolean {
    if (!hasLocationPermission(context)) return false
    val manager = context.getSystemService(LocationManager::class.java) ?: return false
    return LocationManagerCompat.isLocationEnabled(manager)
}

/**
 * Captures the patient's current coordinates without blocking SOS dispatch beyond [timeoutMs].
 * Prefers a recent cached fix (< 2 minutes old) before requesting a fresh provider fix.
 */
suspend fun getCurrentCoordinatesOrNull(
    context: Context,
    timeoutMs: Long = 2_500L
): GeoCoordinates? {
    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasFine && !hasCoarse) return null
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    if (!LocationManagerCompat.isLocationEnabled(manager)) return null

    val bestRecent = pickBestRecentLocation(context, manager)
    if (bestRecent != null && System.currentTimeMillis() - bestRecent.time <= RECENT_LOCATION_MAX_AGE_MS) {
        return GeoCoordinates(bestRecent.latitude, bestRecent.longitude)
    }

    val provider = selectBestEnabledProvider(manager)
        ?: return bestRecent?.let { GeoCoordinates(it.latitude, it.longitude) }

    val fresh = withTimeoutOrNull(timeoutMs.milliseconds) {
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                LocationManagerCompat.getCurrentLocation(
                    manager,
                    provider,
                    signal,
                    ContextCompat.getMainExecutor(context)
                ) { location ->
                    if (continuation.isActive) {
                        continuation.resume(location)
                    }
                }
            } catch (e: SecurityException) {
                locationLogger.w(e) { "Location permission denied while obtaining SOS coordinates" }
                if (continuation.isActive) continuation.resume(null)
            } catch (e: Exception) {
                locationLogger.w(e) { "Failed to obtain current SOS location" }
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }

    val chosen = fresh ?: bestRecent ?: return null
    return GeoCoordinates(chosen.latitude, chosen.longitude)
}

private fun pickBestRecentLocation(context: Context, manager: LocationManager): Location? {
    val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasFine && !hasCoarse) return null

    val candidates = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
    }.mapNotNull { provider ->
        try {
            manager.getLastKnownLocation(provider)
        } catch (_: SecurityException) {
            null
        }
    }
    return candidates.maxByOrNull { it.time }
}

private fun selectBestEnabledProvider(manager: LocationManager): String? {
    val preferred = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        } else {
            // On API 29-30 there is no FUSED_PROVIDER; NETWORK_PROVIDER resolves indoors within 1-4s.
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }
    }
    return preferred.firstOrNull { provider ->
        runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
    }
}

/** Formats coordinates cleanly for UI labels and accessibility announcements. */
fun formatCoordinates(latitude: Double, longitude: Double): String =
    String.format(Locale.US, "%.5f, %.5f", latitude, longitude)

/** Builds an HTTPS Google Maps link safe for SMS bodies and browser fallback. */
fun buildGoogleMapsUrl(latitude: Double, longitude: Double): String =
    String.format(Locale.US, "https://maps.google.com/?q=%.6f,%.6f", latitude, longitude)

/** Opens the coordinates directly in the device's Maps app or falls back to a browser map URL. */
fun openMapLocation(
    context: Context,
    latitude: Double,
    longitude: Double,
    label: String
) {
    val encodedLabel = Uri.encode(label)
    val geoUri = String.format(
        Locale.US,
        "geo:%.6f,%.6f?q=%.6f,%.6f(%s)",
        latitude,
        longitude,
        latitude,
        longitude,
        encodedLabel
    ).toUri()
    val flags = if (context is Activity) 0 else Intent.FLAG_ACTIVITY_NEW_TASK
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri).addFlags(flags))
    } catch (_: ActivityNotFoundException) {
        try {
            val webUri = buildGoogleMapsUrl(latitude, longitude).toUri()
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri).addFlags(flags))
        } catch (e: ActivityNotFoundException) {
            locationLogger.w(e) { "No activity available to open map coordinates" }
        }
    }
}
