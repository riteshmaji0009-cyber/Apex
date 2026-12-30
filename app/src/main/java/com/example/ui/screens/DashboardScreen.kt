package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.LightingEffect
import com.example.domain.model.RgbColor
import com.example.ui.components.CompactConnectionPill
import com.example.ui.components.MultiSegmentNeonStrip
import com.example.ui.components.NeonColorWheel
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonLogoBadge
import com.example.ui.components.NeonSlider
import com.example.ui.components.SectionHeader
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSpecular
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonElectricBlue
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.NeonUiState

private val QUICK_SWATCHES = listOf(
    "Red" to RgbColor.Red,
    "Green" to RgbColor.Green,
    "Blue" to RgbColor.Blue,
    "Cyan" to RgbColor.Cyan,
    "Purple" to RgbColor.Purple,
    "Magenta" to RgbColor.Magenta,
    "Warm" to RgbColor.WarmWhite,
    "White" to RgbColor.White,
)

@Composable
fun DashboardScreen(
    state: NeonUiState,
    onTogglePower: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenEffects: () -> Unit,
    onOpenCustomize: () -> Unit,
    onColorWheelPick: (Float, Int, Boolean) -> Unit,
    onSelectRgb: (RgbColor) -> Unit,
    onApplyHex: (String) -> Boolean,
    onBrightnessChange: (Int, Boolean) -> Unit,
    onSaturationChange: (Int) -> Unit,
    onKelvinChange: (Int) -> Unit,
    onToggleFavoriteColor: (RgbColor) -> Unit,
    onSelectEffect: (LightingEffect) -> Unit,
    onUpdateZone: (Int, Boolean?, RgbColor?, Int?) -> Unit,
    onQuickSavePreset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var hexInput by remember { mutableStateOf(state.selectedColor.toHex()) }
    var hexError by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }

    LaunchedEffect(state.selectedColor) {
        hexInput = state.selectedColor.toHex()
        hexError = false
    }

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_neon_hero_1798619745282)
    } else null

    val isCurrentFav = state.selectedColor.toHex() in state.favoriteColors
    val activeAccent by animateColorAsState(
        targetValue = if (state.isPoweredOn) state.previewColor.toComposeColor() else TextMuted,
        animationSpec = tween(240),
        label = "dashboard_accent",
    )

    val breath = rememberInfiniteTransition(label = "power_breath")
    val haloScale by breath.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(2100, easing = LinearEasing), RepeatMode.Reverse),
        label = "halo_scale",
    )

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Minimal Flagship Top Bar (Brand + Live Compact BLE Status Pill)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NeonLogoBadge()
                CompactConnectionPill(
                    state = state.connectionState,
                    onClick = onOpenDevices,
                )
            }
        }

        // 2. Hero Light Stage Card (Power Orb + Room Atmosphere + Multi-Segment Live Strip)
        item {
            val stageShape = RoundedCornerShape(30.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(stageShape)
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                if (state.isPoweredOn) activeAccent.copy(alpha = 0.6f) else GlassSpecular,
                                GlassSpecular,
                                Color.Transparent,
                            )
                        ),
                        shape = stageShape,
                    )
            ) {
                AsyncImage(
                    model = R.drawable.img_neon_hero_1798619745282,
                    contentDescription = "Neon RGB wall atmosphere",
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
                // Tinted dark frosted overlay reacting subtly to live RGB output
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0xB8060810),
                                    if (state.isPoweredOn) activeAccent.copy(alpha = 0.16f) else Color(0xCC060810),
                                    Color(0xEE060810),
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = if (state.isPoweredOn) "${state.brightness}%" else "OFF",
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                                color = TextPrimary,
                            )
                            Text(
                                text = "${state.activeEffect.displayName} • ${state.selectedColor.toHex()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.isPoweredOn) activeAccent else TextSecondary,
                            )
                        }

                        // Giant Illuminated Tactile Power Orb
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .drawBehind {
                                    if (state.isPoweredOn) {
                                        drawCircle(
                                            brush = Brush.radialGradient(
                                                colors = listOf(
                                                    activeAccent.copy(alpha = 0.58f),
                                                    activeAccent.copy(alpha = 0.14f),
                                                    Color.Transparent,
                                                ),
                                                center = Offset(size.width / 2f, size.height / 2f),
                                                radius = size.maxDimension * 0.78f * haloScale,
                                            ),
                                            radius = size.maxDimension * 0.78f * haloScale,
                                        )
                                    }
                                }
                                .clip(CircleShape)
                                .background(
                                    if (state.isPoweredOn) {
                                        Brush.linearGradient(listOf(activeAccent, NeonElectricBlue))
                                    } else {
                                        Brush.verticalGradient(listOf(Color(0xFF1D2233), Color(0xFF111420)))
                                    }
                                )
                                .border(
                                    width = 2.dp,
                                    color = if (state.isPoweredOn) Color.White.copy(alpha = 0.85f) else GlassSpecular,
                                    shape = CircleShape,
                                )
                                .clickable(onClick = onTogglePower)
                                .testTag("power_toggle_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PowerSettingsNew,
                                contentDescription = if (state.isPoweredOn) "Turn LED strip off" else "Turn LED strip on",
                                tint = if (state.isPoweredOn) Color(0xFF05070E) else TextSecondary,
                                modifier = Modifier.size(36.dp),
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    MultiSegmentNeonStrip(
                        segments = state.previewStripColors,
                        brightnessPercent = state.brightness,
                        isPoweredOn = state.isPoweredOn,
                        headerLabel = "LIVE STRIP OUTPUT",
                        telemetryLabel = state.protocolConfig.protocolType.shortCode,
                    )
                }
            }
        }

        // 3. Fat Liquid-Fill Tactile Sliders (Flagship Smart-Lighting Control Feel)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NeonSlider(
                    label = "Brightness",
                    valueText = "${state.brightness}%",
                    value = state.brightness.toFloat(),
                    valueRange = 0f..100f,
                    accentColor = activeAccent,
                    icon = Icons.Rounded.Brightness6,
                    onValueChange = { onBrightnessChange(it.toInt(), true) },
                    onValueChangeFinished = { onBrightnessChange(state.brightness, false) },
                    testTag = "brightness_slider",
                )
                NeonSlider(
                    label = "Saturation",
                    valueText = "${state.saturation}%",
                    value = state.saturation.toFloat(),
                    valueRange = 0f..100f,
                    accentColor = NeonPurple,
                    icon = Icons.Rounded.ColorLens,
                    onValueChange = { onSaturationChange(it.toInt()) },
                    testTag = "saturation_slider",
                )
                NeonSlider(
                    label = "Color Temp",
                    valueText = "${state.kelvin}K",
                    value = state.kelvin.toFloat(),
                    valueRange = 1800f..10000f,
                    accentColor = RgbColor.fromKelvin(state.kelvin).toComposeColor(),
                    icon = Icons.Rounded.WbSunny,
                    onValueChange = { onKelvinChange(it.toInt()) },
                    testTag = "kelvin_slider",
                )
            }
        }

        // 4. Bento Shortcut Cards (Effects Library | Customize Mode)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NeonGlassCard(
                    glowAccent = NeonCyan,
                    cornerRadius = 24.dp,
                    contentPadding = 16.dp,
                    onClick = onOpenEffects,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(NeonCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Effects",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "12 built-in modes",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }

                NeonGlassCard(
                    glowAccent = NeonMagenta,
                    cornerRadius = 24.dp,
                    contentPadding = 16.dp,
                    onClick = onOpenCustomize,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dashboard_customize_card"),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.linearGradient(listOf(NeonPurple, NeonMagenta))
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = Color(0xFF05070E),
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Customize",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Build DIY effects",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }
        }

        // 5. Precision Color Wheel Studio Card
        item {
            NeonGlassCard(glowAccent = if (state.isPoweredOn) activeAccent else null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "SPECTRUM WHEEL",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${state.selectedColor.toHex()}  •  RGB(${state.selectedColor.r}, ${state.selectedColor.g}, ${state.selectedColor.b})",
                            style = MaterialTheme.typography.labelSmall,
                            color = activeAccent,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onToggleFavoriteColor(state.selectedColor) },
                            modifier = Modifier.testTag("favorite_color_button"),
                        ) {
                            Icon(
                                imageVector = if (isCurrentFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Toggle favorite color",
                                tint = if (isCurrentFav) NeonMagenta else TextSecondary,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(GlassSurface)
                                .border(1.dp, GlassSpecular, CircleShape)
                                .clickable(onClick = onQuickSavePreset)
                                .padding(horizontal = 14.dp)
                                .testTag("quick_save_preset_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+ Save",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    NeonColorWheel(
                        hue = state.hue,
                        saturationPercent = state.saturation,
                        selectedColor = state.selectedColor,
                        onColorPick = { h, s, finished -> onColorWheelPick(h, s, !finished) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    QUICK_SWATCHES.forEach { (label, swatch) ->
                        val selected = state.selectedColor == swatch
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectRgb(swatch) }
                                .padding(horizontal = 3.dp, vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(swatch.toComposeColor())
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                                        shape = CircleShape,
                                    )
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) TextPrimary else TextSecondary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = hexInput,
                        onValueChange = { next ->
                            hexInput = next.take(7)
                            hexError = false
                        },
                        label = { Text("HEX Code") },
                        singleLine = true,
                        isError = hexError,
                        textStyle = MaterialTheme.typography.labelMedium.copy(color = TextPrimary),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { hexError = !onApplyHex(hexInput) }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorder,
                            focusedLabelColor = NeonCyan,
                            unfocusedLabelColor = TextSecondary,
                            errorBorderColor = NeonCoral,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hex_color_input"),
                    )
                    Box(
                        modifier = Modifier
                            .height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.horizontalGradient(listOf(NeonCyan, NeonElectricBlue)))
                            .clickable { hexError = !onApplyHex(hexInput) }
                            .padding(horizontal = 20.dp)
                            .testTag("apply_hex_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "SET",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF05070E),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (hexError) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Enter a valid #RRGGBB hex value (e.g. #1AF2FF)",
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonCoral,
                    )
                }
            }
        }

        // 6. Recently Used Effects Ribbon
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Quick Effects")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    state.recentEffects.forEach { effect ->
                        val active = state.activeEffect == effect && state.isPoweredOn
                        val colors = effect.previewColors.map { it.toComposeColor() }
                        val brush = if (colors.size >= 2) Brush.linearGradient(colors)
                        else Brush.linearGradient(listOf(colors.first(), colors.first()))

                        Row(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(CircleShape)
                                .background(GlassSurface.copy(alpha = 0.85f))
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) NeonCyan else GlassSpecular,
                                    shape = CircleShape,
                                )
                                .clickable { onSelectEffect(effect) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(brush)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = effect.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 7. Expandable Advanced RGB Channels & Multi-Zone Segments
        item {
            NeonGlassCard(onClick = { showAdvanced = !showAdvanced }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = NeonPurple,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Channels & Zones",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                            )
                            Text(
                                text = "Fine-tune R/G/B & segmented LED zones",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                    Icon(
                        imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (showAdvanced) "Collapse" else "Expand",
                        tint = TextSecondary,
                    )
                }

                AnimatedVisibility(visible = showAdvanced) {
                    Column(
                        modifier = Modifier.padding(top = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        NeonSlider(
                            label = "Red Channel",
                            valueText = "${state.selectedColor.r}",
                            value = state.selectedColor.r.toFloat(),
                            valueRange = 0f..255f,
                            accentColor = Color(0xFFFF4060),
                            onValueChange = { onSelectRgb(state.selectedColor.copy(r = it.toInt())) },
                            testTag = "channel_r_slider",
                        )
                        NeonSlider(
                            label = "Green Channel",
                            valueText = "${state.selectedColor.g}",
                            value = state.selectedColor.g.toFloat(),
                            valueRange = 0f..255f,
                            accentColor = NeonGreen,
                            onValueChange = { onSelectRgb(state.selectedColor.copy(g = it.toInt())) },
                            testTag = "channel_g_slider",
                        )
                        NeonSlider(
                            label = "Blue Channel",
                            valueText = "${state.selectedColor.b}",
                            value = state.selectedColor.b.toFloat(),
                            valueRange = 0f..255f,
                            accentColor = NeonElectricBlue,
                            onValueChange = { onSelectRgb(state.selectedColor.copy(b = it.toInt())) },
                            testTag = "channel_b_slider",
                        )

                        Spacer(Modifier.height(4.dp))
                        SectionHeader(
                            title = if (state.protocolConfig.protocolType.supportsZonePayload) {
                                "Zones (${state.protocolConfig.protocolType.shortCode} Active)"
                            } else {
                                "Zones (Requires Multi-Zone Controller)"
                            }
                        )
                        state.zones.forEach { zone ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFF0A0D16))
                                    .border(1.dp, GlassBorder.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(zone.color().toComposeColor())
                                            .clickable {
                                                onUpdateZone(zone.id, null, state.selectedColor, state.brightness)
                                            }
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(zone.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(
                                            text = "Tap dot for ${state.selectedColor.toHex()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted,
                                        )
                                    }
                                }
                                Switch(
                                    checked = zone.enabled,
                                    onCheckedChange = { onUpdateZone(zone.id, it, null, null) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color(0xFF05060C),
                                        checkedTrackColor = NeonCyan,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
