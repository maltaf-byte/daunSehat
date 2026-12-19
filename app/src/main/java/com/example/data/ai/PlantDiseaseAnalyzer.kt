package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.catalog.PlantCatalogRepository
import com.example.data.model.AnalysisMode
import com.example.data.model.DiagnosisOutput
import com.example.data.model.PathogenType
import com.example.data.model.SeverityLevel
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.roundToInt

private const val TAG = "PlantDiseaseAnalyzer"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class PlantDiseaseAnalyzer {

    private val diagnosisSchema = Schema.obj(
        properties = mapOf(
            "cropName" to Schema.string(description = "Nama tanaman dalam Bahasa Indonesia, misal Cabai Merah, Padi, Pisang, Pepaya, Jagung, Kentang, Tomat, atau Tanaman Hias"),
            "diseaseName" to Schema.string(description = "Nama penyakit daun atau status 'Daun Sehat' dalam Bahasa Indonesia"),
            "pathogenType" to Schema.enumeration(
                values = listOf("JAMUR", "BAKTERI", "VIRUS", "HAMA", "NUTRISI", "SEHAT"),
                description = "Kategori patogen penyebab"
            ),
            "confidencePercent" to Schema.integer(description = "Skor keyakinan model 0 sampai 100"),
            "severity" to Schema.enumeration(
                values = listOf("SEHAT", "RENDAH", "SEDANG", "TINGGI"),
                description = "Tingkat keparahan gejala pada daun"
            ),
            "summary" to Schema.string(description = "Ringkasan visual gejala bercak, klorosis, atau hama pada daun"),
            "organicTreatment" to Schema.string(description = "Solusi pengendalian organik/nabati/hayati lengkap dengan bahan dan cara aplikasi"),
            "chemicalTreatment" to Schema.string(description = "Rekomendasi bahan aktif fungisida/bakterisida/insektisida kimiawi sesuai tingkat keparahan"),
            "preventionTips" to Schema.string(description = "Tips pencegahan jarak tanam, penyiraman, sanitasi, dan pemupukan"),
            "alternatives" to Schema.array(
                items = Schema.string(),
                description = "Maksimal 3 kemungkinan diagnosis banding lain beserta persentase estimasinya, misal 'Antraknosa (12%)'"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = diagnosisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun analyzeOnline(
        preprocessed: PreprocessedLeafResult,
        selectedCropHint: String?,
        locationName: String,
        temperatureC: Double?,
        humidityPercent: Int?
    ): DiagnosisOutput {
        val weatherContext = if (temperatureC != null && humidityPercent != null) {
            "Cuaca lokasi ($locationName): suhu ${temperatureC}°C, kelembapan ${humidityPercent}%."
        } else {
            "Lokasi pengguna: $locationName."
        }
        val cropHintText = if (!selectedCropHint.isNullOrBlank() && selectedCropHint != "Deteksi Otomatis") {
            "Pengguna memilih kategori tanaman: $selectedCropHint."
        } else {
            "Identifikasi jenis tanaman secara otomatis dari pola tulang dan bentuk daun."
        }

        val promptContent = content {
            image(preprocessed.roiEnhancedBitmap)
            text(
                """
                Anda adalah pakar fitopatologi dan agronomi Indonesia. Analisis foto daun tanaman ini (yang telah diprapemrosesan ROI dan peningkatan kontras).
                $cropHintText
                $weatherContext
                Metrik warna piksel daun terukur: hijau sehat=${(preprocessed.metrics.healthyGreenRatio * 100).roundToInt()}%, kuning klorosis=${(preprocessed.metrics.yellowChlorosisRatio * 100).roundToInt()}%, cokelat nekrotik=${(preprocessed.metrics.brownNecroticRatio * 100).roundToInt()}%, putih tepung=${(preprocessed.metrics.whitePowderyRatio * 100).roundToInt()}%.
                Berikan diagnosis penyakit daun paling akurat (atau nyatakan Daun Sehat jika tidak ada gejala patologis/defisiensi nyata), lengkap dengan solusi organik/hayati, rekomendasi bahan aktif kimiawi yang aman, tips pencegahan budidaya, serta 2-3 alternatif penyakit mirip beserta persentasenya. Gunakan Bahasa Indonesia yang praktis untuk petani.
                """.trimIndent()
            )
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model AI mengembalikan respons kosong.")
        }

        val json = JSONObject(jsonString)
        val altArray = json.optJSONArray("alternatives")
        val alternatives = buildList {
            if (altArray != null) {
                for (i in 0 until minOf(altArray.length(), 4)) {
                    val item = altArray.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }

        return DiagnosisOutput(
            cropName = json.optString("cropName", selectedCropHint ?: "Tanaman"),
            diseaseName = json.optString("diseaseName", "Gejala Bercak Daun"),
            pathogenType = PathogenType.fromRaw(json.optString("pathogenType")),
            confidencePercent = json.optInt("confidencePercent", 82).coerceIn(1, 99),
            severity = SeverityLevel.fromRaw(json.optString("severity")),
            summary = json.optString("summary", "Terdeteksi pola visual perubahan warna jaringan daun."),
            organicTreatment = json.optString("organicTreatment", "Pangkas daun sakit dan aplikasikan Trichoderma sp."),
            chemicalTreatment = json.optString("chemicalTreatment", "Konsultasikan fungisida/bakterisida selektif sesuai patogen."),
            preventionTips = json.optString("preventionTips", "Atur jarak tanam dan hindari kelembapan berlebih di malam hari."),
            alternatives = alternatives,
            analysisMode = AnalysisMode.ONLINE_AI,
            thumbnailBase64 = preprocessed.thumbnailBase64
        )
    }

    /**
     * Offline heuristic leaf diagnostic engine using preprocessed HSV lesion telemetry +
     * local 8-crop botanical knowledge base so field scanning works completely without signal.
     */
    fun analyzeOffline(
        preprocessed: PreprocessedLeafResult,
        selectedCropHint: String?
    ): DiagnosisOutput {
        val m = preprocessed.metrics
        val targetCrop = PlantCatalogRepository.supportedCrops.firstOrNull {
            it.name.equals(selectedCropHint, ignoreCase = true)
        } ?: PlantCatalogRepository.supportedCrops.first { it.id == "cabai" }

        val symptomLoad = m.yellowChlorosisRatio + m.brownNecroticRatio + m.whitePowderyRatio + m.rustOrangeRatio

        if (m.healthyGreenRatio > 0.62f && symptomLoad < 0.14f) {
            val conf = (78 + (m.healthyGreenRatio * 18)).roundToInt().coerceIn(70, 96)
            return DiagnosisOutput(
                cropName = targetCrop.name,
                diseaseName = "Daun Sehat (Klorofil Optimal)",
                pathogenType = PathogenType.SEHAT,
                confidencePercent = conf,
                severity = SeverityLevel.SEHAT,
                summary = "Analisis luring mendeteksi dominasi pigmen hijau klorofil (${(m.healthyGreenRatio * 100).roundToInt()}%) tanpa bercak nekrotik atau klorosis signifikan.",
                organicTreatment = "Pertahankan pemupukan organik kompos matang dan semprot pupuk hayati cair setiap 14 hari.",
                chemicalTreatment = "Tidak diperlukan penyemprotan pestisida kimia.",
                preventionTips = "Lakukan pemantauan rutin seminggu sekali pada pagi hari untuk menjaga kesehatan tajuk ${targetCrop.name}.",
                alternatives = listOf("Klorosis Awal (${(m.yellowChlorosisRatio * 100).roundToInt()}%)"),
                analysisMode = AnalysisMode.OFFLINE_HEURISTIC,
                thumbnailBase64 = preprocessed.thumbnailBase64
            )
        }

        val matchedDisease = targetCrop.diseases.firstOrNull {
            it.primaryVisualTrigger == m.dominantTrigger
        } ?: targetCrop.diseases.first()

        val otherDiseases = targetCrop.diseases.filter { it.id != matchedDisease.id }
        val severity = when {
            symptomLoad >= 0.42f -> SeverityLevel.TINGGI
            symptomLoad >= 0.22f -> SeverityLevel.SEDANG
            else -> SeverityLevel.RENDAH
        }
        val confidence = (66 + (symptomLoad * 45)).roundToInt().coerceIn(64, 91)
        val altList = otherDiseases.take(2).mapIndexed { idx, disease ->
            val altPct = (18 - idx * 7).coerceAtLeast(5)
            "${disease.diseaseName} ($altPct%)"
        }

        return DiagnosisOutput(
            cropName = targetCrop.name,
            diseaseName = matchedDisease.diseaseName,
            pathogenType = matchedDisease.pathogenType,
            confidencePercent = confidence,
            severity = severity,
            summary = "Mode Luring menganalisis distribusi spektrum daun (nekrotik ${(m.brownNecroticRatio * 100).roundToInt()}%, klorosis ${(m.yellowChlorosisRatio * 100).roundToInt()}%, tepung ${(m.whitePowderyRatio * 100).roundToInt()}%). Gejala cocok dengan ${matchedDisease.symptoms}",
            organicTreatment = matchedDisease.organicTreatment,
            chemicalTreatment = matchedDisease.chemicalTreatment,
            preventionTips = matchedDisease.preventionTips,
            alternatives = altList,
            analysisMode = AnalysisMode.OFFLINE_HEURISTIC,
            thumbnailBase64 = preprocessed.thumbnailBase64
        )
    }
}
