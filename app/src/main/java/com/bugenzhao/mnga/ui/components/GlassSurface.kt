package com.bugenzhao.mnga.ui.components

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.bugenzhao.mnga.ui.root.DockScheme
import com.bugenzhao.mnga.ui.root.GlassSpec
import com.bugenzhao.mnga.ui.root.glassTintBase
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import kotlin.math.min

/** The veil color a glass surface paints over its sampled backdrop. */
fun glassTintColor(spec: GlassSpec, scheme: DockScheme): Color =
    glassTintBase(scheme).copy(alpha = spec.tintAlpha(scheme))

/**
 * Liquid glass over [backdrop] (a Kyant layer recording of the content
 * beneath), following the library's effect order — color filter
 * (saturation) ⇒ blur ⇒ lens — with its specular [Highlight] and the
 * material's veil tint as the surface. The cast shadow is a plain
 * Compose shadow (Kyant's own shadow element stays off) so every glass
 * surface in the app shares one shadow language.
 *
 * Degradation: effects need API 31+ (blur/saturation) and the lens needs
 * API 33+ — Kyant no-ops the unsupported steps itself. Below API 31 the
 * surface falls back to a denser plain tint (a frost approximation with
 * no sampled backdrop at all).
 *
 * [shadowColor] optionally pins the cast shadow's ambient/spot color
 * (the tab dock's aligned rim model uses it — see MainTabDock); null
 * keeps the plain default-color shadow every other surface shares.
 *
 * [pressProgress] (§9.7 press deformation, v1.8.13): an optional live
 * 0..1 press drive — while it rises, the lens strengthens (×1.75 at
 * full press) and the specular highlight brightens, so a pressed
 * button's glass visibly reacts; at rest (0) the surface is the plain
 * spec, value for value. Read inside the draw effects, exactly as the
 * dock pill reads its DampedDragAnimation.
 */
fun Modifier.liquidGlass(
    backdrop: LayerBackdrop,
    shape: Shape,
    spec: GlassSpec,
    scheme: DockScheme,
    shadowRadius: Dp = 12.dp,
    shadowColor: Color? = null,
    debugShowSample: Boolean = false,
    debugColor: Color = Color.Magenta,
    pressProgress: (() -> Float)? = null,
): Modifier {
    val tint = glassTintColor(spec, scheme)
    val base = if (shadowColor != null) {
        shadow(
            shadowRadius, shape, clip = false,
            ambientColor = shadowColor, spotColor = shadowColor,
        )
    } else {
        shadow(shadowRadius, shape, clip = false)
    }
    if (debugShowSample && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        // Diagnostic mode (settings → Glass Debug): draw the recorded
        // backdrop texture raw — no saturation, blur, lens or tint —
        // with a bright outline. If the texture inside the outline
        // scrolls in sync with, and aligns seamlessly against, the
        // content around the surface, sampling is healthy and any
        // remaining "fake" look lives in the effect mix; a frozen,
        // shifted or wrong texture is visible immediately.
        return base
            .drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {},
                highlight = { null },
                shadow = { null },
                onDrawSurface = {},
            )
            .border(2.dp, debugColor, shape)
    }
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        base.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                if (spec.saturation != 1f) {
                    colorControls(saturation = spec.saturation)
                }
                if (spec.blurDp > 0f) {
                    blur(spec.blurDp.dp.toPx())
                }
                if (spec.refractionAmountDp > 0f && spec.refractionHeightDp > 0f) {
                    // The lens SDF needs the band within the corner radius
                    // and the amount within the surface's small side;
                    // clamp both so small buttons stay artifact-free.
                    // §9.7: a live press strengthens the lens on top of
                    // the spec values (the clamps still apply after the
                    // boost, so small faces stay artifact-free).
                    val pressBoost = 1f + 0.75f * (pressProgress?.invoke() ?: 0f)
                    lens(
                        refractionHeight = min(
                            spec.refractionHeightDp.dp.toPx() * pressBoost,
                            size.minDimension / 2f,
                        ),
                        refractionAmount = min(
                            spec.refractionAmountDp.dp.toPx() * pressBoost,
                            size.minDimension,
                        ),
                        chromaticAberration = spec.chromaticAberration,
                    )
                }
            },
            highlight = {
                val p = pressProgress?.invoke() ?: 0f
                Highlight(
                    alpha = (spec.highlightAlpha * (1f + 0.3f * p)).coerceAtMost(1f),
                )
            },
            shadow = { null },
            onDrawSurface = { drawRect(tint) },
        )
    } else {
        base.background(
            tint.copy(alpha = (tint.alpha * 1.5f).coerceAtMost(0.95f)),
            shape,
        )
    }
}

/**
 * The NON-sampling frosted material: the same veil hue as [liquidGlass]
 * at the denser alpha the API < 31 fallback uses, plus a rim border
 * standing in for the lens edge the sampled version gets for free, and
 * the shared cast shadow. Nothing is recorded and nothing is sampled,
 * so the surface is deterministic by construction — it can only ever
 * show its own veil over whatever the window compositor puts beneath
 * it, never a texture, a stale frame or a shader artifact.
 *
 * Used where sampling has proven unreliable on device despite a
 * structurally sound backdrop: the topic-details header circles and
 * round reply button (v1.8.7). Their backdrop is a flat page-color
 * recording by crash-isolation design, yet under the liquid preset
 * (24/24dp lens + dispersion) the Kyant effect chain rendered faceted
 * ghosts and dispersed color wedges inside them — the header pair also
 * sits outside the recording's bounds — and the library exposes no
 * sample clamp/offset control to correct the mapping. Over the
 * details page's near-uniform background the frosted read is visually
 * the same material minus the artifacts.
 *
 * v1.8.8 dense-veil rule, decoupled from the sampled spec: the old
 * alpha (spec × 1.5 = 0.48 under the liquid preset) has NO blur
 * behind it, so whatever sits under the disc — post card edges and
 * text, even the disc's own cast shadow seen back through the fill —
 * read through sharply and pooled into a bright polygonal patch on
 * device (v1.8.7 still showed it). The veil now has a per-scheme
 * opacity floor of ~0.9, so the disc reads as one uniform milky
 * circle and nothing beneath it can show a shape through it.
 *
 * v1.8.11 §9.6 finish: on top of the dense veil, a vertical sheen
 * gradient (bright at the top edge, gone by mid-height) stands in for
 * the specular highlight a sampled lens would produce, and the rim
 * becomes a matching vertical gradient — brightest at the top,
 * faintest at the bottom — so the disc reads as lit glass and keeps
 * contrast against the flat page color around it. Still no sampling,
 * no refraction: frost + highlight only, per the spec's non-sampling
 * glass clause.
 */
fun Modifier.frostedGlass(
    shape: Shape,
    spec: GlassSpec,
    scheme: DockScheme,
    shadowRadius: Dp = 12.dp,
): Modifier {
    val tint = glassTintColor(spec, scheme)
    val frostAlpha = maxOf(
        tint.alpha * 1.5f,
        when (scheme) {
            DockScheme.Dark -> 0.90f
            DockScheme.Light -> 0.92f
            DockScheme.Classic -> 0.92f
        },
    ).coerceAtMost(0.97f)
    val frost = tint.copy(alpha = frostAlpha)
    val (rimTop, rimMid, rimBottom, sheenTop) = when (scheme) {
        DockScheme.Dark -> listOf(0.38f, 0.18f, 0.08f, 0.10f)
        DockScheme.Light -> listOf(0.70f, 0.45f, 0.25f, 0.18f)
        DockScheme.Classic -> listOf(0.65f, 0.42f, 0.22f, 0.16f)
    }
    val rimBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
        0f to Color.White.copy(alpha = rimTop),
        0.5f to Color.White.copy(alpha = rimMid),
        1f to Color.White.copy(alpha = rimBottom),
    )
    val sheenBrush = androidx.compose.ui.graphics.Brush.verticalGradient(
        0f to Color.White.copy(alpha = sheenTop),
        0.55f to Color.Transparent,
        1f to Color.Transparent,
    )
    return this
        .shadow(shadowRadius, shape, clip = false)
        .background(frost, shape)
        .background(sheenBrush, shape)
        .border(1.dp, rimBrush, shape)
}

/**
 * The §9.6 non-sampling glass color for dialog and bottom-sheet
 * surfaces: the same veil hue as [frostedGlass] at a dialog-grade
 * opacity, so a Miuix dialog (a separate window that can never sample
 * the app's backdrop recording) reads as frosted glass over its dim
 * scrim instead of a flat solid panel. Pass as the component's
 * `backgroundColor`. Call once per host composable — the underlying
 * settings subscription must not sit inside a conditional branch.
 */
@Composable
fun dialogGlassColor(): Color {
    val glass = com.bugenzhao.mnga.ui.root.rememberGlassSettings()
    val alpha = when (glass.scheme) {
        DockScheme.Dark -> 0.88f
        DockScheme.Light -> 0.92f
        DockScheme.Classic -> 0.92f
    }
    return glassTintBase(glass.scheme).copy(alpha = alpha)
}

/**
 * A top-bar circle button on the non-sampling [frostedGlass] material
 * (§9.6): the shared form for header buttons that sit outside — or
 * above — any backdrop recording (topic-list header, tab-root top
 * bars, subpage back buttons). The circle owns its click and holds a
 * bare icon, the stack proven on the topic-details header pair.
 *
 * §9.7 (v1.8.13): a fixed, non-draggable element gets NO drag
 * deformation — only the spec's separate lightweight press feedback,
 * a spring scale to 0.88 while pressed (underdamped, so the release
 * settles with a small bounce). The layout size never changes; the
 * scale lives in the graphics layer only.
 */
@Composable
fun FrostedCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val glass = com.bugenzhao.mnga.ui.root.rememberGlassSettings()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "frostedCirclePressScale",
    )
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .frostedGlass(CircleShape, glass.spec, glass.scheme, shadowRadius = 8.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * The §9.7 press-deformation engine for sampled glass buttons
 * (v1.8.13), modeled on the dock pill's DampedDragAnimation: the same
 * Kyant catalog spring set — press progress on spring(ζ 1.0, k 1000),
 * scaleX on spring(ζ 0.6, k 250), scaleY on spring(ζ 0.7, k 250). The
 * two scale springs' different damping is what makes the growth and
 * the release read as jelly rather than a uniform zoom: X and Y
 * overshoot out of phase and settle with a wobble.
 *
 * Press-only by design: the buttons it drives (the topic-list refresh
 * FAB, the image viewer's overlay buttons) sit at FIXED anchors — the
 * FAB's dock-grouped placement is a shipped decision (v1.8.4) — so
 * there is no free-drag repositioning and no velocity term; the
 * deformation follows the press, and [release] springs everything
 * back to the rest state (progress 0, scale 1). The layout size never
 * participates: consumers apply the scale in a graphics layer and the
 * press progress inside the backdrop effects.
 */
class GlassPressDeform(private val scope: CoroutineScope) {

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val scaleXAnimation = Animatable(1f, 0.001f)
    private val scaleYAnimation = Animatable(1f, 0.001f)

    val pressProgress: Float get() = pressProgressAnimation.value
    val scaleX: Float get() = scaleXAnimation.value
    val scaleY: Float get() = scaleYAnimation.value

    fun press() {
        scope.launch {
            launch { pressProgressAnimation.animateTo(1f, PRESS_SPEC) }
            launch { scaleXAnimation.animateTo(PRESSED_SCALE, SCALE_X_SPEC) }
            launch { scaleYAnimation.animateTo(PRESSED_SCALE, SCALE_Y_SPEC) }
        }
    }

    fun release() {
        scope.launch {
            launch { pressProgressAnimation.animateTo(0f, PRESS_SPEC) }
            launch { scaleXAnimation.animateTo(1f, SCALE_X_SPEC) }
            launch { scaleYAnimation.animateTo(1f, SCALE_Y_SPEC) }
        }
    }

    private companion object {
        val PRESS_SPEC = spring(1f, 1000f, 0.001f)
        val SCALE_X_SPEC = spring(0.6f, 250f, 0.001f)
        val SCALE_Y_SPEC = spring(0.7f, 250f, 0.001f)

        /** Growth at full press; the dock pill's 78/56 targets a wide
         * capsule — a round button reads right at a gentler 1.18. */
        const val PRESSED_SCALE = 1.18f
    }
}

/**
 * A floating glass button: [size] × [size] (or as given) of liquid glass
 * with centered content. Used for the topic-list refresh FAB, the
 * page-indicator siblings and the image viewer's overlay buttons — all
 * following the one glass material setting.
 *
 * §9.7 (v1.8.13): the button carries the [GlassPressDeform] press
 * deformation — while pressed, its scale springs grow it with the
 * jelly wobble and its lens strengthens (see [liquidGlass]'s
 * pressProgress); on release everything springs back to the rest
 * spec. Same recipe family as the dock pill and the Marea floating
 * button (Kyant drag/press lens), press-driven because the button's
 * anchor is fixed.
 */
@Composable
fun GlassButton(
    backdrop: LayerBackdrop,
    spec: GlassSpec,
    scheme: DockScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    debugShowSample: Boolean = false,
    debugColor: Color = Color.Magenta,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val deform = remember { GlassPressDeform(scope) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    LaunchedEffect(pressed) {
        if (pressed) deform.press() else deform.release()
    }
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = deform.scaleX
                scaleY = deform.scaleY
            }
            .liquidGlass(
                backdrop, shape, spec, scheme,
                shadowRadius = 8.dp,
                debugShowSample = debugShowSample,
                debugColor = debugColor,
                pressProgress = { deform.pressProgress },
            )
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * [GlassButton]'s non-sampling sibling on the [frostedGlass] material:
 * same geometry and shadow language, no backdrop. Used by the
 * topic-details round reply button (v1.8.7 — see [frostedGlass]).
 *
 * §9.7 (v1.8.13): non-sampling glass takes no drag deformation — the
 * same lightweight press scale as [FrostedCircleButton] is its only
 * press feedback.
 */
@Composable
fun FrostedGlassButton(
    spec: GlassSpec,
    scheme: DockScheme,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "frostedButtonPressScale",
    )
    Box(
        modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .frostedGlass(shape, spec, scheme, shadowRadius = 8.dp)
            .clip(shape)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
