package dev.glass.soundbar

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelSettingsTest {
    @Test fun savedDisabledButtonsAndHiddenLabelsSurviveSnapshotDecode() {
        val saved = PanelSettings.fromValues(mapOf("ringer_button" to false,
            "dnd_button" to false, "headset_button" to false, "hide_labels" to true, "tone" to -0.6f))
        assertFalse(saved.ringerButton)
        assertFalse(saved.dndButton)
        assertFalse(saved.headsetButton)
        assertTrue(saved.hideLabels)
        assertEquals(-0.6f, saved.tone)
    }

    @Test fun previousSettingsHaveVisibleLabelsByDefault() {
        val defaults = PanelSettings.fromValues(mapOf("ringer_button" to false))
        assertFalse(defaults.hideLabels)
        assertFalse(defaults.liquidGlassMaterial)
        assertTrue(defaults.liquidGlassTint)
        assertTrue(defaults.nativePanelTint)
        assertTrue(defaults.nativeSliderTint)
        assertTrue(defaults.liquidSliderTint)
        assertEquals(0f, defaults.nativeSliderTone, 0.001f)
        assertEquals(0f, defaults.nativeSliderDarkTone, 0.001f)
        assertEquals(0f, defaults.liquidPanelTone, 0.001f)
        assertEquals(0f, defaults.liquidPanelDarkTone, 0.001f)
        assertEquals(0f, defaults.liquidSliderTone, 0.001f)
        assertEquals(0f, defaults.liquidSliderDarkTone, 0.001f)
        assertEquals(LiquidGlassStyle.IOS27, defaults.glassStyle)
    }

    @Test fun liquidGlassAndNativeBaseColorsStayIndependentAcrossDecode() {
        val decoded = PanelSettings.fromValues(
            mapOf(
                "liquid_glass_material" to true,
                "glass_style" to "ios26",
                "liquid_glass_tint" to false,
                "native_panel_tint" to true,
                "native_slider_tint" to false,
                "tone" to 0.4f,
                "dark_tone" to -0.3f,
                "native_slider_tone" to 0.2f,
                "native_slider_dark_tone" to -0.5f,
                "liquid_panel_tone" to 0.7f,
                "liquid_panel_dark_tone" to -0.8f,
                "liquid_slider_tint" to true,
                "liquid_slider_tone" to -0.25f,
                "liquid_slider_dark_tone" to 0.6f,
            ),
        )
        assertTrue(decoded.liquidGlassMaterial)
        assertFalse(decoded.panelTintEnabled())
        assertTrue(decoded.sliderTintEnabled())
        assertEquals(0.7f, decoded.liquidPanelTone, 0.001f)
        assertEquals(-0.8f, decoded.liquidPanelDarkTone, 0.001f)
        assertEquals(-0.25f, decoded.liquidSliderTone, 0.001f)
        assertEquals(0.6f, decoded.liquidSliderDarkTone, 0.001f)

        val nativeDecoded = decoded.copy(liquidGlassMaterial = false)
        assertTrue(nativeDecoded.panelTintEnabled())
        assertFalse(nativeDecoded.sliderTintEnabled())
        assertEquals(0.4f, nativeDecoded.tone, 0.001f)
        assertEquals(-0.3f, nativeDecoded.darkTone, 0.001f)
        assertEquals(0.2f, nativeDecoded.nativeSliderTone, 0.001f)
        assertEquals(-0.5f, nativeDecoded.nativeSliderDarkTone, 0.001f)
        assertEquals(LiquidGlassStyle.IOS26, decoded.glassStyle)
        assertEquals(LiquidGlassStyle.IOS27, PanelSettings.fromValues(mapOf("glass_style" to "unknown")).glassStyle)
    }

    @Test
    fun `materialStyle maps material and liquid glass style round trip`() {
        assertEquals(MaterialStyle.COLOR_OS_17, MaterialStyle.fromKey("coloros17"))
        assertEquals(MaterialStyle.IOS_26, MaterialStyle.fromKey("ios26"))
        assertEquals(MaterialStyle.IOS_27, MaterialStyle.fromKey("ios27"))
        assertEquals(MaterialStyle.IOS_27, MaterialStyle.fromKey("unknown"))
        assertEquals(MaterialStyle.IOS_27, MaterialStyle.fromKey(null))

        val base = PanelSettings()
        assertEquals(MaterialStyle.COLOR_OS_17, base.materialStyle())

        val ios26 = base.withMaterialStyle(MaterialStyle.IOS_26)
        assertTrue(ios26.liquidGlassMaterial)
        assertEquals(LiquidGlassStyle.IOS26, ios26.glassStyle)
        assertEquals(MaterialStyle.IOS_26, ios26.materialStyle())

        val colorOs = ios26.withMaterialStyle(MaterialStyle.COLOR_OS_17)
        assertFalse(colorOs.liquidGlassMaterial)
        assertEquals(MaterialStyle.COLOR_OS_17, colorOs.materialStyle())

        val ios27 = colorOs.withMaterialStyle(MaterialStyle.IOS_27)
        assertTrue(ios27.liquidGlassMaterial)
        assertEquals(LiquidGlassStyle.IOS27, ios27.glassStyle)
        assertEquals(MaterialStyle.IOS_27, ios27.materialStyle())
    }

    @Test
    fun `dispersion defaults to 0_25 and clamps in fromValues`() {
        assertEquals(PanelSettings.DEFAULT_DISPERSION, PanelSettings().dispersion, 0.0001f)
        assertEquals(0f, PanelSettings.DEFAULT_DISPERSION, 0.0001f)
        assertEquals(0.6f, PanelSettings.fromValues(mapOf("dispersion" to 0.6f)).dispersion, 0.0001f)
        assertEquals(0f, PanelSettings.fromValues(mapOf("dispersion" to -0.5f)).dispersion, 0.0001f)
        assertEquals(1f, PanelSettings.fromValues(mapOf("dispersion" to 2f)).dispersion, 0.0001f)
    }

    @Test
    fun `tint opacity defaults to neutral scale and isolates native vs liquid`() {
        val base = PanelSettings()
        assertEquals(0.5f, base.panelTintOpacity(), 0.0001f)
        assertEquals(1f, base.panelTintAlphaScale(), 0.0001f)
        assertEquals(1f, base.sliderTintAlphaScale(), 0.0001f)

        val decoded = PanelSettings.fromValues(
            mapOf(
                "liquid_glass_material" to true,
                "native_panel_opacity" to 0.25f,
                "native_slider_opacity" to 0.75f,
                "liquid_panel_opacity" to 0.1f,
                "liquid_slider_opacity" to 0.9f,
            ),
        )
        assertEquals(0.2f, decoded.panelTintAlphaScale(), 0.0001f)
        assertEquals(1.8f, decoded.sliderTintAlphaScale(), 0.0001f)
        val nativeDecoded = decoded.copy(liquidGlassMaterial = false)
        assertEquals(0.5f, nativeDecoded.panelTintAlphaScale(), 0.0001f)
        assertEquals(1.5f, nativeDecoded.sliderTintAlphaScale(), 0.0001f)
    }
}
