package com.example.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MelawiLocationTest {
    @Test
    fun acceptsMallawiCityAndCenterVillages() {
        assertTrue(isMelawiLocation("ملوي - المدينة"))
        assertTrue(isMelawiLocation("ملوي - إبشادات"))
        assertTrue(isMelawiLocation("ملوي - تندة"))
    }

    @Test
    fun rejectsLocationsOutsideMallawi() {
        assertFalse(isMelawiLocation("أسيوط - المدينة"))
        assertFalse(isMelawiLocation("المنيا"))
        assertFalse(isMelawiLocation("ديروط - المدينة"))
    }
}
