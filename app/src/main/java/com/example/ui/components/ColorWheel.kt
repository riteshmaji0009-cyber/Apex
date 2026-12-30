package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.domain.model.RgbColor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Interactive HSV neon color wheel rendered with Jetpack Compose Canvas.
 * Supports smooth tap & drag selection with an outer ambient glow halo.
 */
@Composable
fun NeonColorWheel(
    hue: Float,
    saturationPercent: Int,
    selectedColor: RgbColor,
    onColorPick: (hue: Float, saturationPercent: Int, finished: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    fun handlePoint(point: Offset, finished: Boolean) {
        if (boxSize.width == 0 || boxSize.height == 0) return
        val cx = boxSize.width / 2f
        val cy = boxSize.height / 2f
        val wheelRadius = minOf(cx, cy) * 0.86f
        val dx = point.x - cx
        val dy = point.y - cy
        val distance = hypot(dx, dy)
        val sat = (distance / wheelRadius).coerceIn(0f, 1f)
        var angleDeg = (atan2(dy.toDouble(), dx.toDouble()) * 180.0 / PI).toFloat()
        if (angleDeg < 0f) angleDeg += 360f
        onColorPick(angleDeg, (sat * 100f).toInt(), finished)
    }

    val sweepColors = remember {
        List(13) { i ->
            RgbColor.fromHsv(i * 30f % 360f, 1f, 1f).toComposeColor()
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 280.dp)
            .aspectRatio(1f)
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectTapGestures { offset -> handlePoint(offset, finished = true) }
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset -> handlePoint(offset, finished = false) },
                    onDrag = { change, _ ->
                        change.consume()
                        handlePoint(change.position, finished = false)
                    },
                    onDragEnd = {
                        onColorPick(hue, saturationPercent, true)
                    },
                )
            }
            .testTag("rgb_color_wheel"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension / 2f) * 0.86f
            val active = selectedColor.toComposeColor()

            // Ambient outer neon halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(active.copy(alpha = 0.36f), Color.Transparent),
                    center = center,
                    radius = size.minDimension / 2f,
                ),
                radius = size.minDimension / 2f,
                center = center,
            )

            // Hue sweep spectrum
            drawCircle(
                brush = Brush.sweepGradient(colors = sweepColors, center = center),
                radius = radius,
                center = center,
            )

            // Radial white core for saturation blend
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White, Color.White.copy(alpha = 0.35f), Color.Transparent),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )

            // Sleek metallic glass rim
            drawCircle(
                color = Color.White.copy(alpha = 0.16f),
                radius = radius,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )

            // Selector reticle thumb
            val rad = hue * PI.toFloat() / 180f
            val dist = (saturationPercent.coerceIn(0, 100) / 100f) * radius
            val thumbCenter = Offset(
                x = center.x + cos(rad) * dist,
                y = center.y + sin(rad) * dist,
            )

            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = 16.dp.toPx(),
                center = thumbCenter,
            )
            drawCircle(
                color = active,
                radius = 12.dp.toPx(),
                center = thumbCenter,
            )
            drawCircle(
                color = Color.White,
                radius = 12.dp.toPx(),
                center = thumbCenter,
                style = Stroke(width = 2.6.dp.toPx()),
            )
        }
    }
}
