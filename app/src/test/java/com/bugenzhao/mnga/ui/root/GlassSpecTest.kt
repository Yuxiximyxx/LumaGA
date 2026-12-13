package com.bugenzhao.mnga.ui.root

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * v1.10.0: glass material tiers and fine-tuning sliders removed; only
 * the default (former FROSTED) spec remains. These tests pin it and
 * the dock rim palette.
 */
class GlassSpecTest {

    @Test
    fun `default spec is the former frosted preset value for value`() {
        val spec = defaultGlassSpec()
        assertEquals(0.55f, spec.tintAlphaDark, 0f)
        assertEquals(0.58f, spec.tintAlphaLight, 0f)
        assertEquals(0.88f, spec.tintAlphaClassic, 0f)
        assertEquals(20f, spec.blurDp, 0f)
        assertEquals(1.3f, spec.saturation, 0f)
        assertEquals(20f, spec.refractionHeightDp, 0f)
        assertEquals(6f, spec.refractionAmountDp, 0f)
        assertEquals(0f, spec.dispersion, 0f)
        assertEquals(0.45f, spec.highlightAlpha, 0f)
    }

    @Test
    fun `dock colors keep the frosted palette`() {
        assertEquals(Color.Black.copy(alpha = 0.18f), dockColors(DockScheme.Dark).pill)
        assertEquals(Color.Black.copy(alpha = 0.10f), dockColors(DockScheme.Light).pill)
        assertEquals(Color(0xFF4A3B18).copy(alpha = 0.14f), dockColors(DockScheme.Classic).pill)
    }

    @Test
    fun `large lens scale caps the band for dialogs`() {
        val scaled = defaultGlassSpec().withLensScale(GlassVariantScale.LARGE)
        assertEquals(7f, scaled.refractionHeightDp, 0.001f)
        assertEquals(2.1f, scaled.refractionAmountDp, 0.001f)
    }
}
