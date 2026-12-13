package com.bugenzhao.mnga.ui.root

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.bugenzhao.mnga.App
import com.bugenzhao.mnga.storage.ColorSchemeMode

/**
 * The fully-resolved glass parameters every glass surface in the app
 * (tab dock, floating buttons, page capsule, image-viewer buttons) is
 * rendered with: veil alpha per color scheme, the Kyant effect chain
 * (saturation / blur / lens) and the specular highlight strength.
 *
 * Calibration follows Kyant0/AndroidLiquidGlass (the library doing the
 * rendering) and the three liquid-glass-recipes identities, cross-checked
 * against the sister c001apk fork's miuix16/17 spec table:
 *
 * - LIQUID: the Kyant recipe itself — extremely thin veil (dark
 *   #121212 α0.32 / light #FAFAFA α0.32), small blur 8 so the backdrop
 *   stays readable, saturation 1.5 (Kyant's `vibrancy()`), the full
 *   24/24dp lens with dispersion, the strongest highlight.
 * - CLEAR （毛玻璃）: the thinnest veil, the smallest blur (6) and the
 *   highest saturation (1.8) — the most transparent, airiest glass —
 *   with a medium lens (16/10) and a bright highlight.
 * - FROSTED （磨砂， the default): the thickest veil and the big blur
 *   (20) with restrained saturation (1.3) — matte — and only a whisper
 *   of lens (20/6). The veil alphas (0.55 dark / 0.58 light) plus the
 *   saturation keep it from collapsing into the flat white board the
 *   v1.7.0 approximation shipped with.
 *
 * The Classic scheme keeps its cream veil hue; its alphas preserve the
 * shipped per-material identity (frosted 0.88 / clear 0.45 / liquid
 * 0.22), the sepia theme needing a denser veil to read on its light
 * background.
 */
data class GlassSpec(
    val tintAlphaDark: Float,
    val tintAlphaLight: Float,
    val tintAlphaClassic: Float,
    val blurDp: Float,
    val saturation: Float,
    val refractionHeightDp: Float,
    val refractionAmountDp: Float,
    /** 0 = lens dispersion shader off; >0 = on (Kyant's dispersion is a
     * fixed-strength shader, so the value only gates it — its strength
     * corresponds to the recipes' ≈0.2 step). */
    val dispersion: Float,
    val highlightAlpha: Float,
) {
    fun tintAlpha(scheme: DockScheme): Float = when (scheme) {
        DockScheme.Dark -> tintAlphaDark
        DockScheme.Light -> tintAlphaLight
        DockScheme.Classic -> tintAlphaClassic
    }

    val chromaticAberration: Boolean get() = dispersion > 0f

}

/** Veil hue per scheme; the material identity lives in the alpha. */
fun glassTintBase(scheme: DockScheme): Color = when (scheme) {
    DockScheme.Dark -> Color(0xFF121212)
    DockScheme.Light -> Color(0xFFFAFAFA)
    DockScheme.Classic -> Color(0xFFFFF6DF)
}

/** Foreground (icon/text) color that stays legible on the glass. */
fun glassContentColor(scheme: DockScheme): Color = when (scheme) {
    DockScheme.Dark -> Color(0xFFF2F2F7)
    DockScheme.Light -> Color(0xFF3A3A3C)
    DockScheme.Classic -> Color(0xFF6B5D3E)
}

/**
 * The one glass spec (v1.10.0: material tiers and fine-tuning sliders
 * removed at the user's direction; old stored values are ignored).
 * This is the former FROSTED default, value for value: thickest veil,
 * big blur 20, restrained saturation 1.3, whisper of lens 20/6.
 */
fun defaultGlassSpec(): GlassSpec = GlassSpec(
    tintAlphaDark = 0.55f,
    tintAlphaLight = 0.58f,
    tintAlphaClassic = 0.88f,
    blurDp = 20f,
    saturation = 1.3f,
    refractionHeightDp = 20f,
    refractionAmountDp = 6f,
    dispersion = 0f,
    highlightAlpha = 0.45f,
)

/**
 * Lens strength per floating-face size class, following the sister
 * c001apk fork's miuix17 variant table (Apple's rule: the larger the
 * glass face, the weaker its refraction — big faces are backgrounds,
 * not lenses). Small control faces (buttons, toasts) take the spec
 * whole; menus take the medium step; sheets and dialogs would take the
 * large step (band additionally capped, as in the sister fork).
 */
object GlassVariantScale {
    const val SMALL = 1.0f
    const val MEDIUM = 0.6f
    const val LARGE = 0.35f
    const val LARGE_BAND_CAP_DP = 14f
}

/** This spec with its lens scaled by [factor] (see [GlassVariantScale]). */
fun GlassSpec.withLensScale(factor: Float): GlassSpec {
    if (factor == 1f) return this
    val bandCap = if (factor <= GlassVariantScale.LARGE) {
        GlassVariantScale.LARGE_BAND_CAP_DP
    } else {
        Float.MAX_VALUE
    }
    return copy(
        refractionHeightDp = minOf(refractionHeightDp * factor, bandCap),
        refractionAmountDp = refractionAmountDp * factor,
    )
}

fun dockSchemeFor(mode: ColorSchemeMode, systemInDark: Boolean): DockScheme = when (mode) {
    ColorSchemeMode.CLASSIC -> DockScheme.Classic
    ColorSchemeMode.DARK -> DockScheme.Dark
    ColorSchemeMode.LIGHT -> DockScheme.Light
    ColorSchemeMode.AUTO -> if (systemInDark) DockScheme.Dark else DockScheme.Light
}

/** Everything a glass surface needs, resolved from the live settings. */
data class GlassSettings(
    val spec: GlassSpec,
    val scheme: DockScheme,
    /** Diagnostic mode (settings toggle): render the raw sample. */
    val debugShowSample: Boolean = false,
    val glassEnabled: Boolean = true,
)

@Composable
fun rememberGlassSettings(): GlassSettings {
    val prefs = App.prefs
    val debugShowSample by prefs.glassDebugShowSample.flow.collectAsState()
    val glassEnabled by prefs.glassEnabled.flow.collectAsState()
    val systemDark = isSystemInDarkTheme()
    return GlassSettings(
        spec = if (glassEnabled) defaultGlassSpec()
        else defaultGlassSpec().copy(
            tintAlphaDark = 1f, tintAlphaLight = 1f, tintAlphaClassic = 1f,
            blurDp = 0f, saturation = 1f, refractionHeightDp = 0f,
            refractionAmountDp = 0f, dispersion = 0f, highlightAlpha = 0f,
        ),
        scheme = if (systemDark) DockScheme.Dark else DockScheme.Light,
        debugShowSample = debugShowSample,
        glassEnabled = glassEnabled,
    )
}
