package com.example.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarketplaceLocationsTest {
    @Test
    fun includesEveryAssiutCenter() {
        val centers = listOf(
            "أسيوط", "ديروط", "منفلوط", "القوصية", "أبنوب",
            "أبو تيج", "الغنايم", "ساحل سليم", "البداري", "صدفا", "الفتح"
        )

        centers.forEach { center ->
            assertTrue(
                "Missing center: $center",
                ASSIUT_DAIRUT_LOCATIONS.any { it.contains(center) }
            )
        }
    }

    @Test
    fun includesMallawiAndDeirMawasVillages() {
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.count { it.startsWith("المنيا - ملوي - ") && !it.endsWith(" - المدينة") } == 49)
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.count { it.startsWith("المنيا - ديرمواس - ") && !it.endsWith(" - المدينة") } == 29)
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.contains("المنيا - ملوي - المدينة"))
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.contains("المنيا - ديرمواس - المدينة"))
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.contains("المنيا - ملوي - البرشا"))
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.contains("المنيا - ملوي - هور"))
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.contains("المنيا - ديرمواس - دلجا"))
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.contains("المنيا - ديرمواس - كفر خزام"))
    }

    @Test
    fun recognizesAssiutAndMinyaMarketplaceAreas() {
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.contains("أسيوط - ديروط الشريف"))
        assertTrue(ASSIUT_DAIRUT_LOCATIONS.contains("أسيوط - نزلة سرقنا"))
        assertTrue(isAssiutDairutLocation("أسيوط - مركز القوصية"))
        assertTrue(isAssiutDairutLocation("المنيا - ملوي - البرشا"))
        assertTrue(isAssiutDairutLocation("المنيا - ديرمواس - دلجا"))
        assertFalse(isAssiutDairutLocation("المنيا - مغاغة"))
    }
}
