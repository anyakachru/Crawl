package com.crawl.app.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.google.android.gms.maps.model.LatLng
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/*
 * AI usage: I had AI help me build out the skeleton code for this file, and
 * had it work alongside me to build the rest of it.
 */
/*
 * WalkingRoutes.kt  (issue #43, Track my crawl)
 *
 * Gets a real walking path through the crawl's stops from the Google Routes
 * API (computeRoutes, travelMode = WALK). The result is the street-by-street
 * line the map draws, plus total time/distance and the time for each leg.
 *
 * Setup: "Routes API" must be enabled for MAPS_API_KEY in Google Cloud
 * Console. If the key is restricted to Android apps, Google checks the
 * X-Android-Package / X-Android-Cert headers we send below.
 *
 * Results are cached by the list of stops, so opening the map again doesn't
 * cost another request (Routes is billed per call).
 */

data class WalkingRoute(
    val path: List<LatLng>,
    val totalMinutes: Int,
    val totalMeters: Int,
    val legMinutes: List<Int>, // stop 1 -> 2, stop 2 -> 3, ...
)

class WalkingRouteClient(context: Context, private val apiKey: String) {

    private val appContext = context.applicationContext

    /** Returns null if there are fewer than 2 stops or the request fails. */
    suspend fun walkingRoute(stops: List<LatLng>): WalkingRoute? {
        if (stops.size < 2 || apiKey.isBlank()) return null
        cache[stops]?.let { return it }

        return withContext(Dispatchers.IO) {
            try {
                val route = request(stops)
                if (route != null) cache[stops] = route
                route
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't load walking route", e)
                null
            }
        }
    }

    private fun request(stops: List<LatLng>): WalkingRoute? {
        val body = JSONObject().apply {
            put("origin", waypoint(stops.first()))
            put("destination", waypoint(stops.last()))
            if (stops.size > 2) {
                put("intermediates", JSONArray(stops.subList(1, stops.size - 1).map(::waypoint)))
            }
            put("travelMode", "WALK")
        }

        val connection = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("X-Goog-Api-Key", apiKey)
            setRequestProperty("X-Goog-FieldMask", FIELD_MASK)
            setRequestProperty("X-Android-Package", appContext.packageName)
            signingCertSha1()?.let { setRequestProperty("X-Android-Cert", it) }
        }

        try {
            connection.outputStream.use { it.write(body.toString().toByteArray()) }
            if (connection.responseCode !in 200..299) {
                val error = connection.errorStream?.bufferedReader()?.readText()
                Log.w(TAG, "Routes API error ${connection.responseCode}: $error")
                return null
            }
            val json = JSONObject(connection.inputStream.bufferedReader().readText())
            return parse(json)
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(json: JSONObject): WalkingRoute? {
        val route = json.optJSONArray("routes")?.optJSONObject(0) ?: return null
        val encoded = route.optJSONObject("polyline")?.optString("encodedPolyline").orEmpty()
        if (encoded.isEmpty()) return null

        val legs = route.optJSONArray("legs") ?: JSONArray()
        val legMinutes = (0 until legs.length()).map { i ->
            secondsToMinutes(legs.getJSONObject(i).optString("duration"))
        }

        return WalkingRoute(
            path = decodePolyline(encoded),
            totalMinutes = secondsToMinutes(route.optString("duration")),
            totalMeters = route.optInt("distanceMeters"),
            legMinutes = legMinutes,
        )
    }

    private fun waypoint(point: LatLng) = JSONObject().put(
        "location",
        JSONObject().put(
            "latLng",
            JSONObject().put("latitude", point.latitude).put("longitude", point.longitude),
        ),
    )

    /** SHA-1 of the app's signing certificate, formatted like Cloud Console expects. */
    @Suppress("DEPRECATION")
    private fun signingCertSha1(): String? = try {
        val pm = appContext.packageManager
        val signature = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                .signingInfo?.apkContentsSigners?.firstOrNull()
        } else {
            pm.getPackageInfo(appContext.packageName, PackageManager.GET_SIGNATURES)
                .signatures?.firstOrNull()
        }
        signature?.let { sig ->
            MessageDigest.getInstance("SHA-1").digest(sig.toByteArray())
                .joinToString("") { "%02X".format(it) }
        }
    } catch (e: Exception) {
        null
    }

    companion object {
        private const val TAG = "WalkingRouteClient"

        // Shared across screens/instances for the life of the app process.
        private val cache = java.util.concurrent.ConcurrentHashMap<List<LatLng>, WalkingRoute>()
        private const val ENDPOINT = "https://routes.googleapis.com/directions/v2:computeRoutes"
        private const val FIELD_MASK =
            "routes.duration,routes.distanceMeters,routes.polyline.encodedPolyline,routes.legs.duration"

        /** Routes API durations look like "754s". */
        private fun secondsToMinutes(duration: String): Int {
            val seconds = duration.removeSuffix("s").toDoubleOrNull() ?: return 0
            return ((seconds + 59) / 60).toInt()
        }

        /** Standard Google encoded-polyline decoding. */
        fun decodePolyline(encoded: String): List<LatLng> {
            val points = mutableListOf<LatLng>()
            var index = 0
            var lat = 0
            var lng = 0
            while (index < encoded.length) {
                var result = 0
                var shift = 0
                var b: Int
                do {
                    b = encoded[index++].code - 63
                    result = result or ((b and 0x1f) shl shift)
                    shift += 5
                } while (b >= 0x20)
                lat += if (result and 1 != 0) (result shr 1).inv() else result shr 1

                result = 0
                shift = 0
                do {
                    b = encoded[index++].code - 63
                    result = result or ((b and 0x1f) shl shift)
                    shift += 5
                } while (b >= 0x20)
                lng += if (result and 1 != 0) (result shr 1).inv() else result shr 1

                points += LatLng(lat / 1e5, lng / 1e5)
            }
            return points
        }
    }
}
