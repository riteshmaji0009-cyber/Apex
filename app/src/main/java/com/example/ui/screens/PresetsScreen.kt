package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.LightingEffect
import com.example.domain.model.LightingPreset
import com.example.domain.model.RgbColor
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.NeonSlider
import com.example.ui.components.SectionHeader
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.NeonUiState

@Composable
fun PresetsScreen(
    state: NeonUiState,
    onApplyPreset: (LightingPreset) -> Unit,
    onSavePreset: (String?, String, String, Int, Int, LightingEffect, Int) -> Unit,
    onTogglePresetFavorite: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onSelectFavoriteColor: (RgbColor) -> Unit,
    onToggleFavoriteColor: (RgbColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    var editingPreset by remember { mutableStateOf<LightingPreset?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var favoritesOnly by remember { mutableStateOf(false) }

    val displayedPresets = remember(state.presets, favoritesOnly) {
        if (favoritesOnly) state.presets.filter { it.isFavorite } else state.presets
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "PRESETS & PROFILES",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Saved locally on this device • instant recall",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(NeonCyan.copy(alpha = 0.16f))
                        .border(1.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .clickable {
                            editingPreset = null
                            showEditor = true
                        }
                        .padding(horizontal = 14.dp)
                        .testTag("add_preset_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New preset",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "New",
                            style = MaterialTheme.typography.labelLarge,
                            color = NeonCyan,
                        )
                    }
                }
            }
        }

        // Favorite Colors Strip
        item {
            NeonGlassCard {
                SectionHeader(title = "Favorite Colors")
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    state.favoriteColors.forEach { hex ->
                        val color = RgbColor.fromHex(hex) ?: RgbColor.Cyan
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectFavoriteColor(color) }
                                .padding(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(color.toComposeColor())
                                    .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = hex,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                        }
                    }
                    // Save current color button
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onToggleFavoriteColor(state.selectedColor) }
                            .padding(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(NeonPurple.copy(alpha = 0.18f))
                                .border(1.dp, NeonPurple.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Save current color as favorite",
                                tint = NeonPurple,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Add",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonPurple,
                        )
                    }
                }
            }
        }

        // Filter Chips
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !favoritesOnly,
                    onClick = { favoritesOnly = false },
                    label = { Text("All (${state.presets.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                        selectedLabelColor = NeonCyan,
                    ),
                )
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { favoritesOnly = true },
                    label = { Text("Favorites (${state.presets.count { it.isFavorite }})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonMagenta.copy(alpha = 0.2f),
                        selectedLabelColor = NeonMagenta,
                    ),
                )
            }
        }

        if (displayedPresets.isEmpty()) {
            item {
                NeonGlassCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(40.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (favoritesOnly) "No favorite presets yet" else "No presets saved yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap New to capture your current RGB setup and effect profile.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                }
            }
        } else {
            items(displayedPresets, key = { it.id }) { preset ->
                val color = preset.color()
                NeonGlassCard(
                    glowAccent = color.toComposeColor(),
                    onClick = { onApplyPreset(preset) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(color.toComposeColor())
                                .border(1.5.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Apply ${preset.name}",
                                tint = if (color.r + color.g + color.b > 420) Color.Black else Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${preset.effect.displayName} • ${preset.colorHex} • ${preset.brightness}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row {
                            IconButton(onClick = { onTogglePresetFavorite(preset.id) }) {
                                Icon(
                                    imageVector = if (preset.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Favorite ${preset.name}",
                                    tint = if (preset.isFavorite) NeonMagenta else TextSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(onClick = {
                                editingPreset = preset
                                showEditor = true
                            }) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit ${preset.name}",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                            IconButton(onClick = { onDeletePreset(preset.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete ${preset.name}",
                                    tint = NeonCoral,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        PresetEditorDialog(
            initial = editingPreset,
            defaultColor = state.selectedColor.toHex(),
            defaultBrightness = state.brightness,
            defaultSaturation = state.saturation,
            defaultEffect = state.activeEffect,
            defaultSpeed = state.effectSpeed,
            onDismiss = { showEditor = false },
            onSave = { name, hex, bright, sat, effect, speed ->
                onSavePreset(editingPreset?.id, name, hex, bright, sat, effect, speed)
                showEditor = false
            },
        )
    }
}

@Composable
private fun PresetEditorDialog(
    initial: LightingPreset?,
    defaultColor: String,
    defaultBrightness: Int,
    defaultSaturation: Int,
    defaultEffect: LightingEffect,
    defaultSpeed: Int,
    onDismiss: () -> Unit,
    onSave: (String, String, Int, Int, LightingEffect, Int) -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name ?: "Gaming Setup") }
    var hex by remember { mutableStateOf(initial?.colorHex ?: defaultColor) }
    var brightness by remember { mutableStateOf(initial?.brightness ?: defaultBrightness) }
    var saturation by remember { mutableStateOf(initial?.saturation ?: defaultSaturation) }
    var effect by remember { mutableStateOf(initial?.effect ?: defaultEffect) }
    var speed by remember { mutableStateOf(initial?.speed ?: defaultSpeed) }
    val validHex = RgbColor.fromHex(hex) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF101424),
        title = {
            Text(
                text = if (initial == null) "Save New Preset" else "Edit Preset",
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Profile Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = hex,
                    onValueChange = { hex = it.take(7) },
                    label = { Text("Color HEX") },
                    singleLine = true,
                    isError = !validHex,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = GlassBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Effect Mode",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LightingEffect.entries.forEach { mode ->
                        FilterChip(
                            selected = effect == mode,
                            onClick = { effect = mode },
                            label = { Text(mode.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.2f),
                                selectedLabelColor = NeonCyan,
                            ),
                        )
                    }
                }
                NeonSlider(
                    label = "Brightness",
                    valueText = "$brightness%",
                    value = brightness.toFloat(),
                    valueRange = 0f..100f,
                    onValueChange = { brightness = it.toInt() },
                )
                if (effect.supportsSpeed) {
                    NeonSlider(
                        label = "Speed",
                        valueText = "$speed%",
                        value = speed.toFloat(),
                        valueRange = 5f..100f,
                        accentColor = NeonPurple,
                        onValueChange = { speed = it.toInt() },
                    )
                }
            }
        },
        confirmButton = {
            NeonGradientButton(
                text = "Save",
                enabled = validHex,
                onClick = { onSave(name, RgbColor.fromHex(hex)!!.toHex(), brightness, saturation, effect, speed) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        },
    )
}
