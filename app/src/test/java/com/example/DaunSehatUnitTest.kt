package com.example

import com.example.data.catalog.PlantCatalogRepository
import com.example.data.local.DaunSehatDatabase
import com.example.data.network.TelemetryService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DaunSehatUnitTest {

    @Test
    fun `catalog contains 8 supported crops including pisang and pepaya`() {
        val crops = PlantCatalogRepository.supportedCrops
        assertEquals(8, crops.size)
        val names = crops.map { it.name.lowercase() }
        assertTrue(names.any { "pisang" in it })
        assertTrue(names.any { "pepaya" in it })
        assertTrue(names.any { "padi" in it })
        assertTrue(names.any { "cabai" in it })
        crops.forEach { crop ->
            assertTrue("Crop ${crop.name} must have diseases", crop.diseases.isNotEmpty())
            crop.diseases.forEach { d ->
                assertTrue(d.organicTreatment.isNotBlank())
                assertTrue(d.chemicalTreatment.isNotBlank())
                assertTrue(d.preventionTips.isNotBlank())
            }
        }
    }

    @Test
    fun `default location is Padang Sumatera Barat and city search matches Indonesia`() {
        val def = PlantCatalogRepository.defaultCity
        assertEquals("Padang, Sumatera Barat", def.fullName)
        val matches = PlantCatalogRepository.searchCitiesOffline("Padang")
        assertTrue(matches.any { it.name == "Padang" && it.province == "Sumatera Barat" })

        val nearest = PlantCatalogRepository.findNearestCity(-0.95, 100.42)
        assertEquals("Padang", nearest.name)
    }

    @Test
    fun `commodity prices compare local regional price against national average`() {
        val padangPrices = PlantCatalogRepository.getCommodityPricesForLocation("Padang, Sumatera Barat")
        val papuaPrices = PlantCatalogRepository.getCommodityPricesForLocation("Jayapura, Papua")
        assertTrue(padangPrices.size >= 7)
        val padangChili = padangPrices.first { "Cabai" in it.commodityName }
        val papuaChili = papuaPrices.first { "Cabai" in it.commodityName }
        assertTrue(papuaChili.localPriceIdr > padangChili.localPriceIdr)
        assertEquals(padangChili.nationalAverageIdr, papuaChili.nationalAverageIdr)
    }
}
