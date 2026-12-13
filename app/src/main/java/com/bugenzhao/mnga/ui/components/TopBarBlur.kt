package com.bugenzhao.mnga.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * §9.8 progressive top-bar blur (v1.8.14) — the legado-with-MD3 Haze
 * recipe: page content scrolls under the top bar (status bar + title
 * area); the bar carries no solid band and is not a glass layer — a
 * blur of the content beneath it whose intensity falls 1 → 0 from top
 * to bottom (vertical gradient), veiled with the page surface color
 * so the title stays readable. Blur radius 24dp and a 0.73 surface
 * tint, legado's own defaults.
 *
 * Route choice — the Haze library, NOT the Kyant backdrop chain:
 * Kyant's blur is uniform over a surface (no progressive,
 * gradient-masked mode), and a bar-slot consumer sampling a screen's
 * Kyant recording is precisely the v1.8.5 crash geometry (see
 * ScreenBackdrop.kt — do not re-add). Haze is built for app bars:
 * [topBarBlurSource] marks the page's scrolling content subtree and
 * the bar's background draws [hazeBlur] from that capture. The two
 * systems never interact — the dock / FAB / menu Kyant sampling
 * chains are untouched, the blur's source is the content layer only,
 * and the bar's frosted glass buttons live in the bar slot, outside
 * the source subtree, so no glass enters the blur (§9.8's red line;
 * §9.2's independent glass buttons coexist unchanged). Below API 31
 * Haze has no RenderEffect to drive and the band degrades to the
 * surface tint alone.
 *
 * Wiring per page (one shared shape): hold one state from
 * [rememberTopBarBlurState], wrap the Scaffold's bar in
 * [TopBarProgressiveBlur], put [topBarBlurSource] on the scrolling
 * content root, and let the content extend under the bar — drop the
 * Scaffold's top padding from the content's layout inset and add it
 * to the scrollable's own top content padding instead, so the first
 * screenful composes exactly as before and only scrolled content
 * enters the blur band.
 */
@Composable
fun rememberTopBarBlurState(): HazeState = remember { HazeState() }

/** The content-side half: marks [this] subtree as the blur's source. */
fun Modifier.topBarBlurSource(state: HazeState): Modifier = this.hazeSource(state)

/**
 * The bar-side half: a progressive-blur background the size of the
 * bar (status-bar area included — the wrapped bar's own bounds carry
 * its inset), with the bar's content drawn sharp above it.
 */
@Composable
fun TopBarProgressiveBlur(
    state: HazeState,
    content: @Composable () -> Unit,
) {
    val surface = MiuixTheme.colorScheme.surface
    val style = remember(surface) {
        HazeBlurStyle {
            blurRadius(24.dp)
            backgroundColor(surface)
            colorEffects(
                listOf(HazeColorEffect.tint(surface.copy(alpha = 0.88f))),
            )
        }.then {
            progressive(
                HazeProgressive.verticalGradient(
                    startIntensity = 1f,
                    endIntensity = 0.45f,
                ),
            )
        }
    }
    Box {
        Box(
            Modifier
                .matchParentSize()
                .hazeBlur(input = HazeInput.Sources(state), style = style),
        )
        content()
    }
}
