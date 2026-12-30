package com.example.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.ui.components.MultiSegmentNeonStrip
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonSlider
import com.example.ui.components.SectionHeader
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.NeonUiState

@Composable
fun EffectsScreen(
    state: NeonUiState,
    showCustomizeMode: Boolean,
    onToggleCustomizeMode: (Boolean) -> Unit,
    onSelectEffect: (LightingEffect, String?) -> Unit,
    onSpeedChange: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onSaveDiyEffect: (String?, String, List<DiyStep>, DiyTransitionMode, DiyDirection, Boolean, Int, Int, Boolean) -> CustomDiyEffect,
    onDeleteDiyEffect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingEditEffect by remember { mutableStateOf<CustomDiyEffect?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        // Shared Header & Mode Switch (Library | Customize Studio)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (showCustomizeMode) "CUSTOMIZE STUDIO" else "LIGHTING EFFECTS",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = if (showCustomizeMode) {
                            "Build multi-step custom effects & patterns"
                        } else {
                            "12 modes • hardware & app-side engines"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
            }

            // Neon Segmented Mode Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0A0D18))
                    .border(1.dp, GlassBorder.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ModeSegmentTab(
                    label = "Library (12)",
                    icon = Icons.Rounded.AutoAwesome,
                    selected = !showCustomizeMode,
                    onClick = { onToggleCustomizeMode(false) },
                    testTag = "effects_tab_library",
                    modifier = Modifier.weight(1f),
                )
                ModeSegmentTab(
                    label = "Customize",
                    icon = Icons.Rounded.Tune,
                    selected = showCustomizeMode,
                    onClick = { onToggleCustomizeMode(true) },
                    testTag = "effects_tab_customize",
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Crossfade(
            targetState = showCustomizeMode,
            animationSpec = tween(220),
            label = "effects_mode_crossfade",
            modifier = Modifier.weight(1f),
        ) { isCustomize ->
            if (isCustomize) {
                CustomizeStudioContent(
                    state = state,
                    initialEditEffect = pendingEditEffect,
                    onSaveEffect = onSaveDiyEffect,
                    onPlayCustomEffect = { diy -> onSelectEffect(LightingEffect.CUSTOM_DIY, diy.id) },
                    onDeleteCustomEffect = onDeleteDiyEffect,
                )
            } else {
                EffectsLibraryContent(
                    state = state,
                    onSelectEffect = onSelectEffect,
                    onSpeedChange = onSpeedChange,
                    onBrightnessChange = onBrightnessChange,
                    onOpenCustomize = { diy ->
                        pendingEditEffect = diy
                        onToggleCustomizeMode(true)
                    },
                    onDeleteDiyEffect = onDeleteDiyEffect,
                )
            }
        }
    }
}

@Composable
private fun ModeSegmentTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.28f), NeonPurple.copy(alpha = 0.34f)))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) NeonCyan.copy(alpha = 0.65f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) NeonCyan else TextMuted,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) TextPrimary else TextSecondary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun EffectsLibraryContent(
    state: NeonUiState,
    onSelectEffect: (LightingEffect, String?) -> Unit,
    onSpeedChange: (Int) -> Unit,
    onBrightnessChange: (Int) -> Unit,
    onOpenCustomize: (CustomDiyEffect?) -> Unit,
    onDeleteDiyEffect: (String) -> Unit,
) {
    val effectPairs = remember { LightingEffect.entries.chunked(2) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Live Multi-Segment Strip & Tuning Card
        item {
            NeonGlassCard(glowAccent = state.previewColor.toComposeColor()) {
                MultiSegmentNeonStrip(
                    segments = state.previewStripColors,
                    brightnessPercent = state.brightness,
                    isPoweredOn = state.isPoweredOn,
                    headerLabel = "LIVE LED OUTPUT",
                    telemetryLabel = "${state.activeEffect.displayName} • ${state.brightness}%",
                )
                Spacer(Modifier.height(12.dp))
                NeonSlider(
                    label = "Brightness",
                    valueText = "${state.brightness}%",
                    value = state.brightness.toFloat(),
                    valueRange = 0f..100f,
                    accentColor = state.previewColor.toComposeColor(),
                    onValueChange = { onBrightnessChange(it.toInt()) },
                    testTag = "effects_brightness_slider",
                )
                if (state.activeEffect.supportsSpeed) {
                    NeonSlider(
                        label = "Animation Speed",
                        valueText = "${state.effectSpeed}%",
                        value = state.effectSpeed.toFloat(),
                        valueRange = 5f..100f,
                        accentColor = NeonCyan,
                        onValueChange = { onSpeedChange(it.toInt()) },
                        testTag = "effects_speed_slider",
                    )
                }
            }
        }

        // 2-Column Effect Grid
        items(effectPairs) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                pair.forEach { effect ->
                    val isSelected = state.activeEffect == effect && state.isPoweredOn
                    EffectCard(
                        effect = effect,
                        isSelected = isSelected,
                        onClick = {
                            if (effect == LightingEffect.CUSTOM_DIY) {
                                onSelectEffect(effect, state.activeDiyEffectId)
                            } else {
                                onSelectEffect(effect, null)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // Saved Custom DIY Effects
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(
                title = "Your Custom Effects (${state.diyEffects.size})",
                trailing = {
                    Text(
                        text = "+ Build New",
                        style = MaterialTheme.typography.labelLarge,
                        color = NeonCyan,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenCustomize(null) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            )
        }
        items(state.diyEffects, key = { it.id }) { diy ->
            val active = state.activeEffect == LightingEffect.CUSTOM_DIY && state.activeDiyEffectId == diy.id
            val previewColors = diy.colors().map { it.toComposeColor() }
            val gradient = if (previewColors.size >= 2) Brush.horizontalGradient(previewColors)
            else Brush.horizontalGradient(listOf(previewColors.first(), previewColors.first()))

            NeonGlassCard(
                glowAccent = if (active) NeonMagenta else null,
                onClick = { onSelectEffect(LightingEffect.CUSTOM_DIY, diy.id) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = diy.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${diy.transitionMode.displayName} • ${diy.direction.displayName} • ${diy.resolvedSteps().size} steps",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onOpenCustomize(diy) }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Customize ${diy.name}",
                                tint = NeonCyan,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        IconButton(onClick = { onDeleteDiyEffect(diy.id) }) {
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

@Composable
private fun EffectCard(
    effect: LightingEffect,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = effect.previewColors.map { it.toComposeColor() }
    val brush = if (colors.size >= 2) Brush.horizontalGradient(colors)
    else Brush.horizontalGradient(listOf(colors.first(), colors.first()))

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(GlassSurface.copy(alpha = 0.9f))
            .border(
                width = if (isSelected) 1.6.dp else 1.dp,
                color = if (isSelected) NeonCyan else GlassBorder.copy(alpha = 0.7f),
                shape = RoundedCornerShape(20.dp),
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("effect_card_${effect.name.lowercase()}"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50))
                .background(brush)
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isSelected) Icons.Rounded.PlayArrow else Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = if (isSelected) NeonCyan else TextSecondary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (effect.hardwareDrivenWhenAvailable) "HW" else "APP",
                style = MaterialTheme.typography.labelSmall,
                color = if (effect.hardwareDrivenWhenAvailable) NeonCyan else NeonPurple,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = effect.displayName,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = effect.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
