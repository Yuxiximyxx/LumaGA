// 移植自 Kyant0/AndroidLiquidGlass 的 catalog 示例（Apache License 2.0）：
// InteractiveHighlight.kt / DragGestureInspector.kt，经 Marea 的
// InteractiveHighlight.kt 中转（那边仅改了包名），落点参数与弹簧规格逐项照搬。
package com.bugenzhao.mnga.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.util.fastCoerceIn
import androidx.compose.ui.util.fastFirstOrNull
import com.kyant.backdrop.RuntimeShader
import com.kyant.backdrop.asComposeShader
import com.kyant.backdrop.isRuntimeShaderSupported
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The §9.7 in-place drag deformation engine for sampled glass buttons
 * (v1.8.14), a faithful port of the recipe behind Marea's history-page
 * floating button (its LiquidGlassSurface + InteractiveHighlight, both
 * from the Kyant catalog's LiquidButton):
 *
 * - The button never leaves its anchor. While the finger presses and
 *   drags on it, [offset] tracks the finger's displacement from the
 *   landing point (snapped per move event); on release the position
 *   spring (ζ 0.5, k 300) animates it back to the landing point, so
 *   the stretch relaxes with a spring settle instead of snapping.
 * - [pressProgress] (same ζ 0.5 / k 300 spring) drives the press
 *   growth in the consumer's layer math and the lens boost inside
 *   [liquidGlass].
 * - [highlightModifier] paints the finger-following specular highlight
 *   (a radial RuntimeShader gradient centered on the finger, alpha
 *   scaled by press progress; a flat veil where runtime shaders are
 *   unavailable) — the catalog's exact fallback included.
 * - The gesture inspector only PEEKS (Initial-pass down, no event is
 *   ever consumed), so the button's own clickable keeps working
 *   untouched; a parent scroll that consumes the moves cancels the
 *   deformation (and the click) through the inspector's consumed
 *   check, exactly as in the source.
 *
 * One deliberate deviation from Marea's FAB: the click gate. Marea's
 * clickable fires on release even after a drag; here a drag whose
 * displacement from the landing point ever exceeds the touch slop
 * suppresses the pending click (see [consumeClickSuppression]) — the
 * platform's own tap-vs-drag convention, applied explicitly because
 * this button's tap detector sits in a sibling overlay where no
 * scrollable parent can consume the drag away.
 */
class GlassDragDeform(
    val animationScope: CoroutineScope,
    val position: (size: Size, offset: Offset) -> Offset = { _, offset -> offset },
) {

    private val pressProgressAnimationSpec = spring<Float>(0.5f, 300f, 0.001f)
    private val positionAnimationSpec = spring(0.5f, 300f, Offset.VisibilityThreshold)

    private val pressProgressAnimation = Animatable(0f, 0.001f)
    private val positionAnimation =
        Animatable(Offset.Zero, Offset.VectorConverter, Offset.VisibilityThreshold)

    private var startPosition = Offset.Zero
    val pressProgress: Float get() = pressProgressAnimation.value
    val offset: Offset get() = positionAnimation.value - startPosition

    // Set synchronously from the drag callback (main thread, event
    // order) the moment the finger strays past the touch slop; read
    // and cleared by the click handler when the release lands.
    private var draggedBeyondSlop = false

    /** True (once) when the gesture that just ended dragged past the
     * touch slop, so the click it would otherwise fire is swallowed. */
    fun consumeClickSuppression(): Boolean {
        val suppress = draggedBeyondSlop
        draggedBeyondSlop = false
        return suppress
    }

    private val shader =
        if (isRuntimeShaderSupported()) {
            RuntimeShader(
                """
uniform float2 size;
layout(color) uniform half4 color;
uniform float radius;
uniform float2 position;

half4 main(float2 coord) {
    float dist = distance(coord, position);
    float intensity = smoothstep(radius, radius * 0.5, dist);
    return color * intensity;
}""",
            )
        } else {
            null
        }

    val highlightModifier: Modifier =
        Modifier.drawWithContent {
            val progress = pressProgressAnimation.value
            if (progress > 0f) {
                if (shader != null) {
                    drawRect(
                        Color.White.copy(0.08f * progress),
                        blendMode = BlendMode.Plus,
                    )
                    shader.apply {
                        val position = position(size, positionAnimation.value)
                        setFloatUniform("size", size.width, size.height)
                        setColorUniform("color", Color.White.copy(0.15f * progress))
                        setFloatUniform("radius", size.minDimension * 1.5f)
                        setFloatUniform(
                            "position",
                            position.x.fastCoerceIn(0f, size.width),
                            position.y.fastCoerceIn(0f, size.height),
                        )
                    }
                    drawRect(
                        ShaderBrush(shader.asComposeShader()),
                        blendMode = BlendMode.Plus,
                    )
                } else {
                    drawRect(
                        Color.White.copy(0.25f * progress),
                        blendMode = BlendMode.Plus,
                    )
                }
            }
            drawContent()
        }

    val gestureModifier: Modifier =
        Modifier.pointerInput(animationScope) {
            val touchSlopPx = viewConfiguration.touchSlop
            inspectDragGestures(
                onDragStart = { down ->
                    startPosition = down.position
                    draggedBeyondSlop = false
                    animationScope.launch {
                        launch { pressProgressAnimation.animateTo(1f, pressProgressAnimationSpec) }
                        launch { positionAnimation.snapTo(startPosition) }
                    }
                },
                onDragEnd = {
                    animationScope.launch {
                        launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                        launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                    }
                },
                onDragCancel = {
                    animationScope.launch {
                        launch { pressProgressAnimation.animateTo(0f, pressProgressAnimationSpec) }
                        launch { positionAnimation.animateTo(startPosition, positionAnimationSpec) }
                    }
                },
            ) { change, _ ->
                if ((change.position - startPosition).getDistance() > touchSlopPx) {
                    draggedBeyondSlop = true
                }
                animationScope.launch { positionAnimation.snapTo(change.position) }
            }
        }
}

private suspend fun PointerInputScope.inspectDragGestures(
    onDragStart: (down: PointerInputChange) -> Unit = {},
    onDragEnd: (change: PointerInputChange) -> Unit = {},
    onDragCancel: () -> Unit = {},
    onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
) {
    awaitEachGesture {
        val initialDown = awaitFirstDown(false, PointerEventPass.Initial)

        val down = awaitFirstDown(false)
        val drag = initialDown

        onDragStart(down)
        onDrag(drag, Offset.Zero)
        val upEvent = drag(
            pointerId = drag.id,
            onDrag = { onDrag(it, it.positionChange()) },
        )
        if (upEvent == null) {
            onDragCancel()
        } else {
            onDragEnd(upEvent)
        }
    }
}

private suspend inline fun AwaitPointerEventScope.drag(
    pointerId: PointerId,
    onDrag: (PointerInputChange) -> Unit,
): PointerInputChange? {
    val isPointerUp = currentEvent.changes.fastFirstOrNull { it.id == pointerId }?.pressed != true
    if (isPointerUp) {
        return null
    }
    var pointer = pointerId
    while (true) {
        val change = awaitDragOrUp(pointer) ?: return null
        if (change.isConsumed) {
            return null
        }
        if (change.changedToUpIgnoreConsumed()) {
            return change
        }
        onDrag(change)
        pointer = change.id
    }
}

private suspend inline fun AwaitPointerEventScope.awaitDragOrUp(
    pointerId: PointerId,
): PointerInputChange? {
    var pointer = pointerId
    while (true) {
        val event = awaitPointerEvent()
        val dragEvent = event.changes.fastFirstOrNull { it.id == pointer } ?: return null
        if (dragEvent.changedToUpIgnoreConsumed()) {
            val otherDown = event.changes.fastFirstOrNull { it.pressed }
            if (otherDown == null) {
                return dragEvent
            } else {
                pointer = otherDown.id
            }
        } else {
            val hasDragged = dragEvent.previousPosition != dragEvent.position
            if (hasDragged) {
                return dragEvent
            }
        }
    }
}
