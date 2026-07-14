package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ARGENTINA_CITIES
import com.example.data.AlertEntity
import com.example.data.CityInfo
import com.example.data.LightningStrike
import java.text.SimpleDateFormat
import java.util.*

// Bento Grid Custom Color Palette
val StormDarkBlue = Color(0xFF1C1B1F)  // Dark body background #1C1B1F
val StormCardBg = Color(0xFF2B2930)    // Main card panel background #2B2930
val NeonCyan = Color(0xFFD0BCFF)       // Light lavender accent highlight #D0BCFF
val ElectricYellow = Color(0xFFFFE500) // Flash active strike / bolt
val DangerRed = Color(0xFFF2B8B5)      // Modern soft error pink
val SafeGreen = Color(0xFFB5F2C5)      // Modern soft success green
val RadarGreenCenter = Color(0xFF00FF66) // Vibrant green for radar center & sweep pulse
val StormRed = Color(0xFFFF1744)         // Deep vibrant red for extreme cells and alert landmarks
val StormOrange = Color(0xFFFF9100)      // Vibrant orange for electrical storm (lightning / tormentas eléctricas)
val MutedSlate = Color(0xFF938F99)     // Description neutral text #938F99
val BentoBorder = Color(0xFF49454F)    // Panel borders #49454F
val VioletAccent = Color(0xFF381E72)   // Premium violet container #381E72
val VioletBorder = Color(0xFF4F378B)   // Premium violet container border #4F378B
val DarkestViolet = Color(0xFF211F26)  // Background for Risk component #211F26

@Composable
fun StormTrackerScreen(viewModel: StormViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    
    // Notification permission request launcher
    var hasNotificationPermission by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            hasNotificationPermission = isGranted
            viewModel.toggleNotifications(isGranted)
        }
    )

    // Request notification permissions automatically on startup on Android 13+
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotificationPermission = true
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(StormDarkBlue)
            .statusBarsPadding()
            .navigationBarsPadding(),
        topBar = {
            StormTopAppBar(
                isSimulating = state.isSimulating,
                onToggleSimulation = { viewModel.toggleSimulation() }
            )
        },
        containerColor = StormDarkBlue
    ) { paddingValues ->
        // Adaptive Container (Centering width on tablets to look gorgeous)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp) // Perfect responsive constraint
                    .background(StormDarkBlue)
            ) {
                // Top Live Threat Indicator Bar
                LiveThreatBanner(
                    nearestStrike = state.nearestStrike,
                    alertRadius = state.alertRadiusKm,
                    alertPhrase = state.activeStormsAlertPhrase
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Geographic Radar Interactive Map
                    item {
                        RadarMapCard(
                            selectedCity = state.selectedCity,
                            activeStrikes = state.activeStrikes,
                            stormCells = state.activeStormCells,
                            alertRadius = state.alertRadiusKm
                        )
                    }

                    // Stat summary boxes
                    item {
                        StatsSection(
                            sessionStrikesCount = state.totalStrikesSession,
                            nearestStrikeDistance = state.nearestStrike?.distanceKm,
                            nearestStrikePower = state.nearestStrike?.intensityKa,
                            cellCount = state.activeStormCells.size
                        )
                    }

                    // City quick buttons scrolling bar
                    item {
                        CitySelectorRow(
                            selectedCity = state.selectedCity,
                            onCitySelected = { viewModel.selectCity(it) }
                        )
                    }

                    // System Trigger configurations slider and toggles
                    item {
                        StormConfigurationsCard(
                            alertRadius = state.alertRadiusKm,
                            onRadiusChange = { viewModel.setAlertRadius(it) },
                            notificationsEnabled = state.notificationsEnabled,
                            onNotificationsToggle = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    viewModel.toggleNotifications(enabled)
                                }
                            },
                            soundEnabled = state.soundEnabled,
                            onSoundToggle = { viewModel.toggleSound(it) }
                        )
                    }

                    // In-app / Real-time notifications alert logs
                    item {
                        AlertLogsCard(
                            alerts = state.alertsLog,
                            onClearHistory = { viewModel.clearAlertsHistory() }
                        )
                    }

                    // Safety guide & Storm checklist
                    item {
                        StormSafetyAccordion()
                    }
                    
                    item {
                        Text(
                            text = "Argentina - Monitoreo Atmosférico Satelital de descargas nube-tierra en tiempo real.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlate,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StormTopAppBar(
    isSimulating: Boolean,
    onToggleSimulation: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Bolt badge - Background: D0BCFF (NeonCyan), Foreground: 381E72 (VioletAccent)
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFD0BCFF)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⚡",
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 18.sp),
                    textAlign = TextAlign.Center
                )
            }
            Column {
                Text(
                    text = "Relámpago AR",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = Color(0xFFE6E1E5)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isSimulating) Color(0xFFB5F2C5) else Color(0xFFF2B8B5))
                    )
                    Text(
                        text = if (isSimulating) "Sincronizado" else "Sincronización Pausada",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF938F99)
                    )
                }
            }
        }

        // Live status action button
        IconButton(
            onClick = onToggleSimulation,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .border(1.dp, Color(0xFF49454F), CircleShape)
                .background(Color(0xFF2B2930))
                .testTag("toggle_sim_button")
        ) {
            Icon(
                imageVector = if (isSimulating) Icons.Default.Refresh else Icons.Default.PlayArrow,
                contentDescription = "Simulación",
                tint = if (isSimulating) Color(0xFFD0BCFF) else Color(0xFFFFE500),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun LiveThreatBanner(
    nearestStrike: LightningStrike?,
    alertRadius: Double,
    alertPhrase: String
) {
    val isDanger = nearestStrike != null && nearestStrike.distanceKm <= alertRadius
    val borderBrush = Brush.horizontalGradient(
        if (isDanger) listOf(DangerRed, Color(0xFFFF7F00)) else listOf(NeonCyan, MutedSlate)
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .border(1.2.dp, borderBrush, RoundedCornerShape(24.dp))
            .background(StormCardBg.copy(alpha = 0.85f), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isDanger) Icons.Default.Warning else Icons.Default.Info,
            contentDescription = "Estado de tormentas",
            tint = if (isDanger) DangerRed else NeonCyan,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isDanger) "⚡ RIESGO ELÉCTRICO DETECTADO" else "⚡ SISTEMA DE ALERTA ACTIVO",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
                color = if (isDanger) DangerRed else NeonCyan
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = alertPhrase,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 18.sp),
                color = Color.White
            )
        }
    }
}

@Composable
fun RadarMapCard(
    selectedCity: CityInfo,
    activeStrikes: List<LightningStrike>,
    stormCells: List<com.example.data.StormCell>,
    alertRadius: Double,
    isFullScreen: Boolean = false,
    onToggleFullScreen: (() -> Unit)? = null
) {
    var scale by remember { mutableStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var isFullScreenState by remember { mutableStateOf(false) }

    val effectiveFullScreen = isFullScreen || isFullScreenState

    if (isFullScreenState) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { isFullScreenState = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(StormDarkBlue)
            ) {
                RadarMapCard(
                    selectedCity = selectedCity,
                    activeStrikes = activeStrikes,
                    stormCells = stormCells,
                    alertRadius = alertRadius,
                    isFullScreen = true,
                    onToggleFullScreen = { isFullScreenState = false }
                )
            }
        }
    }

    // Argentina Map range coordinates used for Canvas drawing (expanded to include all of Argentina and Patagonia)
    val latMax = -21.0f
    val latMin = -56.0f
    val lngMin = -75.0f
    val lngMax = -53.0f

    // Infinitely rotating sweeping radar brush and line
    val infiniteTransition = rememberInfiniteTransition(label = "RadarSweep")
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarRotation"
    )

    // Pulse animation for selected location
    val selectedCityPulse by infiniteTransition.animateFloat(
        initialValue = 4f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = EaseOutCirc),
            repeatMode = RepeatMode.Restart
        ),
        label = "cityPulse"
    )

    // Boundary Vertices coordinates of Argentina mapped nicely to cover all provinces including Patagonia and Tierra del Fuego
    val argentinaOuterPath = listOf(
        Pair(-22.1f, -65.6f), // Jujuy
        Pair(-22.0f, -63.7f), // Formosa norte/Yacuiba
        Pair(-25.2f, -57.7f), // Clorinda
        Pair(-27.3f, -58.6f), // Corrientes / Chaco
        Pair(-27.3f, -55.9f), // Misiones sur-oeste
        Pair(-26.2f, -53.6f), // Bernardo de Irigoyen (Misiones extremo este)
        Pair(-29.7f, -57.1f), // Paso de los Libres
        Pair(-33.0f, -58.4f), // Delta del Uruguay
        Pair(-34.6f, -58.3f), // Buenos Aires / CABA
        Pair(-36.3f, -56.7f), // San Clemente del Tuyú
        Pair(-38.0f, -57.5f), // Mar del Plata
        Pair(-38.8f, -62.2f), // Bahía Blanca
        Pair(-40.8f, -62.3f), // Viedma
        Pair(-42.7f, -65.0f), // Puerto Madryn
        Pair(-45.8f, -67.5f), // Comodoro Rivadavia
        Pair(-47.7f, -65.9f), // Puerto Deseado
        Pair(-51.6f, -69.2f), // Río Gallegos
        Pair(-52.6f, -68.6f), // Cabo del Espíritu Santo
        Pair(-54.8f, -68.3f), // Ushuaia (Canal Beagle / Tierra del Fuego)
        Pair(-54.6f, -65.1f), // Cabo San Diego (Tierra del Fuego extremo este)
        Pair(-54.8f, -68.6f), // Volviendo oeste
        Pair(-50.3f, -72.3f), // El Calafate
        Pair(-46.5f, -71.8f), // Perito Moreno
        Pair(-42.9f, -71.4f), // Esquel
        Pair(-41.1f, -71.3f), // Bariloche
        Pair(-38.9f, -70.1f), // Neuquén cordillera
        Pair(-35.5f, -70.5f), // Mendoza frontera oeste
        Pair(-30.2f, -69.8f), // San Juan oeste
        Pair(-26.9f, -68.3f), // Catamarca oeste
        Pair(-24.1f, -68.5f), // Salta oeste
        Pair(-22.1f, -65.6f)  // Cierre loop
    )

    Card(
        modifier = if (effectiveFullScreen) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxWidth()
                .height(380.dp)
                .border(1.2.dp, BentoBorder, RoundedCornerShape(28.dp))
                .clickable {
                    if (onToggleFullScreen != null) onToggleFullScreen() else isFullScreenState = true
                }
        },
        colors = CardDefaults.cardColors(containerColor = StormCardBg),
        shape = if (effectiveFullScreen) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(28.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Real-time active banner overlay (matching Design HTML)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 16.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .background(Color(0xFF1C1B1F).copy(alpha = 0.85f), RoundedCornerShape(50))
                        .border(1.dp, BentoBorder, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    val pulseTransition = rememberInfiniteTransition(label = "RadarPulse")
                    val pulseAlpha by pulseTransition.animateFloat(
                        initialValue = 0.4f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1000, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "pulseAlpha"
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFF1744).copy(alpha = pulseAlpha))
                    )
                    Text(
                        text = "ACTIVIDAD EN TIEMPO REAL",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 1.sp
                        ),
                        color = Color.White
                    )
                }
            }
            // Stars/Slight atmospheric grid
            val baseCanvasModifier = Modifier
                .fillMaxSize()
                .testTag(if (effectiveFullScreen) "radar_canvas_fullscreen" else "radar_canvas")

            val interactiveCanvasModifier = if (effectiveFullScreen) {
                baseCanvasModifier
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onTap = { centroid ->
                                if (scale < 1.8f) {
                                    scale = 2.2f
                                    val centerX = size.width / 2f
                                    val centerY = size.height / 2f
                                    val maxTx = (2.2f - 1f) * size.width / 2f
                                    val maxTy = (2.2f - 1f) * size.height / 2f
                                    offset = Offset(
                                        x = (centerX - centroid.x).coerceIn(-maxTx, maxTx),
                                        y = (centerY - centroid.y).coerceIn(-maxTy, maxTy)
                                    )
                                } else {
                                    scale = 1.0f
                                    offset = Offset.Zero
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 5f)
                            val maxTx = (scale - 1f) * size.width / 2f
                            val maxTy = (scale - 1f) * size.height / 2f
                            offset = Offset(
                                x = if (scale == 1f) 0f else (offset.x + pan.x).coerceIn(-maxTx, maxTx),
                                y = if (scale == 1f) 0f else (offset.y + pan.y).coerceIn(-maxTy, maxTy)
                            )
                        }
                    }
            } else {
                baseCanvasModifier
            }

            Canvas(
                modifier = interactiveCanvasModifier
            ) {
                val canvasW = size.width
                val canvasH = size.height

                // Center of the geographical bounding box
                val latCenter = -38.5
                val lngCenter = -64.0
                // Average latitude cosine factor for Argentina to correct longitude scale:
                // cos(-38.5 degrees) is approximately 0.7826
                val cosLat = 0.7826f

                // Total degree dimensions of the geographic bounding box in effective projection scale:
                val wDeg = (lngMax - lngMin) * cosLat // 22.0 * 0.7826 = 17.2172
                val hDeg = (latMax - latMin)        // 35.0

                // Pixel per degree scale factor (using minimum of X and Y scale to prevent map distortion)
                val scaleX = canvasW / wDeg
                val scaleY = canvasH / hDeg
                val mapScale = minOf(scaleX, scaleY) * 0.93f

                // Center of the canvas
                val centerX = canvasW / 2f
                val centerY = canvasH / 2f

                // 1. Convert Lat/Lng into Canvas X/Y Offset Function (Uniformly scaled, no distortion)
                fun mapToOffset(latitude: Double, longitude: Double): Offset {
                    val dx = (longitude.toFloat() - lngCenter.toFloat()) * cosLat
                    val dy = (latitude.toFloat() - latCenter.toFloat())
                    
                    val x = centerX + dx * mapScale
                    val y = centerY - dy * mapScale
                    return Offset(x, y)
                }

                withTransform({
                    translate(offset.x, offset.y)
                    scale(scale, scale, pivot = Offset(size.width / 2f, size.height / 2f))
                }) {

                // Draw beautiful deep ocean background fill
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFF0F1424), Color(0xFF070911))
                    ),
                    size = size
                )

                // 2. Map Argentina map contours
                val contourPath = Path().apply {
                    val startOffset = mapToOffset(argentinaOuterPath[0].first.toDouble(), argentinaOuterPath[0].second.toDouble())
                    moveTo(startOffset.x, startOffset.y)
                    for (i in 1 until argentinaOuterPath.size) {
                        val offset = mapToOffset(argentinaOuterPath[i].first.toDouble(), argentinaOuterPath[i].second.toDouble())
                        lineTo(offset.x, offset.y)
                    }
                    close()
                }

                // Draw neighboring land Chile to the West
                val chilePath = Path().apply {
                    val start = mapToOffset(-21.0, -75.0)
                    moveTo(start.x, start.y)
                    lineTo(mapToOffset(-22.1, -65.6).x, mapToOffset(-22.1, -65.6).y)
                    lineTo(mapToOffset(-24.1, -68.5).x, mapToOffset(-24.1, -68.5).y)
                    lineTo(mapToOffset(-26.9, -68.3).x, mapToOffset(-26.9, -68.3).y)
                    lineTo(mapToOffset(-30.2, -69.8).x, mapToOffset(-30.2, -69.8).y)
                    lineTo(mapToOffset(-35.5, -70.5).x, mapToOffset(-35.5, -70.5).y)
                    lineTo(mapToOffset(-38.9, -70.1).x, mapToOffset(-38.9, -70.1).y)
                    lineTo(mapToOffset(-41.1, -71.3).x, mapToOffset(-41.1, -71.3).y)
                    lineTo(mapToOffset(-42.9, -71.4).x, mapToOffset(-42.9, -71.4).y)
                    lineTo(mapToOffset(-46.5, -71.8).x, mapToOffset(-46.5, -71.8).y)
                    lineTo(mapToOffset(-50.3, -72.3).x, mapToOffset(-50.3, -72.3).y)
                    lineTo(mapToOffset(-54.8, -68.6).x, mapToOffset(-54.8, -68.6).y)
                    lineTo(mapToOffset(-56.0, -75.0).x, mapToOffset(-56.0, -75.0).y)
                    close()
                }
                drawPath(
                    path = chilePath,
                    color = Color(0xFF1E2129) // Darker slate terrain representing neighboring Chile
                )

                // Draw neighboring land (Bolivia, Paraguay, Brazil, Uruguay) to the Northeast
                val northeastNeighborsPath = Path().apply {
                    val start = mapToOffset(-21.0, -65.6)
                    moveTo(start.x, start.y)
                    lineTo(mapToOffset(-22.0, -63.7).x, mapToOffset(-22.0, -63.7).y)
                    lineTo(mapToOffset(-25.2, -57.7).x, mapToOffset(-25.2, -57.7).y)
                    lineTo(mapToOffset(-27.3, -58.6).x, mapToOffset(-27.3, -58.6).y)
                    lineTo(mapToOffset(-27.3, -55.9).x, mapToOffset(-27.3, -55.9).y)
                    lineTo(mapToOffset(-26.2, -53.6).x, mapToOffset(-26.2, -53.6).y)
                    lineTo(mapToOffset(-29.7, -57.1).x, mapToOffset(-29.7, -57.1).y)
                    lineTo(mapToOffset(-33.0, -58.4).x, mapToOffset(-33.0, -58.4).y)
                    lineTo(mapToOffset(-34.4, -58.5).x, mapToOffset(-34.4, -58.5).y)
                    lineTo(canvasW, mapToOffset(-34.4, -58.5).y)
                    lineTo(canvasW, 0f)
                    lineTo(mapToOffset(-21.0, -53.0).x, 0f)
                    close()
                }
                drawPath(
                    path = northeastNeighborsPath,
                    color = Color(0xFF22242C) // Muted slate terrain for North-East neighbor countries
                )

                // Base color for Argentina Landmass (Patagonia and base soil)
                drawPath(
                    path = contourPath,
                    color = Color(0xFF322E26)
                )

                // The Humid Grassland / Pampas Region (green center-east overlay)
                drawPath(
                    path = contourPath,
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF234C28), Color.Transparent),
                        center = mapToOffset(-33.5, -61.2),
                        radius = canvasH * 0.35f
                    )
                )

                // The Mesopotamia & Tropical forests (heavy green northeast overlay)
                drawPath(
                    path = contourPath,
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF144D31), Color.Transparent),
                        center = mapToOffset(-26.5, -56.0),
                        radius = canvasH * 0.22f
                    )
                )

                // Dry elevated Andes & Cuyo sandy plains (arid ochre west overlay)
                drawPath(
                    path = contourPath,
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF4C422E), Color.Transparent),
                        center = mapToOffset(-28.0, -68.0),
                        radius = canvasH * 0.25f
                    )
                )

                // Tundra Patagonia Cold region (deep cold grey south overlay)
                drawPath(
                    path = contourPath,
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF394452), Color.Transparent),
                        center = mapToOffset(-50.0, -69.5),
                        radius = canvasH * 0.22f
                    )
                )

                // Andes Mountain Range ridge zone border
                val andesPath = Path().apply {
                    val p1 = mapToOffset(-54.8, -68.3)
                    val p2 = mapToOffset(-50.3, -72.3)
                    val p3 = mapToOffset(-46.5, -71.8)
                    val p4 = mapToOffset(-42.9, -71.4)
                    val p5 = mapToOffset(-41.1, -71.3)
                    val p6 = mapToOffset(-38.9, -70.1)
                    val p7 = mapToOffset(-35.5, -70.5)
                    val p8 = mapToOffset(-30.2, -69.8)
                    val p9 = mapToOffset(-26.9, -68.3)
                    val p10 = mapToOffset(-24.1, -68.5)
                    val p11 = mapToOffset(-22.1, -65.6)
                    moveTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    lineTo(p3.x, p3.y)
                    lineTo(p4.x, p4.y)
                    lineTo(p5.x, p5.y)
                    lineTo(p6.x, p6.y)
                    lineTo(p7.x, p7.y)
                    lineTo(p8.x, p8.y)
                    lineTo(p9.x, p9.y)
                    lineTo(p10.x, p10.y)
                    lineTo(p11.x, p11.y)
                    
                    lineTo(mapToOffset(-22.1, -64.4).x, mapToOffset(-22.1, -64.4).y)
                    lineTo(mapToOffset(-24.1, -67.3).x, mapToOffset(-24.1, -67.3).y)
                    lineTo(mapToOffset(-26.9, -67.1).x, mapToOffset(-26.9, -67.1).y)
                    lineTo(mapToOffset(-30.2, -68.4).x, mapToOffset(-30.2, -68.4).y)
                    lineTo(mapToOffset(-35.5, -69.2).x, mapToOffset(-35.5, -69.2).y)
                    lineTo(mapToOffset(-38.9, -68.9).x, mapToOffset(-38.9, -68.9).y)
                    lineTo(mapToOffset(-41.1, -70.2).x, mapToOffset(-41.1, -70.2).y)
                    lineTo(mapToOffset(-42.9, -70.2).x, mapToOffset(-42.9, -70.2).y)
                    lineTo(mapToOffset(-46.5, -70.6).x, mapToOffset(-46.5, -70.6).y)
                    lineTo(mapToOffset(-50.3, -71.1).x, mapToOffset(-50.3, -71.1).y)
                    lineTo(mapToOffset(-54.8, -67.3).x, mapToOffset(-54.8, -67.3).y)
                    close()
                }
                drawPath(
                    path = andesPath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF2C2822), Color(0xFF1B1A17)),
                        startX = mapToOffset(-35.0, -71.0).x,
                        endX = mapToOffset(-35.0, -68.0).x
                    )
                )

                // High Andes Snow Peaks markers (glowing white points representing glaciated summits)
                val peaksList = listOf(
                    Pair(-32.65, -70.0), // Aconcagua
                    Pair(-33.35, -69.7), // Tupungato
                    Pair(-41.1, -71.3),  // Tronador (Bariloche zone)
                    Pair(-49.3, -73.0),  // Fitz Roy
                    Pair(-54.8, -68.3)   // Isla de Tierra del Fuego peaks
                )
                for (peak in peaksList) {
                    val peakOffset = mapToOffset(peak.first, peak.second)
                    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 1.8f.dp.toPx(), center = peakOffset)
                }

                // Hydrography (Glowing Rivers of Argentina)
                // 1. Río Paraná
                val paranaPath = Path().apply {
                    val r1 = mapToOffset(-27.2, -58.7)
                    moveTo(r1.x, r1.y)
                    quadraticTo(
                        mapToOffset(-29.5, -59.5).x, mapToOffset(-29.5, -59.5).y,
                        mapToOffset(-31.6, -60.7).x, mapToOffset(-31.6, -60.7).y
                    )
                    quadraticTo(
                        mapToOffset(-32.5, -60.8).x, mapToOffset(-32.5, -60.8).y,
                        mapToOffset(-32.9, -60.6).x, mapToOffset(-32.9, -60.6).y
                    )
                    lineTo(mapToOffset(-34.2, -58.5).x, mapToOffset(-34.2, -58.5).y)
                }
                drawPath(
                    path = paranaPath,
                    color = Color(0xFF6EDDFF).copy(alpha = 0.45f),
                    style = Stroke(width = 1.2.dp.toPx())
                )

                // 2. Río Uruguay
                val uruguayPath = Path().apply {
                    val ur1 = mapToOffset(-27.2, -56.1)
                    moveTo(ur1.x, ur1.y)
                    quadraticTo(
                        mapToOffset(-30.0, -57.5).x, mapToOffset(-30.0, -57.5).y,
                        mapToOffset(-33.0, -58.4).x, mapToOffset(-33.0, -58.4).y
                    )
                    lineTo(mapToOffset(-34.2, -58.4).x, mapToOffset(-34.2, -58.4).y)
                }
                drawPath(
                    path = uruguayPath,
                    color = Color(0xFF6EDDFF).copy(alpha = 0.35f),
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // 3. Río de la Plata connection estuary
                val deLaPlataPath = Path().apply {
                    moveTo(mapToOffset(-34.2, -58.5).x, mapToOffset(-34.2, -58.5).y)
                    lineTo(mapToOffset(-34.6, -58.2).x, mapToOffset(-34.6, -58.2).y)
                    lineTo(mapToOffset(-35.5, -56.5).x, mapToOffset(-35.5, -56.5).y)
                }
                drawPath(
                    path = deLaPlataPath,
                    color = Color(0xFF6EDDFF).copy(alpha = 0.55f),
                    style = Stroke(width = 2.2.dp.toPx())
                )

                // 4. Río Negro (Northern Patagonia)
                val rioNegroPath = Path().apply {
                    moveTo(mapToOffset(-38.9, -68.0).x, mapToOffset(-38.9, -68.0).y)
                    quadraticTo(
                        mapToOffset(-39.9, -65.0).x, mapToOffset(-39.9, -65.0).y,
                        mapToOffset(-41.0, -62.8).x, mapToOffset(-41.0, -62.8).y
                    )
                }
                drawPath(
                    path = rioNegroPath,
                    color = Color(0xFF6EDDFF).copy(alpha = 0.35f),
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Draw map contour line. Stylized glowing neon violet/lavender stroke
                drawPath(
                    path = contourPath,
                    color = NeonCyan,
                    style = Stroke(width = 1.8.dp.toPx())
                )

                // Aeronautical Coordinate Grid lines & Text labels overlay
                val latitudeLines = listOf(-25f, -30f, -35f, -40f, -45f, -50f, -55f)
                val longitudeLines = listOf(-70f, -65f, -60f, -55f)

                for (lat in latitudeLines) {
                    val y = mapToOffset(lat.toDouble(), lngCenter).y
                    drawLine(
                        color = Color(0xFFD0BCFF).copy(alpha = 0.12f),
                        start = Offset(0f, y),
                        end = Offset(canvasW, y),
                        strokeWidth = 0.5.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                    )
                }

                for (lng in longitudeLines) {
                    val x = mapToOffset(latCenter, lng.toDouble()).x
                    drawLine(
                        color = Color(0xFFD0BCFF).copy(alpha = 0.12f),
                        start = Offset(x, 0f),
                        end = Offset(x, canvasH),
                        strokeWidth = 0.5.dp.toPx(),
                        pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f)
                    )
                }

                // Grid label text drawings
                val gridPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#44D0BCFF")
                    textSize = 8.5.dp.toPx()
                    typeface = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL)
                }
                for (lat in latitudeLines) {
                    if (lat <= latMax && lat >= latMin) {
                        val y = mapToOffset(lat.toDouble(), lngCenter).y
                        drawContext.canvas.nativeCanvas.drawText(
                            "${Math.abs(lat.toInt())}°S",
                            12.dp.toPx(),
                            y - 4.dp.toPx(),
                            gridPaint
                        )
                    }
                }
                for (lng in longitudeLines) {
                    if (lng >= lngMin && lng <= lngMax) {
                        val x = mapToOffset(latCenter, lng.toDouble()).x
                        drawContext.canvas.nativeCanvas.drawText(
                            "${Math.abs(lng.toInt())}°W",
                            x + 4.dp.toPx(),
                            canvasH - 8.dp.toPx(),
                            gridPaint
                        )
                    }
                }

                // Major Reference Cities dots and labels overlay
                val cityLabelPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#77D0BCFF")
                    textSize = 7.5.dp.toPx()
                    typeface = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL)
                }
                val mapCitiesPoints = listOf(
                    Triple(-34.60, -58.38, "CABA"),
                    Triple(-31.41, -64.18, "Cba"),
                    Triple(-32.95, -60.64, "Ros"),
                    Triple(-32.89, -68.85, "Mza"),
                    Triple(-26.82, -65.22, "Tuc"),
                    Triple(-38.95, -68.06, "Nqn"),
                    Triple(-45.86, -67.48, "CR"),
                    Triple(-54.80, -68.30, "Ush"),
                    Triple(-24.78, -65.42, "Sla")
                )
                for (item in mapCitiesPoints) {
                    val cityOffset = mapToOffset(item.first, item.second)
                    drawCircle(
                        color = Color(0xFFD0BCFF).copy(alpha = 0.45f),
                        radius = 2.dp.toPx(),
                        center = cityOffset
                    )
                    drawContext.canvas.nativeCanvas.drawText(
                        item.third,
                        cityOffset.x + 3.dp.toPx(),
                        cityOffset.y - 1.dp.toPx(),
                        cityLabelPaint
                    )
                }

                // 3. Draw storm cell coverage circles (glowing radars)
                for (cell in stormCells) {
                    val cellOffset = mapToOffset(cell.centerLat, cell.centerLng)
                    // Radius conversion approximation (roughly 1km = 1.5px on compact map metrics)
                    val visualRadius = (cell.radiusKm * 1.6f).toFloat()

                    val cellColor = when (cell.severity) {
                        com.example.data.StormCell.Severity.MODERADA -> Color(0x3300E676)
                        com.example.data.StormCell.Severity.FUERTE -> Color(0x44FFE500)
                        com.example.data.StormCell.Severity.EXTREMA -> Color(0x55FF1744)
                    }

                    // Base cloud radius
                    drawCircle(
                        color = cellColor,
                        radius = visualRadius,
                        center = cellOffset
                    )

                    // Storm cell center core
                    drawCircle(
                        color = when (cell.severity) {
                            com.example.data.StormCell.Severity.MODERADA -> SafeGreen
                            com.example.data.StormCell.Severity.FUERTE -> ElectricYellow
                            com.example.data.StormCell.Severity.EXTREMA -> StormRed
                        }.copy(alpha = 0.6f),
                        radius = 8.dp.toPx(),
                        center = cellOffset
                    )
                }

                // 4. Draw Selected City Center & Proximity Alert Radar Ring
                val chosenCityOffset = mapToOffset(selectedCity.latitude, selectedCity.longitude)
                val alertRadiusPx = (alertRadius * 1.6f).toFloat()

                // Radar Alert Zone
                drawCircle(
                    color = NeonCyan.copy(alpha = 0.08f),
                    radius = alertRadiusPx,
                    center = chosenCityOffset
                )
                drawCircle(
                    color = NeonCyan.copy(alpha = 0.3f),
                    radius = alertRadiusPx,
                    center = chosenCityOffset,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Sweeping Radar Line representation
                withTransform({
                    rotate(rotationAngle, chosenCityOffset)
                }) {
                    drawLine(
                        brush = Brush.horizontalGradient(
                            listOf(NeonCyan.copy(alpha = 0.7f), Color.Transparent),
                            startX = chosenCityOffset.x,
                            endX = chosenCityOffset.x + alertRadiusPx
                        ),
                        start = chosenCityOffset,
                        end = Offset(chosenCityOffset.x + alertRadiusPx, chosenCityOffset.y),
                        strokeWidth = 2.dp.toPx()
                    )
                    // Pie Sweep alpha fade
                    drawArc(
                        color = NeonCyan.copy(alpha = 0.05f),
                        startAngle = 0f,
                        sweepAngle = -45f,
                        useCenter = true,
                        topLeft = Offset(chosenCityOffset.x - alertRadiusPx, chosenCityOffset.y - alertRadiusPx),
                        size = androidx.compose.ui.geometry.Size(alertRadiusPx * 2, alertRadiusPx * 2)
                    )
                }

                // City pulse and center point
                drawCircle(
                    color = RadarGreenCenter.copy(alpha = 1f - (selectedCityPulse / 18f)),
                    radius = selectedCityPulse.dp.toPx(),
                    center = chosenCityOffset,
                    style = Stroke(width = 1.5.dp.toPx())
                )
                drawCircle(
                    color = RadarGreenCenter,
                    radius = 4.5.dp.toPx(),
                    center = chosenCityOffset
                )

                // 5. Draw active Lightning Strikes
                for (strike in activeStrikes) {
                    val strikeOffset = mapToOffset(strike.latitude, strike.longitude)
                    val strikeAlpha = strike.brightness

                    // Expanding discharge shockwave ring (expanding from strike epicenter)
                    val ringExp = (1.0f - strikeAlpha) * 45.dp.toPx()
                    drawCircle(
                        color = StormOrange.copy(alpha = strikeAlpha * 0.4f),
                        radius = ringExp,
                        center = strikeOffset,
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    // Core bright impact dot
                    drawCircle(
                        color = Color.White.copy(alpha = strikeAlpha),
                        radius = 4.dp.toPx(),
                        center = strikeOffset
                    )

                    // Custom bold crosshairs lightning symbol drawing
                    drawLine(
                        color = StormOrange.copy(alpha = strikeAlpha),
                        start = Offset(strikeOffset.x - 7.dp.toPx(), strikeOffset.y),
                        end = Offset(strikeOffset.x + 7.dp.toPx(), strikeOffset.y),
                        strokeWidth = 2.dp.toPx()
                    )
                    drawLine(
                        color = StormOrange.copy(alpha = strikeAlpha),
                        start = Offset(strikeOffset.x, strikeOffset.y - 7.dp.toPx()),
                        end = Offset(strikeOffset.x, strikeOffset.y + 7.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                // 6. Draw other major Argentinian Cities
                for (city in ARGENTINA_CITIES) {
                    if (city.name != selectedCity.name) {
                        val cityOffset = mapToOffset(city.latitude, city.longitude)
                        drawCircle(
                            color = MutedSlate.copy(alpha = 0.5f),
                            radius = 2.5.dp.toPx(),
                            center = cityOffset
                        )
                    }
                }
            } // End of withTransform
        } // End of Canvas

            // High-visual labels overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Text("Leyenda Radar", style = MaterialTheme.typography.labelSmall, color = MutedSlate, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(RadarGreenCenter))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Centro Radar", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = Color.White)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(StormRed))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Celdas Extremas", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = Color.White)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(StormOrange))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Tormenta Eléctrica", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = Color.White)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(10.dp).border(1.dp, NeonCyan, CircleShape))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Límite de Alerta", style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = Color.White)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Column {
                    Text(
                        text = "Área: Centro y Norte de Argentina",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlate
                    )
                    if (effectiveFullScreen) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Ciudad de monitoreo: ${selectedCity.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }
            }

            // Floating Interactive Zoom Controls (Only shown in fullscreen)
            if (effectiveFullScreen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        if (scale > 1f) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.75f),
                                border = BorderStroke(1.dp, BentoBorder),
                            ) {
                                Text(
                                    text = String.format(Locale.US, "Zoom %.1fx", scale),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = NeonCyan,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (scale > 1f || offset != Offset.Zero) {
                                FilledIconButton(
                                    onClick = {
                                        scale = 1f
                                        offset = Offset.Zero
                                    },
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        containerColor = Color.Black.copy(alpha = 0.8f),
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .size(36.dp)
                                        .border(1.dp, BentoBorder, CircleShape)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Restablecer vista rápida",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }

                            FilledIconButton(
                                onClick = {
                                    scale = (scale - 0.5f).coerceIn(1f, 5f)
                                    if (scale == 1f) offset = Offset.Zero
                                },
                                enabled = scale > 1f,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.8f),
                                    contentColor = Color.White,
                                    disabledContainerColor = Color.Black.copy(alpha = 0.4f),
                                    disabledContentColor = MutedSlate
                                ),
                                modifier = Modifier
                                    .size(36.dp)
                                    .border(1.dp, BentoBorder.copy(alpha = if (scale > 1f) 1f else 0.4f), CircleShape)
                            ) {
                                Text(
                                    text = "—",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    ),
                                    color = if (scale > 1f) Color.White else MutedSlate
                                )
                            }

                            FilledIconButton(
                                onClick = {
                                    scale = (scale + 0.5f).coerceIn(1f, 5f)
                                },
                                enabled = scale < 5f,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = Color.Black.copy(alpha = 0.8f),
                                    contentColor = Color.White,
                                    disabledContainerColor = Color.Black.copy(alpha = 0.4f),
                                    disabledContentColor = MutedSlate
                                ),
                                modifier = Modifier
                                    .size(36.dp)
                                    .border(1.dp, BentoBorder.copy(alpha = if (scale < 5f) 1f else 0.4f), CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Acercar",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Top-Left Control Overlay: CLOSE button for fullscreen OR AMPLIAR badge for compact mode
            if (effectiveFullScreen) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.8f), RoundedCornerShape(50))
                            .border(1.dp, BentoBorder, RoundedCornerShape(50))
                            .clickable {
                                if (onToggleFullScreen != null) onToggleFullScreen() else isFullScreenState = false
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "CERRAR",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.5.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    contentAlignment = Alignment.TopStart
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(50))
                            .border(1.dp, BentoBorder, RoundedCornerShape(50))
                            .clickable {
                                if (onToggleFullScreen != null) onToggleFullScreen() else isFullScreenState = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "AMPLIAR ⛶",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 8.5.sp,
                                letterSpacing = 0.5.sp
                            ),
                            color = NeonCyan
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatsSection(
    sessionStrikesCount: Int,
    nearestStrikeDistance: Double?,
    nearestStrikePower: Double?,
    cellCount: Int
) {
    // Dynamic Risk calculation
    val riskPercent = when {
        nearestStrikeDistance == null -> 5
        nearestStrikeDistance <= 10.0 -> 95
        nearestStrikeDistance <= 30.0 -> 75
        nearestStrikeDistance <= 100.0 -> 45
        else -> 15
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Row 1: Alerta Próxima (Cell A) and Descargas Count (Cell B)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // CELL A: Alerta Próxima (Special bold violet banner bg-[#381E72])
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(135.dp)
                    .border(1.2.dp, VioletBorder, RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = VioletAccent),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Alerta",
                                tint = Color(0xFFEADDFF),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "ALERTA PRÓXIMA",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                                color = Color(0xFFEADDFF).copy(alpha = 0.8f)
                            )
                        }
                    }
                    
                    Column {
                        val distanceText = if (nearestStrikeDistance != null) {
                            "${String.format("%.1f", nearestStrikeDistance)} km"
                        } else {
                            "Sin descargas"
                        }
                        Text(
                            text = distanceText,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                            color = Color.White
                        )
                        Text(
                            text = if (nearestStrikeDistance != null) "Dirección: Intensa" else "Zona Estable",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                            color = Color(0xFFEADDFF).copy(alpha = 0.7f)
                        )
                    }
                }
            }

            // CELL B: Descargas en Sesión (bg-[#2B2930])
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(135.dp)
                    .border(1.2.dp, BentoBorder, RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = StormCardBg),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = "Estadísticas",
                                tint = NeonCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "DESCARGAS (SESIÓN)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                                color = MutedSlate
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "$sessionStrikesCount",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Black),
                            color = Color(0xFFE6E1E5)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (sessionStrikesCount > 0) "▲ +12% vs hora ant." else "• Monitoreo Activo",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = Color(0xFFB5F2C5)
                            )
                        }
                    }
                }
            }
        }

        // Row 2: Config status (Cell C) and Risk Index Gauge (Cell D)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // CELL C: Notificaciones / Radio Info (bg-[#2B2930])
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(135.dp)
                    .border(1.2.dp, BentoBorder, RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = StormCardBg),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Alertas",
                                tint = NeonCyan,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "NOTIFICACIONES",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp),
                                color = MutedSlate
                            )
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Radio Activo",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFE6E1E5)
                            )
                            // Clean small active badge toggle pill representation
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(18.dp)
                                    .clip(CircleShape)
                                    .background(NeonCyan),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(2.dp)
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(VioletAccent)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Alertas push activadas para ubicación actual.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, lineHeight = 13.sp),
                            color = MutedSlate
                        )
                    }
                }
            }

            // CELL D: Risk Index Custom Circle Gauge (bg-[#211F26])
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(135.dp)
                    .border(1.2.dp, BentoBorder, RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = DarkestViolet),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Circle gauge
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .padding(top = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 5.dp.toPx()
                            // Gray background track
                            drawCircle(
                                color = BentoBorder,
                                radius = size.width / 2.3f - strokeWidth,
                                style = Stroke(width = strokeWidth)
                            )
                            // Colored arc
                            drawArc(
                                color = NeonCyan,
                                startAngle = -90f,
                                sweepAngle = (riskPercent.toFloat() / 100f) * 360f,
                                useCenter = false,
                                style = Stroke(width = strokeWidth)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$riskPercent%",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                        }
                    }
                    Text(
                        text = "ÍNDICE DE RIESGO",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp, letterSpacing = 0.5.sp),
                        color = MutedSlate,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun StatItem(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    subtitle: String,
    iconColor: Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = StormCardBg),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = MutedSlate, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black), color = iconColor)
            Spacer(modifier = Modifier.height(2.dp))
            Text(subtitle, style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp), color = MutedSlate, textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun CitySelectorRow(
    selectedCity: CityInfo,
    onCitySelected: (CityInfo) -> Unit
) {
    Column {
        Text(
            text = "UBICACIÓN A MONITOREAR",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MutedSlate,
            modifier = Modifier.padding(bottom = 6.dp)
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(ARGENTINA_CITIES) { city ->
                val isSelected = city.name == selectedCity.name
                val border = if (isSelected) BorderStroke(1.5.dp, NeonCyan) else BorderStroke(1.dp, StormCardBg)
                val bgColor = if (isSelected) StormCardBg else StormCardBg.copy(alpha = 0.5f)

                Row(
                    modifier = Modifier
                        .background(bgColor, RoundedCornerShape(12.dp))
                        .border(border, RoundedCornerShape(12.dp))
                        .clickable { onCitySelected(city) }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("city_${city.name.replace(" ", "_")}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Posición",
                        tint = if (isSelected) NeonCyan else MutedSlate,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = city.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = city.province,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 9.sp),
                            color = MutedSlate
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StormConfigurationsCard(
    alertRadius: Double,
    onRadiusChange: (Double) -> Unit,
    notificationsEnabled: Boolean,
    onNotificationsToggle: (Boolean) -> Unit,
    soundEnabled: Boolean,
    onSoundToggle: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, BentoBorder, RoundedCornerShape(28.dp)),
        colors = CardDefaults.cardColors(containerColor = StormCardBg),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = "CONFIGURACIÓN DE ALERTA PROXIMIDAD",
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlate,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(14.dp))

            // Slider for Distance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Radio de Alerta", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                Text(
                    "${alertRadius.toInt()} km",
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold
                )
            }
            Slider(
                value = alertRadius.toFloat(),
                onValueChange = { onRadiusChange(it.toDouble()) },
                valueRange = 5f..120f,
                steps = 22,
                colors = SliderDefaults.colors(
                    thumbColor = NeonCyan,
                    activeTrackColor = NeonCyan,
                    inactiveTrackColor = MutedSlate.copy(alpha = 0.3f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                ),
                modifier = Modifier.testTag("radius_slider")
            )

            HorizontalDivider(color = MutedSlate.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 12.dp))

            // Push Notification Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Notificaciones",
                        tint = if (notificationsEnabled) ElectricYellow else MutedSlate,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Notificaciones Push", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Text("Enviar alertas de rayos cercanos", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                }
                Switch(
                    checked = notificationsEnabled,
                    onCheckedChange = onNotificationsToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = ElectricYellow,
                        checkedTrackColor = ElectricYellow.copy(alpha = 0.4f),
                        uncheckedThumbColor = MutedSlate,
                        uncheckedTrackColor = MutedSlate.copy(alpha = 0.1f)
                    ),
                    modifier = Modifier.testTag("push_toggle")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Vibration/Alert Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Haptics",
                        tint = if (soundEnabled) SafeGreen else MutedSlate,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Vibración Háptica Estruendo", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Text("Vibrar fuerte al simular el trueno", style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                    }
                }
                Switch(
                    checked = soundEnabled,
                    onCheckedChange = onSoundToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SafeGreen,
                        checkedTrackColor = SafeGreen.copy(alpha = 0.4f),
                        uncheckedThumbColor = MutedSlate,
                        uncheckedTrackColor = MutedSlate.copy(alpha = 0.1f)
                    ),
                    modifier = Modifier.testTag("haptic_toggle")
                )
            }
        }
    }
}

@Composable
fun AlertLogsCard(
    alerts: List<AlertEntity>,
    onClearHistory: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, BentoBorder, RoundedCornerShape(28.dp)),
        colors = CardDefaults.cardColors(containerColor = StormCardBg),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "HISTORIAL DE IMPACTOS EN RANGO",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate,
                    fontWeight = FontWeight.Bold
                )

                if (alerts.isNotEmpty()) {
                    Text(
                        text = "Limpiar Todo",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                        color = DangerRed,
                        modifier = Modifier
                            .clickable { onClearHistory() }
                            .padding(4.dp)
                            .testTag("clear_history_btn")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (alerts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Libre de tormentas",
                            tint = SafeGreen,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            "Ningún rayo detectado dentro del radio.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedSlate,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val dateFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    alerts.take(15).forEach { alert ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StormDarkBlue.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(DangerRed.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "Rayo",
                                        tint = StormOrange,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = alert.cityName,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Intensidad: ${String.format("%.1f", alert.intensityKa)} kA",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSlate
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${String.format("%.1f", alert.distanceKm)} km de dist.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DangerRed
                                )
                                Text(
                                    text = dateFormat.format(Date(alert.timestamp)),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                                    color = MutedSlate
                                )
                                
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StormSafetyAccordion() {
    var isExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.2.dp, BentoBorder, RoundedCornerShape(28.dp)),
        colors = CardDefaults.cardColors(containerColor = StormCardBg),
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(
            modifier = Modifier
                .clickable { isExpanded = !isExpanded }
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Seguridad",
                        tint = SafeGreen,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "MANUAL DE PROTECCIÓN CONTRA RAYOS",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = "Expandir guía de seguridad",
                    tint = MutedSlate
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Text(
                        text = "Regla de Seguridad Básica (La Regla 30/30):",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = StormOrange
                    )
                    Text(
                        text = "1. Si transcurren menos de 30 segundos entre la aparición del relámpago luminoso y escuchar el sonido del trueno, busque refugio cerrado de inmediato.\n" +
                                "2. Permanezca adentro por al menos 30 minutos después del último rayo o trueno escuchado.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Text(
                        text = "🚫 Qué evitar durante la tormenta eléctrica:",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = DangerRed
                    )
                    Text(
                        text = "• NO se refugie bajo árboles o estructuras metálicas aisladas.\n" +
                                "• NO use duchas, grifería, ni hable por teléfonos fijos enchufados.\n" +
                                "• EVITE espacios abiertos como campos de juego, terrazas o lagos.\n" +
                                "• DESCONECTE electrodomésticos para protegerlos de sobrecargas de tensión en la red.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Text(
                        text = "✅ Refugios Seguros:",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = SafeGreen
                    )
                    Text(
                        text = "• Edificios habitables con tuberías y cableado eléctrico conectado a tierra.\n" +
                                "• Vehículos de metal cerrados (de techo duro); actúan como una jaula de Faraday, desviando la descarga de forma segura al suelo.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                }
            }
        }
    }
}
