package com.example.ui

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Vibrator
import android.os.VibrationEffect
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.*
import kotlin.random.Random

data class StormUiState(
    val selectedCity: CityInfo = ARGENTINA_CITIES[0], // Defaults to CABA
    val activeStrikes: List<LightningStrike> = emptyList(),
    val activeStormCells: List<StormCell> = emptyList(),
    val alertRadiusKm: Double = 30.0,
    val alertsLog: List<AlertEntity> = emptyList(),
    val nearestStrike: LightningStrike? = null,
    val notificationsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val isSimulating: Boolean = true,
    val totalStrikesSession: Int = 0,
    val activeStormsAlertPhrase: String = "Inestabilidad moderada en la zona central."
)

class StormViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = AlertRepository(database.alertDao())

    private val _uiState = MutableStateFlow(StormUiState())
    val uiState: StateFlow<StormUiState> = _uiState.asStateFlow()

    private var simulationJob: Job? = null
    private var decayJob: Job? = null
    private var strikeIdCounter = 1L

    private val channelId = "thunderstorm_alerts_channel"

    init {
        createNotificationChannel()
        initStormCells()
        observeAlertsLog()
        startSimulation()
        startDecayLoop()
    }

    private fun initStormCells() {
        val initialCells = listOf(
            StormCell(
                id = "cell_ba",
                name = "Frente Pampeano",
                centerLat = -34.2,
                centerLng = -59.1,
                radiusKm = 140.0,
                severity = StormCell.Severity.FUERTE,
                movementDir = "Sudeste"
            ),
            StormCell(
                id = "cell_cba",
                name = "Sistema Sierras Centrales",
                centerLat = -31.5,
                centerLng = -64.3,
                radiusKm = 180.0,
                severity = StormCell.Severity.EXTREMA,
                movementDir = "Este"
            ),
            StormCell(
                id = "cell_sf",
                name = "Celda Convectiva Litoral",
                centerLat = -32.5,
                centerLng = -60.9,
                radiusKm = 110.0,
                severity = StormCell.Severity.MODERADA,
                movementDir = "Noreste"
            ),
            StormCell(
                id = "cell_noa",
                name = "Baja del NOA",
                centerLat = -26.5,
                centerLng = -65.1,
                radiusKm = 150.0,
                severity = StormCell.Severity.FUERTE,
                movementDir = "Norte"
            ),
            StormCell(
                id = "cell_pat_n",
                name = "Sistema Norpatagónico",
                centerLat = -41.2,
                centerLng = -68.8,
                radiusKm = 160.0,
                severity = StormCell.Severity.MODERADA,
                movementDir = "Este"
            ),
            StormCell(
                id = "cell_pat_s",
                name = "Inestabilidad Austral",
                centerLat = -49.5,
                centerLng = -70.5,
                radiusKm = 130.0,
                severity = StormCell.Severity.FUERTE,
                movementDir = "Sudeste"
            )
        )
        _uiState.update { it.copy(activeStormCells = initialCells) }
    }

    private fun observeAlertsLog() {
        viewModelScope.launch {
            repository.allAlerts.collect { alerts ->
                _uiState.update { it.copy(alertsLog = alerts) }
            }
        }
    }

    fun selectCity(city: CityInfo) {
        _uiState.update { it.copy(selectedCity = city) }
        recalculateDistances()
    }

    fun setAlertRadius(radius: Double) {
        _uiState.update { it.copy(alertRadiusKm = radius) }
        recalculateDistances()
    }

    fun toggleNotifications(enabled: Boolean) {
        _uiState.update { it.copy(notificationsEnabled = enabled) }
    }

    fun toggleSound(enabled: Boolean) {
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun toggleSimulation() {
        val current = _uiState.value.isSimulating
        _uiState.update { it.copy(isSimulating = !current) }
        if (!current) {
            startSimulation()
        } else {
            simulationJob?.cancel()
        }
    }

    fun clearAlertsHistory() {
        viewModelScope.launch {
            repository.clearAllAlerts()
        }
    }

    private fun startSimulation() {
        simulationJob?.cancel()
        simulationJob = viewModelScope.launch {
            while (true) {
                delay(Random.nextLong(1500, 3200))
                if (_uiState.value.isSimulating) {
                    generateRandomStrike()
                    driftStormCells()
                }
            }
        }
    }

    private fun startDecayLoop() {
        decayJob?.cancel()
        decayJob = viewModelScope.launch {
            while (true) {
                delay(100)
                decayStrikes()
            }
        }
    }

    private fun generateRandomStrike() {
        val state = _uiState.value
        if (state.activeStormCells.isEmpty()) return

        // Pick an active storm cell
        val cell = state.activeStormCells.random()

        // Generate near the storm center
        val distanceOffsetKm = Random.nextDouble(10.0, cell.radiusKm)
        val angleRad = Random.nextDouble(0.0, 2 * Math.PI)

        // Convert distance offset (km) to Lat/Lng offsets
        val latOffset = (distanceOffsetKm * cos(angleRad)) / 111.0
        val lngOffset = (distanceOffsetKm * sin(angleRad)) / (111.0 * cos(Math.toRadians(cell.centerLat)))

        val strikeLat = cell.centerLat + latOffset
        val strikeLng = cell.centerLng + lngOffset

        // Verify bounds (keep in general simulated Argentina tracking box - expanded to include Patagonia and Ushuaia)
        if (strikeLat < -55.5 || strikeLat > -21.5 || strikeLng < -74.5 || strikeLng > -53.0) {
            // Out of bounds, let's wrap it back
            return
        }

        val distanceToSelected = calculateDistance(
            lat1 = state.selectedCity.latitude,
            lon1 = state.selectedCity.longitude,
            lat2 = strikeLat,
            lon2 = strikeLng
        )

        val intensityKa = Random.nextDouble(12.0, 115.0)

        val newStrike = LightningStrike(
            id = strikeIdCounter++,
            latitude = strikeLat,
            longitude = strikeLng,
            intensityKa = intensityKa,
            timestamp = System.currentTimeMillis(),
            distanceKm = distanceToSelected,
            isCloudToGround = Random.nextBoolean()
        )

        // Add to active flashes
        val updatedStrikes = state.activeStrikes + newStrike

        _uiState.update {
            it.copy(
                activeStrikes = updatedStrikes,
                totalStrikesSession = it.totalStrikesSession + 1
            )
        }

        recalculateDistances()

        // Push Alert Proximity Check
        if (distanceToSelected <= state.alertRadiusKm) {
            triggerProximityAlert(newStrike)
        }
    }

    private fun decayStrikes() {
        _uiState.update { state ->
            val updated = state.activeStrikes.map {
                it.copy(brightness = it.brightness - 0.05f)
            }.filter { it.brightness > 0.0f }
            state.copy(activeStrikes = updated)
        }
    }

    private fun driftStormCells() {
        _uiState.update { state ->
            val drifted = state.activeStormCells.map { cell ->
                // Drift by a tiny factor
                val latDrift = when {
                    cell.movementDir.contains("Norte") -> 0.02
                    cell.movementDir.contains("Sur") || cell.movementDir.contains("Sudeste") -> -0.02
                    else -> Random.nextDouble(-0.01, 0.01)
                }
                val lngDrift = when {
                    cell.movementDir.contains("Este") || cell.movementDir.contains("Sudeste") || cell.movementDir.contains("Noreste") -> 0.02
                    cell.movementDir.contains("Oeste") -> -0.02
                    else -> Random.nextDouble(-0.01, 0.01)
                }

                var newLat = cell.centerLat + latDrift
                var newLng = cell.centerLng + lngDrift

                // Bounce or wrap keeping cells in Argentinian soil (expanded to all Patagonia and northern regions)
                if (newLat < -55.0) newLat = -26.0
                if (newLat > -22.0) newLat = -42.0
                if (newLng < -73.5) newLng = -58.0
                if (newLng > -53.5) newLng = -65.0

                cell.copy(centerLat = newLat, centerLng = newLng)
            }
            state.copy(activeStormCells = drifted)
        }
    }

    private fun recalculateDistances() {
        _uiState.update { state ->
            val currentCity = state.selectedCity
            val updatedStrikes = state.activeStrikes.map { strike ->
                val distance = calculateDistance(
                    currentCity.latitude,
                    currentCity.longitude,
                    strike.latitude,
                    strike.longitude
                )
                strike.copy(distanceKm = distance)
            }
            val nearest = updatedStrikes.minByOrNull { it.distanceKm }
            val phrase = generateAlertPhrase(nearest, state.alertRadiusKm)
            state.copy(
                activeStrikes = updatedStrikes,
                nearestStrike = nearest,
                activeStormsAlertPhrase = phrase
            )
        }
    }

    private fun generateAlertPhrase(nearest: LightningStrike?, alertRadius: Double): String {
        return when {
            nearest == null -> "Cielo parcialmente estable. No se registran descargas activas en rango."
            nearest.distanceKm <= 10.0 -> "¡ALERTA EXTREMA! Actividad eléctrica severa a solo ${String.format("%.1f", nearest.distanceKm)} km de distancia. Busque refugio inmediatamente."
            nearest.distanceKm <= alertRadius -> "Alerta por descargas cercanas detectadas a ${String.format("%.1f", nearest.distanceKm)} km de tu ubicación."
            nearest.distanceKm <= 100.0 -> "Actividad de tormenta detectada a menos de 100 km. Monitoree de cerca."
            else -> "Tormentas activas a una distancia segura de la ubicación actual."
        }
    }

    private fun triggerProximityAlert(strike: LightningStrike) {
        val state = _uiState.value
        val cityName = state.selectedCity.name

        // 1. Insert into database (Alerts Log)
        viewModelScope.launch {
            repository.insertAlert(
                AlertEntity(
                    cityName = cityName,
                    distanceKm = strike.distanceKm,
                    intensityKa = strike.intensityKa,
                    latitude = strike.latitude,
                    longitude = strike.longitude,
                    timestamp = System.currentTimeMillis()
                )
            )
        }

        // 2. Perform Haptic Feedback (Vibration)
        if (state.soundEnabled) {
            triggerVibration()
        }

        // 3. Trigger Android System Notification
        if (state.notificationsEnabled) {
            triggerSystemNotification(cityName, strike.distanceKm, strike.intensityKa)
        }
    }

    private fun triggerVibration() {
        try {
            val vibrator = getApplication<Application>().getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(400, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(400)
                }
            }
        } catch (e: Exception) {
            Log.e("StormViewModel", "Vibration failed", e)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "Alertas de Rayos"
            val descriptionText = "Canal de notificaciones push para cuando ocurren caídas de rayos cerca."
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = descriptionText
                enableLights(true)
                enableVibration(true)
            }
            val notificationManager = getApplication<Application>().getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun triggerSystemNotification(city: String, distanceKm: Double, intensityKa: Double) {
        val notificationManager = getApplication<Application>().getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val title = "⚡ Alerta de Rayo Cercano: $city"
        val text = "Un relámpago con intensidad de ${String.format("%.1f", intensityKa)} kA ha impactado a solo ${String.format("%.1f", distanceKm)} km de distancia."

        val builder = NotificationCompat.Builder(getApplication(), channelId)
            .setSmallIcon(android.R.drawable.stat_sys_warning) // basic standard system icon
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 300, 100, 300))

        notificationManager.notify(strikeIdCounter.toInt(), builder.build())
    }

    // Mathematical Haversine Distance Formula
    private fun calculateDistance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0 // Earth's Radius in km
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return r * c
    }
}
