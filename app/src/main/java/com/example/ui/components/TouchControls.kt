package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HudGlass
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment
import kotlin.math.sqrt

/**
 * Multi-touch friendly virtual joystick outputting normalized forward/strafe vectors.
 */
@Composable
fun VirtualJoystick(
    size: Dp = 132.dp,
    onMoveVector: (forward: Float, strafe: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(size)
            .background(HudGlass, CircleShape)
            .border(1.5.dp, StoneBorder, CircleShape)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val radiusPx = this.size.width / 2f
                    val maxTravel = radiusPx * 0.68f
                    val center = Offset(radiusPx, radiusPx)

                    fun updateFromPos(pos: Offset) {
                        val delta = pos - center
                        val dist = sqrt(delta.x * delta.x + delta.y * delta.y)
                        val clamped = if (dist > maxTravel && dist > 1e-3f) {
                            delta * (maxTravel / dist)
                        } else {
                            delta
                        }
                        knobOffset = clamped
                        val strafe = (clamped.x / maxTravel).coerceIn(-1f, 1f)
                        val forward = (-clamped.y / maxTravel).coerceIn(-1f, 1f)
                        onMoveVector(forward, strafe)
                    }

                    updateFromPos(down.position)
                    do {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        updateFromPos(change.position)
                        change.consume()
                    } while (true)

                    knobOffset = Offset.Zero
                    onMoveVector(0f, 0f)
                }
            }
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val sprintRingR = this.size.width * 0.38f
            drawCircle(
                color = StoneBorder.copy(alpha = 0.45f),
                radius = sprintRingR,
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            val knobCenter = center + knobOffset
            val mag = sqrt(knobOffset.x * knobOffset.x + knobOffset.y * knobOffset.y) / (this.size.width * 0.34f)
            val knobColor = if (mag > 0.85f) SunlitAmber else MossEmerald
            drawCircle(
                color = knobColor.copy(alpha = 0.9f),
                radius = this.size.width * 0.19f,
                center = knobCenter
            )
            drawCircle(
                color = WarmParchment.copy(alpha = 0.7f),
                radius = this.size.width * 0.19f,
                center = knobCenter,
                style = Stroke(width = 2.dp.toPx())
            )
        }
    }
}

/**
 * Raw multi-touch drag surface for smooth camera look rotation on the right side.
 */
@Composable
fun LookDragSurface(
    onLookDelta: (dx: Float, dy: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var prevPos = down.position
                do {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    val delta = change.position - prevPos
                    prevPos = change.position
                    if (delta.x != 0f || delta.y != 0f) {
                        onLookDelta(delta.x, delta.y)
                    }
                    change.consume()
                } while (true)
            }
        }
    )
}
