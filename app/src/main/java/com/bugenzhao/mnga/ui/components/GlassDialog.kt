package com.bugenzhao.mnga.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bugenzhao.mnga.ui.root.GlassVariantScale
import com.bugenzhao.mnga.ui.root.LocalScreenBackdropRegistry
import com.bugenzhao.mnga.ui.root.rememberGlassSettings
import com.bugenzhao.mnga.ui.root.withLensScale
import com.kyant.backdrop.backdrops.LayerBackdrop
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Host-layer glass dialogs (v1.10.0, spec section 5): every dialog that
 * used to be a Miuix WindowDialog (its own window, unable to sample the
 * activity window's backdrop recording, so it could only wear a tint)
 * now registers here and is rendered by [GlassDialogHost] at the root —
 * outside every screen's recorded subtree, sibling of the tab dock —
 * sampling the current screen's backdrop recording (the same registry
 * the toast host reads, falling back to the dock backdrop the shell
 * records on non-tab destinations). Sampling geometry follows the
 * ScreenBackdrop rules: the consumer is never inside the recording,
 * the recording lives with the screen, and no glass layer (dock,
 * capsule, toast) is part of the sampled subtree.
 *
 * Shell parameters match MagicCube's GlassDialogShell: scrim black
 * alpha 0.36 with NO animation, panel corner 28dp, horizontal margin
 * 24dp, height capped at 75% of the screen with the title fixed and
 * the body scrolling, shadow 10dp, 1dp rim border. The panel itself
 * fades in with a slight scale. Glass off (or no backdrop available)
 * falls back to a solid surface panel with the same rim.
 */
class GlassDialogEntry internal constructor() {
    var title: String? by mutableStateOf(null)
    var summary: String? by mutableStateOf(null)
    var onDismissRequest: () -> Unit by mutableStateOf({})
    var content: @Composable () -> Unit by mutableStateOf({})
}

class GlassDialogRegistry {
    internal val entries = mutableStateListOf<GlassDialogEntry>()
    internal fun register(entry: GlassDialogEntry) {
        if (entry !in entries) entries.add(entry)
    }
    internal fun unregister(entry: GlassDialogEntry) {
        entries.remove(entry)
    }
}

val LocalGlassDialogRegistry = compositionLocalOf<GlassDialogRegistry?> { null }

/**
 * True while any glass dialog is present. Other sampled glass layers
 * (tab dock, capsule rows, back-to-top) hide while a dialog is up and
 * return when it closes, so at most the dialog glass layer is on
 * screen (user rule, v1.10.0).
 */
@Composable
fun rememberGlassDialogPresent(): Boolean =
    LocalGlassDialogRegistry.current?.entries?.isNotEmpty() == true

/**
 * Drop-in replacement for Miuix WindowDialog at the existing call
 * sites: same show/title/summary/onDismissRequest/content shape, but
 * rendered by the root host as true sampled glass. Without a registry
 * in scope (previews/tests) it falls back to the Miuix window dialog.
 */
@Composable
fun GlassWindowDialog(
    show: Boolean = true,
    title: String? = null,
    summary: String? = null,
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit,
) {
    val registry = LocalGlassDialogRegistry.current
    if (registry == null) {
        if (show) {
            top.yukonga.miuix.kmp.extra.WindowDialog(
                show = true,
                title = title,
                summary = summary,
                backgroundColor = dialogGlassColor(),
                onDismissRequest = onDismissRequest,
            ) { content() }
        }
        return
    }
    if (!show) return
    val entry = remember { GlassDialogEntry() }
    SideEffect {
        entry.title = title
        entry.summary = summary
        entry.onDismissRequest = onDismissRequest
        entry.content = content
    }
    DisposableEffect(registry, entry) {
        registry.register(entry)
        onDispose { registry.unregister(entry) }
    }
}

/**
 * Renders every registered dialog. Installed once at the root, above
 * the navigation surface and the dock, inside the navigator/backdrop
 * providers so dialog content keeps its composition locals.
 * [fallbackBackdrop] is the dock backdrop (recorded by the shell on
 * non-tab destinations, by the tab roots themselves otherwise).
 */
@Composable
fun GlassDialogHost(
    registry: GlassDialogRegistry,
    fallbackBackdrop: LayerBackdrop?,
) {
    val entries = registry.entries
    if (entries.isEmpty()) return
    val glass = rememberGlassSettings()
    val screenRegistry = LocalScreenBackdropRegistry.current
    val backdrop = if (glass.glassEnabled) {
        screenRegistry?.activeBackdrop ?: fallbackBackdrop
    } else {
        null
    }
    val top = entries.last()
    BackHandler { top.onDismissRequest() }
    BoxWithConstraints(
        Modifier.fillMaxSize().imePadding(),
    ) {
        // Scrim: black alpha 0.36, no animation (spec section 5).
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.36f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { top.onDismissRequest() },
        )
        entries.forEachIndexed { index, entry ->
            val isTop = index == entries.lastIndex
            AnimatedVisibility(
                visible = true,
                modifier = Modifier.align(Alignment.Center),
                enter = fadeIn() + scaleIn(initialScale = 0.92f),
            ) {
                val shape = RoundedCornerShape(28.dp)
                val dark = MiuixTheme.colorScheme.surfaceContainer.luminance() < 0.5f
                val shadowColor = Color.Black.copy(alpha = if (dark) 0.22f else 0.10f)
                val borderColor = if (dark) {
                    Color.White.copy(alpha = 0.10f)
                } else {
                    Color.Black.copy(alpha = 0.07f)
                }
                Box(
                    Modifier
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth()
                        .heightIn(max = this@BoxWithConstraints.maxHeight * 0.75f)
                        .shadow(
                            elevation = 10.dp,
                            shape = shape,
                            clip = false,
                            ambientColor = shadowColor,
                            spotColor = shadowColor,
                        )
                        .then(
                            if (backdrop != null) {
                                Modifier
                                    .liquidGlass(
                                        backdrop,
                                        shape,
                                        glass.spec.withLensScale(GlassVariantScale.LARGE),
                                        glass.scheme,
                                        shadowRadius = 0.dp,
                                        debugShowSample = glass.debugShowSample,
                                    )
                                    .border(1.dp, borderColor, shape)
                            } else {
                                Modifier
                                    .background(MiuixTheme.colorScheme.surfaceContainer, shape)
                                    .border(1.dp, borderColor, shape)
                            },
                        )
                        .clip(shape),
                ) {
                    Column(Modifier.padding(24.dp)) {
                        entry.title?.let { title ->
                            Text(
                                text = title,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                        }
                        entry.summary?.let { summary ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = summary,
                                fontSize = 14.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (entry.title != null || entry.summary != null) {
                            Spacer(Modifier.height(16.dp))
                        }
                        // Body scrolls inside the 75% cap; title stays fixed.
                        Column(
                            Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            entry.content()
                        }
                    }
                    if (!isTop) {
                        // Lower dialogs stay visible under the top one but
                        // must not take touches.
                        Box(
                            Modifier.matchParentSize().clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {},
                        )
                    }
                }
            }
        }
    }
}
