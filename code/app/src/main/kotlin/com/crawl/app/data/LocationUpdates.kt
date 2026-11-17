package com.crawl.app.data

import android.annotation.SuppressLint
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.LatLng

/*
 * LocationUpdates.kt  (AC-17, Start crawl)
 *
 * Live GPS for a crawl: the Map uses it to notice when you've reached the
 * first bar (so the crawl can start) and to draw directions from where you are.
 *
 * Updates only run while [enabled] is true and the screen asking for them is
 * showing, so the GPS isn't left on in the background.
 */

private const val UPDATE_INTERVAL_MS = 5_000L

/**
 * Returns the user's latest location, updated about every 5 seconds while
 * [enabled]. Returns null if location permission isn't granted or no fix yet.
 */
@SuppressLint("MissingPermission") // checked with hasLocationPermission() below
@Composable
fun rememberCurrentLocation(enabled: Boolean): LatLng? {
    val context = LocalContext.current
    var location by remember { mutableStateOf<LatLng?>(null) }
    val allowed = hasLocationPermission(context)

    DisposableEffect(enabled, allowed) {
        if (!enabled || !allowed) {
            return@DisposableEffect onDispose { }
        }

        val client = LocationServices.getFusedLocationProviderClient(context)
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS).build()
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { location = LatLng(it.latitude, it.longitude) }
            }
        }

        // Show the last known spot right away, then keep it updated.
        client.lastLocation.addOnSuccessListener { last ->
            if (last != null && location == null) location = LatLng(last.latitude, last.longitude)
        }
        client.requestLocationUpdates(request, callback, Looper.getMainLooper())

        onDispose { client.removeLocationUpdates(callback) }
    }

    return if (enabled && allowed) location else null
}
