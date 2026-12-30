package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.MusicSyncMode
import com.example.ui.components.NeonGlassCard
import com.example.ui.components.NeonGradientButton
import com.example.ui.components.NeonSlider
import com.example.ui.components.SectionHeader
import com.example.ui.components.SpectrumVisualizer
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.NeonAmber
import com.example.ui.theme.NeonCoral
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.NeonUiState

@Composable
fun MusicSyncScreen(
    state: NeonUiState,
    onStartSync: () -> Unit,
    onStopSync: () -> Unit,
    onSelectMode: (MusicSyncMode) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        micGranted = granted
        if (granted) onStartSync()
    }

    val spec = state.spectrum

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Text(
                    text = "MUSIC SYNC",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "Live FFT microphone reactivity • bass, mids & treble",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }

        // Visualizer Stage Card
        item {
            NeonGlassCard(glowAccent = if (spec.isActive) state.previewColor.toComposeColor() else NeonPurple) {
                SpectrumVisualizer(
                    spectrum = spec,
                    reactiveColor = state.previewColor.toComposeColor(),
                )
                Spacer(Modifier.height(14.dp))
                // Frequency Band Meters
                FrequencyBandBar("BASS (20–250 Hz)", spec.bass, NeonMagenta)
                Spacer(Modifier.height(8.dp))
                FrequencyBandBar("MIDS (250–2k Hz)", spec.mids, NeonPurple)
                Spacer(Modifier.height(8.dp))
                FrequencyBandBar("TREBLE (2–10k Hz)", spec.treble, NeonCyan)
                Spacer(Modifier.height(16.dp))

                if (spec.errorMessage != null) {
                    Text(
                        text = spec.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonCoral,
                        modifier = Modifier.padding(bottom = 10.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    NeonGradientButton(
                        text = if (spec.isActive) "Stop Music Sync" else if (micGranted) "Start Music Sync" else "Allow Mic & Start",
                        colors = if (spec.isActive) listOf(NeonCoral, NeonMagenta) else listOf(NeonCyan, NeonPurple, NeonMagenta),
                        onClick = {
                            if (spec.isActive) {
                                onStopSync()
                            } else if (micGranted) {
                                onStartSync()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        testTag = "music_sync_toggle_button",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Sensitivity Control
        item {
            NeonGlassCard {
                NeonSlider(
                    label = "Audio Reactivity Gain",
                    valueText = "${"%.2f".format(state.musicSensitivity)}×",
                    value = state.musicSensitivity,
                    valueRange = 0.4f..2.5f,
                    accentColor = NeonMagenta,
                    onValueChange = onSensitivityChange,
                    testTag = "music_sensitivity_slider",
                )
            }
        }

        // Visualization Modes
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Visualization Modes")
                MusicSyncMode.entries.forEach { mode ->
                    val selected = state.musicMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(GlassSurface.copy(alpha = 0.9f))
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) NeonCyan else GlassBorder.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(18.dp),
                            )
                            .clickable { onSelectMode(mode) }
                            .padding(14.dp)
                            .testTag("music_mode_${mode.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (selected) NeonCyan.copy(alpha = 0.2f) else Color(0xFF0A0D18)
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (selected && spec.isActive) Icons.Rounded.Stop else Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (selected) NeonCyan else TextSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = mode.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }
        }

        // Honest Hardware/App-Side Processing Notice
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(NeonAmber.copy(alpha = 0.1f))
                    .border(1.dp, NeonAmber.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = if (micGranted) Icons.Rounded.Info else Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = NeonAmber,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Music Sync performs real-time audio FFT analysis on this phone and streams rate-limited (~13 Hz) RGB commands over BLE. Smooth response requires a connected controller supporting Write Without Response or adequate MTU throughput.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun FrequencyBandBar(
    label: String,
    level: Float,
    color: Color,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
            )
            Text(
                text = "${(level * 100f).toInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { level.coerceIn(0f, 1f) },
            color = color,
            trackColor = GlassBorder.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
        )
    }
}
