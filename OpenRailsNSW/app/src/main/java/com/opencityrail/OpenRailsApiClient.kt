package com.opencityrail

import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.IOException
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Url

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

class OpenRailsApiClient(httpClient: OkHttpClient = OkHttpClient()) {
    private val service = Retrofit.Builder()
        .baseUrl("https://localhost/")
        .client(httpClient)
        .addConverterFactory(
            MoshiConverterFactory.create(
                Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
            )
        )
        .build()
        .create(OpenRailsApi::class.java)

    suspend fun fetchVehicles(baseUrl: String): VehicleFeed {
        val url = buildVehiclesUrl(baseUrl)
        val response = service.getVehicles(url)
        if (!response.isSuccessful) {
            throw IOException("Server returned HTTP ${response.code()}")
        }
        val body = response.body()
            ?: throw IOException("Server returned an empty response.")
        return body.toVehicleFeed()
    }

    private fun buildVehiclesUrl(baseUrl: String): String {
        val base = baseUrl.trim().trimEnd('/').toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Enter a valid HTTPS server address.")
        if (!base.isHttps) {
            throw IllegalArgumentException("The server address must use HTTPS.")
        }
        return base.newBuilder()
            .addPathSegments("api/vehicles")
            .build()
            .toString()
    }

    private fun VehicleApiResponse.toVehicleFeed(): VehicleFeed {
        val vehicles = vehicles.orEmpty().mapIndexedNotNull { index, item ->
            val latitude = item.latitude ?: return@mapIndexedNotNull null
            val longitude = item.longitude ?: return@mapIndexedNotNull null
            if (!latitude.isFinite() || !longitude.isFinite()) return@mapIndexedNotNull null
            if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
                return@mapIndexedNotNull null
            }

            val routeColor = normalizeColor(item.routeColor.orEmpty()) ?: DEFAULT_ROUTE_COLOR
            val textColor = normalizeColor(item.routeTextColor.orEmpty())
                ?: readableTextColor(routeColor)
            TrackedVehicle(
                id = item.id.clean()
                    .ifBlank { item.label.clean() }
                    .ifBlank { "Unknown vehicle ${index + 1}" },
                runNumber = item.runNumber.clean(),
                routeName = item.routeName.clean()
                    .ifBlank { item.routeId.clean() }
                    .ifBlank { "Train" },
                destination = item.destination.clean().ifBlank { "Destination unavailable" },
                stopName = item.stopName.clean().ifBlank { item.stopId.clean() },
                setName = item.setName.clean(),
                vehicleClass = item.vehicleClass.clean(),
                tripId = item.tripId.clean(),
                routeId = item.routeId.clean(),
                latitude = latitude,
                longitude = longitude,
                speedMetresPerSecond = item.speed?.takeIf { it.isFinite() },
                bearing = item.bearing?.takeIf { it.isFinite() },
                ageSeconds = item.ageSeconds?.takeIf { it >= 0 },
                routeColor = routeColor,
                textColor = textColor
            )
        }
        return VehicleFeed(
            status = status.clean().ifBlank { "unknown" },
            message = message.clean(),
            updatedAt = updatedAt.clean().ifBlank { null },
            vehicles = vehicles
        )
    }

    private fun String?.clean(): String = this.orEmpty().trim()

    private fun normalizeColor(value: String): String? {
        val color = value.trim().removePrefix("#")
        return if (color.matches(Regex("[0-9a-fA-F]{6}"))) "#${color.uppercase()}" else null
    }

    private fun readableTextColor(color: String): String {
        val channels = color.removePrefix("#").chunked(2).map { it.toInt(16) / 255.0 }
        val luminance = 0.2126 * channels[0] + 0.7152 * channels[1] + 0.0722 * channels[2]
        return if (luminance > 0.62) "#101820" else "#FFFFFF"
    }

    companion object {
        private const val DEFAULT_ROUTE_COLOR = "#71808E"
    }
}

private interface OpenRailsApi {
    @GET
    suspend fun getVehicles(@Url url: String): Response<VehicleApiResponse>
}

private data class VehicleApiResponse(
    val status: String? = null,
    val message: String? = null,
    @Json(name = "updated_at") val updatedAt: String? = null,
    val vehicles: List<VehicleApiItem>? = null
)

private data class VehicleApiItem(
    val id: String? = null,
    val label: String? = null,
    @Json(name = "run_number") val runNumber: String? = null,
    @Json(name = "route_name") val routeName: String? = null,
    @Json(name = "route_id") val routeId: String? = null,
    val destination: String? = null,
    @Json(name = "stop_name") val stopName: String? = null,
    @Json(name = "stop_id") val stopId: String? = null,
    @Json(name = "set_name") val setName: String? = null,
    @Json(name = "vehicle_category_id") val vehicleClass: String? = null,
    @Json(name = "trip_id") val tripId: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val speed: Double? = null,
    val bearing: Double? = null,
    @Json(name = "age_seconds") val ageSeconds: Int? = null,
    @Json(name = "route_color") val routeColor: String? = null,
    @Json(name = "route_text_color") val routeTextColor: String? = null
)
