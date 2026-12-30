package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DevicesScreen
import com.example.ui.screens.EffectsScreen
import com.example.ui.screens.MusicSyncScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.GlassSpecular
import com.example.ui.theme.GlassSurfaceElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonRgbTheme
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PureOledBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.NeonControlViewModel

private enum class AppDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("dashboard", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    EFFECTS("effects", "Effects", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    MUSIC("music", "Music", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    PRESETS("presets", "Presets", Icons.Rounded.Palette, Icons.Outlined.Palette),
    DEVICES("devices", "Devices", Icons.Rounded.Bluetooth, Icons.Outlined.Bluetooth),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val viewModel: NeonControlViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            NeonRgbTheme(pureOled = state.pureOledMode) {
                NeonRgbAppShell(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun NeonRgbAppShell(viewModel: NeonControlViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    var effectsCustomizeMode by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BackHandler(enabled = currentDestination != AppDestination.HOME) {
        currentDestination = AppDestination.HOME
    }

    val liveAmbient by animateColorAsState(
        targetValue = if (state.isPoweredOn) state.previewColor.toComposeColor() else Color(0xFF1A1D2C),
        animationSpec = tween(420),
        label = "ambient_room_glow",
    )

    val baseBg = if (state.pureOledMode) PureOledBlack else ObsidianBlack

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(baseBg)
            .drawBehind {
                if (!state.pureOledMode && state.isPoweredOn) {
                    val strength = (state.brightness / 100f).coerceIn(0.18f, 1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                liveAmbient.copy(alpha = 0.24f * strength),
                                NeonPurple.copy(alpha = 0.08f * strength),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.08f),
                            radius = size.maxDimension * 0.62f,
                        ),
                        radius = size.maxDimension * 0.62f,
                        center = Offset(size.width * 0.5f, size.height * 0.08f),
                    )
                }
            }
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = if (useRail) 0.dp else 12.dp),
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = GlassSurfaceElevated,
                        contentColor = TextPrimary,
                        actionColor = NeonCyan,
                        shape = RoundedCornerShape(16.dp),
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    FloatingGlassDock(
                        current = currentDestination,
                        accent = liveAmbient,
                        isPoweredOn = state.isPoweredOn,
                        onSelect = { currentDestination = it },
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = if (state.pureOledMode) PureOledBlack else CarbonSurface.copy(alpha = 0.92f),
                        contentColor = TextPrimary,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = NeonCyan,
                                    selectedTextColor = NeonCyan,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                    indicatorColor = NeonMagenta.copy(alpha = 0.22f),
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Crossfade(
                        targetState = currentDestination,
                        animationSpec = tween(220),
                        label = "tab_crossfade",
                    ) { dest ->
                        when (dest) {
                            AppDestination.HOME -> DashboardScreen(
                                state = state,
                                onTogglePower = viewModel::togglePower,
                                onOpenDevices = { currentDestination = AppDestination.DEVICES },
                                onOpenEffects = {
                                    effectsCustomizeMode = false
                                    currentDestination = AppDestination.EFFECTS
                                },
                                onOpenCustomize = {
                                    effectsCustomizeMode = true
                                    currentDestination = AppDestination.EFFECTS
                                },
                                onColorWheelPick = viewModel::selectHueAndSaturation,
                                onSelectRgb = { viewModel.selectRgb(it, switchToStatic = true, throttleBle = false) },
                                onApplyHex = viewModel::applyHexInput,
                                onBrightnessChange = viewModel::setBrightness,
                                onSaturationChange = viewModel::setSaturation,
                                onKelvinChange = viewModel::setColorTemperature,
                                onToggleFavoriteColor = viewModel::toggleFavoriteColor,
                                onSelectEffect = { viewModel.selectEffect(it) },
                                onUpdateZone = viewModel::updateZone,
                                onQuickSavePreset = {
                                    viewModel.savePreset(
                                        existingId = null,
                                        name = "Neon ${state.selectedColor.toHex()}",
                                        colorHex = state.selectedColor.toHex(),
                                        brightness = state.brightness,
                                        saturation = state.saturation,
                                        effect = state.activeEffect,
                                        speed = state.effectSpeed,
                                    )
                                },
                            )
                            AppDestination.EFFECTS -> EffectsScreen(
                                state = state,
                                showCustomizeMode = effectsCustomizeMode,
                                onToggleCustomizeMode = { effectsCustomizeMode = it },
                                onSelectEffect = viewModel::selectEffect,
                                onSpeedChange = viewModel::setEffectSpeed,
                                onBrightnessChange = { viewModel.setBrightness(it, throttleBle = true) },
                                onSaveDiyEffect = viewModel::saveDiyEffect,
                                onDeleteDiyEffect = viewModel::deleteDiyEffect,
                            )
                            AppDestination.MUSIC -> MusicSyncScreen(
                                state = state,
                                onStartSync = viewModel::startMusicSync,
                                onStopSync = viewModel::stopMusicSync,
                                onSelectMode = viewModel::setMusicMode,
                                onSensitivityChange = viewModel::setMusicSensitivity,
                            )
                            AppDestination.PRESETS -> PresetsScreen(
                                state = state,
                                onApplyPreset = viewModel::applyPreset,
                                onSavePreset = viewModel::savePreset,
                                onTogglePresetFavorite = viewModel::togglePresetFavorite,
                                onDeletePreset = viewModel::deletePreset,
                                onSelectFavoriteColor = { viewModel.selectRgb(it, switchToStatic = true) },
                                onToggleFavoriteColor = viewModel::toggleFavoriteColor,
                            )
                            AppDestination.DEVICES -> DevicesScreen(
                                state = state,
                                onRefreshEnvironment = viewModel::refreshBleEnvironment,
                                onStartScan = viewModel::startBleScan,
                                onStopScan = viewModel::stopBleScan,
                                onConnect = viewModel::connectToDevice,
                                onReconnectLast = viewModel::reconnectLastDevice,
                                onDisconnect = viewModel::disconnectDevice,
                                onUpdateProtocol = viewModel::updateProtocolConfig,
                                onSendRawHex = viewModel::sendRawHexCommand,
                                onClearDiagnostics = viewModel::clearDiagnostics,
                                onAutoReconnectChange = viewModel::setAutoReconnect,
                                onHapticsChange = viewModel::setHapticsEnabled,
                                onPureOledChange = viewModel::setPureOledMode,
                                onResetSettings = viewModel::resetAllSettings,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Floating frosted-glass bottom dock matching flagship smart-home lighting apps.
 */
@Composable
private fun FloatingGlassDock(
    current: AppDestination,
    accent: Color,
    isPoweredOn: Boolean,
    onSelect: (AppDestination) -> Unit,
) {
    val activeTint = if (isPoweredOn) accent else NeonCyan
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .height(66.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xE8161A28), Color(0xF20D101B))
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(GlassSpecular, Color.Transparent)
                    ),
                    shape = RoundedCornerShape(30.dp),
                )
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppDestination.entries.forEach { dest ->
                val selected = current == dest
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) activeTint.copy(alpha = 0.16f) else Color.Transparent
                        )
                        .border(
                            width = if (selected) 1.dp else 0.dp,
                            color = if (selected) activeTint.copy(alpha = 0.35f) else Color.Transparent,
                            shape = CircleShape,
                        )
                        .clickable { onSelect(dest) }
                        .testTag("nav_${dest.route}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = dest.label,
                            tint = if (selected) activeTint else TextMuted,
                            modifier = Modifier.size(21.dp),
                        )
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) TextPrimary else TextMuted,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
