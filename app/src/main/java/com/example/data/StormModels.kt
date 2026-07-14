package com.example.data

data class CityInfo(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val province: String
)

data class StormCell(
    val id: String,
    val name: String,
    val centerLat: Double,
    val centerLng: Double,
    val radiusKm: Double,
    val severity: Severity,
    val movementDir: String
) {
    enum class Severity {
        MODERADA, FUERTE, EXTREMA
    }
}

data class LightningStrike(
    val id: Long,
    val latitude: Double,
    val longitude: Double,
    val intensityKa: Double, // in kiloAmperes (e.g. 10 to 120 kA)
    val timestamp: Long,
    var distanceKm: Double = 999.9,
    var isCloudToGround: Boolean = true,
    var brightness: Float = 1.0f // decays over time
)

val ARGENTINA_CITIES = listOf(
    CityInfo("CABA / Buenos Aires", -34.6037, -58.3816, "Buenos Aires"),
    CityInfo("Rosario", -32.9468, -60.6393, "Santa Fe"),
    CityInfo("Córdoba", -31.4135, -64.1811, "Córdoba"),
    CityInfo("Santa Fe", -31.6107, -60.6973, "Santa Fe"),
    CityInfo("San Miguel de Tucumán", -26.8241, -65.2216, "Tucumán"),
    CityInfo("Mendoza", -32.8895, -68.8458, "Mendoza"),
    CityInfo("Salta", -24.7821, -65.4232, "Salta"),
    CityInfo("Posadas", -27.3671, -55.8961, "Misiones"),
    CityInfo("Resistencia", -27.4511, -58.9866, "Chaco"),
    CityInfo("Mar del Plata", -38.0055, -57.5426, "Buenos Aires"),
    CityInfo("La Plata", -34.9214, -57.9545, "Buenos Aires"),
    CityInfo("Bahía Blanca", -38.7183, -62.2662, "Buenos Aires"),
    CityInfo("Neuquén", -38.9516, -68.0591, "Neuquén"),
    CityInfo("Comodoro Rivadavia", -45.8647, -67.4808, "Chubut"),
    CityInfo("Río Gallegos", -51.6230, -69.2160, "Santa Cruz"),
    CityInfo("Ushuaia", -54.8019, -68.3030, "Tierra del Fuego")
)
