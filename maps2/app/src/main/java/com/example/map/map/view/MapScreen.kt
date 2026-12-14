package com.example.map.map.view

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.location.LocationManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.StyleSpan
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import com.example.map.R
import com.example.map.view.MapHeaderBar
import com.example.map.map.model.Alert
import com.example.map.map.model.AlertStatus
import com.example.map.map.model.AlertZone
import com.example.map.map.repository.AlertZoneRepository
import com.example.map.map.util.MapAssetHelper
import com.example.map.map.viewmodel.MapViewModel
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

class MapScreen : ComponentActivity() {

    private val defaultLatLng = LatLng(4.084461, -76.193498)
    private lateinit var mapView: MapView
    private lateinit var mapLibreMap: MapLibreMap
    private lateinit var viewModel: MapViewModel
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var alertZoneRepository: AlertZoneRepository

    private lateinit var locationStateContainer: LinearLayout
    private lateinit var enableLocationButton: Button

    private lateinit var btnAtender: Button
    private lateinit var btnMostrarInformacion: Button
    private lateinit var btnAtendida: Button
    private lateinit var infoPanel: View
    private lateinit var tvInfoAddress: TextView
    private lateinit var tvInfoExtra: TextView

    private var currentUserLocation: LatLng? = null

    // --- Seguimiento GPS (solo mientras la pantalla está en primer plano) ---
    private var isScreenActive = false
    private var isLocationUpdatesActive = false
    private var initialFixInFlight = false
    private var hasCenteredOnUser = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            val location = result.lastLocation ?: return
            onUserLocationReceived(LatLng(location.latitude, location.longitude))
        }
    }
    private var isReceiverRegistered = false
    private var isMapReady = false

    // Controla el toggle "Mostrar información" / "Esconder información".
    // Es un estado propio de la UI, independiente de AlertStatus, para que
    // el polling o un refresco de la misma alerta nunca lo reinicie ni
    // reabra el panel automáticamente.
    private var isInfoPanelVisible = false

    // Últimos valores con los que se configuraron los controles de alerta.
    // Solo sirven para detectar un cambio REAL de alerta seleccionada o de
    // estado, y así reiniciar el panel únicamente en ese caso (no en cada
    // refresco del polling con la misma alerta).
    private var lastUiSelectedId: Int? = null
    private var lastUiStatus: AlertStatus? = null

    private var infoPanelStyled = false
    private var buttonsStyled = false
    private var actionInProgress = false

    private var bmpType: Bitmap? = null
    private var bmpPlace: Bitmap? = null
    private var bmpInjured: Bitmap? = null
    private var bmpNow: Bitmap? = null
    private var bmpPerson: Bitmap? = null
    private var bmpNote: Bitmap? = null

    // --- Estado para "Limitar zona" ---
    // IDLE → PICK_FIRST → PICK_SECOND → PREVIEW → (confirmar | cancelar) → IDLE.
    // Mientras no se confirma, NADA se guarda ni se envía al ViewModel.
    private enum class ZonePhase { IDLE, PICK_FIRST, PICK_SECOND, PREVIEW }

    private var zonePhase = ZonePhase.IDLE
    private var zoneCornerA: LatLng? = null
    private var zoneCornerB: LatLng? = null
    private val hasZoneState = mutableStateOf(false)

    // --- Overlays de guía (solo UI) ---
    private var headerHeightPx = 0
    private lateinit var overlayColumn: LinearLayout
    private lateinit var guidanceCard: LinearLayout
    private lateinit var tvGuidanceTitle: TextView
    private lateinit var tvGuidanceBody: TextView
    private lateinit var guidanceButtons: LinearLayout
    private lateinit var btnGuidancePrimary: Button
    private lateinit var btnGuidanceSecondary: Button
    private var guidancePrimaryAction: (() -> Unit)? = null
    private var guidanceSecondaryAction: (() -> Unit)? = null

    // Panel lateral izquierdo (resumen + lista)
    private lateinit var sideToggle: TextView
    private lateinit var sidePanel: ScrollView
    private lateinit var sidePanelContent: LinearLayout
    private var sidePanelOpen = false
    private var lastSidePanelSignature: String? = null

    // Vértices arrastrables de la zona provisional
    private lateinit var handleA: View
    private lateinit var handleB: View

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var loadPointsRunnable: Runnable

    private val locationProviderStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            if (action == LocationManager.PROVIDERS_CHANGED_ACTION || action == LocationManager.MODE_CHANGED_ACTION) {
                syncLocationStateAndFetchIfPossible()
            }
        }
    }

    private val locationPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val fineGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (fineGranted || coarseGranted) {
            syncLocationStateAndFetchIfPossible()
        } else {
            Toast.makeText(this, "Permiso de ubicacion denegado. Mostrando mapa general.", Toast.LENGTH_LONG).show()
            moveCameraTo(defaultLatLng)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(applicationContext)
        setContentView(R.layout.activity_map_screen)

        mapView = findViewById(R.id.mapLibreView)
        locationStateContainer = findViewById(R.id.locationStateContainer)
        enableLocationButton = findViewById(R.id.btnEnableLocation)

        btnAtender = findViewById(R.id.btnAtender)
        btnMostrarInformacion = findViewById(R.id.btnMostrarInformacion)
        btnAtendida = findViewById(R.id.btnAtendida)
        infoPanel = findViewById(R.id.infoPanel)
        tvInfoAddress = findViewById(R.id.tvInfoAddress)
        tvInfoExtra = findViewById(R.id.tvInfoExtra)

        viewModel = ViewModelProvider(this)[MapViewModel::class.java]
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        alertZoneRepository = AlertZoneRepository(this)

        // Se conoce desde el inicio si hay zona guardada, para no mostrar
        // por error la tarjeta «Zona no delimitada» mientras carga el mapa.
        hasZoneState.value = alertZoneRepository.getZone() != null

        mapView.onCreate(savedInstanceState)
        setupMap()
        setupHeaderOverlay()
        setupGuidanceOverlay()
        setupZoneHandles()
        observeAlerts()
        observeSelectedAlert()
        observeAlertStatus()
        observeRoute()
        observeLocationState()
        setupLocationUiActions()
        setupAlertButtons()
        styleMapButtons()
        applyBottomInsets(btnAtender, btnMostrarInformacion, btnAtendida)
        refreshOverlays()
        viewModel.loadPoints()
        requestLocationPermissions()
    }

    /**
     * Agrega el EmergencyHeader (Compose) como overlay sobre el layout XML
     * existente, sin modificar activity_map_screen.xml. Se añade directamente
     * sobre el FrameLayout raíz de la Activity (android.R.id.content).
     *
     * Además, una vez que el header termina de dibujarse, se mide su altura
     * real y se aplica como desplazamiento superior del infoPanel y de la
     * columna de guía, para que queden justo debajo del header.
     */
    private fun setupHeaderOverlay() {
        val composeHeader = ComposeView(this).apply {
            setContent {
                MapHeaderBar(
                    hasZone = hasZoneState.value,
                    onLimitarZonaClick = { startZoneSelection() },
                    onLimpiarZonaClick = { clearZone() }
                )
            }
        }
        val rootContent = findViewById<ViewGroup>(android.R.id.content)
        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP
        )
        rootContent.addView(composeHeader, params)

        composeHeader.viewTreeObserver.addOnGlobalLayoutListener(object : ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                val headerHeight = composeHeader.height
                if (headerHeight > 0) {
                    headerHeightPx = headerHeight
                    applyInfoPanelTopOffset(headerHeight)
                    applyOverlayTopOffset()
                    composeHeader.viewTreeObserver.removeOnGlobalLayoutListener(this)
                }
            }
        })
    }

    /**
     * Desplaza el infoPanel verticalmente para que quede debajo del header,
     * usando la altura real medida del header (no un valor hardcodeado).
     */
    private fun applyInfoPanelTopOffset(headerHeightPx: Int) {
        val layoutParams = infoPanel.layoutParams
        if (layoutParams is ViewGroup.MarginLayoutParams) {
            layoutParams.topMargin = headerHeightPx
            infoPanel.layoutParams = layoutParams
        } else {
            infoPanel.setPadding(
                infoPanel.paddingLeft,
                headerHeightPx,
                infoPanel.paddingRight,
                infoPanel.paddingBottom
            )
        }
    }

    private fun applyOverlayTopOffset() {
        if (!::overlayColumn.isInitialized) return
        val lp = overlayColumn.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        lp.topMargin = headerHeightPx + dp(8)
        overlayColumn.layoutParams = lp
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun setupMap() {
        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.addOnMapClickListener { latLng -> onMapClick(latLng) }
            // Los vértices de la zona provisional son Views superpuestas: se
            // reubican cuando la cámara se mueve para seguir su coordenada.
            map.addOnCameraMoveListener { repositionHandles() }
            map.addOnCameraIdleListener { repositionHandles() }
            try {
                val pmtilesFile = MapAssetHelper.ensurePmtilesFile(this)
                val styleJson = MapAssetHelper.loadStyleJson(this, pmtilesFile)
                map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
                    setupOverlayLayers(style)
                    isMapReady = true
                    map.moveCamera(
                        CameraUpdateFactory.newLatLngZoom(defaultLatLng, 15.0)
                    )
                    syncLocationStateAndFetchIfPossible()
                    redrawAlertPoints()

                    // Restaurar zona guardada localmente (si existe)
                    val savedZone = alertZoneRepository.getZone()
                    viewModel.setAlertZone(savedZone)
                    hasZoneState.value = savedZone != null
                    drawZoneRectangle(savedZone)
                    refreshOverlays()
                }
            } catch (error: Exception) {
                Log.e("MapScreen", "No fue posible cargar el mapa offline.", error)
                Toast.makeText(
                    this,
                    "No fue posible cargar tulua.pmtiles desde assets.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun setupOverlayLayers(style: Style) {
        addMarkerImages(style)

        style.addSource(GeoJsonSource(USER_SOURCE_ID))
        style.addLayer(
            SymbolLayer(USER_LAYER_ID, USER_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(ICON_OFFICER),
                PropertyFactory.iconSize(1f),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_CENTER),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true)
            )
        )

        // Misma fuente y la misma capa para todas las alertas.
        // El icono sale de la propiedad "marker": pin rojo (pendiente),
        // pin rojo con aro (seleccionada) o pin naranja (en atención).
        style.addSource(GeoJsonSource(POINTS_SOURCE_ID))
        style.addLayer(
            SymbolLayer(POINTS_LAYER_ID, POINTS_SOURCE_ID).withProperties(
                PropertyFactory.iconImage(Expression.get(PROP_MARKER)),
                PropertyFactory.iconSize(1f),
                PropertyFactory.iconAnchor(Property.ICON_ANCHOR_BOTTOM),
                PropertyFactory.iconAllowOverlap(true),
                PropertyFactory.iconIgnorePlacement(true),
                PropertyFactory.symbolSortKey(Expression.get(PROP_SORT))
            )
        )

        style.addSource(GeoJsonSource(ROUTE_SOURCE_ID))
        style.addLayer(
            LineLayer(ROUTE_LAYER_ID, ROUTE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.BLUE),
                PropertyFactory.lineWidth(5f)
            )
        )

        // --- Zona de emergencias (rectángulo azul semitransparente) ---
        style.addSource(GeoJsonSource(ZONE_SOURCE_ID))
        style.addLayer(
            FillLayer(ZONE_FILL_LAYER_ID, ZONE_SOURCE_ID).withProperties(
                PropertyFactory.fillColor(Color.parseColor("#2196F3")),
                PropertyFactory.fillOpacity(0.25f)
            )
        )
        style.addLayer(
            LineLayer(ZONE_LINE_LAYER_ID, ZONE_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Color.parseColor("#1565C0")),
                PropertyFactory.lineWidth(3f)
            )
        )

        // --- Zona PROVISIONAL (naranja, línea discontinua) ---
        // Se dibuja encima de la zona guardada, que se conserva intacta
        // hasta que el usuario confirme la nueva.
        style.addSource(GeoJsonSource(PREVIEW_SOURCE_ID))
        style.addLayer(
            FillLayer(PREVIEW_FILL_LAYER_ID, PREVIEW_SOURCE_ID).withProperties(
                PropertyFactory.fillColor(COLOR_PREVIEW),
                PropertyFactory.fillOpacity(0.22f)
            )
        )
        style.addLayer(
            LineLayer(PREVIEW_LINE_LAYER_ID, PREVIEW_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(COLOR_PREVIEW),
                PropertyFactory.lineWidth(3f),
                PropertyFactory.lineDasharray(arrayOf(2f, 2f))
            )
        )
    }

    // ---------------------------------------------------------------
    // Clic en el mapa: zona o selección de alerta
    // ---------------------------------------------------------------

    /**
     * - Si se está delimitando una zona, el clic va a la lógica de zona.
     * - Si no, se comprueba si el policía tocó un punto de alerta.
     */
    private fun onMapClick(latLng: LatLng): Boolean {
        if (zonePhase != ZonePhase.IDLE) {
            return onMapClickForZone(latLng)
        }
        return selectAlertAt(latLng)
    }

    /**
     * Consulta a MapLibre los features renderizados de POINTS_LAYER_ID cerca
     * del toque (área de ALERT_TAP_RADIUS_DP para facilitar el toque con el
     * dedo). Si hay varios, se elige el más cercano al toque. Devuelve true
     * solo si se tocó un punto de alerta.
     */
    private fun selectAlertAt(latLng: LatLng): Boolean {
        if (!isMapReady) return false

        val projection = mapLibreMap.projection
        val tapPoint = projection.toScreenLocation(latLng)
        val radiusPx = ALERT_TAP_RADIUS_DP * resources.displayMetrics.density
        val tapArea = RectF(
            tapPoint.x - radiusPx,
            tapPoint.y - radiusPx,
            tapPoint.x + radiusPx,
            tapPoint.y + radiusPx
        )

        val features = mapLibreMap.queryRenderedFeatures(tapArea, POINTS_LAYER_ID)
        if (features.isEmpty()) return false

        val tappedId = features
            .mapNotNull { feature ->
                val alertId = feature.getNumberProperty(PROP_ALERT_ID)?.toInt()
                    ?: return@mapNotNull null
                val point = feature.geometry() as? Point
                    ?: return@mapNotNull null
                val screen = projection.toScreenLocation(
                    LatLng(point.latitude(), point.longitude())
                )
                val dx = screen.x - tapPoint.x
                val dy = screen.y - tapPoint.y
                alertId to (dx * dx + dy * dy)
            }
            .minByOrNull { it.second }
            ?.first
            ?: return false

        val status = viewModel.getAlertStatus().value
        val selectedId = viewModel.getSelectedAlert().value?.id
        if (status == AlertStatus.EN_ATENCION && tappedId != selectedId) {
            // El ViewModel ignora la selección mientras hay una alerta EN_ATENCION.
            Toast.makeText(
                this,
                "Termina la atención actual para seleccionar otra alerta.",
                Toast.LENGTH_SHORT
            ).show()
            return true
        }

        viewModel.selectAlert(tappedId)
        return true
    }

    // ---------------------------------------------------------------
    // Limitar zona
    // ---------------------------------------------------------------

    private fun startZoneSelection() {
        zonePhase = ZonePhase.PICK_FIRST
        zoneCornerA = null
        zoneCornerB = null
        sidePanelOpen = false
        hideZoneHandles()
        drawPreviewRectangle(null)
        refreshOverlays()
    }

    private fun onMapClickForZone(point: LatLng): Boolean {
        when (zonePhase) {
            ZonePhase.PICK_FIRST -> {
                zoneCornerA = point
                zonePhase = ZonePhase.PICK_SECOND
                showHandle(handleA)
                refreshOverlays()
            }
            ZonePhase.PICK_SECOND -> {
                zoneCornerB = point
                zonePhase = ZonePhase.PREVIEW
                showHandle(handleB)
                drawPreviewRectangle()
                refreshOverlays()
            }
            // En la vista previa los toques sueltos en el mapa no hacen nada:
            // la zona se ajusta arrastrando los vértices.
            ZonePhase.PREVIEW -> Unit
            ZonePhase.IDLE -> return false
        }
        return true
    }

    /** Descarta la zona provisional. No toca la zona guardada. */
    private fun cancelZoneSelection() {
        zonePhase = ZonePhase.IDLE
        zoneCornerA = null
        zoneCornerB = null
        hideZoneHandles()
        drawPreviewRectangle(null)
        refreshOverlays()
    }

    /** Solo aquí se guarda la zona y se envía al ViewModel. */
    private fun confirmZoneSelection() {
        val a = zoneCornerA
        val b = zoneCornerB
        if (zonePhase != ZonePhase.PREVIEW || a == null || b == null) return

        if (a.latitude == b.latitude || a.longitude == b.longitude) {
            Toast.makeText(
                this,
                "Separa los vértices para que la zona tenga área.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val zone = AlertZone.fromCorners(
            firstLat = a.latitude,
            firstLng = a.longitude,
            secondLat = b.latitude,
            secondLng = b.longitude
        )

        zonePhase = ZonePhase.IDLE
        zoneCornerA = null
        zoneCornerB = null
        hideZoneHandles()
        drawPreviewRectangle(null)

        alertZoneRepository.saveZone(zone)
        viewModel.setAlertZone(zone)
        hasZoneState.value = true
        drawZoneRectangle(zone)
        refreshOverlays()

        Toast.makeText(this, "Zona guardada.", Toast.LENGTH_SHORT).show()
    }

    private fun clearZone() {
        zonePhase = ZonePhase.IDLE
        zoneCornerA = null
        zoneCornerB = null
        hideZoneHandles()
        drawPreviewRectangle(null)

        alertZoneRepository.clearZone()
        viewModel.setAlertZone(null)
        hasZoneState.value = false
        drawZoneRectangle(null)
        refreshOverlays()

        Toast.makeText(this, "Zona eliminada.", Toast.LENGTH_SHORT).show()
    }

    private fun drawZoneRectangle(zone: AlertZone?) {
        if (!isMapReady) return
        val source = mapLibreMap.style?.getSourceAs<GeoJsonSource>(ZONE_SOURCE_ID) ?: return

        if (zone == null) {
            source.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
            return
        }

        val corners = listOf(
            Point.fromLngLat(zone.minLng, zone.minLat),
            Point.fromLngLat(zone.maxLng, zone.minLat),
            Point.fromLngLat(zone.maxLng, zone.maxLat),
            Point.fromLngLat(zone.minLng, zone.maxLat),
            Point.fromLngLat(zone.minLng, zone.minLat)
        )
        source.setGeoJson(Polygon.fromLngLats(listOf(corners)))
    }

    /**
     * Dibuja el rectángulo provisional a partir de los dos vértices actuales.
     * Sin argumentos usa zoneCornerA / zoneCornerB; con null lo borra.
     */
    private fun drawPreviewRectangle() {
        val a = zoneCornerA
        val b = zoneCornerB
        if (a == null || b == null) {
            drawPreviewRectangle(null)
            return
        }
        drawPreviewRectangle(Pair(a, b))
    }

    private fun drawPreviewRectangle(corners: Pair<LatLng, LatLng>?) {
        if (!isMapReady) return
        val source = mapLibreMap.style?.getSourceAs<GeoJsonSource>(PREVIEW_SOURCE_ID) ?: return

        if (corners == null) {
            source.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
            return
        }

        val (a, b) = corners
        val minLat = minOf(a.latitude, b.latitude)
        val maxLat = maxOf(a.latitude, b.latitude)
        val minLng = minOf(a.longitude, b.longitude)
        val maxLng = maxOf(a.longitude, b.longitude)
        val ring = listOf(
            Point.fromLngLat(minLng, minLat),
            Point.fromLngLat(maxLng, minLat),
            Point.fromLngLat(maxLng, maxLat),
            Point.fromLngLat(minLng, maxLat),
            Point.fromLngLat(minLng, minLat)
        )
        source.setGeoJson(Polygon.fromLngLats(listOf(ring)))
    }

    // ---------------------------------------------------------------
    // Vértices arrastrables
    //
    // Son dos Views circulares sobre el mapa (no una API especial de
    // MapLibre). Solo capturan el toque sobre ellas mismas, por lo que los
    // gestos normales del mapa (zoom, desplazamiento) siguen funcionando
    // en el resto de la pantalla. Se usan únicamente
    // projection.toScreenLocation / fromScreenLocation y los listeners de
    // cámara de MapLibreMap.
    // ---------------------------------------------------------------

    private val handleSizePx: Int get() = dp(40)

    private fun setupZoneHandles() {
        val rootContent = findViewById<ViewGroup>(android.R.id.content)
        handleA = createHandle()
        handleB = createHandle()
        attachHandleDrag(handleA, isFirst = true)
        attachHandleDrag(handleB, isFirst = false)
        rootContent.addView(handleA, FrameLayout.LayoutParams(handleSizePx, handleSizePx))
        rootContent.addView(handleB, FrameLayout.LayoutParams(handleSizePx, handleSizePx))
    }

    private fun createHandle(): View {
        return View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(COLOR_PREVIEW)
                setStroke(dp(4), Color.WHITE)
            }
            elevation = dp(6).toFloat()
            visibility = View.GONE
        }
    }

    private fun attachHandleDrag(handle: View, isFirst: Boolean) {
        var offsetX = 0f
        var offsetY = 0f
        handle.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    view.parent?.requestDisallowInterceptTouchEvent(true)
                    offsetX = view.x - event.rawX
                    offsetY = view.y - event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    view.x = event.rawX + offsetX
                    view.y = event.rawY + offsetY
                    updateCornerFromHandle(view, isFirst)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    updateCornerFromHandle(view, isFirst)
                    view.parent?.requestDisallowInterceptTouchEvent(false)
                    true
                }
                else -> false
            }
        }
    }

    /** Posición del MapView dentro del contenedor raíz donde viven las Views. */
    private fun mapOffsetInRoot(): PointF {
        val rootContent = findViewById<ViewGroup>(android.R.id.content)
        val mapLoc = IntArray(2)
        val rootLoc = IntArray(2)
        mapView.getLocationOnScreen(mapLoc)
        rootContent.getLocationOnScreen(rootLoc)
        return PointF((mapLoc[0] - rootLoc[0]).toFloat(), (mapLoc[1] - rootLoc[1]).toFloat())
    }

    private fun updateCornerFromHandle(handle: View, isFirst: Boolean) {
        if (!isMapReady) return
        val offset = mapOffsetInRoot()
        val centerX = handle.x + handleSizePx / 2f - offset.x
        val centerY = handle.y + handleSizePx / 2f - offset.y
        val latLng = mapLibreMap.projection.fromScreenLocation(PointF(centerX, centerY))
        if (isFirst) zoneCornerA = latLng else zoneCornerB = latLng
        drawPreviewRectangle()
    }

    private fun placeHandle(handle: View, latLng: LatLng) {
        val p = mapLibreMap.projection.toScreenLocation(latLng)
        val offset = mapOffsetInRoot()
        handle.x = p.x + offset.x - handleSizePx / 2f
        handle.y = p.y + offset.y - handleSizePx / 2f
    }

    private fun repositionHandles() {
        if (!isMapReady || !::handleA.isInitialized) return
        if (zonePhase == ZonePhase.IDLE) return
        zoneCornerA?.let { placeHandle(handleA, it) }
        zoneCornerB?.let { placeHandle(handleB, it) }
    }

    private fun showHandle(handle: View) {
        handle.visibility = View.VISIBLE
        handle.bringToFront()
        handle.post { repositionHandles() }
    }

    private fun hideZoneHandles() {
        if (!::handleA.isInitialized) return
        handleA.visibility = View.GONE
        handleB.visibility = View.GONE
    }

    // ---------------------------------------------------------------
    // Tarjeta de guía (zona, instrucciones, confirmación, avisos de alertas)
    // ---------------------------------------------------------------

    private fun cardBackground(): GradientDrawable = GradientDrawable().apply {
        setColor(Color.WHITE)
        cornerRadius = 14f * resources.displayMetrics.density
        setStroke(dp(1).coerceAtLeast(1), COLOR_STROKE)
    }

    private fun setupGuidanceOverlay() {
        val rootContent = findViewById<ViewGroup>(android.R.id.content)

        overlayColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // ---- Tarjeta ----
        guidanceCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBackground()
            elevation = dp(4).toFloat()
            setPadding(dp(14), dp(12), dp(14), dp(12))
            visibility = View.GONE
        }
        tvGuidanceTitle = TextView(this).apply {
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COLOR_TITLE)
        }
        tvGuidanceBody = TextView(this).apply {
            textSize = 14f
            setTextColor(COLOR_LABEL)
        }
        guidanceButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        btnGuidancePrimary = Button(this)
        btnGuidanceSecondary = Button(this)
        styleActionButton(btnGuidancePrimary, filled = true, glyph = BUTTON_LOCATION)
        styleActionButton(btnGuidanceSecondary, filled = false, glyph = BUTTON_LOCATION)
        btnGuidanceSecondary.setCompoundDrawables(null, null, null, null)
        btnGuidancePrimary.minHeight = dp(44)
        btnGuidancePrimary.minimumHeight = dp(44)
        btnGuidanceSecondary.minHeight = dp(44)
        btnGuidanceSecondary.minimumHeight = dp(44)
        btnGuidancePrimary.setOnClickListener { guidancePrimaryAction?.invoke() }
        btnGuidanceSecondary.setOnClickListener { guidanceSecondaryAction?.invoke() }

        val primaryParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        val secondaryParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        primaryParams.marginEnd = dp(8)
        guidanceButtons.addView(btnGuidancePrimary, primaryParams)
        guidanceButtons.addView(btnGuidanceSecondary, secondaryParams)

        guidanceCard.addView(tvGuidanceTitle)
        guidanceCard.addView(tvGuidanceBody)
        val buttonsParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        buttonsParams.topMargin = dp(10)
        guidanceCard.addView(guidanceButtons, buttonsParams)

        overlayColumn.addView(
            guidanceCard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        // ---- Control compacto del panel lateral ----
        sideToggle = TextView(this).apply {
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(COLOR_BRAND)
            gravity = Gravity.CENTER
            background = cardBackground().apply {
                setStroke(dp(1).coerceAtLeast(1) + 1, COLOR_BRAND)
            }
            elevation = dp(3).toFloat()
            setPadding(dp(14), dp(9), dp(14), dp(9))
            isClickable = true
            visibility = View.GONE
            setOnClickListener {
                sidePanelOpen = !sidePanelOpen
                lastSidePanelSignature = null
                refreshSidePanel()
            }
        }
        val toggleParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        toggleParams.topMargin = dp(8)
        toggleParams.gravity = Gravity.START
        overlayColumn.addView(sideToggle, toggleParams)

        // ---- Panel lateral (ancho fijo, altura limitada) ----
        val maxPanelHeight = (resources.displayMetrics.heightPixels * 0.5f).toInt()
        sidePanel = object : ScrollView(this@MapScreen) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                super.onMeasure(
                    widthMeasureSpec,
                    MeasureSpec.makeMeasureSpec(maxPanelHeight, MeasureSpec.AT_MOST)
                )
            }
        }.apply {
            background = cardBackground()
            elevation = dp(4).toFloat()
            isClickable = true
            visibility = View.GONE
        }
        sidePanelContent = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        sidePanel.addView(
            sidePanelContent,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        val panelParams = LinearLayout.LayoutParams(dp(280), ViewGroup.LayoutParams.WRAP_CONTENT)
        panelParams.topMargin = dp(6)
        panelParams.gravity = Gravity.START
        overlayColumn.addView(sidePanel, panelParams)

        val columnParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            Gravity.TOP
        )
        columnParams.leftMargin = dp(10)
        columnParams.rightMargin = dp(10)
        columnParams.topMargin = headerHeightPx + dp(8)
        rootContent.addView(overlayColumn, columnParams)
    }

    private fun showGuidance(
        title: String?,
        body: String,
        primaryText: String? = null,
        primaryGlyph: Int = BUTTON_DONE,
        onPrimary: (() -> Unit)? = null,
        secondaryText: String? = null,
        onSecondary: (() -> Unit)? = null
    ) {
        guidanceCard.visibility = View.VISIBLE

        if (title == null) {
            tvGuidanceTitle.visibility = View.GONE
        } else {
            tvGuidanceTitle.visibility = View.VISIBLE
            tvGuidanceTitle.text = title
        }
        tvGuidanceBody.text = body

        guidancePrimaryAction = onPrimary
        guidanceSecondaryAction = onSecondary

        if (primaryText == null) {
            btnGuidancePrimary.visibility = View.GONE
        } else {
            btnGuidancePrimary.visibility = View.VISIBLE
            btnGuidancePrimary.text = primaryText
            btnGuidancePrimary.setCompoundDrawables(
                buttonGlyph(primaryGlyph, Color.WHITE), null, null, null
            )
        }
        if (secondaryText == null) {
            btnGuidanceSecondary.visibility = View.GONE
        } else {
            btnGuidanceSecondary.visibility = View.VISIBLE
            btnGuidanceSecondary.text = secondaryText
        }
        guidanceButtons.visibility =
            if (primaryText == null && secondaryText == null) View.GONE else View.VISIBLE
    }

    private fun hideGuidance() {
        guidanceCard.visibility = View.GONE
    }

    /**
     * Decide qué muestra la tarjeta superior según el momento del flujo:
     * delimitación → sin zona → avisos de alertas → (nada en atención).
     */
    private fun refreshGuidance() {
        if (!::guidanceCard.isInitialized) return

        val status = viewModel.getAlertStatus().value ?: AlertStatus.SIN_ALERTA
        val selected = viewModel.getSelectedAlert().value
        val alerts = viewModel.getAlerts().value.orEmpty()

        when {
            zonePhase == ZonePhase.PICK_FIRST -> showGuidance(
                title = "Delimitar zona",
                body = "Selecciona el primer punto de la zona.",
                secondaryText = "Cancelar",
                onSecondary = { cancelZoneSelection() }
            )
            zonePhase == ZonePhase.PICK_SECOND -> showGuidance(
                title = "Delimitar zona",
                body = "Ahora selecciona el segundo punto.",
                secondaryText = "Cancelar",
                onSecondary = { cancelZoneSelection() }
            )
            zonePhase == ZonePhase.PREVIEW -> showGuidance(
                title = "¿Estás seguro de esta zona?",
                body = "Revisa la zona. Puedes mover los dos vértices para ampliar o reducir el rectángulo.",
                primaryText = "Confirmar zona",
                primaryGlyph = BUTTON_DONE,
                onPrimary = { confirmZoneSelection() },
                secondaryText = "Cancelar",
                onSecondary = { cancelZoneSelection() }
            )
            !hasZoneState.value -> showGuidance(
                title = "Zona no delimitada",
                body = "Delimita una zona para comenzar a consultar las alertas de emergencia.",
                primaryText = "Limitar zona",
                primaryGlyph = BUTTON_LOCATION,
                onPrimary = { startZoneSelection() }
            )
            status == AlertStatus.EN_ATENCION -> hideGuidance()
            alerts.isEmpty() -> showGuidance(
                title = null,
                body = "No hay alertas activas en la zona delimitada."
            )
            selected == null -> showGuidance(
                title = null,
                body = "Toca una alerta del mapa o de la lista para seleccionarla e iniciar su atención."
            )
            else -> {
                val type = selected.emergencyType.trim().ifEmpty { "Emergencia" }
                val address = selected.address.trim().ifEmpty { "Dirección no disponible" }
                showGuidance(
                    title = "Alerta seleccionada",
                    body = "$type · $address\nPulsa «Atender» para iniciar su atención."
                )
            }
        }
    }

    /** Punto único de refresco de los overlays de guía. */
    private fun refreshOverlays() {
        if (!::overlayColumn.isInitialized) return

        // Con la información de la alerta abierta, el espacio superior es
        // para ese panel: la columna de guía se oculta (sin perder estado).
        val infoHasPriority = zonePhase == ZonePhase.IDLE &&
                viewModel.getAlertStatus().value == AlertStatus.EN_ATENCION &&
                isInfoPanelVisible
        overlayColumn.visibility = if (infoHasPriority) View.GONE else View.VISIBLE

        refreshGuidance()
        refreshSidePanel()
    }

    // ---------------------------------------------------------------
    // Panel lateral: resumen + lista
    // ---------------------------------------------------------------

    private fun isAttending(alert: Alert, selectedId: Int?): Boolean {
        return alert.status.equals("EnAtencion", ignoreCase = true) ||
                (viewModel.getAlertStatus().value == AlertStatus.EN_ATENCION && alert.id == selectedId)
    }

    private fun statusLabel(alert: Alert, selectedId: Int?): String {
        return if (isAttending(alert, selectedId)) {
            "En atención"
        } else {
            readableStatus(alert.status) ?: "Pendiente"
        }
    }

    private fun refreshSidePanel() {
        if (!::sidePanel.isInitialized) return

        val canShow = zonePhase == ZonePhase.IDLE && hasZoneState.value
        if (!canShow) sidePanelOpen = false

        val alerts = viewModel.getAlerts().value.orEmpty()
        val selectedId = viewModel.getSelectedAlert().value?.id

        sideToggle.visibility = if (canShow) View.VISIBLE else View.GONE
        sideToggle.text = "Alertas (${alerts.size})  ${if (sidePanelOpen) "▴" else "▾"}"

        if (!sidePanelOpen) {
            sidePanel.visibility = View.GONE
            lastSidePanelSignature = null
            return
        }
        sidePanel.visibility = View.VISIBLE

        // Solo se reconstruye cuando cambia algo visible: así el polling con
        // los mismos datos no reinicia el desplazamiento de la lista.
        val signature = buildString {
            append(selectedId).append('#')
            append(viewModel.getAlertStatus().value).append('#')
            alerts.forEach { a ->
                append(a.id).append('|').append(a.status).append('|')
                    .append(a.emergencyType).append('|').append(a.address).append(';')
            }
        }
        if (signature == lastSidePanelSignature) return
        lastSidePanelSignature = signature

        buildSidePanelContent(alerts, selectedId)
    }

    private fun makeText(text: String, sizeSp: Float, color: Int, bold: Boolean): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
    }

    private fun buildSidePanelContent(alerts: List<Alert>, selectedId: Int?) {
        sidePanelContent.removeAllViews()

        val attendingCount = alerts.count { isAttending(it, selectedId) }
        val pendingCount = alerts.size - attendingCount

        sidePanelContent.addView(makeText("Resumen de la zona", 15f, COLOR_TITLE, true))

        val summaryLines = listOf(
            "Total: ${alerts.size}",
            "Pendientes: $pendingCount",
            "En atención: $attendingCount"
        )
        summaryLines.forEach { line ->
            val tv = makeText(line, 13f, COLOR_LABEL, false)
            (tv.layoutParams as? LinearLayout.LayoutParams)
            sidePanelContent.addView(tv)
        }

        if (alerts.isNotEmpty()) {
            val byType = alerts
                .groupingBy { it.emergencyType.trim().ifEmpty { "Sin tipo" } }
                .eachCount()
                .entries
                .sortedByDescending { it.value }

            val typesTitle = makeText("Por tipo de emergencia", 13f, COLOR_TITLE, true)
            sidePanelContent.addView(
                typesTitle,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            )
            byType.forEach { (type, count) ->
                sidePanelContent.addView(makeText("$type: $count", 13f, COLOR_LABEL, false))
            }
        }

        // Separador
        val divider = View(this).apply { setBackgroundColor(COLOR_STROKE) }
        sidePanelContent.addView(
            divider,
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1).coerceAtLeast(1))
                .apply {
                    topMargin = dp(10)
                    bottomMargin = dp(6)
                }
        )

        if (alerts.isEmpty()) {
            sidePanelContent.addView(
                makeText("No hay alertas activas en la zona delimitada.", 13f, COLOR_LABEL, false)
            )
            return
        }

        alerts.forEach { alert ->
            sidePanelContent.addView(buildAlertRow(alert, selectedId))
        }
    }

    private fun buildAlertRow(alert: Alert, selectedId: Int?): View {
        val attending = isAttending(alert, selectedId)
        val isSelected = alert.id == selectedId

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(8))
            isClickable = true
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(if (isSelected) COLOR_SELECTED_ROW else Color.WHITE)
                setStroke(
                    dp(1).coerceAtLeast(1) + (if (isSelected) 1 else 0),
                    if (isSelected) COLOR_ALERT else COLOR_STROKE
                )
            }
            setOnClickListener { onSidePanelAlertClicked(alert) }
        }

        val type = alert.emergencyType.trim().ifEmpty { "Emergencia" }
        val address = alert.address.trim().ifEmpty { "Dirección no disponible" }

        row.addView(makeText(type, 14f, COLOR_TITLE, true))
        row.addView(makeText(address, 13f, COLOR_LABEL, false))
        row.addView(
            makeText(
                statusLabel(alert, selectedId),
                12f,
                if (attending) COLOR_ATTENDING else COLOR_ALERT,
                true
            )
        )

        val params = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = dp(6)
        row.layoutParams = params
        return row
    }

    /**
     * Seleccionar desde la lista usa el mismo mecanismo que el mapa:
     * viewModel.selectAlert(id). Al seleccionar, el panel se contrae para
     * dejar espacio al botón «Atender» y se centra el mapa en la alerta.
     */
    private fun onSidePanelAlertClicked(alert: Alert) {
        val status = viewModel.getAlertStatus().value
        val selectedId = viewModel.getSelectedAlert().value?.id

        if (status == AlertStatus.EN_ATENCION) {
            if (alert.id != selectedId) {
                Toast.makeText(
                    this,
                    "Termina la atención actual para seleccionar otra alerta.",
                    Toast.LENGTH_SHORT
                ).show()
            }
            return
        }
        if (actionInProgress) return

        viewModel.selectAlert(alert.id)
        sidePanelOpen = false
        animateCameraTo(LatLng(alert.lat, alert.lng))
        refreshOverlays()
    }

    // ---------------------------------------------------------------
    // Observers de alertas
    // ---------------------------------------------------------------

    /**
     * alerts → todos los puntos del mapa y el panel lateral. El ViewModel
     * ya entrega solo las alertas dentro de la zona; aquí no se filtra nada.
     */
    private fun observeAlerts() {
        viewModel.getAlerts().observe(this) {
            redrawAlertPoints()
            refreshOverlays()
        }
    }

    /**
     * selectedAlert → resaltado del punto, controles, panel y ruta.
     */
    private fun observeSelectedAlert() {
        viewModel.getSelectedAlert().observe(this) { alert ->
            redrawAlertPoints()
            updateAlertControls()

            // La ruta la gestiona el ViewModel (limpia o recalcula según la
            // selección); aquí solo se borra el trazo si no hay alerta.
            if (alert == null) {
                clearRoute()
            }

            // Si el panel ya estaba visible (el usuario lo abrió), se refresca
            // con los datos más recientes de la misma alerta, sin cambiar
            // visibilidad ni texto del botón. Si cambió la alerta
            // seleccionada, updateAlertControls() ya cerró el panel.
            if (isInfoPanelVisible && alert != null) {
                showInfoPanel(alert)
            }
        }
    }

    private fun observeAlertStatus() {
        viewModel.getAlertStatus().observe(this) {
            updateAlertControls()
        }
        viewModel.getActionInProgress().observe(this) { inProgress ->
            actionInProgress = inProgress == true
            applyButtonBusyState()
        }
    }

    /**
     * Configura botones y panel a partir de la alerta seleccionada y del
     * AlertStatus:
     * - sin selección o SIN_ALERTA → nada visible
     * - ALERTA_DETECTADA con selección → solo «Atender»
     * - EN_ATENCION → «Mostrar información» + «Atendida»
     *
     * El panel se oculta y su contenido se descarta únicamente cuando cambia
     * la alerta seleccionada o el estado. Un refresco del polling con la
     * misma alerta no lo toca.
     */
    private fun updateAlertControls() {
        val status = viewModel.getAlertStatus().value ?: AlertStatus.SIN_ALERTA
        val selected = viewModel.getSelectedAlert().value

        if (selected?.id != lastUiSelectedId || status != lastUiStatus) {
            lastUiSelectedId = selected?.id
            lastUiStatus = status
            infoPanel.visibility = View.GONE
            resetInfoPanelToggle()
            // Al entrar al flujo de atención, el panel general se contrae
            // para dar prioridad a los controles de esa emergencia.
            if (status == AlertStatus.EN_ATENCION) {
                sidePanelOpen = false
            }
        }

        when {
            selected == null || status == AlertStatus.SIN_ALERTA -> {
                btnAtender.visibility = View.GONE
                btnMostrarInformacion.visibility = View.GONE
                btnAtendida.visibility = View.GONE
                infoPanel.visibility = View.GONE
            }
            status == AlertStatus.EN_ATENCION -> {
                btnAtender.visibility = View.GONE
                btnMostrarInformacion.visibility = View.VISIBLE
                btnAtendida.visibility = View.VISIBLE
            }
            else -> {
                // Pendiente seleccionada: la información sigue oculta
                // hasta que el servidor confirme la atención.
                btnAtender.visibility = View.VISIBLE
                btnMostrarInformacion.visibility = View.GONE
                btnAtendida.visibility = View.GONE
                infoPanel.visibility = View.GONE
                if (isInfoPanelVisible) {
                    resetInfoPanelToggle()
                }
            }
        }
        applyButtonBusyState()
        refreshOverlays()
    }

    private fun resetInfoPanelToggle() {
        isInfoPanelVisible = false
        btnMostrarInformacion.text = "Mostrar información"
        tvInfoAddress.text = ""
        tvInfoExtra.text = ""
        tvInfoExtra.visibility = View.GONE
    }

    private fun setupAlertButtons() {
        btnAtender.setOnClickListener {
            viewModel.onAtenderClicked()
        }
        btnMostrarInformacion.setOnClickListener {
            if (isInfoPanelVisible) {
                infoPanel.visibility = View.GONE
                isInfoPanelVisible = false
                btnMostrarInformacion.text = "Mostrar información"
            } else {
                val alert = viewModel.getSelectedAlert().value
                if (viewModel.getAlertStatus().value != AlertStatus.EN_ATENCION || alert == null) {
                    return@setOnClickListener
                }
                // El panel general se contrae: no compite con la información.
                sidePanelOpen = false
                showInfoPanel(alert)
                isInfoPanelVisible = true
                btnMostrarInformacion.text = "Esconder información"
            }
            refreshOverlays()
        }
        btnAtendida.setOnClickListener {
            infoPanel.visibility = View.GONE
            resetInfoPanelToggle()
            viewModel.onAtendidaClicked()
            refreshOverlays()
        }
    }

    private fun showInfoPanel(alert: Alert?) {
        if (alert == null) return
        if (viewModel.getAlertStatus().value != AlertStatus.EN_ATENCION) return

        applyInfoPanelStyle()
        tvInfoAddress.text = buildMainInfo(alert)

        val extra = buildAdditionalInfo(alert)
        if (extra == null) {
            tvInfoExtra.text = ""
            tvInfoExtra.visibility = View.GONE
        } else {
            tvInfoExtra.text = extra
            tvInfoExtra.visibility = View.VISIBLE
        }
        infoPanel.visibility = View.VISIBLE
    }

    private fun applyInfoPanelStyle() {
        if (infoPanelStyled) return
        infoPanelStyled = true

        val density = resources.displayMetrics.density
        val horizontal = (12 * density).toInt()
        val top = (10 * density).toInt()

        infoPanel.background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = 14f * density
            setStroke((1f * density).toInt().coerceAtLeast(1), COLOR_STROKE)
        }
        infoPanel.elevation = 2f * density
        infoPanel.isClickable = true

        val layoutParams = infoPanel.layoutParams
        if (layoutParams is ViewGroup.MarginLayoutParams) {
            val side = (10 * density).toInt()
            layoutParams.leftMargin = side
            layoutParams.rightMargin = side
            infoPanel.layoutParams = layoutParams
        }

        ensureInfoIcons()
        styleInfoText(tvInfoAddress, horizontal, top, (4 * density).toInt())
        styleInfoText(tvInfoExtra, horizontal, (8 * density).toInt(), top)
    }

    private fun styleInfoText(view: TextView, start: Int, top: Int, bottom: Int) {
        view.maxLines = Int.MAX_VALUE
        view.isSingleLine = false
        view.ellipsize = null
        view.gravity = Gravity.START
        view.includeFontPadding = false
        view.setLineSpacing(1f * resources.displayMetrics.density, 1.05f)
        view.setTextColor(COLOR_TITLE)
        view.setPadding(start, top, start, bottom)
    }

    private fun ensureInfoIcons() {
        if (bmpType != null) return
        val density = resources.displayMetrics.density
        bmpType = drawInfoIcon(density) { canvas, cx, cy, r -> glyphAlert(canvas, cx, cy, r, COLOR_ALERT, density) }
        bmpPlace = drawInfoIcon(density) { canvas, cx, cy, r -> glyphPin(canvas, cx, cy, r) }
        bmpInjured = drawInfoIcon(density) { canvas, cx, cy, r -> glyphCross(canvas, cx, cy, r) }
        bmpNow = drawInfoIcon(density) { canvas, cx, cy, r -> glyphClock(canvas, cx, cy, r, COLOR_ATTENDING, density) }
        bmpPerson = drawInfoIcon(density) { canvas, cx, cy, r -> glyphPerson(canvas, cx, cy, r) }
        bmpNote = drawInfoIcon(density) { canvas, cx, cy, r -> glyphNote(canvas, cx, cy, r) }
    }

    private fun buildMainInfo(alert: Alert): CharSequence {
        ensureInfoIcons()
        val sb = SpannableStringBuilder()
        val type = alert.emergencyType.trim()
        val status = readableStatus(alert.status)
            ?: if (viewModel.getAlertStatus().value == AlertStatus.EN_ATENCION) "En atención" else null
        if (type.isNotEmpty() || status != null) {
            bmpType?.let { sb.appendIcon(it) }
            if (type.isNotEmpty()) {
                sb.appendSpan(type, COLOR_TITLE, 17, bold = true)
            }
            if (status != null) {
                if (type.isNotEmpty()) sb.append("   ")
                sb.appendSpan(status, COLOR_ATTENDING, 12, bold = true)
            }
            sb.append("\n")
        }
        bmpPlace?.let { sb.appendIcon(it) }
        val address = alert.address.trim().ifEmpty { "Dirección no disponible" }
        sb.appendSpan(address, COLOR_TITLE, 14, bold = false)
        return sb
    }

    /**
     * Solo incluye respuestas que la API envió de verdad.
     * Boolean null = no respondido. Texto vacío o en blanco = ausente.
     * Si no queda ningún dato opcional, no hay sección.
     */
    private fun buildAdditionalInfo(alert: Alert): CharSequence? {
        ensureInfoIcons()
        val sb = SpannableStringBuilder()
        alert.injured?.let { answered ->
            bmpInjured?.let { sb.appendInlineFact(it, "Heridos", answered.toSiNo(), emphasize = answered) }
        }
        alert.happeningNow?.let { answered ->
            bmpNow?.let { sb.appendInlineFact(it, "En curso", answered.toSiNo(), emphasize = answered) }
        }
        alert.affectedPerson?.let { answered ->
            bmpPerson?.let { sb.appendInlineFact(it, "Afectada", answered.toSiNo(), emphasize = false) }
        }
        val notes = alert.additionalInformation.trim()
        if (notes.isNotEmpty()) {
            bmpNote?.let { sb.appendInlineFact(it, notes, value = null, emphasize = false) }
        }
        return sb.takeIf { it.isNotEmpty() }
    }

    private fun readableStatus(status: String): String? {
        val raw = status.trim()
        if (raw.isEmpty()) return null
        return when (raw.lowercase()) {
            "enatencion", "en_atencion", "en atención", "en atencion" -> "En atención"
            else -> raw
        }
    }

    private fun SpannableStringBuilder.appendInlineFact(
        icon: Bitmap,
        label: String,
        value: String?,
        emphasize: Boolean
    ) {
        if (isNotEmpty()) append("\n")
        appendIcon(icon)
        appendSpan(label, if (value == null) COLOR_TITLE else COLOR_LABEL, 13, bold = false)
        if (!value.isNullOrBlank()) {
            append("   ")
            appendSpan(
                value,
                if (emphasize) COLOR_CRITICAL else COLOR_TITLE,
                14,
                bold = true
            )
        }
    }

    private fun SpannableStringBuilder.appendIcon(bitmap: Bitmap) {
        val drawable = BitmapDrawable(resources, bitmap)
        val size = bitmap.width
        drawable.setBounds(0, 0, size, size)
        val start = length
        append("\u00A0")
        setSpan(
            ImageSpan(drawable),
            start,
            start + 1,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        )
        append(" ")
    }

    private fun SpannableStringBuilder.appendSpan(
        text: String,
        color: Int,
        sizeSp: Int,
        bold: Boolean
    ) {
        val start = length
        append(text)
        setSpan(ForegroundColorSpan(color), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        setSpan(AbsoluteSizeSpan(sizeSp, true), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (bold) {
            setSpan(StyleSpan(Typeface.BOLD), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    private fun Boolean.toSiNo(): String = if (this) "Sí" else "No"

    private fun styleMapButtons() {
        if (buttonsStyled) return
        buttonsStyled = true
        styleActionButton(btnAtender, filled = true, glyph = BUTTON_ATTEND)
        styleActionButton(btnMostrarInformacion, filled = false, glyph = BUTTON_INFO)
        styleActionButton(btnAtendida, filled = true, glyph = BUTTON_DONE)
        styleActionButton(enableLocationButton, filled = false, glyph = BUTTON_LOCATION)
    }

    /**
     * Sube las vistas por encima de la barra de navegación del sistema
     * (equivalente a navigationBarsPadding() en Compose).
     *
     * Suma la altura de la barra al margen inferior original de cada vista.
     * Las vistas deben tener LayoutParams con márgenes (FrameLayout,
     * LinearLayout, ConstraintLayout, etc.); si no, se omiten.
     */
    private fun applyBottomInsets(vararg views: View) {
        views.forEach { view ->
            val params = view.layoutParams as? ViewGroup.MarginLayoutParams ?: return@forEach
            val originalBottomMargin = params.bottomMargin

            ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
                val navBarHeight = insets
                    .getInsets(WindowInsetsCompat.Type.navigationBars())
                    .bottom
                (v.layoutParams as ViewGroup.MarginLayoutParams).bottomMargin =
                    originalBottomMargin + navBarHeight
                v.requestLayout()
                insets
            }
            ViewCompat.requestApplyInsets(view)
        }
    }

    private fun styleActionButton(button: Button, filled: Boolean, glyph: Int) {
        val density = resources.displayMetrics.density
        val radius = 14f * density
        val textColor = if (filled) Color.WHITE else COLOR_BRAND
        val disabledText = if (filled) 0xFFE4E8F2.toInt() else 0xFF9AA3B5.toInt()
        val iconColor = textColor

        val enabledBg = GradientDrawable().apply {
            cornerRadius = radius
            if (filled) {
                setColor(COLOR_BRAND)
            } else {
                setColor(Color.WHITE)
                setStroke((1.5f * density).toInt().coerceAtLeast(1), COLOR_BRAND)
            }
        }
        val disabledBg = GradientDrawable().apply {
            cornerRadius = radius
            if (filled) {
                setColor(0xFFB7C0D6.toInt())
            } else {
                setColor(Color.WHITE)
                setStroke((1.5f * density).toInt().coerceAtLeast(1), 0xFFD5DAE6.toInt())
            }
        }
        button.background = StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled), disabledBg)
            addState(intArrayOf(), enabledBg)
        }
        ViewCompat.setBackgroundTintList(button, null)
        button.stateListAnimator = null
        button.elevation = 0f
        button.isAllCaps = false
        button.gravity = Gravity.CENTER
        button.minHeight = (50 * density).toInt()
        button.minimumHeight = (50 * density).toInt()
        button.textSize = 15f
        button.typeface = Typeface.DEFAULT_BOLD
        button.setTextColor(
            ColorStateList(
                arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
                intArrayOf(disabledText, textColor)
            )
        )
        val padH = (14 * density).toInt()
        val padV = (8 * density).toInt()
        button.setPadding(padH, padV, padH, padV)
        button.setCompoundDrawables(buttonGlyph(glyph, iconColor), null, null, null)
        button.compoundDrawablePadding = (8 * density).toInt()
    }

    private fun applyButtonBusyState() {
        if (!buttonsStyled) return
        val busy = actionInProgress
        btnAtender.isEnabled = !busy
        btnAtendida.isEnabled = !busy
        val alpha = if (busy) 0.72f else 1f
        btnAtender.alpha = alpha
        btnAtendida.alpha = alpha
    }

    private fun buttonGlyph(kind: Int, color: Int): Drawable {
        val density = resources.displayMetrics.density
        val size = (20 * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bitmap.density = resources.displayMetrics.densityDpi
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = 1.7f * density
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val cx = size / 2f
        val cy = size / 2f
        val r = size * 0.34f
        when (kind) {
            BUTTON_ATTEND -> {
                canvas.drawCircle(cx, cy, r, paint)
                paint.style = Paint.Style.FILL
                val path = Path().apply {
                    moveTo(cx - r * 0.28f, cy - r * 0.48f)
                    lineTo(cx + r * 0.5f, cy)
                    lineTo(cx - r * 0.28f, cy + r * 0.48f)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            BUTTON_INFO -> {
                canvas.drawCircle(cx, cy, r, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy - r * 0.42f, 1.15f * density, paint)
                canvas.drawRoundRect(
                    cx - 0.85f * density,
                    cy - r * 0.12f,
                    cx + 0.85f * density,
                    cy + r * 0.55f,
                    density,
                    density,
                    paint
                )
            }
            BUTTON_DONE -> {
                paint.strokeWidth = 2f * density
                canvas.drawLine(cx - r * 0.7f, cy, cx - r * 0.15f, cy + r * 0.5f, paint)
                canvas.drawLine(cx - r * 0.15f, cy + r * 0.5f, cx + r * 0.75f, cy - r * 0.5f, paint)
            }
            else -> {
                canvas.drawCircle(cx, cy, r * 0.72f, paint)
                canvas.drawLine(cx, cy - r, cx, cy + r, paint)
                canvas.drawLine(cx - r, cy, cx + r, cy, paint)
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, 1.3f * density, paint)
            }
        }
        return BitmapDrawable(resources, bitmap).apply {
            setBounds(0, 0, size, size)
        }
    }

    private fun addMarkerImages(style: Style) {
        val density = resources.displayMetrics.density
        style.addImage(ICON_ALERT, drawAlertPin(density, COLOR_ALERT, emphasized = false, attending = false))
        style.addImage(ICON_ALERT_SELECTED, drawAlertPin(density, COLOR_ALERT, emphasized = true, attending = false))
        style.addImage(ICON_ATTENDING, drawAlertPin(density, COLOR_ATTENDING, emphasized = true, attending = true))
        style.addImage(ICON_OFFICER, drawOfficerPuck(density))
    }

    private fun markerKey(alert: Alert, selectedId: Int?): String {
        val attending = alert.status.equals("EnAtencion", ignoreCase = true) ||
                (viewModel.getAlertStatus().value == AlertStatus.EN_ATENCION && alert.id == selectedId)
        return when {
            attending -> ICON_ATTENDING
            alert.id == selectedId -> ICON_ALERT_SELECTED
            else -> ICON_ALERT
        }
    }

    private fun drawAlertPin(
        density: Float,
        fill: Int,
        emphasized: Boolean,
        attending: Boolean
    ): Bitmap {
        val width = ((if (emphasized) 30f else 26f) * density).toInt().coerceAtLeast(1)
        val height = ((if (emphasized) 38f else 34f) * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.density = resources.displayMetrics.densityDpi
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val cx = width / 2f
        val headR = width * 0.34f
        val cy = headR + (if (emphasized) 2.2f * density else 1.2f * density)

        if (emphasized) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.2f * density
            paint.color = Color.WHITE
            canvas.drawCircle(cx, cy, headR + 1.3f * density, paint)
        }

        paint.style = Paint.Style.FILL
        paint.color = fill
        canvas.drawCircle(cx, cy, headR, paint)
        val tail = Path().apply {
            moveTo(cx - headR * 0.58f, cy + headR * 0.25f)
            lineTo(cx + headR * 0.58f, cy + headR * 0.25f)
            lineTo(cx, height - density * 0.8f)
            close()
        }
        canvas.drawPath(tail, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = density
        paint.color = 0x55000000
        canvas.drawCircle(cx, cy, headR, paint)

        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawCircle(cx, cy, headR * 0.58f, paint)

        if (attending) {
            glyphClock(canvas, cx, cy, headR * 0.30f, fill, density)
        } else {
            glyphAlert(canvas, cx, cy, headR * 0.30f, fill, density)
        }
        return bitmap
    }

    private fun drawOfficerPuck(density: Float): Bitmap {
        val size = (22f * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bitmap.density = resources.displayMetrics.densityDpi
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val c = size / 2f
        val outer = size / 2f - density
        paint.color = 0x66000000
        canvas.drawCircle(c, c, outer, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(c, c, outer - density * 0.7f, paint)
        paint.color = COLOR_OFFICER
        canvas.drawCircle(c, c, outer - 2.4f * density, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(c, c, outer * 0.28f, paint)
        return bitmap
    }

    private fun drawInfoIcon(
        density: Float,
        draw: (Canvas, Float, Float, Float) -> Unit
    ): Bitmap {
        val size = (16f * density).toInt().coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bitmap.density = resources.displayMetrics.densityDpi
        val canvas = Canvas(bitmap)
        draw(canvas, size / 2f, size / 2f, size * 0.36f)
        return bitmap
    }

    private fun glyphAlert(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int, density: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            this.color = color
        }
        val w = (1.15f * density).coerceAtLeast(r * 0.22f)
        canvas.drawRoundRect(cx - w, cy - r * 0.85f, cx + w, cy + r * 0.15f, w, w, paint)
        canvas.drawCircle(cx, cy + r * 0.62f, w, paint)
    }

    private fun glyphPin(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BRAND
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy - r * 0.15f, r * 0.72f, paint)
        val path = Path().apply {
            moveTo(cx - r * 0.48f, cy + r * 0.15f)
            lineTo(cx + r * 0.48f, cy + r * 0.15f)
            lineTo(cx, cy + r)
            close()
        }
        canvas.drawPath(path, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(cx, cy - r * 0.15f, r * 0.28f, paint)
    }

    private fun glyphCross(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_CRITICAL
            style = Paint.Style.FILL
        }
        val arm = r * 0.28f
        canvas.drawRoundRect(cx - arm, cy - r, cx + arm, cy + r, arm, arm, paint)
        canvas.drawRoundRect(cx - r, cy - arm, cx + r, cy + arm, arm, arm, paint)
    }

    private fun glyphClock(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        r: Float,
        color: Int,
        density: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1.4f * density).coerceAtLeast(1.5f)
            strokeCap = Paint.Cap.ROUND
            this.color = color
        }
        canvas.drawCircle(cx, cy, r, paint)
        canvas.drawLine(cx, cy, cx, cy - r * 0.62f, paint)
        canvas.drawLine(cx, cy, cx + r * 0.48f, cy + r * 0.08f, paint)
    }

    private fun glyphPerson(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_LABEL
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy - r * 0.45f, r * 0.38f, paint)
        canvas.drawRoundRect(
            cx - r * 0.7f,
            cy - r * 0.05f,
            cx + r * 0.7f,
            cy + r,
            r * 0.5f,
            r * 0.5f,
            paint
        )
    }

    private fun glyphNote(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val density = resources.displayMetrics.density
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_LABEL
            style = Paint.Style.STROKE
            strokeWidth = density * 1.3f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawRoundRect(
            cx - r,
            cy - r * 0.85f,
            cx + r * 0.7f,
            cy + r * 0.85f,
            r * 0.2f,
            r * 0.2f,
            paint
        )
        canvas.drawLine(cx - r * 0.55f, cy - r * 0.3f, cx + r * 0.25f, cy - r * 0.3f, paint)
        canvas.drawLine(cx - r * 0.55f, cy + r * 0.15f, cx + r * 0.25f, cy + r * 0.15f, paint)
    }

    // ---------------------------------------------------------------
    // Dibujo de alertas
    // ---------------------------------------------------------------

    /**
     * Redibuja los puntos con el estado actual del ViewModel
     * (lista de alertas + alerta seleccionada para el resaltado).
     */
    private fun redrawAlertPoints() {
        drawAlertPoints(
            alerts = viewModel.getAlerts().value.orEmpty(),
            selectedId = viewModel.getSelectedAlert().value?.id
        )
    }

    /**
     * 1 Alert → 1 Feature, todos en POINTS_SOURCE_ID.
     * Cada Feature lleva el Alert.id como feature id y como propiedad
     * "alertId" (se usa para identificar el punto tocado).
     */
    private fun drawAlertPoints(alerts: List<Alert>, selectedId: Int? = null) {
        if (!isMapReady) return
        val source = mapLibreMap.style?.getSourceAs<GeoJsonSource>(POINTS_SOURCE_ID) ?: return

        val features = alerts.map { alert ->
            Feature.fromGeometry(
                Point.fromLngLat(alert.lng, alert.lat),
                null,
                alert.id.toString()
            ).apply {
                val icon = markerKey(alert, selectedId)
                addNumberProperty(PROP_ALERT_ID, alert.id)
                addStringProperty(PROP_EMERGENCY_TYPE, alert.emergencyType)
                addBooleanProperty(PROP_SELECTED, alert.id == selectedId)
                addStringProperty(PROP_MARKER, icon)
                addNumberProperty(
                    PROP_SORT,
                    when (icon) {
                        ICON_ATTENDING -> 3
                        ICON_ALERT_SELECTED -> 2
                        else -> 1
                    }
                )
            }
        }
        source.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    private fun clearRoute() {
        if (!isMapReady) return
        val source = mapLibreMap.style?.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID) ?: return
        source.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
    }

    private fun startAutoLoadPoints() {
        loadPointsRunnable = object : Runnable {
            override fun run() {
                viewModel.loadPoints()
                handler.postDelayed(this, 10_000)
            }
        }
        handler.post(loadPointsRunnable)
    }

    private fun stopAutoLoadPoints() {
        if (::loadPointsRunnable.isInitialized) {
            handler.removeCallbacks(loadPointsRunnable)
        }
    }

    private fun observeRoute() {
        viewModel.getRoutePoints().observe(this) { routePoints ->
            drawRoute(routePoints)
        }

        viewModel.getRouteError().observe(this) { errorMessage ->
            if (!errorMessage.isNullOrBlank()) {
                Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun observeLocationState() {
        viewModel.getLocationServiceEnabled().observe(this) { enabled ->
            locationStateContainer.visibility = if (enabled) View.GONE else View.VISIBLE
        }
    }

    private fun setupLocationUiActions() {
        enableLocationButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        }
    }

    private fun requestLocationPermissions() {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {
            syncLocationStateAndFetchIfPossible()
        } else {
            locationPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // ---------------------------------------------------------------
    // Seguimiento GPS
    // ---------------------------------------------------------------

    private fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    /**
     * Parámetros SOLICITADOS al proveedor (Android no garantiza entregar
     * exactamente cada 5 s): prioridad alta, 5 s deseados, 3 s mínimo entre
     * actualizaciones y 5 m de desplazamiento mínimo.
     *
     * Se usa LocationRequest.create() porque existe en todas las versiones de
     * play-services-location (está marcada como deprecada en las recientes).
     */
    @Suppress("DEPRECATION")
    private fun buildLocationRequest(): LocationRequest {
        return LocationRequest.create()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setInterval(LOCATION_INTERVAL_MS)
            .setFastestInterval(LOCATION_FASTEST_INTERVAL_MS)
            .setSmallestDisplacement(LOCATION_MIN_DISPLACEMENT_METERS)
    }

    /**
     * Inicia las actualizaciones GPS. Es idempotente: si ya están activas, o
     * no se cumplen las condiciones (pantalla activa, mapa listo, permiso y
     * GPS habilitado), no hace nada. Así se puede llamar varias veces sin
     * registrar el callback duplicado.
     */
    @Suppress("MissingPermission")
    private fun startLocationUpdates() {
        if (isLocationUpdatesActive) return
        if (!isScreenActive || !isMapReady) return
        if (!hasLocationPermission()) return
        if (!isLocationServiceEnabled()) return

        try {
            fusedLocationClient
                .requestLocationUpdates(
                    buildLocationRequest(),
                    locationCallback,
                    Looper.getMainLooper()
                )
                .addOnFailureListener {
                    Log.w("MapScreen", "No se pudieron iniciar las actualizaciones GPS.", it)
                    isLocationUpdatesActive = false
                }
            isLocationUpdatesActive = true
        } catch (error: SecurityException) {
            Log.w("MapScreen", "Sin permiso para actualizaciones GPS.", error)
            isLocationUpdatesActive = false
            return
        }

        // Con el filtro de 5 m el primer fix puede tardar: se pide una vez
        // una posición inicial para que el punto aparezca cuanto antes.
        requestInitialFix()
    }

    private fun stopLocationUpdates() {
        if (!isLocationUpdatesActive) return
        fusedLocationClient.removeLocationUpdates(locationCallback)
        isLocationUpdatesActive = false
    }

    /**
     * Posición puntual inicial (solo si todavía no hay ninguna). No mueve la
     * cámara a la ubicación por defecto si falla.
     */
    @Suppress("MissingPermission")
    private fun requestInitialFix() {
        if (initialFixInFlight || currentUserLocation != null) return
        if (!hasLocationPermission()) return

        initialFixInFlight = true
        val tokenSource = CancellationTokenSource()
        fusedLocationClient
            .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.token)
            .addOnSuccessListener { current ->
                if (current != null) {
                    initialFixInFlight = false
                    onUserLocationReceived(LatLng(current.latitude, current.longitude))
                } else {
                    fusedLocationClient.lastLocation
                        .addOnSuccessListener { last ->
                            initialFixInFlight = false
                            if (last != null) {
                                onUserLocationReceived(LatLng(last.latitude, last.longitude))
                            } else {
                                Log.w("MapScreen", "No fue posible obtener la ubicacion del usuario.")
                            }
                        }
                        .addOnFailureListener {
                            initialFixInFlight = false
                            Log.w("MapScreen", "Error obteniendo ultima ubicacion.", it)
                        }
                }
            }
            .addOnFailureListener {
                initialFixInFlight = false
                Log.w("MapScreen", "Error obteniendo ubicacion actual.", it)
            }
            .addOnCanceledListener { initialFixInFlight = false }
    }

    /**
     * Punto de entrada de toda ubicación válida (callback continuo o fix
     * inicial). La cámara se centra UNA sola vez, con la primera ubicación;
     * después solo se mueve el punto verde.
     */
    private fun onUserLocationReceived(userLocation: LatLng) {
        if (!userLocation.latitude.isFinite() || !userLocation.longitude.isFinite()) return

        val isFirst = !hasCenteredOnUser
        updateUserLocation(userLocation)
        if (isFirst) {
            hasCenteredOnUser = true
            animateCameraTo(userLocation)
        }
    }

    private fun updateUserLocation(userLocation: LatLng) {
        currentUserLocation = userLocation

        if (isMapReady) {
            val source = mapLibreMap.style?.getSourceAs<GeoJsonSource>(USER_SOURCE_ID)
            source?.setGeoJson(Point.fromLngLat(userLocation.longitude, userLocation.latitude))
        }

        // El ViewModel decide si corresponde recalcular la ruta.
        viewModel.updatePoliceLocation(userLocation.latitude, userLocation.longitude)
    }

    private fun drawRoute(routeCoordinates: List<List<Double>>) {
        if (!isMapReady) return
        val source = mapLibreMap.style?.getSourceAs<GeoJsonSource>(ROUTE_SOURCE_ID) ?: return

        if (routeCoordinates.isEmpty()) {
            source.setGeoJson(FeatureCollection.fromFeatures(emptyArray()))
            return
        }

        val points = routeCoordinates.map { coordinate ->
            Point.fromLngLat(coordinate[0], coordinate[1])
        }
        source.setGeoJson(LineString.fromLngLats(points))
    }

    private fun moveCameraTo(latLng: LatLng) {
        if (!isMapReady) return
        mapLibreMap.moveCamera(CameraUpdateFactory.newLatLng(latLng))
    }

    private fun animateCameraTo(latLng: LatLng) {
        if (!isMapReady) return
        mapLibreMap.animateCamera(CameraUpdateFactory.newLatLng(latLng))
    }

    private fun isLocationServiceEnabled(): Boolean {
        return try {
            val manager = getSystemService(LOCATION_SERVICE) as? LocationManager ?: return false
            manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (error: Exception) {
            Log.w("MapScreen", "No se pudo verificar el estado de ubicacion.", error)
            false
        }
    }

    /**
     * Comprueba el estado del GPS y arranca o detiene el seguimiento.
     * Si el GPS se apaga se conserva el último punto verde y NO se mueve la
     * cámara; el aviso de ubicación deshabilitada lo muestra el ViewModel.
     */
    private fun syncLocationStateAndFetchIfPossible() {
        val isLocationEnabled = isLocationServiceEnabled()
        viewModel.setLocationServiceEnabled(isLocationEnabled)

        if (isLocationEnabled) {
            startLocationUpdates()
        } else {
            stopLocationUpdates()
        }
    }

    private fun registerLocationStateReceiver() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(LocationManager.PROVIDERS_CHANGED_ACTION)
            addAction(LocationManager.MODE_CHANGED_ACTION)
        }
        registerReceiver(locationProviderStateReceiver, filter)
        isReceiverRegistered = true
    }

    private fun unregisterLocationStateReceiver() {
        if (!isReceiverRegistered) return
        unregisterReceiver(locationProviderStateReceiver)
        isReceiverRegistered = false
    }

    override fun onStart() {
        super.onStart()
        mapView.onStart()
        registerLocationStateReceiver()
    }

    override fun onStop() {
        unregisterLocationStateReceiver()
        mapView.onStop()
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
        isScreenActive = true
        syncLocationStateAndFetchIfPossible()
        startAutoLoadPoints()
    }

    override fun onPause() {
        stopAutoLoadPoints()
        isScreenActive = false
        stopLocationUpdates()
        mapView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        stopLocationUpdates()
        mapView.onDestroy()
        super.onDestroy()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapView.onLowMemory()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapView.onSaveInstanceState(outState)
    }

    companion object {
        private const val USER_SOURCE_ID = "user-location-source"
        private const val USER_LAYER_ID = "user-location-layer"
        private const val POINTS_SOURCE_ID = "json-points-source"
        private const val POINTS_LAYER_ID = "json-points-layer"
        private const val ROUTE_SOURCE_ID = "route-source"
        private const val ROUTE_LAYER_ID = "route-layer"
        private const val ZONE_SOURCE_ID = "alert-zone-source"
        private const val ZONE_FILL_LAYER_ID = "alert-zone-fill-layer"
        private const val ZONE_LINE_LAYER_ID = "alert-zone-line-layer"
        private const val PREVIEW_SOURCE_ID = "alert-zone-preview-source"
        private const val PREVIEW_FILL_LAYER_ID = "alert-zone-preview-fill-layer"
        private const val PREVIEW_LINE_LAYER_ID = "alert-zone-preview-line-layer"

        // Propiedades de cada Feature de alerta
        private const val PROP_ALERT_ID = "alertId"
        private const val PROP_EMERGENCY_TYPE = "emergencyType"
        private const val PROP_SELECTED = "selected"
        private const val PROP_MARKER = "marker"
        private const val PROP_SORT = "sort"

        private const val ICON_ALERT = "mk-alert"
        private const val ICON_ALERT_SELECTED = "mk-alert-selected"
        private const val ICON_ATTENDING = "mk-attending"
        private const val ICON_OFFICER = "mk-officer"

        private const val BUTTON_ATTEND = 1
        private const val BUTTON_INFO = 2
        private const val BUTTON_DONE = 3
        private const val BUTTON_LOCATION = 4

        // Parámetros solicitados al proveedor de ubicación
        private const val LOCATION_INTERVAL_MS = 5_000L
        private const val LOCATION_FASTEST_INTERVAL_MS = 3_000L
        private const val LOCATION_MIN_DISPLACEMENT_METERS = 5f

        // Radio de toque alrededor del dedo para detectar un punto de alerta
        private const val ALERT_TAP_RADIUS_DP = 24f

        private const val COLOR_TITLE = 0xFF1B1B1F.toInt()
        private const val COLOR_LABEL = 0xFF5C6370.toInt()
        private const val COLOR_CRITICAL = 0xFF9B2335.toInt()
        private const val COLOR_STROKE = 0xFFE3E5E8.toInt()
        private const val COLOR_BRAND = 0xFF244295.toInt()
        private const val COLOR_ALERT = 0xFFC62828.toInt()
        private const val COLOR_ATTENDING = 0xFFEF6C00.toInt()
        private const val COLOR_OFFICER = 0xFF2E7D32.toInt()
        private const val COLOR_PREVIEW = 0xFFF57C00.toInt()
        private const val COLOR_SELECTED_ROW = 0xFFFDECEC.toInt()
    }
}