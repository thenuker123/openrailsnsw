package com.opencityrail

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.PointF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import io.appwrite.Client
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.PropertyFactory.circleColor
import org.maplibre.android.style.layers.PropertyFactory.circleRadius
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeColor
import org.maplibre.android.style.layers.PropertyFactory.circleStrokeWidth
import org.maplibre.android.style.layers.PropertyFactory.textAllowOverlap
import org.maplibre.android.style.layers.PropertyFactory.textColor
import org.maplibre.android.style.layers.PropertyFactory.textField
import org.maplibre.android.style.layers.PropertyFactory.textHaloColor
import org.maplibre.android.style.layers.PropertyFactory.textHaloWidth
import org.maplibre.android.style.layers.PropertyFactory.textIgnorePlacement
import org.maplibre.android.style.layers.PropertyFactory.textSize
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : Activity() {

    private lateinit var mapView: MapView
    private lateinit var statusText: TextView
    private lateinit var countText: TextView
    private lateinit var vehicleList: LinearLayout
    private lateinit var listScroll: ScrollView
    private lateinit var searchInput: EditText
    private lateinit var panelToggle: TextView
    private lateinit var apiClient: OpenRailsApiClient
    private lateinit var appwriteClient: Client

    private val activityScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val preferences by lazy { getSharedPreferences(PREFERENCES_NAME, MODE_PRIVATE) }
    private var mapLibreMap: MapLibreMap? = null
    private var trainSource: GeoJsonSource? = null
    private var mapReady = false
    private var screenActive = false
    private var refreshPending = false
    private var panelExpanded = true
    private var refreshJob: Job? = null
    private var pollingJob: Job? = null
    private var latestVehicles: List<TrackedVehicle> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(11, 17, 25)
        window.navigationBarColor = Color.rgb(11, 17, 25)

        val mapHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "OpenRailsNSW-Android/0.2.0")
                    .build()
                chain.proceed(request)
            }
            .build()
        MapLibre.getInstance(this)
        HttpRequestUtil.setOkHttpClient(mapHttpClient)
        apiClient = OpenRailsApiClient(mapHttpClient)
        appwriteClient = Client(this)
            .setEndpoint(BuildConfig.APPWRITE_ENDPOINT)
            .setProject(BuildConfig.APPWRITE_PROJECT_ID)

        buildScreen(savedInstanceState)
    }

    private fun buildScreen(savedInstanceState: Bundle?) {
        val root = FrameLayout(this).apply { setBackgroundColor(BACKGROUND) }
        mapView = MapView(this).also { it.onCreate(savedInstanceState) }
        root.addView(
            mapView,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val topPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(12), dp(12))
            background = roundedBackground(PANEL, 18, PANEL_BORDER)
            elevation = dp(6).toFloat()
        }
        val topRow = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleColumn.addView(label("OPENRAILS NSW", 14f, TEXT_PRIMARY, true))
        statusText = label("Connecting to live trains…", 12f, TEXT_MUTED)
        statusText.maxLines = 2
        statusText.ellipsize = TextUtils.TruncateAt.END
        statusText.setPadding(0, dp(4), 0, 0)
        titleColumn.addView(statusText)
        topRow.addView(titleColumn)
        topRow.addView(actionButton("↻", "Refresh train positions") { requestRefresh() })
        topRow.addView(actionButton("⚙", "Configure data server") { showServerSettings() })
        topPanel.addView(topRow)

        searchInput = EditText(this).apply {
            hint = "Search run, route or destination"
            setSingleLine(true)
            textSize = 14f
            setTextColor(TEXT_PRIMARY)
            setHintTextColor(TEXT_DIM)
            setPadding(dp(12), 0, dp(12), 0)
            background = roundedBackground(INPUT, 10, PANEL_BORDER)
            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44)
            ).apply { topMargin = dp(12) }
            layoutParams = params
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) =
                    renderVehicleList()
                override fun afterTextChanged(s: Editable?) = Unit
            })
        }
        topPanel.addView(searchInput)

        root.addView(
            topPanel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            ).apply {
                setMargins(dp(12), dp(12), dp(12), 0)
            }
        )

        val recenter = actionButton("⌖", "Return to Sydney") {
            mapLibreMap?.animateCamera(
                org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                    LatLng(SYDNEY_LATITUDE, SYDNEY_LONGITUDE),
                    SYDNEY_ZOOM
                )
            )
        }
        root.addView(
            recenter,
            FrameLayout.LayoutParams(dp(46), dp(46), Gravity.END or Gravity.CENTER_VERTICAL)
                .apply { setMargins(0, 0, dp(12), dp(28)) }
        )

        val bottomPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(10))
            background = roundedBackground(PANEL, 18, PANEL_BORDER)
            elevation = dp(8).toFloat()
        }
        val panelHeader = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
        }
        val headingColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        headingColumn.addView(label("LIVE TRAINS", 11f, TEXT_MUTED, true))
        countText = label("Waiting for data", 15f, TEXT_PRIMARY, true).also {
            it.setPadding(0, dp(3), 0, 0)
        }
        headingColumn.addView(countText)
        panelHeader.addView(headingColumn)
        panelToggle = actionButton("⌄", "Collapse train list") { toggleVehiclePanel() }
        panelHeader.addView(panelToggle)
        bottomPanel.addView(panelHeader)

        listScroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        vehicleList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        listScroll.addView(
            vehicleList,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        bottomPanel.addView(
            listScroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(205)
            )
        )

        val attribution = label("© OpenStreetMap contributors", 10f, TEXT_MUTED)
        attribution.gravity = Gravity.END
        attribution.setPadding(0, dp(6), 0, 0)
        attribution.setOnClickListener {
            startActivity(
                android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://www.openstreetmap.org/copyright")
                )
            )
        }
        bottomPanel.addView(attribution)
        root.addView(
            bottomPanel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                setMargins(dp(12), 0, dp(12), dp(12))
            }
        )

        setContentView(root)

        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(SYDNEY_LATITUDE, SYDNEY_LONGITUDE))
                .zoom(SYDNEY_ZOOM)
                .build()
            map.setStyle(Style.Builder().fromJson(OSM_STYLE_JSON)) { style ->
                val source = GeoJsonSource(TRAIN_SOURCE_ID, EMPTY_FEATURE_COLLECTION)
                style.addSource(source)
                style.addLayer(
                    CircleLayer(TRAIN_LAYER_ID, TRAIN_SOURCE_ID).withProperties(
                        circleRadius(7f),
                        circleColor(Expression.get("marker_color")),
                        circleStrokeWidth(2f),
                        circleStrokeColor("#101820")
                    )
                )
                style.addLayer(
                    SymbolLayer(TRAIN_LABEL_LAYER_ID, TRAIN_SOURCE_ID).withProperties(
                        textField(Expression.get("marker_label")),
                        textSize(10f),
                        textColor(Expression.get("label_color")),
                        textHaloColor("#101820"),
                        textHaloWidth(1f),
                        textAllowOverlap(true),
                        textIgnorePlacement(true)
                    )
                )
                trainSource = source
                mapReady = true
                statusText.text = "Map ready · loading live train positions"
                installTrainTapListener(map)
                if (screenActive) startPolling()
            }
        }
    }

    private fun installTrainTapListener(map: MapLibreMap) {
        map.addOnMapClickListener { latLng ->
            val point: PointF = map.projection.toScreenLocation(latLng)
            val feature = map.queryRenderedFeatures(point, TRAIN_LAYER_ID)
                .firstOrNull()
            val vehicleId = feature?.getStringProperty("vehicle_id")
            val vehicle = latestVehicles.firstOrNull { it.id == vehicleId }
            if (vehicle == null) {
                false
            } else {
                showVehicleDetails(vehicle)
                true
            }
        }
    }

    private fun requestRefresh() {
        if (!screenActive || !mapReady) return
        if (refreshJob?.isActive == true) {
            refreshPending = true
            return
        }

        refreshJob = activityScope.launch {
            do {
                refreshPending = false
                statusText.text = "Updating live train positions…"
                val baseUrl = preferences.getString(API_BASE_URL_KEY, BuildConfig.OPENRAILS_API_BASE_URL)
                    ?: BuildConfig.OPENRAILS_API_BASE_URL
                try {
                    val feed = apiClient.fetchVehicles(baseUrl)
                    if (!screenActive || isFinishing || isDestroyed) return@launch
                    latestVehicles = feed.vehicles
                    trainSource?.setGeoJson(toFeatureCollectionJson(feed.vehicles))
                    val time = feed.updatedAt?.substringAfter('T')?.take(8)
                        ?: SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
                    val status = when (feed.status) {
                        "live" -> "LIVE"
                        "demo" -> "DEMO"
                        else -> feed.status.uppercase(Locale.getDefault())
                    }
                    statusText.text = "$status · updated $time"
                    if (feed.message.isNotBlank() && feed.status != "live") {
                        statusText.text = "$status · ${feed.message}"
                    }
                    countText.text = "${feed.vehicles.size} ${if (feed.vehicles.size == 1) "train" else "trains"}"
                    renderVehicleList()
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    if (!screenActive || isFinishing || isDestroyed) return@launch
                    val error = exception.message ?: "Check your connection and server address."
                    statusText.text = "Unable to load trains · $error"
                    if (latestVehicles.isEmpty()) {
                        countText.text = "No train positions"
                        renderEmptyMessage("Could not load live data. Tap ↻ to retry or ⚙ to change the server.")
                    }
                }
            }
            while (refreshPending && screenActive)
        }
    }

    private fun startPolling() {
        if (!screenActive || !mapReady || pollingJob?.isActive == true) return
        pollingJob = activityScope.launch {
            while (isActive) {
                requestRefresh()
                refreshJob?.join()
                delay(REFRESH_INTERVAL_MS)
            }
        }
    }

    private fun renderVehicleList() {
        if (!::vehicleList.isInitialized) return
        vehicleList.removeAllViews()
        val query = searchInput.text?.toString()?.trim()?.lowercase(Locale.getDefault()).orEmpty()
        val visible = latestVehicles.filter { vehicle ->
            query.isBlank() || listOf(
                vehicle.id,
                vehicle.runNumber,
                vehicle.routeName,
                vehicle.routeId,
                vehicle.destination,
                vehicle.stopName,
                vehicle.setName
            ).any { it.lowercase(Locale.getDefault()).contains(query) }
        }

        if (visible.isEmpty()) {
            val message = if (latestVehicles.isEmpty()) {
                "Train positions will appear here when the feed is available."
            } else {
                "No trains match “$query”."
            }
            renderEmptyMessage(message)
            return
        }

        visible.take(MAX_VISIBLE_LIST_ITEMS).forEach { vehicle ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(9), dp(10), dp(9))
                background = roundedBackground(ROW, 11, ROW_BORDER)
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    mapLibreMap?.animateCamera(
                        org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                            LatLng(vehicle.latitude, vehicle.longitude),
                            14.0
                        )
                    )
                    showVehicleDetails(vehicle)
                }
            }
            val colorStripe = View(this).apply {
                background = roundedBackground(Color.parseColor(vehicle.routeColor), 3)
            }
            row.addView(
                colorStripe,
                LinearLayout.LayoutParams(dp(4), dp(38)).apply { rightMargin = dp(10) }
            )
            val textColumn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val serviceTitle = buildString {
                if (vehicle.runNumber.isNotBlank()) append("${vehicle.runNumber} · ")
                append(vehicle.routeName)
                if (vehicle.destination.isNotBlank()) append(" → ${vehicle.destination}")
            }
            textColumn.addView(label(serviceTitle, 13f, TEXT_PRIMARY, true))
            val metadata = listOfNotNull(
                vehicle.setName.takeIf { it.isNotBlank() },
                vehicle.stopName.takeIf { it.isNotBlank() }?.let { "Near $it" },
                vehicle.ageSeconds?.let { "${it}s ago" }
            ).joinToString(" · ")
            textColumn.addView(
                label(metadata.ifBlank { "Tap for live service details" }, 11f, TEXT_MUTED)
            )
            row.addView(textColumn)
            vehicleList.addView(
                row,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            )
        }
        if (visible.size > MAX_VISIBLE_LIST_ITEMS) {
            vehicleList.addView(
                label("Showing first $MAX_VISIBLE_LIST_ITEMS trains · search to narrow results", 11f, TEXT_MUTED).apply {
                    setPadding(dp(4), dp(4), dp(4), dp(8))
                }
            )
        }
    }

    private fun renderEmptyMessage(message: String) {
        vehicleList.removeAllViews()
        vehicleList.addView(
            label(message, 12f, TEXT_MUTED).apply {
                setPadding(dp(3), dp(12), dp(3), dp(16))
            }
        )
    }

    private fun toggleVehiclePanel() {
        panelExpanded = !panelExpanded
        listScroll.visibility = if (panelExpanded) View.VISIBLE else View.GONE
        searchInput.visibility = if (panelExpanded) View.VISIBLE else View.GONE
        panelToggle.text = if (panelExpanded) "⌄" else "⌃"
        panelToggle.contentDescription = if (panelExpanded) "Collapse train list" else "Expand train list"
    }

    private fun showVehicleDetails(vehicle: TrackedVehicle) {
        val speed = vehicle.speedMetresPerSecond?.let { "%.0f km/h".format(Locale.getDefault(), it * 3.6) }
            ?: "Unavailable"
        val bearing = vehicle.bearing?.let { bearingDirection(it) } ?: "Unavailable"
        val details = buildString {
            append(vehicle.routeName)
            append(" → ")
            append(vehicle.destination)
            append("\n\n")
            append("Run number: ${vehicle.runNumber.ifBlank { "—" }}\n")
            append("Vehicle: ${vehicle.id.ifBlank { "—" }}\n")
            append("Train class: ${vehicle.vehicleClass.ifBlank { "Unknown" }}\n")
            append("Set: ${vehicle.setName.ifBlank { "Unknown" }}\n")
            append("Current stop: ${vehicle.stopName.ifBlank { "Unavailable" }}\n")
            append("Speed: $speed\n")
            append("Direction: $bearing\n")
            append("Last update: ${vehicle.ageSeconds?.let { "$it seconds ago" } ?: "Unknown"}")
        }
        AlertDialog.Builder(this)
            .setTitle(vehicle.runNumber.ifBlank { vehicle.routeName })
            .setMessage(details)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun showServerSettings() {
        val input = EditText(this).apply {
            setSingleLine(true)
            setText(preferences.getString(API_BASE_URL_KEY, BuildConfig.OPENRAILS_API_BASE_URL))
            hint = "https://your-openrails-server.example"
            textSize = 14f
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = roundedBackground(INPUT, 10, PANEL_BORDER)
        }
        val appwritePing = actionButton(
            "Check Appwrite connection",
            "Ping the configured Appwrite project"
        ) {
            checkAppwriteConnection()
        }.apply {
            text = "Check Appwrite connection"
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)
            ).apply { topMargin = dp(8) }
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(4), dp(22), 0)
            addView(input)
            addView(appwritePing)
            addView(
                label("Uses the public /api/vehicles endpoint. No TfNSW key is stored in the app.", 12f, TEXT_MUTED).apply {
                    setPadding(0, dp(10), 0, 0)
                }
            )
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Data server")
            .setView(container)
            .setPositiveButton("Save", null)
            .setNeutralButton("Use default") { _, _ ->
                preferences.edit().remove(API_BASE_URL_KEY).apply()
                latestVehicles = emptyList()
                renderVehicleList()
                requestRefresh()
            }
            .setNegativeButton("Cancel", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val url = input.text.toString().trim().trimEnd('/')
                val parsed = Uri.parse(url)
                if (!parsed.scheme.equals("https", ignoreCase = true) || parsed.host.isNullOrBlank()) {
                    input.error = "Enter a valid HTTPS server address."
                    return@setOnClickListener
                }
                preferences.edit().putString(API_BASE_URL_KEY, url).apply()
                latestVehicles = emptyList()
                renderVehicleList()
                statusText.text = "Connecting to $url"
                requestRefresh()
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun checkAppwriteConnection() {
        activityScope.launch {
            try {
                appwriteClient.ping()
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Appwrite connected")
                    .setMessage("Successfully reached the configured Appwrite project.")
                    .setPositiveButton("OK", null)
                    .show()
            } catch (exception: Exception) {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Appwrite connection failed")
                    .setMessage(exception.message ?: "The Appwrite ping request failed.")
                    .setPositiveButton("OK", null)
                    .show()
            }
        }
    }

    private fun toFeatureCollectionJson(vehicles: List<TrackedVehicle>): String {
        val features = JSONArray()
        vehicles.forEach { vehicle ->
            val geometry = JSONObject()
                .put("type", "Point")
                .put("coordinates", JSONArray().put(vehicle.longitude).put(vehicle.latitude))
            val properties = JSONObject()
                .put("vehicle_id", vehicle.id)
                .put("marker_label", vehicle.markerLabel)
                .put("marker_color", vehicle.routeColor)
                .put("label_color", vehicle.textColor)
            features.put(
                JSONObject()
                    .put("type", "Feature")
                    .put("geometry", geometry)
                    .put("properties", properties)
            )
        }
        return JSONObject()
            .put("type", "FeatureCollection")
            .put("features", features)
            .toString()
    }

    private fun bearingDirection(bearing: Double): String {
        val directions = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        return directions[(Math.round(bearing / 45.0).toInt() % directions.size + directions.size) % directions.size]
    }

    private fun actionButton(text: String, description: String, action: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(TEXT_PRIMARY)
            contentDescription = description
            background = roundedBackground(ROW, 11, PANEL_BORDER)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                leftMargin = dp(7)
            }
        }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

    private fun roundedBackground(color: Int, radiusDp: Int, stroke: Int? = null) =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onStart() {
        super.onStart()
        mapView.onStart()
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
        screenActive = true
        if (mapReady) startPolling()
    }

    override fun onPause() {
        screenActive = false
        pollingJob?.cancel()
        pollingJob = null
        refreshJob?.cancel()
        refreshJob = null
        refreshPending = false
        mapView.onPause()
        super.onPause()
    }

    override fun onStop() {
        mapView.onStop()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        mapView.onSaveInstanceState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView.onLowMemory()
    }

    override fun onDestroy() {
        activityScope.cancel()
        mapView.onDestroy()
        super.onDestroy()
    }

    companion object {
        private const val PREFERENCES_NAME = "openrails_native"
        private const val API_BASE_URL_KEY = "api_base_url"
        private const val REFRESH_INTERVAL_MS = 15_000L
        private const val MAX_VISIBLE_LIST_ITEMS = 30
        private const val TRAIN_SOURCE_ID = "sydney-trains-source"
        private const val TRAIN_LAYER_ID = "sydney-trains-markers"
        private const val TRAIN_LABEL_LAYER_ID = "sydney-trains-labels"
        private const val EMPTY_FEATURE_COLLECTION = "{\"type\":\"FeatureCollection\",\"features\":[]}"
        private const val SYDNEY_LATITUDE = -33.8688
        private const val SYDNEY_LONGITUDE = 151.2093
        private const val SYDNEY_ZOOM = 10.4

        private val BACKGROUND = Color.rgb(11, 17, 25)
        private val PANEL = Color.rgb(16, 25, 35)
        private val PANEL_BORDER = Color.rgb(43, 59, 77)
        private val INPUT = Color.rgb(13, 21, 30)
        private val ROW = Color.rgb(20, 30, 41)
        private val ROW_BORDER = Color.rgb(37, 51, 68)
        private val TEXT_PRIMARY = Color.rgb(234, 241, 247)
        private val TEXT_MUTED = Color.rgb(140, 157, 174)
        private val TEXT_DIM = Color.rgb(96, 114, 132)

        private const val OSM_STYLE_JSON = """
            {
              "version": 8,
              "name": "OpenStreetMap",
              "sources": {
                "osm-raster": {
                  "type": "raster",
                  "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
                  "tileSize": 256,
                  "attribution": "© OpenStreetMap contributors"
                }
              },
              "layers": [
                {
                  "id": "osm-base",
                  "type": "raster",
                  "source": "osm-raster",
                  "minzoom": 0,
                  "maxzoom": 19
                }
              ]
            }
        """
    }
}
