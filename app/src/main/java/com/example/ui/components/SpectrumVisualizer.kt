package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.data.audio.AudioSpectrumState
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonElectricBlue
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple

@Composable
fun SpectrumVisualizer(
    spectrum: AudioSpectrumState,
    reactiveColor: Color,
    modifier: Modifier = Modifier,
) {
    val energyAnim by animateFloatAsState(
        targetValue = if (spectrum.isActive) spectrum.energy else 0.08f,
        animationSpec = tween(70),
        label = "energy_pulse",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
    ) {
        val center = Offset(size.width / 2f, size.height * 0.44f)
        val baseRadius = size.minDimension * 0.24f
        val pulseRadius = baseRadius * (1f + energyAnim * 0.38f + if (spectrum.beatDetected) 0.14f else 0f)

        // Outer beat aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    reactiveColor.copy(alpha = if (spectrum.isActive) 0.45f * energyAnim + 0.1f else 0.1f),
                    NeonPurple.copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = center,
                radius = pulseRadius * 1.9f,
            ),
            radius = pulseRadius * 1.9f,
            center = center,
        )

        // Bass ring
        drawCircle(
            color = NeonMagenta.copy(alpha = if (spectrum.isActive) 0.3f + spectrum.bass * 0.7f else 0.2f),
            radius = baseRadius * (1.12f + spectrum.bass * 0.32f),
            center = center,
            style = Stroke(width = 3.dp.toPx()),
        )

        // Core reactive orb
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(NeonCyan, NeonElectricBlue, NeonPurple, NeonMagenta, NeonCyan),
                center = center,
            ),
            radius = baseRadius * (0.78f + energyAnim * 0.22f),
            center = center,
            style = Stroke(width = 5.dp.toPx()),
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(reactiveColor.copy(alpha = 0.65f), Color(0xFF0A0D18)),
                center = center,
                radius = baseRadius * 0.74f,
            ),
            radius = baseRadius * 0.74f,
            center = center,
        )

        // Spectrum bars along the lower stage
        val bars = if (spectrum.bars.isNotEmpty()) spectrum.bars else List(24) { 0.06f }
        val barAreaTop = size.height * 0.78f
        val barMaxHeight = size.height * 0.20f
        val count = bars.size
        val slot = size.width / count
        val barWidth = slot * 0.56f

        bars.forEachIndexed { idx, level ->
            val h = (if (spectrum.isActive) level else 0.08f).coerceIn(0.06f, 1f) * barMaxHeight
            val x = idx * slot + (slot - barWidth) / 2f
            val y = barAreaTop + (barMaxHeight - h)
            val ratio = idx.toFloat() / (count - 1).coerceAtLeast(1)
            val barColor = when {
                ratio < 0.33f -> NeonMagenta
                ratio < 0.66f -> NeonPurple
                else -> NeonCyan
            }
            drawRoundRect(
                color = if (spectrum.isActive) barColor else GlassBorder,
                topLeft = Offset(x, y),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(4.dp.toPx()),
            )
        }
    }
}
