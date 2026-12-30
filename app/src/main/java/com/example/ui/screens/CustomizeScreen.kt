package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.CustomDiyEffect
import com.example.domain.model.DiyDirection
import com.example.domain.model.DiyStep
import com.example.domain.model.DiyTransitionMode
import com.example.domain.model.LightingEffect
import com.example.domain.model.RgbColor
import com.example.ui.components.MultiSegmentNeonStrip
import com.example.ui.components.NeonColorWheel
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.NeonSlider
import com.example.ui.components.SectionHeader
import com.example.ui.theme.GlassBorder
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
import kotlinx.coroutines.delay

private data class StarterTemplate(
    val name: String,
    val mode: DiyTransitionMode,
    val direction: DiyDirection,
    val speed: Int,
    val steps: List<DiyStep>,
)

private val CUSTOMIZE_TEMPLATES = listOf(
    StarterTemplate(
        name = "Cyberpunk Chase",
        mode = DiyTransitionMode.WAVE,
        direction = DiyDirection.FORWARD,
        speed = 68,
        steps = listOf(
            DiyStep("#00F0FF", 500, 100),
            DiyStep("#2979FF", 500, 85),
            DiyStep("#FF1F8E", 500, 100),
            DiyStep("#9B51FF", 500, 90),
        ),
    ),
    StarterTemplate(
        name = "Police Pulse",
        mode = DiyTransitionMode.STROBE,
        direction = DiyDirection.MIRROR,
        speed = 82,
        steps = listOf(
            DiyStep("#FF1844", 350, 100),
            DiyStep("#000000", 200, 10),
            DiyStep("#2979FF", 350, 100),
            DiyStep("#000000", 200, 10),
        ),
    ),
    StarterTemplate(
        name = "Fire Ember",
        mode = DiyTransitionMode.BREATHE,
        direction = DiyDirection.PING_PONG,
        speed = 46,
        steps = listOf(
            DiyStep("#FF1844", 800, 100),
            DiyStep("#FF6A00", 700, 95),
            DiyStep("#FFAB00", 600, 85),
            DiyStep("#5C0A0A", 750, 50),
        ),
    ),
    StarterTemplate(
        name = "Matrix Neon",
        mode = DiyTransitionMode.WAVE,
        direction = DiyDirection.REVERSE,
        speed = 62,
        steps = listOf(
            DiyStep("#00FF88", 550, 100),
            DiyStep("#007A43", 500, 65),
            DiyStep("#00F0FF", 500, 85),
            DiyStep("#021F12", 450, 25),
        ),
    ),
)

private val QUICK_STEP_COLORS = listOf(
    "#00F0FF", "#2979FF", "#9B51FF", "#FF1F8E", "#FF1844", "#FF6A00", "#FFAB00", "#00FF88", "#FFFFFF", "#000000",
)

/**
 * Full-screen studio-grade Customize Mode matching the obsidian glass & neon UI system.
 * Lets users design multi-step LED sequences with per-step color wheel, HEX, duration,
 * brightness, reorder/duplicate, motion direction, transition curve, live 16-bead strip
 * preview, and instant save/apply to connected BLE strips.
 */
@Composable
fun CustomizeStudioContent(
    state: NeonUiState,
    initialEditEffect: CustomDiyEffect? = null,
    onSaveEffect: (String?, String, List<DiyStep>, DiyTransitionMode, DiyDirection, Boolean, Int, Int, Boolean) -> CustomDiyEffect,
    onPlayCustomEffect: (CustomDiyEffect) -> Unit,
    onDeleteCustomEffect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var effectName by remember { mutableStateOf("My Neon Flow") }
    var transitionMode by remember { mutableStateOf(DiyTransitionMode.WAVE) }
    var direction by remember { mutableStateOf(DiyDirection.FORWARD) }
    var loopEnabled by remember { mutableStateOf(true) }
    var speed by remember { mutableIntStateOf(60) }
    var masterBrightness by remember { mutableIntStateOf(92) }
    val steps = remember {
        mutableStateListOf(
            DiyStep("#00F0FF", 700, 100),
            DiyStep("#9B51FF", 700, 95),
            DiyStep("#FF1F8E", 700, 100),
        )
    }
    var selectedStepIndex by remember { mutableIntStateOf(0) }
    var stepHexInput by remember { mutableStateOf(steps[0].colorHex) }
    var localPhase by remember { mutableStateOf(0f) }

    LaunchedEffect(initialEditEffect?.id) {
        if (initialEditEffect != null) {
            editingId = initialEditEffect.id
            effectName = initialEditEffect.name
            transitionMode = initialEditEffect.transitionMode
            direction = initialEditEffect.direction
            loopEnabled = initialEditEffect.loop
            speed = initialEditEffect.speed
            masterBrightness = initialEditEffect.brightness
            steps.clear()
            steps.addAll(initialEditEffect.resolvedSteps())
            selectedStepIndex = 0
        }
    }

    // Keep live preview animating directly from the user's unsaved draft!
    val draft = remember(editingId, effectName, transitionMode, direction, loopEnabled, speed, masterBrightness, steps.toList()) {
        CustomDiyEffect(
            id = editingId ?: "draft_preview",
            name = effectName,
            colorsHex = steps.map { it.colorHex },
            transitionMode = transitionMode,
            speed = speed,
            brightness = masterBrightness,
            direction = direction,
            loop = loopEnabled,
            steps = steps.toList(),
        )
    }

    LaunchedEffect(speed, transitionMode, direction, loopEnabled, steps.size) {
        while (true) {
            val stepFactor = 0.25f + (speed / 100f) * 1.9f
            localPhase += 0.03f * stepFactor
            delay(50L)
        }
    }

    val safeSelectedIdx = selectedStepIndex.coerceIn(0, steps.lastIndex.coerceAtLeast(0))
    val activeStep = steps.getOrNull(safeSelectedIdx) ?: DiyStep("#00F0FF", 700, 100)
    val activeStepRgb = activeStep.color()
    val activeStepHsv = activeStepRgb.toHsv()
    val liveSegments = remember(draft, localPhase) { draft.sampleStripSegments(localPhase, 16) }
    val playingStepIdx = remember(draft, localPhase) { draft.activeStepIndexAt(localPhase) }

    LaunchedEffect(safeSelectedIdx, activeStep.colorHex) {
        stepHexInput = activeStep.colorHex
    }

    fun loadEffectIntoEditor(effect: CustomDiyEffect, keepId: Boolean) {
        editingId = if (keepId) effect.id else null
        effectName = effect.name
        transitionMode = effect.transitionMode
        direction = effect.direction
        loopEnabled = effect.loop
        speed = effect.speed
        masterBrightness = effect.brightness
        steps.clear()
        steps.addAll(effect.resolvedSteps())
        selectedStepIndex = 0
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. Live Multi-Segment Preview Card
        item {
            val accent by animateColorAsState(
                targetValue = liveSegments[liveSegments.size / 2].toComposeColor(),
                animationSpec = tween(140),
                label = "studio_glow",
            )
            NeonGlassCard(glowAccent = accent) {
                MultiSegmentNeonStrip(
                    segments = liveSegments,
                    brightnessPercent = masterBrightness,
                    isPoweredOn = true,
                    headerLabel = "LIVE CUSTOM PREVIEW",
                    telemetryLabel = "${transitionMode.displayName} • ${steps.size} Steps • $speed%",
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NeonGradientButton(
                        text = if (editingId == null) "Save & Run Live" else "Update & Run",
                        colors = listOf(NeonCyan, NeonElectricBlue, NeonPurple),
                        onClick = {
                            val saved = onSaveEffect(
                                editingId,
                                effectName,
                                steps.toList(),
                                transitionMode,
                                direction,
                                loopEnabled,
                                speed,
                                masterBrightness,
                                true,
                            )
                            editingId = saved.id
                        },
                        testTag = "customize_save_run_button",
                        modifier = Modifier.weight(1f),
                    )
                    if (editingId != null) {
                        Box(
                            modifier = Modifier
                                .height(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(NeonPurple.copy(alpha = 0.2f))
                                .border(1.dp, NeonPurple.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                .clickable {
                                    val copy = onSaveEffect(
                                        null,
                                        "$effectName Copy",
                                        steps.toList(),
                                        transitionMode,
                                        direction,
                                        loopEnabled,
                                        speed,
                                        masterBrightness,
                                        true,
                                    )
                                    editingId = copy.id
                                    effectName = copy.name
                                }
                                .padding(horizontal = 14.dp)
                                .testTag("customize_save_copy_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Save as copy",
                                tint = NeonCyan,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // 2. Effect Name & Starter Templates
        item {
            NeonGlassCard {
                OutlinedTextField(
                    value = effectName,
                    onValueChange = { effectName = it.take(32) },
                    label = { Text("Custom Effect Name") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(color = TextPrimary),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedLabelColor = NeonCyan,
                        unfocusedLabelColor = TextSecondary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customize_name_input"),
                )
                Spacer(Modifier.height(12.dp))
                SectionHeader(title = "Starter Templates (Tap to Remix)")
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CUSTOMIZE_TEMPLATES.forEach { tpl ->
                        val brush = Brush.horizontalGradient(tpl.steps.map { it.color().toComposeColor() })
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(GlassSurface)
                                .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    editingId = null
                                    effectName = tpl.name
                                    transitionMode = tpl.mode
                                    direction = tpl.direction
                                    speed = tpl.speed
                                    steps.clear()
                                    steps.addAll(tpl.steps)
                                    selectedStepIndex = 0
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(brush)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = tpl.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        // 3. Keyframe Timeline Card
        item {
            NeonGlassCard {
                SectionHeader(
                    title = "Keyframe Timeline (${steps.size}/10)",
                    trailing = {
                        Text(
                            text = "${steps.sumOf { it.durationMs }} ms loop",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                        )
                    }
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    steps.forEachIndexed { idx, step ->
                        val isSelected = idx == safeSelectedIdx
                        val isPlayingHere = idx == playingStepIdx
                        val stepColor = step.color().toComposeColor()

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) GlassSurface.copy(alpha = 0.98f) else Color(0xFF0A0D18))
                                .border(
                                    width = if (isSelected) 2.dp else if (isPlayingHere) 1.5.dp else 1.dp,
                                    color = if (isSelected) NeonCyan else if (isPlayingHere) NeonMagenta else GlassBorder,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { selectedStepIndex = idx }
                                .padding(vertical = 10.dp, horizontal = 6.dp)
                                .testTag("customize_step_$idx"),
                        ) {
                            Text(
                                text = "S${idx + 1}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) NeonCyan else TextMuted,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(stepColor)
                                    .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${step.durationMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                            Text(
                                text = "${step.brightnessPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                            )
                        }
                    }

                    // Add Step Button
                    if (steps.size < 10) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .width(64.dp)
                                .height(104.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(NeonCyan.copy(alpha = 0.1f))
                                .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                                .clickable {
                                    val nextColor = QUICK_STEP_COLORS[steps.size % QUICK_STEP_COLORS.size]
                                    steps.add(DiyStep(nextColor, 700, 100))
                                    selectedStepIndex = steps.lastIndex
                                }
                                .testTag("customize_add_step_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add timeline step",
                                tint = NeonCyan,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Add",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                            )
                        }
                    }
                }
            }
        }

        // 4. Selected Step Editor (Color Wheel + Duration + Brightness + Actions)
        item {
            NeonGlassCard(glowAccent = activeStepRgb.toComposeColor()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "EDIT STEP ${safeSelectedIdx + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "${activeStep.colorHex} • ${activeStep.durationMs}ms • ${activeStep.brightnessPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = activeStepRgb.toComposeColor(),
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            enabled = safeSelectedIdx > 0,
                            onClick = {
                                val moved = steps.removeAt(safeSelectedIdx)
                                steps.add(safeSelectedIdx - 1, moved)
                                selectedStepIndex = safeSelectedIdx - 1
                            },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Move step left",
                                tint = if (safeSelectedIdx > 0) TextPrimary else TextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            enabled = safeSelectedIdx < steps.lastIndex,
                            onClick = {
                                val moved = steps.removeAt(safeSelectedIdx)
                                steps.add(safeSelectedIdx + 1, moved)
                                selectedStepIndex = safeSelectedIdx + 1
                            },
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "Move step right",
                                tint = if (safeSelectedIdx < steps.lastIndex) TextPrimary else TextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            enabled = steps.size < 10,
                            onClick = {
                                steps.add(safeSelectedIdx + 1, activeStep.copy())
                                selectedStepIndex = safeSelectedIdx + 1
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Duplicate step",
                                tint = if (steps.size < 10) NeonCyan else TextMuted,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(
                            enabled = steps.size > 2,
                            onClick = {
                                steps.removeAt(safeSelectedIdx)
                                selectedStepIndex = (safeSelectedIdx - 1).coerceAtLeast(0)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete step",
                                tint = if (steps.size > 2) NeonCoral else TextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    NeonColorWheel(
                        hue = activeStepHsv.hue,
                        saturationPercent = (activeStepHsv.saturation * 100f).toInt(),
                        selectedColor = activeStepRgb,
                        onColorPick = { h, s, _ ->
                            val picked = RgbColor.fromHsv(h, s / 100f, 1f)
                            steps[safeSelectedIdx] = activeStep.copy(colorHex = picked.toHex())
                        },
                        modifier = Modifier.size(210.dp),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    QUICK_STEP_COLORS.forEach { hex ->
                        val c = RgbColor.fromHex(hex) ?: RgbColor.Cyan
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(c.toComposeColor())
                                .border(
                                    width = if (activeStep.colorHex.equals(hex, ignoreCase = true)) 2.5.dp else 1.dp,
                                    color = if (activeStep.colorHex.equals(hex, ignoreCase = true)) Color.White else GlassBorder,
                                    shape = CircleShape,
                                )
                                .clickable { steps[safeSelectedIdx] = activeStep.copy(colorHex = hex) }
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = stepHexInput,
                        onValueChange = { raw ->
                            stepHexInput = raw.take(7)
                            RgbColor.fromHex(stepHexInput)?.let { parsed ->
                                steps[safeSelectedIdx] = activeStep.copy(colorHex = parsed.toHex())
                            }
                        },
                        label = { Text("Step HEX") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelMedium.copy(color = TextPrimary),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = GlassBorder,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(10.dp))
                NeonSlider(
                    label = "Step Duration",
                    valueText = "${activeStep.durationMs} ms",
                    value = activeStep.durationMs.toFloat(),
                    valueRange = 200f..3000f,
                    accentColor = NeonCyan,
                    onValueChange = { ms ->
                        val rounded = ((ms / 50f).toInt() * 50).coerceIn(200, 3000)
                        steps[safeSelectedIdx] = activeStep.copy(durationMs = rounded)
                    },
                )
                NeonSlider(
                    label = "Step Brightness",
                    valueText = "${activeStep.brightnessPercent}%",
                    value = activeStep.brightnessPercent.toFloat(),
                    valueRange = 0f..100f,
                    accentColor = NeonMagenta,
                    onValueChange = { br ->
                        steps[safeSelectedIdx] = activeStep.copy(brightnessPercent = br.toInt())
                    },
                )
            }
        }

        // 5. Motion & Transition Engine Card
        item {
            NeonGlassCard {
                SectionHeader(title = "Transition Style")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DiyTransitionMode.entries.forEach { mode ->
                        FilterChip(
                            selected = transitionMode == mode,
                            onClick = { transitionMode = mode },
                            label = { Text(mode.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                selectedLabelColor = NeonCyan,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                SectionHeader(title = "Flow Direction")
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DiyDirection.entries.forEach { dir ->
                        FilterChip(
                            selected = direction == dir,
                            onClick = { direction = dir },
                            label = { Text(dir.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonPurple.copy(alpha = 0.24f),
                                selectedLabelColor = NeonCyan,
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                NeonSlider(
                    label = "Master Speed",
                    valueText = "$speed%",
                    value = speed.toFloat(),
                    valueRange = 5f..100f,
                    accentColor = NeonCyan,
                    onValueChange = { speed = it.toInt() },
                )
                NeonSlider(
                    label = "Master Brightness",
                    valueText = "$masterBrightness%",
                    value = masterBrightness.toFloat(),
                    valueRange = 10f..100f,
                    accentColor = NeonPurple,
                    onValueChange = { masterBrightness = it.toInt() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Loop Continuously", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("Repeat sequence seamlessly", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Switch(
                        checked = loopEnabled,
                        onCheckedChange = { loopEnabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color(0xFF05060C),
                            checkedTrackColor = NeonCyan,
                        ),
                    )
                }
            }
        }

        // 6. Saved Custom Effects Library
        item {
            SectionHeader(title = "Saved Custom Effects (${state.diyEffects.size})")
        }
        items(state.diyEffects, key = { it.id }) { diy ->
            val isActive = state.activeEffect == LightingEffect.CUSTOM_DIY && state.activeDiyEffectId == diy.id
            val previewColors = diy.colors().map { it.toComposeColor() }
            val gradient = if (previewColors.size >= 2) Brush.horizontalGradient(previewColors)
            else Brush.horizontalGradient(listOf(previewColors.first(), previewColors.first()))

            NeonGlassCard(
                glowAccent = if (isActive) NeonMagenta else null,
                onClick = { onPlayCustomEffect(diy) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isActive) Icons.Rounded.PlayArrow else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = if (isActive) NeonCyan else NeonPurple,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = diy.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = "${diy.transitionMode.displayName} • ${diy.direction.displayName} • ${diy.resolvedSteps().size} steps",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Row {
                        IconButton(onClick = { loadEffectIntoEditor(diy, keepId = true) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit ${diy.name}",
                                tint = NeonCyan,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(onClick = {
                            if (editingId == diy.id) editingId = null
                            onDeleteCustomEffect(diy.id)
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${diy.name}",
                                tint = NeonCoral,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(gradient)
                )
            }
        }
    }
}
