package com.opencityrail

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class TrackedVehicle(
    val id: String,
    val runNumber: String,
    val routeName: String,
    val destination: String,
    val stopName: String,
    val setName: String,
    val vehicleClass: String,
    val tripId: String,
    val routeId: String,
    val latitude: Double,
    val longitude: Double,
    val speedMetresPerSecond: Double?,
    val bearing: Double?,
    val ageSeconds: Int?,
    val routeColor: String,
    val textColor: String
) {
    val markerLabel: String
        get() = runNumber.ifBlank { routeName.takeIf { it.length <= 5 }.orEmpty() }
}

data class VehicleFeed(
    val status: String,
    val message: String,
    val updatedAt: String?,
    val vehicles: List<TrackedVehicle>
)

class OpenRailsApiClient(private val httpClient: OkHttpClient = defaultHttpClient()) {
    fun fetchVehicles(baseUrl: String): VehicleFeed {
        val base = baseUrl.trim().trimEnd('/').toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Enter a valid HTTPS server address.")
        if (!base.isHttps) {
            throw IllegalArgumentException("The server address must use HTTPS.")
        }

        val url = base.newBuilder()
            .addPathSegments("api/vehicles")
            .build()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "OpenRailsNSW-Android/0.2.0")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Server returned HTTP ${response.code}")
            }
            val body = response.body?.string()
                ?: throw IOException("Server returned an empty response.")
            return parseFeed(JSONObject(body))
        }
    }

    private fun parseFeed(root: JSONObject): VehicleFeed {
        val vehiclesJson = root.optJSONArray("vehicles")
        val vehicles = ArrayList<TrackedVehicle>(vehiclesJson?.length() ?: 0)
        if (vehiclesJson != null) {
            for (index in 0 until vehiclesJson.length()) {
                val item = vehiclesJson.optJSONObject(index) ?: continue
                val latitude = item.optDoubleOrNull("latitude") ?: continue
                val longitude = item.optDoubleOrNull("longitude") ?: continue
                if (!latitude.isFinite() || !longitude.isFinite()) continue
                if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) continue

                val routeColor = normalizeColor(item.optStringOrEmpty("route_color")) ?: DEFAULT_ROUTE_COLOR
                val textColor = normalizeColor(item.optStringOrEmpty("route_text_color"))
                    ?: readableTextColor(routeColor)
                vehicles += TrackedVehicle(
                    id = item.optStringOrEmpty("id")
                        .ifBlank { item.optStringOrEmpty("label") }
                        .ifBlank { "Unknown vehicle ${index + 1}" },
                    runNumber = item.optStringOrEmpty("run_number"),
                    routeName = item.optStringOrEmpty("route_name")
                        .ifBlank { item.optStringOrEmpty("route_id") }
                        .ifBlank { "Train" },
                    destination = item.optStringOrEmpty("destination")
                        .ifBlank { "Destination unavailable" },
                    stopName = item.optStringOrEmpty("stop_name")
                        .ifBlank { item.optStringOrEmpty("stop_id") },
                    setName = item.optStringOrEmpty("set_name"),
                    vehicleClass = item.optStringOrEmpty("vehicle_category_id"),
                    tripId = item.optStringOrEmpty("trip_id"),
                    routeId = item.optStringOrEmpty("route_id"),
                    latitude = latitude,
                    longitude = longitude,
                    speedMetresPerSecond = item.optDoubleOrNull("speed"),
                    bearing = item.optDoubleOrNull("bearing"),
                    ageSeconds = item.optIntOrNull("age_seconds"),
                    routeColor = routeColor,
                    textColor = textColor
                )
            }
        }
        return VehicleFeed(
            status = root.optStringOrEmpty("status").ifBlank { "unknown" },
            message = root.optStringOrEmpty("message"),
            updatedAt = root.optStringOrEmpty("updated_at").ifBlank { null },
            vehicles = vehicles
        )
    }

    private fun normalizeColor(value: String): String? {
        val color = value.trim().removePrefix("#")
        return if (color.matches(Regex("[0-9a-fA-F]{6}"))) "#${color.uppercase()}" else null
    }

    private fun readableTextColor(color: String): String {
        val channels = color.removePrefix("#").chunked(2).map { it.toInt(16) / 255.0 }
        val luminance = 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2]
        return if (luminance > 0.62) "#101820" else "#FFFFFF"
    }

    private fun JSONObject.optStringOrEmpty(name: String): String =
        if (isNull(name)) "" else optString(name, "").trim()

    private fun JSONObject.optDoubleOrNull(name: String): Double? {
        if (isNull(name) || !has(name)) return null
        val value = optDouble(name, Double.NaN)
        return value.takeIf { it.isFinite() }
    }

    private fun JSONObject.optIntOrNull(name: String): Int? {
        if (isNull(name) || !has(name)) return null
        return optInt(name, -1).takeIf { it >= 0 }
    }

    companion object {
        private const val DEFAULT_ROUTE_COLOR = "#71808E"

        private fun defaultHttpClient() = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}
