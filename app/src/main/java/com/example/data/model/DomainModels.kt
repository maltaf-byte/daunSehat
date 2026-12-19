package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PathogenType(val labelId: String) {
    JAMUR("Jamur (Fungi)"),
    BAKTERI("Bakteri"),
    VIRUS("Virus"),
    HAMA("Hama & Serangga"),
    NUTRISI("Defisiensi Nutrisi"),
    SEHAT("Tanaman Sehat");

    companion object {
        fun fromRaw(raw: String?): PathogenType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: JAMUR
    }
}

enum class SeverityLevel(val labelId: String) {
    SEHAT("Sehat"),
    RENDAH("Ringan"),
    SEDANG("Sedang"),
    TINGGI("Berat / Kritis");

    companion object {
        fun fromRaw(raw: String?): SeverityLevel =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SEDANG
    }
}

enum class BlockHealthStatus(val labelId: String) {
    SEHAT("Sehat"),
    WASPADA("Waspada"),
    TERINFEKSI("Terinfeksi");

    companion object {
        fun fromRaw(raw: String?): BlockHealthStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SEHAT
    }
}

enum class AnalysisMode(val labelId: String) {
    ONLINE_AI("AI Cloud (Gemini)"),
    OFFLINE_HEURISTIC("Mode Luring (On-Device)");

    companion object {
        fun fromRaw(raw: String?): AnalysisMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ONLINE_AI
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val locationName: String = "Padang, Sumatera Barat",
    val latitude: Double = -0.9471,
    val longitude: Double = 100.4172,
    val preferredCrop: String = "Cabai Merah",
    val offlineModeEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GardenBlock(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val cropName: String = "",
    val areaHa: Double = 1.0,
    val locationName: String = "Padang, Sumatera Barat",
    val notes: String = "",
    val healthStatus: String = BlockHealthStatus.SEHAT.name,
    val scanCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ScanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockId: String? = null,
    val blockName: String = "Kebun Utama",
    val cropName: String = "",
    val diseaseName: String = "",
    val pathogenType: String = PathogenType.JAMUR.name,
    val confidencePercent: Long = 0L,
    val severity: String = SeverityLevel.SEDANG.name,
    val summary: String = "",
    val organicTreatment: String = "",
    val chemicalTreatment: String = "",
    val preventionTips: String = "",
    val alternatives: List<String> = emptyList(),
    val analysisMode: String = AnalysisMode.ONLINE_AI.name,
    val locationName: String = "Padang, Sumatera Barat",
    val latitude: Double = -0.9471,
    val longitude: Double = 100.4172,
    val thumbnailBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BackupSnapshot(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockCount: Long = 0L,
    val scanCount: Long = 0L,
    val locationName: String = "Padang, Sumatera Barat",
    val payloadSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ForumPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val visibility: String = "PUBLIC",
    val cropName: String = "",
    val title: String = "",
    val question: String = "",
    val diseaseGuess: String = "",
    val locationName: String = "Padang, Sumatera Barat",
    val status: String = "OPEN",
    val replyCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ForumReply(
    @DocumentId val id: String = "",
    val postId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = "PETANI",
    val visibility: String = "PUBLIC",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

// --- Encyclopedia, Location, Weather & Commodity Models ---

data class DiseaseEntry(
    val id: String,
    val cropId: String,
    val cropName: String,
    val diseaseName: String,
    val scientificName: String,
    val pathogenType: PathogenType,
    val symptoms: String,
    val organicTreatment: String,
    val chemicalTreatment: String,
    val preventionTips: String,
    val primaryVisualTrigger: String // "YELLOW_CHLOROSIS", "BROWN_NECROTIC", "WHITE_POWDERY", "RUST_ORANGE"
)

data class CropCatalogItem(
    val id: String,
    val name: String,
    val latinName: String,
    val category: String,
    val optimalTempRange: String,
    val optimalHumidityRange: String,
    val summary: String,
    val diseases: List<DiseaseEntry>
)

data class IndonesianCity(
    val name: String,
    val province: String,
    val latitude: Double,
    val longitude: Double,
    val regionGroup: String // "SUMATERA", "JAWA", "BALI_NUSA", "KALIMANTAN", "SULAWESI", "MALUKU_PAPUA"
) {
    val fullName: String get() = "$name, $province"
}

data class OutbreakAlert(
    val title: String,
    val riskLevel: String, // "TINGGI", "SEDANG", "RENDAH"
    val targetCrops: String,
    val recommendation: String
)

data class WeatherTelemetry(
    val locationName: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val humidityPercent: Int,
    val rainfallMm: Double,
    val windSpeedKmh: Double,
    val weatherCondition: String,
    val timezoneLabel: String,
    val localTimeFormatted: String,
    val isLiveConnection: Boolean,
    val sourceStatus: String,
    val outbreakAlerts: List<OutbreakAlert>
)

data class CommodityPriceItem(
    val commodityName: String,
    val unit: String,
    val localPriceIdr: Int,
    val nationalAverageIdr: Int,
    val dailyChangePercent: Double,
    val regionLabel: String
) {
    val diffVsNationalPercent: Double
        get() = if (nationalAverageIdr > 0) {
            ((localPriceIdr - nationalAverageIdr).toDouble() / nationalAverageIdr) * 100.0
        } else 0.0
}

data class DiagnosisOutput(
    val cropName: String,
    val diseaseName: String,
    val pathogenType: PathogenType,
    val confidencePercent: Int,
    val severity: SeverityLevel,
    val summary: String,
    val organicTreatment: String,
    val chemicalTreatment: String,
    val preventionTips: String,
    val alternatives: List<String>,
    val analysisMode: AnalysisMode,
    val thumbnailBase64: String? = null
)
