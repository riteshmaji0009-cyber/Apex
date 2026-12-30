package com.example.ui.viewmodel

import android.app.Application
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.NeonRgbApplication
import com.example.data.audio.AudioSpectrumState
import com.example.data.ble.BleConnectionState
import com.example.data.ble.BleDiagnosticEntry
import com.example.data.ble.DiscoveredBleDevice
import com.example.domain.model.CustomDiyEffect
import com.example.domain.model.DiyDirection
import com.example.domain.model.DiyStep
import com.example.domain.model.DiyTransitionMode
import com.example.domain.model.LedZone
import com.example.domain.model.LightingEffect
import com.example.domain.model.LightingPreset
import com.example.domain.model.MusicSyncMode
import com.example.domain.model.RgbColor
import com.example.domain.protocol.ProtocolConfig
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class NeonUiState(
    val isPoweredOn: Boolean = true,
    val selectedColor: RgbColor = RgbColor.Cyan,
    val previewColor: RgbColor = RgbColor.Cyan,
    val hue: Float = 183.7f,
    val saturation: Int = 100,
    val brightness: Int = 88,
    val kelvin: Int = 6500,
    val activeEffect: LightingEffect = LightingEffect.STATIC,
    val effectSpeed: Int = 55,
    val recentEffects: List<LightingEffect> = emptyList(),
    val favoriteColors: List<String> = emptyList(),
    val presets: List<LightingPreset> = emptyList(),
    val diyEffects: List<CustomDiyEffect> = emptyList(),
    val activeDiyEffectId: String? = null,
    val previewStripColors: List<RgbColor> = List(16) { RgbColor.Cyan },
    val activeCustomStepIndex: Int = 0,
    val zones: List<LedZone> = emptyList(),
    val musicMode: MusicSyncMode = MusicSyncMode.SPECTRUM_PULSE,
    val musicSensitivity: Float = 1.25f,
    val spectrum: AudioSpectrumState = AudioSpectrumState(),
    val connectionState: BleConnectionState = BleConnectionState.Disconnected,
    val discoveredDevices: List<DiscoveredBleDevice> = emptyList(),
    val diagnostics: List<BleDiagnosticEntry> = emptyList(),
    val lastTxHex: String? = null,
    val protocolConfig: ProtocolConfig = ProtocolConfig(),
    val lastDeviceAddress: String? = null,
    val lastDeviceName: String? = null,
    val autoReconnect: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val pureOledMode: Boolean = false,
)

class NeonControlViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as NeonRgbApplication).container
    private val prefs = container.preferencesRepository
    private val ble = container.bleService
    private val musicEngine = container.musicSyncEngine

    private val _uiState = MutableStateFlow(initialStateFromPrefs())
    val uiState: StateFlow<NeonUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var effectLoopJob: Job? = null
    private var lastBleColorSendMs = 0L

    init {
        val loaded = prefs.loadState()
        ble.updateProtocolConfig(loaded.protocolConfig)
        ble.setAutoReconnect(loaded.autoReconnect, loaded.lastDeviceAddress, loaded.lastDeviceName)

        viewModelScope.launch {
            ble.connectionState.collect { conn ->
                _uiState.update { it.copy(connectionState = conn) }
                if (conn is BleConnectionState.Connected) {
                    prefs.saveLastDevice(conn.info.address, conn.info.name)
                    _uiState.update {
                        it.copy(lastDeviceAddress = conn.info.address, lastDeviceName = conn.info.name)
                    }
                }
            }
        }
        viewModelScope.launch {
            ble.discoveredDevices.collect { devices ->
                _uiState.update { it.copy(discoveredDevices = devices) }
            }
        }
        viewModelScope.launch {
            ble.diagnostics.collect { logs ->
                _uiState.update { it.copy(diagnostics = logs) }
            }
        }
        viewModelScope.launch {
            ble.lastTxHex.collect { hex ->
                _uiState.update { it.copy(lastTxHex = hex) }
            }
        }
        viewModelScope.launch {
            musicEngine.spectrum.collect { spec ->
                _uiState.update { it.copy(spectrum = spec) }
            }
        }

        syncEffectLoop()
        ble.maybeAttemptAutoReconnect()
    }

    private fun initialStateFromPrefs(): NeonUiState {
        val saved = prefs.loadState()
        val color = RgbColor.fromHex(saved.colorHex) ?: RgbColor.Cyan
        val hsv = color.toHsv()
        return NeonUiState(
            isPoweredOn = saved.isPoweredOn,
            selectedColor = color,
            previewColor = color,
            hue = hsv.hue,
            saturation = saved.saturation,
            brightness = saved.brightness,
            kelvin = saved.kelvin,
            activeEffect = saved.activeEffect,
            effectSpeed = saved.effectSpeed,
            recentEffects = saved.recentEffects,
            favoriteColors = saved.favoriteColors,
            presets = saved.presets,
            diyEffects = saved.diyEffects,
            activeDiyEffectId = saved.diyEffects.firstOrNull()?.id,
            zones = saved.zones,
            protocolConfig = saved.protocolConfig,
            lastDeviceAddress = saved.lastDeviceAddress,
            lastDeviceName = saved.lastDeviceName,
            autoReconnect = saved.autoReconnect,
            hapticsEnabled = saved.hapticsEnabled,
            pureOledMode = saved.pureOledMode,
        )
    }

    // --- Power & Color ---

    fun togglePower() {
        val nextPower = !_uiState.value.isPoweredOn
        performHaptic(heavy = true)
        _uiState.update { it.copy(isPoweredOn = nextPower) }
        if (!nextPower && _uiState.value.spectrum.isActive) {
            stopMusicSync()
        }
        ble.sendPower(nextPower)
        persistLightingState()
        syncEffectLoop()
    }

    fun selectHueAndSaturation(hue: Float, saturationPercent: Int, throttleBle: Boolean = true) {
        val clampedSat = saturationPercent.coerceIn(0, 100)
        val color = RgbColor.fromHsv(hue, clampedSat / 100f, 1f)
        updateColorInternal(color, hue, clampedSat, switchToStatic = true, throttleBle = throttleBle)
    }

    fun selectRgb(color: RgbColor, switchToStatic: Boolean = true, throttleBle: Boolean = false) {
        val hsv = color.toHsv()
        updateColorInternal(
            color = color,
            hue = hsv.hue,
            saturationPercent = (hsv.saturation * 100f).toInt().coerceIn(0, 100),
            switchToStatic = switchToStatic,
            throttleBle = throttleBle,
        )
    }

    fun applyHexInput(rawHex: String): Boolean {
        val parsed = RgbColor.fromHex(rawHex) ?: return false
        performHaptic()
        selectRgb(parsed, switchToStatic = true, throttleBle = false)
        return true
    }

    fun setBrightness(percent: Int, throttleBle: Boolean = true) {
        val clamped = percent.coerceIn(0, 100)
        _uiState.update { it.copy(brightness = clamped) }
        if (!throttleBle || shouldSendBleFrame(45L)) {
            val st = _uiState.value
            if (st.activeEffect == LightingEffect.STATIC) {
                ble.sendColor(st.selectedColor, clamped)
            } else {
                ble.sendBrightness(clamped)
            }
        }
        persistLightingState()
    }

    fun setSaturation(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        selectHueAndSaturation(_uiState.value.hue, clamped, throttleBle = true)
    }

    fun setColorTemperature(kelvin: Int) {
        val clamped = kelvin.coerceIn(1800, 10000)
        val tempColor = RgbColor.fromKelvin(clamped)
        val hsv = tempColor.toHsv()
        _uiState.update {
            it.copy(
                kelvin = clamped,
                selectedColor = tempColor,
                previewColor = tempColor,
                hue = hsv.hue,
                saturation = (hsv.saturation * 100f).toInt(),
                activeEffect = LightingEffect.STATIC,
            )
        }
        if (shouldSendBleFrame(50L)) {
            val warmWhite = (((6500 - clamped).coerceAtLeast(0)) / 4700f * 255f).toInt().coerceIn(0, 255)
            ble.sendColor(tempColor, _uiState.value.brightness, warmWhite)
        }
        persistLightingState()
        syncEffectLoop()
    }

    private fun updateColorInternal(
        color: RgbColor,
        hue: Float,
        saturationPercent: Int,
        switchToStatic: Boolean,
        throttleBle: Boolean,
    ) {
        _uiState.update {
            it.copy(
                selectedColor = color,
                previewColor = color,
                hue = hue,
                saturation = saturationPercent,
                activeEffect = if (switchToStatic) LightingEffect.STATIC else it.activeEffect,
                isPoweredOn = if (!it.isPoweredOn && !throttleBle) true else it.isPoweredOn,
            )
        }
        if (switchToStatic) {
            stopMusicSyncIfRunning()
            syncEffectLoop()
        }
        if (!throttleBle || shouldSendBleFrame(45L)) {
            ble.sendColor(color, _uiState.value.brightness)
        }
        persistLightingState()
    }

    // --- Effects & DIY ---

    fun selectEffect(effect: LightingEffect, diyEffectId: String? = null) {
        performHaptic()
        stopMusicSyncIfRunning()
        _uiState.update { current ->
            val updatedRecent = (listOf(effect) + current.recentEffects.filter { it != effect }).take(6)
            current.copy(
                activeEffect = effect,
                activeDiyEffectId = diyEffectId ?: current.activeDiyEffectId,
                recentEffects = updatedRecent,
                isPoweredOn = true,
            )
        }
        val st = _uiState.value
        if (effect == LightingEffect.STATIC) {
            ble.sendColor(st.selectedColor, st.brightness)
        } else if (st.protocolConfig.protocolType.supportsHardwareEffects && effect.hardwareDrivenWhenAvailable) {
            ble.sendHardwareEffect(effect, st.effectSpeed)
        }
        persistLightingState()
        syncEffectLoop()
    }

    fun setEffectSpeed(speedPercent: Int) {
        val clamped = speedPercent.coerceIn(5, 100)
        _uiState.update { it.copy(effectSpeed = clamped) }
        val st = _uiState.value
        if (st.activeEffect != LightingEffect.STATIC &&
            st.protocolConfig.protocolType.supportsHardwareEffects &&
            st.activeEffect.hardwareDrivenWhenAvailable &&
            shouldSendBleFrame(90L)
        ) {
            ble.sendHardwareEffect(st.activeEffect, clamped)
        }
        persistLightingState()
    }

    fun saveDiyEffect(
        existingId: String?,
        name: String,
        steps: List<DiyStep>,
        transitionMode: DiyTransitionMode,
        direction: DiyDirection,
        loop: Boolean,
        speed: Int,
        brightness: Int,
        activateImmediately: Boolean = true,
    ): CustomDiyEffect {
        val cleanName = name.trim().ifEmpty { "Custom Effect" }
        val safeSteps = steps.filter { RgbColor.fromHex(it.colorHex) != null }
            .ifEmpty {
                listOf(
                    DiyStep(RgbColor.Cyan.toHex(), 800, 100),
                    DiyStep(RgbColor.Magenta.toHex(), 800, 100),
                )
            }
        val id = existingId ?: "diy_${UUID.randomUUID().toString().take(8)}"
        val spec = CustomDiyEffect(
            id = id,
            name = cleanName,
            colorsHex = safeSteps.map { it.colorHex.uppercase() },
            transitionMode = transitionMode,
            speed = speed.coerceIn(5, 100),
            brightness = brightness.coerceIn(10, 100),
            direction = direction,
            loop = loop,
            steps = safeSteps.map { it.copy(colorHex = it.colorHex.uppercase()) },
        )
        _uiState.update { st ->
            val updated = if (st.diyEffects.any { it.id == id }) {
                st.diyEffects.map { if (it.id == id) spec else it }
            } else {
                listOf(spec) + st.diyEffects
            }
            prefs.saveDiyEffects(updated)
            st.copy(
                diyEffects = updated,
                activeDiyEffectId = id,
                activeEffect = if (activateImmediately) LightingEffect.CUSTOM_DIY else st.activeEffect,
                effectSpeed = if (activateImmediately) spec.speed else st.effectSpeed,
                brightness = if (activateImmediately) spec.brightness else st.brightness,
                isPoweredOn = if (activateImmediately) true else st.isPoweredOn,
            )
        }
        performHaptic()
        if (activateImmediately) {
            stopMusicSyncIfRunning()
            persistLightingState()
            syncEffectLoop()
        }
        _events.tryEmit("Saved custom effect \"$cleanName\"")
        return spec
    }

    fun previewDiyDraft(draft: CustomDiyEffect) {
        _uiState.update { st ->
            val updated = if (st.diyEffects.any { it.id == draft.id }) {
                st.diyEffects.map { if (it.id == draft.id) draft else it }
            } else st.diyEffects
            st.copy(
                diyEffects = updated,
                activeEffect = LightingEffect.CUSTOM_DIY,
                activeDiyEffectId = draft.id,
                effectSpeed = draft.speed,
                brightness = draft.brightness,
                isPoweredOn = true,
            )
        }
        syncEffectLoop()
    }

    fun deleteDiyEffect(id: String) {
        _uiState.update { st ->
            val updated = st.diyEffects.filterNot { it.id == id }
            prefs.saveDiyEffects(updated)
            st.copy(
                diyEffects = updated,
                activeDiyEffectId = if (st.activeDiyEffectId == id) updated.firstOrNull()?.id else st.activeDiyEffectId,
            )
        }
        _events.tryEmit("DIY effect removed")
    }

    // --- Music Sync ---

    fun setMusicMode(mode: MusicSyncMode) {
        performHaptic()
        _uiState.update { it.copy(musicMode = mode) }
    }

    fun setMusicSensitivity(value: Float) {
        _uiState.update { it.copy(musicSensitivity = value.coerceIn(0.4f, 2.5f)) }
    }

    fun startMusicSync() {
        if (!musicEngine.hasMicrophonePermission()) {
            _events.tryEmit("Grant microphone permission to start Music Sync")
            return
        }
        performHaptic(heavy = true)
        effectLoopJob?.cancel()
        _uiState.update { it.copy(isPoweredOn = true) }
        musicEngine.start(
            onColorFrame = { color, bright ->
                _uiState.update { it.copy(previewColor = color, brightness = bright) }
                if (_uiState.value.connectionState is BleConnectionState.Connected) {
                    ble.sendColor(color, bright)
                }
            },
            modeProvider = { _uiState.value.musicMode },
            sensitivityProvider = { _uiState.value.musicSensitivity },
        )
    }

    fun stopMusicSync() {
        musicEngine.stop()
        _uiState.update { it.copy(previewColor = it.selectedColor) }
        syncEffectLoop()
    }

    private fun stopMusicSyncIfRunning() {
        if (_uiState.value.spectrum.isActive) {
            musicEngine.stop()
        }
    }

    // --- Presets & Favorites ---

    fun toggleFavoriteColor(color: RgbColor) {
        val hex = color.toHex()
        performHaptic()
        _uiState.update { st ->
            val updated = if (hex in st.favoriteColors) {
                st.favoriteColors.filterNot { it == hex }
            } else {
                (listOf(hex) + st.favoriteColors).take(12)
            }
            prefs.saveFavorites(updated)
            st.copy(favoriteColors = updated)
        }
    }

    fun savePreset(
        existingId: String?,
        name: String,
        colorHex: String,
        brightness: Int,
        saturation: Int,
        effect: LightingEffect,
        speed: Int,
    ) {
        val cleanName = name.trim().ifEmpty { "My Profile" }
        val id = existingId ?: "preset_${UUID.randomUUID().toString().take(8)}"
        _uiState.update { st ->
            val existing = st.presets.find { it.id == id }
            val preset = LightingPreset(
                id = id,
                name = cleanName,
                colorHex = colorHex.uppercase(),
                brightness = brightness.coerceIn(0, 100),
                saturation = saturation.coerceIn(0, 100),
                kelvin = st.kelvin,
                effect = effect,
                speed = speed.coerceIn(5, 100),
                isFavorite = existing?.isFavorite ?: false,
                customDiyId = st.activeDiyEffectId.takeIf { effect == LightingEffect.CUSTOM_DIY },
            )
            val updated = if (existing != null) {
                st.presets.map { if (it.id == id) preset else it }
            } else {
                listOf(preset) + st.presets
            }
            prefs.savePresets(updated)
            st.copy(presets = updated)
        }
        performHaptic()
        _events.tryEmit("Preset \"$cleanName\" saved")
    }

    fun applyPreset(preset: LightingPreset) {
        performHaptic()
        val color = preset.color()
        val hsv = color.toHsv()
        stopMusicSyncIfRunning()
        _uiState.update { st ->
            val recent = (listOf(preset.effect) + st.recentEffects.filter { it != preset.effect }).take(6)
            st.copy(
                isPoweredOn = true,
                selectedColor = color,
                previewColor = color,
                hue = hsv.hue,
                saturation = preset.saturation,
                brightness = preset.brightness,
                kelvin = preset.kelvin,
                activeEffect = preset.effect,
                effectSpeed = preset.speed,
                activeDiyEffectId = preset.customDiyId ?: st.activeDiyEffectId,
                recentEffects = recent,
            )
        }
        if (preset.effect == LightingEffect.STATIC) {
            ble.sendColor(color, preset.brightness)
        } else if (_uiState.value.protocolConfig.protocolType.supportsHardwareEffects && preset.effect.hardwareDrivenWhenAvailable) {
            ble.sendHardwareEffect(preset.effect, preset.speed)
        }
        persistLightingState()
        syncEffectLoop()
        _events.tryEmit("Applied \"${preset.name}\"")
    }

    fun togglePresetFavorite(id: String) {
        performHaptic()
        _uiState.update { st ->
            val updated = st.presets.map { if (it.id == id) it.copy(isFavorite = !it.isFavorite) else it }
            prefs.savePresets(updated)
            st.copy(presets = updated)
        }
    }

    fun deletePreset(id: String) {
        _uiState.update { st ->
            val updated = st.presets.filterNot { it.id == id }
            prefs.savePresets(updated)
            st.copy(presets = updated)
        }
        _events.tryEmit("Preset deleted")
    }

    // --- Zones ---

    fun updateZone(zoneId: Int, enabled: Boolean? = null, color: RgbColor? = null, brightness: Int? = null) {
        _uiState.update { st ->
            val updated = st.zones.map { z ->
                if (z.id == zoneId) {
                    val next = z.copy(
                        enabled = enabled ?: z.enabled,
                        colorHex = color?.toHex() ?: z.colorHex,
                        brightness = brightness?.coerceIn(0, 100) ?: z.brightness,
                    )
                    if (st.protocolConfig.protocolType.supportsZonePayload && shouldSendBleFrame(50L)) {
                        ble.sendZoneColor(
                            zoneIndex = next.id,
                            color = if (next.enabled) next.color() else RgbColor.Black,
                            brightnessPercent = next.brightness,
                        )
                    }
                    next
                } else z
            }
            prefs.saveZones(updated)
            st.copy(zones = updated)
        }
    }

    // --- BLE & Settings ---

    fun refreshBleEnvironment() {
        ble.refreshEnvironmentState()
    }

    fun startBleScan() {
        performHaptic()
        ble.startScan()
    }

    fun stopBleScan() {
        ble.stopScan()
    }

    fun connectToDevice(device: DiscoveredBleDevice) {
        performHaptic(heavy = true)
        ble.connect(device.address, device.name)
    }

    fun reconnectLastDevice() {
        val st = _uiState.value
        val mac = st.lastDeviceAddress ?: return
        performHaptic(heavy = true)
        ble.connect(mac, st.lastDeviceName)
    }

    fun disconnectDevice() {
        performHaptic()
        ble.disconnect()
    }

    fun updateProtocolConfig(config: ProtocolConfig) {
        prefs.saveProtocolConfig(config)
        ble.updateProtocolConfig(config)
        _uiState.update { it.copy(protocolConfig = config) }
        _events.tryEmit("Protocol updated: ${config.protocolType.displayName}")
    }

    fun sendRawHexCommand(hex: String) {
        val sent = ble.sendRawHex(hex)
        _events.tryEmit(if (sent) "Raw command queued" else "Not connected (check diagnostics)")
    }

    fun clearDiagnostics() {
        ble.clearDiagnostics()
    }

    fun setAutoReconnect(enabled: Boolean) {
        _uiState.update { it.copy(autoReconnect = enabled) }
        val st = _uiState.value
        ble.setAutoReconnect(enabled, st.lastDeviceAddress, st.lastDeviceName)
        prefs.saveSettings(enabled, st.hapticsEnabled, st.pureOledMode)
    }

    fun setHapticsEnabled(enabled: Boolean) {
        _uiState.update { it.copy(hapticsEnabled = enabled) }
        val st = _uiState.value
        prefs.saveSettings(st.autoReconnect, enabled, st.pureOledMode)
    }

    fun setPureOledMode(enabled: Boolean) {
        _uiState.update { it.copy(pureOledMode = enabled) }
        val st = _uiState.value
        prefs.saveSettings(st.autoReconnect, st.hapticsEnabled, enabled)
    }

    fun resetAllSettings() {
        stopMusicSyncIfRunning()
        val fresh = prefs.resetAll()
        val color = RgbColor.fromHex(fresh.colorHex) ?: RgbColor.Cyan
        val hsv = color.toHsv()
        ble.updateProtocolConfig(fresh.protocolConfig)
        ble.setAutoReconnect(fresh.autoReconnect, null, null)
        _uiState.update {
            NeonUiState(
                isPoweredOn = fresh.isPoweredOn,
                selectedColor = color,
                previewColor = color,
                hue = hsv.hue,
                saturation = fresh.saturation,
                brightness = fresh.brightness,
                kelvin = fresh.kelvin,
                activeEffect = fresh.activeEffect,
                effectSpeed = fresh.effectSpeed,
                recentEffects = fresh.recentEffects,
                favoriteColors = fresh.favoriteColors,
                presets = fresh.presets,
                diyEffects = fresh.diyEffects,
                activeDiyEffectId = fresh.diyEffects.firstOrNull()?.id,
                zones = fresh.zones,
                protocolConfig = fresh.protocolConfig,
                connectionState = it.connectionState,
                discoveredDevices = it.discoveredDevices,
                diagnostics = it.diagnostics,
                autoReconnect = fresh.autoReconnect,
                hapticsEnabled = fresh.hapticsEnabled,
                pureOledMode = fresh.pureOledMode,
            )
        }
        syncEffectLoop()
        _events.tryEmit("All settings reset to factory defaults")
    }

    fun emitMessage(msg: String) {
        _events.tryEmit(msg)
    }

    // --- Software Effect Preview & Streaming Loop ---

    private fun syncEffectLoop() {
        effectLoopJob?.cancel()
        val st = _uiState.value
        if (!st.isPoweredOn || st.activeEffect == LightingEffect.STATIC || st.spectrum.isActive) {
            _uiState.update { cur ->
                cur.copy(
                    previewColor = cur.selectedColor,
                    previewStripColors = List(16) { cur.selectedColor },
                )
            }
            return
        }

        effectLoopJob = viewModelScope.launch {
            var phase = 0f
            var lastBlePush = 0L
            while (isActive) {
                val cur = _uiState.value
                if (!cur.isPoweredOn || cur.activeEffect == LightingEffect.STATIC || cur.spectrum.isActive) break

                val speedFactor = 0.25f + (cur.effectSpeed / 100f) * 2.2f
                phase += 0.032f * speedFactor
                val nextColor = computeEffectColor(cur, phase)
                val stripSegments = computeStripSegments(cur, phase)
                val stepIdx = if (cur.activeEffect == LightingEffect.CUSTOM_DIY) {
                    val diy = cur.diyEffects.find { it.id == cur.activeDiyEffectId } ?: cur.diyEffects.firstOrNull()
                    diy?.activeStepIndexAt(phase * 0.55f) ?: 0
                } else 0
                _uiState.update {
                    it.copy(
                        previewColor = nextColor,
                        previewStripColors = stripSegments,
                        activeCustomStepIndex = stepIdx,
                    )
                }

                // Stream frames for software-only effects when physically connected (max ~10 Hz)
                val isSoftwareStream = !cur.activeEffect.hardwareDrivenWhenAvailable ||
                    !cur.protocolConfig.protocolType.supportsHardwareEffects
                val now = System.currentTimeMillis()
                if (isSoftwareStream &&
                    cur.connectionState is BleConnectionState.Connected &&
                    now - lastBlePush >= 100L
                ) {
                    lastBlePush = now
                    ble.sendColor(nextColor, cur.brightness)
                }

                delay(55L)
            }
        }
    }

    private fun computeStripSegments(state: NeonUiState, phase: Float): List<RgbColor> {
        val count = 16
        return when (state.activeEffect) {
            LightingEffect.CUSTOM_DIY -> {
                val diy = state.diyEffects.find { it.id == state.activeDiyEffectId } ?: state.diyEffects.firstOrNull()
                diy?.sampleStripSegments(phase * 0.55f, count) ?: List(count) { state.selectedColor }
            }
            LightingEffect.RAINBOW -> List(count) { i ->
                RgbColor.fromHsv(((phase * 65f) + i * (360f / count)) % 360f, 1f, 1f)
            }
            LightingEffect.COLOR_WAVE -> {
                val palette = listOf(RgbColor.Blue, RgbColor.Cyan, RgbColor.Green, RgbColor.Cyan)
                List(count) { i -> samplePalette(palette, phase * 0.65f + i * 0.16f, smooth = true) }
            }
            LightingEffect.CHASE -> List(count) { i ->
                val head = ((phase * 3.8f) % count + count) % count
                val dist = kotlin.math.min(kotlin.math.abs(i - head), count - kotlin.math.abs(i - head))
                val tail = (1f - dist / 4.2f).coerceIn(0f, 1f)
                RgbColor.Black.lerp(state.selectedColor.lerp(RgbColor.Magenta, i / count.toFloat()), tail)
            }
            LightingEffect.GRADIENT -> {
                val palette = listOf(RgbColor.Cyan, RgbColor.Purple, RgbColor.Magenta)
                List(count) { i -> samplePalette(palette, phase * 0.35f + i * 0.12f, smooth = true) }
            }
            else -> List(count) { computeEffectColor(state, phase) }
        }
    }

    private fun computeEffectColor(state: NeonUiState, phase: Float): RgbColor = when (state.activeEffect) {
        LightingEffect.STATIC -> state.selectedColor
        LightingEffect.RAINBOW -> RgbColor.fromHsv((phase * 65f) % 360f, 1f, 1f)
        LightingEffect.SMOOTH_CYCLE -> {
            val palette = listOf(RgbColor.Cyan, RgbColor.Purple, RgbColor.Magenta, RgbColor.Blue)
            samplePalette(palette, phase * 0.45f, smooth = true)
        }
        LightingEffect.BREATHING -> {
            val pulse = ((sin(phase * 1.8f) + 1f) / 2f).coerceIn(0.08f, 1f)
            RgbColor.Black.lerp(state.selectedColor, pulse)
        }
        LightingEffect.FLASH -> {
            val step = (phase * 1.9f).toInt() % 4
            when (step) {
                0 -> state.selectedColor
                2 -> RgbColor.Magenta
                else -> RgbColor.Black
            }
        }
        LightingEffect.STROBE -> {
            if ((phase * 5f).toInt() % 2 == 0) RgbColor.White else RgbColor.Black
        }
        LightingEffect.FADE -> {
            val wave = ((sin(phase * 1.0f) + 1f) / 2f)
            state.selectedColor.lerp(RgbColor.Purple, wave)
        }
        LightingEffect.GRADIENT -> {
            samplePalette(listOf(RgbColor.Cyan, RgbColor.Purple, RgbColor.Magenta), phase * 0.38f, smooth = true)
        }
        LightingEffect.COLOR_WAVE -> {
            samplePalette(listOf(RgbColor.Blue, RgbColor.Cyan, RgbColor.Green, RgbColor.Cyan), phase * 0.6f, smooth = true)
        }
        LightingEffect.CHASE -> {
            val wave = ((sin(phase * 3.0f) + 1f) / 2f).coerceIn(0.05f, 1f)
            RgbColor.Cyan.lerp(RgbColor.Magenta, wave)
        }
        LightingEffect.PARTY -> {
            val palette = listOf(RgbColor.Magenta, RgbColor.Cyan, RgbColor(255, 210, 0), RgbColor.Green, RgbColor.Purple)
            samplePalette(palette, phase * 1.4f, smooth = false)
        }
        LightingEffect.CUSTOM_DIY -> {
            val diy = state.diyEffects.find { it.id == state.activeDiyEffectId } ?: state.diyEffects.firstOrNull()
            diy?.sampleColorAt(phase * 0.55f) ?: state.selectedColor
        }
    }

    private fun samplePalette(palette: List<RgbColor>, pos: Float, smooth: Boolean): RgbColor {
        if (palette.isEmpty()) return RgbColor.Cyan
        if (palette.size == 1) return palette.first()
        val wrapped = ((pos % palette.size) + palette.size) % palette.size
        val idx = wrapped.toInt() % palette.size
        if (!smooth) return palette[idx]
        val nextIdx = (idx + 1) % palette.size
        val frac = wrapped - wrapped.toInt()
        return palette[idx].lerp(palette[nextIdx], frac)
    }

    private fun shouldSendBleFrame(minIntervalMs: Long): Boolean {
        val now = System.currentTimeMillis()
        if (now - lastBleColorSendMs >= minIntervalMs) {
            lastBleColorSendMs = now
            return true
        }
        return false
    }

    private fun persistLightingState() {
        val st = _uiState.value
        prefs.saveLightingState(
            isPoweredOn = st.isPoweredOn,
            colorHex = st.selectedColor.toHex(),
            brightness = st.brightness,
            saturation = st.saturation,
            kelvin = st.kelvin,
            effect = st.activeEffect,
            speed = st.effectSpeed,
            recentEffects = st.recentEffects,
        )
    }

    private fun performHaptic(heavy: Boolean = false) {
        if (!_uiState.value.hapticsEnabled) return
        val app = getApplication<Application>()
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            app.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            app.getSystemService(Vibrator::class.java)
        } ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val amp = if (heavy) 160 else 80
                val ms = if (heavy) 24L else 12L
                vibrator.vibrate(VibrationEffect.createOneShot(ms, amp))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(if (heavy) 24L else 12L)
            }
        }
    }

    override fun onCleared() {
        effectLoopJob?.cancel()
        musicEngine.dispose()
        ble.dispose()
        super.onCleared()
    }
}
