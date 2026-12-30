package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.ble.BleConnectionState
import com.example.domain.model.RgbColor
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSpecular
import com.example.ui.theme.GlassSpecularFade
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonElectricBlue
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Luxury frosted-glass card with top-lit specular border and optional soft ambient glow.
 */
@Composable
fun NeonGlassCard(
    modifier: Modifier = Modifier,
    glowAccent: Color? = null,
    borderColor: Color = GlassSpecular,
    cornerRadius: Dp = 26.dp,
    contentPadding: Dp = 18.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            GlassSurfaceElevated.copy(alpha = 0.72f),
            GlassSurface.copy(alpha = 0.84f),
        )
    )
    val borderBrush = if (glowAccent != null) {
        Brush.verticalGradient(
            colors = listOf(
                glowAccent.copy(alpha = 0.52f),
                GlassSpecular,
                glowAccent.copy(alpha = 0.14f),
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(borderColor, GlassSpecularFade, Color.Transparent)
        )
    }

    val clickableMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (glowAccent != null) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = listOf(glowAccent.copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(size.width * 0.5f, 0f),
                                radius = size.width * 0.8f,
                            ),
                            cornerRadius = CornerRadius(cornerRadius.toPx()),
                        )
                    }
                } else Modifier
            )
            .clip(shape)
            .background(bgBrush, shape)
            .border(1.dp, borderBrush, shape)
            .then(clickableMod)
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun NeonLogoBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Brush.sweepGradient(listOf(NeonCyan, NeonPurple, NeonMagenta, NeonCyan)))
                .padding(2.dp)
                .clip(CircleShape)
                .background(Color(0xFF070910)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                drawArc(
                    brush = Brush.linearGradient(listOf(NeonCyan, NeonMagenta)),
                    startAngle = -55f,
                    sweepAngle = 290f,
                    useCenter = false,
                    style = Stroke(width = 2.6.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
                drawLine(
                    color = TextPrimary,
                    start = Offset(size.width / 2f, size.height * 0.08f),
                    end = Offset(size.width / 2f, size.height * 0.48f),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                text = "NEON RGB",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = com.example.ui.theme.OrbitronFamily),
                color = TextPrimary,
                maxLines = 1,
            )
            Text(
                text = "STUDIO CONTROL",
                style = MaterialTheme.typography.labelSmall,
                color = NeonCyan.copy(alpha = 0.85f),
                maxLines = 1,
            )
        }
    }
}

/**
 * Compact header status pill matching Philips Hue / Nanoleaf luxury hardware chrome.
 */
@Composable
fun CompactConnectionPill(
    state: BleConnectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (label, accent, icon) = when (state) {
        is BleConnectionState.Connected -> Triple("LIVE • ${state.info.rssi}dB", NeonGreen, Icons.Rounded.BluetoothConnected)
        is BleConnectionState.Connecting -> Triple("Pairing…", NeonCyan, Icons.Rounded.BluetoothSearching)
        is BleConnectionState.Reconnecting -> Triple("Retry ${state.attempt}/3", NeonAmber, Icons.Rounded.BluetoothSearching)
        is BleConnectionState.Scanning -> Triple("Scanning", NeonCyan, Icons.Rounded.BluetoothSearching)
        is BleConnectionState.BluetoothDisabled -> Triple("BT Off", NeonAmber, Icons.Rounded.BluetoothDisabled)
        is BleConnectionState.PermissionRequired -> Triple("Allow BT", NeonAmber, Icons.Rounded.Bluetooth)
        is BleConnectionState.BluetoothUnsupported -> Triple("No BLE", NeonCoral, Icons.Rounded.ErrorOutline)
        is BleConnectionState.Error -> Triple("BT Error", NeonCoral, Icons.Rounded.ErrorOutline)
        is BleConnectionState.Disconnected -> Triple("Pair Strip", TextSecondary, Icons.Rounded.Bluetooth)
    }

    val pulse = rememberInfiniteTransition(label = "pill_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pill_dot",
    )

    Row(
        modifier = modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(Color(0xB8111420))
            .border(1.dp, accent.copy(alpha = 0.42f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp)
            .testTag("connection_status_pill"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(
                    if (state is BleConnectionState.Connected || state is BleConnectionState.Scanning) accent.copy(alpha = dotAlpha)
                    else accent
                )
        )
        Spacer(Modifier.width(7.dp))
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun ConnectionStatusBadge(
    state: BleConnectionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (label, detail, accent, icon) = when (state) {
        is BleConnectionState.Connected -> Quad(
            state.info.name,
            "${state.info.rssi} dBm • MTU ${state.info.negotiatedMtu}",
            NeonGreen,
            Icons.Rounded.BluetoothConnected,
        )
        is BleConnectionState.Connecting -> Quad(
            "Connecting…",
            state.deviceName,
            NeonCyan,
            Icons.Rounded.BluetoothSearching,
        )
        is BleConnectionState.Reconnecting -> Quad(
            "Reconnecting (${state.attempt}/3)",
            state.deviceName,
            NeonAmber,
            Icons.Rounded.BluetoothSearching,
        )
        is BleConnectionState.Scanning -> Quad(
            "Scanning BLE…",
            "Searching for compatible controllers",
            NeonCyan,
            Icons.Rounded.BluetoothSearching,
        )
        is BleConnectionState.BluetoothDisabled -> Quad(
            "Bluetooth Off",
            "Tap to enable adapter",
            NeonAmber,
            Icons.Rounded.BluetoothDisabled,
        )
        is BleConnectionState.PermissionRequired -> Quad(
            "Permission Needed",
            "Tap to grant BLE access",
            NeonAmber,
            Icons.Rounded.Bluetooth,
        )
        is BleConnectionState.BluetoothUnsupported -> Quad(
            "BLE Unavailable",
            "Hardware unsupported on device",
            NeonCoral,
            Icons.Rounded.ErrorOutline,
        )
        is BleConnectionState.Error -> Quad(
            "Connection Error",
            state.message,
            NeonCoral,
            Icons.Rounded.ErrorOutline,
        )
        is BleConnectionState.Disconnected -> Quad(
            "No Strip Connected",
            "Tap to scan & pair BLE controller",
            TextSecondary,
            Icons.Rounded.Bluetooth,
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(GlassSurface.copy(alpha = 0.82f))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp)
            .testTag("connection_status_card"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (state is BleConnectionState.Connected) "LINK" else "SCAN",
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            fontWeight = FontWeight.Bold,
        )
    }
}

/**
 * Live illuminated neon LED strip bar reflecting active RGB output.
 */
@Composable
fun NeonStripPreview(
    color: RgbColor,
    brightnessPercent: Int,
    isPoweredOn: Boolean,
    effectLabel: String,
    modifier: Modifier = Modifier,
) {
    val activeColor by animateColorAsState(
        targetValue = if (isPoweredOn) color.toComposeColor() else Color(0xFF1A1D2B),
        animationSpec = tween(180),
        label = "strip_color",
    )
    val glowStrength = if (isPoweredOn) (brightnessPercent / 100f).coerceIn(0.1f, 1f) else 0f

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isPoweredOn) "LIVE LED OUTPUT" else "OUTPUT STANDBY",
                style = MaterialTheme.typography.labelSmall,
                color = if (isPoweredOn) activeColor else TextMuted,
            )
            Text(
                text = "$effectLabel • ${color.toHex()} • $brightnessPercent%",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .drawBehind {
                    if (glowStrength > 0f) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    activeColor.copy(alpha = 0.45f * glowStrength),
                                    activeColor.copy(alpha = 0.45f * glowStrength),
                                    Color.Transparent,
                                )
                            ),
                            cornerRadius = CornerRadius(24.dp.toPx()),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isPoweredOn) {
                            Brush.horizontalGradient(
                                listOf(
                                    activeColor.copy(alpha = 0.85f * glowStrength + 0.15f),
                                    Color.White.copy(alpha = 0.78f * glowStrength),
                                    activeColor.copy(alpha = 0.85f * glowStrength + 0.15f),
                                )
                            )
                        } else {
                            Brush.horizontalGradient(listOf(Color(0xFF1A1E2E), Color(0xFF23283D), Color(0xFF1A1E2E)))
                        }
                    )
                    .border(
                        width = 1.dp,
                        color = if (isPoweredOn) activeColor.copy(alpha = 0.9f) else GlassBorder,
                        shape = RoundedCornerShape(50),
                    )
            )
        }
    }
}

/**
 * Addressable multi-segment neon LED strip preview displaying each discrete bead color in real time.
 */
@Composable
fun MultiSegmentNeonStrip(
    segments: List<RgbColor>,
    brightnessPercent: Int,
    isPoweredOn: Boolean,
    headerLabel: String,
    telemetryLabel: String,
    modifier: Modifier = Modifier,
) {
    val beadColors = if (segments.isNotEmpty()) segments else List(16) { RgbColor.Cyan }
    val glowStrength = if (isPoweredOn) (brightnessPercent / 100f).coerceIn(0.12f, 1f) else 0f

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isPoweredOn) headerLabel.uppercase() else "OUTPUT STANDBY",
                style = MaterialTheme.typography.labelSmall,
                color = if (isPoweredOn) NeonCyan else TextMuted,
            )
            Text(
                text = telemetryLabel,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
        }
        Spacer(Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xCC060810))
                .border(1.dp, GlassSpecular, RoundedCornerShape(18.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                val count = beadColors.size
                val gap = 4.5.dp.toPx()
                val beadW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
                val beadH = size.height * 0.6f
                val topY = (size.height - beadH) / 2f

                beadColors.forEachIndexed { i, rgb ->
                    val x = i * (beadW + gap)
                    val col = if (isPoweredOn) rgb.toComposeColor() else Color(0xFF1A1E2E)
                    if (isPoweredOn && (rgb.r + rgb.g + rgb.b) > 20) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(col.copy(alpha = 0.62f * glowStrength), Color.Transparent),
                                center = Offset(x + beadW / 2f, size.height / 2f),
                                radius = beadW * 1.55f,
                            ),
                            radius = beadW * 1.55f,
                            center = Offset(x + beadW / 2f, size.height / 2f),
                        )
                    }
                    drawRoundRect(
                        color = if (isPoweredOn) col.copy(alpha = 0.28f + 0.72f * glowStrength) else col,
                        topLeft = Offset(x, topY),
                        size = Size(beadW, beadH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    )
                    if (isPoweredOn && (rgb.r + rgb.g + rgb.b) > 40) {
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.44f * glowStrength),
                            topLeft = Offset(x + beadW * 0.2f, topY + beadH * 0.16f),
                            size = Size(beadW * 0.6f, beadH * 0.24f),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Premium Govee/Hue-inspired thick tactile pill slider with glowing fill,
 * integrated label, optional leading icon, and live monospace readout.
 */
@Composable
fun NeonSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color = NeonCyan,
    icon: ImageVector? = null,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    testTag: String = "",
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableIntStateOf(1) }
    val fraction = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f))
        .coerceIn(0f, 1f)

    fun mapOffsetToValue(x: Float): Float {
        val t = (x / widthPx.coerceAtLeast(1)).coerceIn(0f, 1f)
        return valueRange.start + t * (valueRange.endInclusive - valueRange.start)
    }

    val isBrightFill = (accentColor.red * 0.299f + accentColor.green * 0.587f + accentColor.blue * 0.114f) > 0.6f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xD80A0D16))
            .border(1.dp, GlassSpecular, RoundedCornerShape(18.dp))
            .onSizeChanged { widthPx = it.width }
            .pointerInput(valueRange) {
                detectTapGestures { offset ->
                    onValueChange(mapOffsetToValue(offset.x))
                    onValueChangeFinished?.invoke()
                }
            }
            .pointerInput(valueRange) {
                detectHorizontalDragGestures(
                    onDragStart = { offset -> onValueChange(mapOffsetToValue(offset.x)) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onValueChange(mapOffsetToValue(change.position.x))
                    },
                    onDragEnd = { onValueChangeFinished?.invoke() },
                    onDragCancel = { onValueChangeFinished?.invoke() },
                )
            }
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Active illuminated liquid fill
        Canvas(modifier = Modifier.fillMaxSize()) {
            val fillW = (size.width * fraction).coerceIn(0f, size.width)
            if (fillW > 2f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            accentColor.copy(alpha = 0.38f),
                            accentColor.copy(alpha = 0.85f),
                        )
                    ),
                    size = Size(fillW, size.height),
                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                )
                // Glossy leading thumb edge
                val edgeX = (fillW - 5.dp.toPx()).coerceAtLeast(3.dp.toPx())
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.82f),
                    topLeft = Offset(edgeX, size.height * 0.24f),
                    size = Size(3.5.dp.toPx(), size.height * 0.52f),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }
        }

        // Integrated label & readout
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (fraction > 0.25f && isBrightFill) Color(0xFF06070C) else TextPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (fraction > 0.35f && isBrightFill) Color(0xFF06070C) else TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = if (fraction > 0.82f && isBrightFill) Color(0xFF06070C) else TextPrimary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
fun NeonGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: List<Color> = listOf(NeonCyan, NeonElectricBlue, NeonPurple),
    enabled: Boolean = true,
    testTag: String = "",
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (enabled) Brush.horizontalGradient(colors)
                else Brush.horizontalGradient(listOf(GlassBorder, GlassBorder))
            )
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.28f) else Color.Transparent,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) Color(0xFF05070E) else TextMuted,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            fontWeight = FontWeight.Bold,
        )
        trailing?.invoke()
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
