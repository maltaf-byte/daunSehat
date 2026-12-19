package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.ImagePreprocessor
import com.example.data.ai.PlantDiseaseAnalyzer
import com.example.data.local.DaunSehatDatabase
import com.example.data.model.AnalysisMode
import com.example.data.model.PathogenType
import com.example.data.network.TelemetryService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DaunSehatRobolectricTest {

    @Test
    fun `resources and app config strings are valid`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("DaunSehat", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `roi preprocessing and offline heuristic distinguish healthy green vs necrotic leaf`() {
        val healthyBitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(34, 139, 34))
        }
        val healthyPre = ImagePreprocessor.preprocessLeafBitmap(healthyBitmap, roiFraction = 0.8f)
        val analyzer = PlantDiseaseAnalyzer()
        val healthyDiag = analyzer.analyzeOffline(healthyPre, "Pisang")
        assertEquals(AnalysisMode.OFFLINE_HEURISTIC, healthyDiag.analysisMode)
        assertEquals(PathogenType.SEHAT, healthyDiag.pathogenType)

        val spottedBitmap = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(120, 68, 28))
        }
        val spottedPre = ImagePreprocessor.preprocessLeafBitmap(spottedBitmap, roiFraction = 0.8f)
        val spottedDiag = analyzer.analyzeOffline(spottedPre, "Pepaya")
        assertEquals("Pepaya", spottedDiag.cropName)
        assertTrue(spottedDiag.confidencePercent in 50..99)
        assertTrue(spottedDiag.organicTreatment.isNotBlank())
        assertTrue(spottedDiag.chemicalTreatment.isNotBlank())
    }

    @Test
    fun `outbreak alerts trigger high risk when humidity and rainfall are elevated`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dao = DaunSehatDatabase.getInstance(context).daunSehatDao()
        val telemetry = TelemetryService(context, dao)
        val alerts = telemetry.computeOutbreakAlerts(tempC = 26.5, humidity = 88, rainfallMm = 4.5)
        assertTrue(alerts.any { it.riskLevel == "TINGGI" })
        assertTrue(alerts.any { "Hawar" in it.title || "Bakteri" in it.title })
    }
}
