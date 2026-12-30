package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.domain.model.CustomDiyEffect
import com.example.domain.model.DiyDirection
import com.example.domain.model.DiyStep
import com.example.domain.model.DiyTransitionMode
import com.example.domain.model.LedZone
import com.example.domain.model.LightingEffect
import com.example.domain.model.LightingPreset
import com.example.domain.model.RgbColor
import com.example.domain.protocol.ChecksumMode
import com.example.domain.protocol.PreferredWriteType
import com.example.domain.protocol.ProtocolConfig
import com.example.domain.protocol.ProtocolType
import org.json.JSONArray
import org.json.JSONObject

data class SavedAppState(
    val isPoweredOn: Boolean = true,
    val colorHex: String = RgbColor.Cyan.toHex(),
    val brightness: Int = 88,
    val saturation: Int = 100,
    val kelvin: Int = 6500,
    val activeEffect: LightingEffect = LightingEffect.STATIC,
    val effectSpeed: Int = 55,
    val recentEffects: List<LightingEffect> = listOf(
        LightingEffect.RAINBOW,
        LightingEffect.SMOOTH_CYCLE,
        LightingEffect.BREATHING,
        LightingEffect.COLOR_WAVE,
    ),
    val favoriteColors: List<String> = listOf("#00F0FF", "#9B51FF", "#FF1F8E", "#2979FF", "#00FF88", "#FFFFFF"),
    val presets: List<LightingPreset> = defaultPresets(),
    val diyEffects: List<CustomDiyEffect> = defaultDiyEffects(),
    val zones: List<LedZone> = defaultZones(),
    val protocolConfig: ProtocolConfig = ProtocolConfig(),
    val lastDeviceAddress: String? = null,
    val lastDeviceName: String? = null,
    val autoReconnect: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val pureOledMode: Boolean = false,
)

class NeonPreferencesRepository(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadState(): SavedAppState {
        val colorHex = prefs.getString(KEY_COLOR_HEX, RgbColor.Cyan.toHex()) ?: RgbColor.Cyan.toHex()
        val effectName = prefs.getString(KEY_ACTIVE_EFFECT, LightingEffect.STATIC.name)
        val activeEffect = LightingEffect.entries.find { it.name == effectName } ?: LightingEffect.STATIC

        val recentEffects = decodeRecentEffects(prefs.getString(KEY_RECENT_EFFECTS, null))
        val favorites = decodeStringList(prefs.getString(KEY_FAVORITES, null))
            .ifEmpty { SavedAppState().favoriteColors }
        val presets = decodePresets(prefs.getString(KEY_PRESETS, null)) ?: defaultPresets()
        val diyEffects = decodeDiyEffects(prefs.getString(KEY_DIY_EFFECTS, null)) ?: defaultDiyEffects()
        val zones = decodeZones(prefs.getString(KEY_ZONES, null)) ?: defaultZones()
        val protocolConfig = decodeProtocol(prefs.getString(KEY_PROTOCOL, null)) ?: ProtocolConfig()

        return SavedAppState(
            isPoweredOn = prefs.getBoolean(KEY_POWER, true),
            colorHex = colorHex,
            brightness = prefs.getInt(KEY_BRIGHTNESS, 88),
            saturation = prefs.getInt(KEY_SATURATION, 100),
            kelvin = prefs.getInt(KEY_KELVIN, 6500),
            activeEffect = activeEffect,
            effectSpeed = prefs.getInt(KEY_EFFECT_SPEED, 55),
            recentEffects = recentEffects,
            favoriteColors = favorites,
            presets = presets,
            diyEffects = diyEffects,
            zones = zones,
            protocolConfig = protocolConfig,
            lastDeviceAddress = prefs.getString(KEY_LAST_MAC, null),
            lastDeviceName = prefs.getString(KEY_LAST_NAME, null),
            autoReconnect = prefs.getBoolean(KEY_AUTO_RECONNECT, true),
            hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
            pureOledMode = prefs.getBoolean(KEY_PURE_OLED, false),
        )
    }

    fun saveLightingState(
        isPoweredOn: Boolean,
        colorHex: String,
        brightness: Int,
        saturation: Int,
        kelvin: Int,
        effect: LightingEffect,
        speed: Int,
        recentEffects: List<LightingEffect>,
    ) {
        prefs.edit()
            .putBoolean(KEY_POWER, isPoweredOn)
            .putString(KEY_COLOR_HEX, colorHex)
            .putInt(KEY_BRIGHTNESS, brightness)
            .putInt(KEY_SATURATION, saturation)
            .putInt(KEY_KELVIN, kelvin)
            .putString(KEY_ACTIVE_EFFECT, effect.name)
            .putInt(KEY_EFFECT_SPEED, speed)
            .putString(KEY_RECENT_EFFECTS, encodeStringList(recentEffects.map { it.name }))
            .apply()
    }

    fun saveFavorites(favorites: List<String>) {
        prefs.edit().putString(KEY_FAVORITES, encodeStringList(favorites)).apply()
    }

    fun savePresets(presets: List<LightingPreset>) {
        val arr = JSONArray()
        presets.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("colorHex", p.colorHex)
                    put("brightness", p.brightness)
                    put("saturation", p.saturation)
                    put("kelvin", p.kelvin)
                    put("effect", p.effect.name)
                    put("speed", p.speed)
                    put("isFavorite", p.isFavorite)
                    if (p.customDiyId != null) put("customDiyId", p.customDiyId)
                    put("createdAtMillis", p.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_PRESETS, arr.toString()).apply()
    }

    fun saveDiyEffects(list: List<CustomDiyEffect>) {
        val arr = JSONArray()
        list.forEach { d ->
            val stepsArr = JSONArray()
            d.resolvedSteps().forEach { step ->
                stepsArr.put(
                    JSONObject().apply {
                        put("colorHex", step.colorHex)
                        put("durationMs", step.durationMs)
                        put("brightnessPercent", step.brightnessPercent)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("colorsHex", JSONArray(d.resolvedSteps().map { it.colorHex }))
                    put("steps", stepsArr)
                    put("transitionMode", d.transitionMode.name)
                    put("direction", d.direction.name)
                    put("loop", d.loop)
                    put("speed", d.speed)
                    put("brightness", d.brightness)
                }
            )
        }
        prefs.edit().putString(KEY_DIY_EFFECTS, arr.toString()).apply()
    }

    fun saveZones(zones: List<LedZone>) {
        val arr = JSONArray()
        zones.forEach { z ->
            arr.put(
                JSONObject().apply {
                    put("id", z.id)
                    put("name", z.name)
                    put("enabled", z.enabled)
                    put("colorHex", z.colorHex)
                    put("brightness", z.brightness)
                }
            )
        }
        prefs.edit().putString(KEY_ZONES, arr.toString()).apply()
    }

    fun saveProtocolConfig(config: ProtocolConfig) {
        val obj = JSONObject().apply {
            put("protocolType", config.protocolType.name)
            put("serviceUuid", config.serviceUuid)
            put("writeUuid", config.writeCharacteristicUuid)
            put("notifyUuid", config.notifyCharacteristicUuid)
            put("preferredWriteType", config.preferredWriteType.name)
            put("customColorTemplate", config.customColorTemplate)
            put("customPowerTemplate", config.customPowerTemplate)
            put("customBrightnessTemplate", config.customBrightnessTemplate)
            put("customZoneTemplate", config.customZoneTemplate)
            put("checksumMode", config.checksumMode.name)
            put("packetDelayMs", config.packetDelayMs)
        }
        prefs.edit().putString(KEY_PROTOCOL, obj.toString()).apply()
    }

    fun saveLastDevice(address: String?, name: String?) {
        prefs.edit()
            .putString(KEY_LAST_MAC, address)
            .putString(KEY_LAST_NAME, name)
            .apply()
    }

    fun saveSettings(autoReconnect: Boolean, haptics: Boolean, pureOled: Boolean) {
        prefs.edit()
            .putBoolean(KEY_AUTO_RECONNECT, autoReconnect)
            .putBoolean(KEY_HAPTICS, haptics)
            .putBoolean(KEY_PURE_OLED, pureOled)
            .apply()
    }

    fun resetAll(): SavedAppState {
        prefs.edit().clear().apply()
        return SavedAppState()
    }

    private fun encodeStringList(items: List<String>): String = JSONArray(items).toString()

    private fun decodeStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { idx -> arr.getString(idx) }
        }.getOrDefault(emptyList())
    }

    private fun decodeRecentEffects(json: String?): List<LightingEffect> {
        val names = decodeStringList(json)
        if (names.isEmpty()) return SavedAppState().recentEffects
        return names.mapNotNull { n -> LightingEffect.entries.find { it.name == n } }
            .ifEmpty { SavedAppState().recentEffects }
    }

    private fun decodePresets(json: String?): List<LightingPreset>? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                LightingPreset(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    colorHex = o.getString("colorHex"),
                    brightness = o.optInt("brightness", 90),
                    saturation = o.optInt("saturation", 100),
                    kelvin = o.optInt("kelvin", 6500),
                    effect = LightingEffect.entries.find { it.name == o.optString("effect") }
                        ?: LightingEffect.STATIC,
                    speed = o.optInt("speed", 50),
                    isFavorite = o.optBoolean("isFavorite", false),
                    customDiyId = o.optString("customDiyId").takeIf { it.isNotBlank() },
                    createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                )
            }
        }.getOrNull()
    }

    private fun decodeDiyEffects(json: String?): List<CustomDiyEffect>? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val colorsArr = o.optJSONArray("colorsHex")
                val colors = if (colorsArr != null) {
                    List(colorsArr.length()) { j -> colorsArr.getString(j) }
                } else listOf("#00F0FF", "#FF1F8E")
                val stepsArr = o.optJSONArray("steps")
                val steps = if (stepsArr != null && stepsArr.length() > 0) {
                    List(stepsArr.length()) { j ->
                        val s = stepsArr.getJSONObject(j)
                        DiyStep(
                            colorHex = s.optString("colorHex", "#00F0FF"),
                            durationMs = s.optInt("durationMs", 800).coerceIn(150, 5000),
                            brightnessPercent = s.optInt("brightnessPercent", 100).coerceIn(0, 100),
                        )
                    }
                } else {
                    colors.map { DiyStep(colorHex = it, durationMs = 800, brightnessPercent = 100) }
                }
                CustomDiyEffect(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    colorsHex = steps.map { it.colorHex },
                    transitionMode = DiyTransitionMode.entries.find { it.name == o.optString("transitionMode") }
                        ?: DiyTransitionMode.SMOOTH,
                    direction = DiyDirection.entries.find { it.name == o.optString("direction") }
                        ?: DiyDirection.FORWARD,
                    loop = o.optBoolean("loop", true),
                    speed = o.optInt("speed", 55),
                    brightness = o.optInt("brightness", 90),
                    steps = steps,
                )
            }
        }.getOrNull()
    }

    private fun decodeZones(json: String?): List<LedZone>? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val arr = JSONArray(json)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                LedZone(
                    id = o.getInt("id"),
                    name = o.getString("name"),
                    enabled = o.optBoolean("enabled", true),
                    colorHex = o.optString("colorHex", "#00F0FF"),
                    brightness = o.optInt("brightness", 90),
                )
            }
        }.getOrNull()
    }

    private fun decodeProtocol(json: String?): ProtocolConfig? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(json)
            val type = ProtocolType.entries.find { it.name == o.optString("protocolType") }
                ?: ProtocolType.ELK_BLEDOM
            ProtocolConfig(
                protocolType = type,
                serviceUuid = o.optString("serviceUuid", type.defaultServiceUuid),
                writeCharacteristicUuid = o.optString("writeUuid", type.defaultWriteUuid),
                notifyCharacteristicUuid = o.optString("notifyUuid", type.defaultNotifyUuid),
                preferredWriteType = PreferredWriteType.entries.find { it.name == o.optString("preferredWriteType") }
                    ?: PreferredWriteType.AUTO,
                customColorTemplate = o.optString("customColorTemplate", "56 {RR} {GG} {BB} {WW} F0 AA"),
                customPowerTemplate = o.optString("customPowerTemplate", "CC {PW} 33"),
                customBrightnessTemplate = o.optString("customBrightnessTemplate", "55 {BR} AA"),
                customZoneTemplate = o.optString("customZoneTemplate", "7A {ZN} {RR} {GG} {BB} {BR} 00"),
                checksumMode = ChecksumMode.entries.find { it.name == o.optString("checksumMode") }
                    ?: ChecksumMode.NONE,
                packetDelayMs = o.optLong("packetDelayMs", 35L),
            )
        }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "neon_rgb_control_prefs"
        private const val KEY_POWER = "power_on"
        private const val KEY_COLOR_HEX = "color_hex"
        private const val KEY_BRIGHTNESS = "brightness"
        private const val KEY_SATURATION = "saturation"
        private const val KEY_KELVIN = "kelvin"
        private const val KEY_ACTIVE_EFFECT = "active_effect"
        private const val KEY_EFFECT_SPEED = "effect_speed"
        private const val KEY_RECENT_EFFECTS = "recent_effects"
        private const val KEY_FAVORITES = "favorite_colors"
        private const val KEY_PRESETS = "presets"
        private const val KEY_DIY_EFFECTS = "diy_effects"
        private const val KEY_ZONES = "zones"
        private const val KEY_PROTOCOL = "protocol_config"
        private const val KEY_LAST_MAC = "last_mac"
        private const val KEY_LAST_NAME = "last_name"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect"
        private const val KEY_HAPTICS = "haptics"
        private const val KEY_PURE_OLED = "pure_oled"
    }
}

fun defaultPresets(): List<LightingPreset> = listOf(
    LightingPreset(
        id = "preset_cyber_cyan",
        name = "Cyber Cyan",
        colorHex = "#00F0FF",
        brightness = 92,
        saturation = 100,
        effect = LightingEffect.STATIC,
        isFavorite = true,
    ),
    LightingPreset(
        id = "preset_synthwave",
        name = "Synthwave Pulse",
        colorHex = "#FF1F8E",
        brightness = 85,
        saturation = 100,
        effect = LightingEffect.GRADIENT,
        speed = 48,
        isFavorite = true,
    ),
    LightingPreset(
        id = "preset_emerald_wave",
        name = "Emerald Flow",
        colorHex = "#00FF88",
        brightness = 80,
        saturation = 95,
        effect = LightingEffect.COLOR_WAVE,
        speed = 40,
    ),
    LightingPreset(
        id = "preset_ultra_violet",
        name = "Ultra Violet",
        colorHex = "#9B51FF",
        brightness = 76,
        saturation = 100,
        effect = LightingEffect.BREATHING,
        speed = 35,
    ),
    LightingPreset(
        id = "preset_studio_white",
        name = "Studio Daylight",
        colorHex = "#F4F7FF",
        brightness = 100,
        saturation = 10,
        kelvin = 5600,
        effect = LightingEffect.STATIC,
    ),
)

fun defaultDiyEffects(): List<CustomDiyEffect> = listOf(
    CustomDiyEffect(
        id = "diy_plasma_horizon",
        name = "Plasma Horizon",
        colorsHex = listOf("#00F0FF", "#2979FF", "#9B51FF", "#FF1F8E"),
        transitionMode = DiyTransitionMode.WAVE,
        direction = DiyDirection.FORWARD,
        speed = 56,
        brightness = 92,
        steps = listOf(
            DiyStep("#00F0FF", 700, 100),
            DiyStep("#2979FF", 650, 90),
            DiyStep("#9B51FF", 800, 100),
            DiyStep("#FF1F8E", 750, 100),
        ),
    ),
    CustomDiyEffect(
        id = "diy_tokyo_drift",
        name = "Tokyo Pulse",
        colorsHex = listOf("#FF1F8E", "#000000", "#00F0FF", "#9B51FF"),
        transitionMode = DiyTransitionMode.BREATHE,
        direction = DiyDirection.PING_PONG,
        speed = 68,
        brightness = 95,
        steps = listOf(
            DiyStep("#FF1F8E", 600, 100),
            DiyStep("#000000", 300, 20),
            DiyStep("#00F0FF", 650, 100),
            DiyStep("#9B51FF", 600, 90),
        ),
    ),
    CustomDiyEffect(
        id = "diy_mirror_aurora",
        name = "Mirror Aurora",
        colorsHex = listOf("#00FF88", "#00F0FF", "#9B51FF"),
        transitionMode = DiyTransitionMode.SMOOTH,
        direction = DiyDirection.MIRROR,
        speed = 42,
        brightness = 88,
        steps = listOf(
            DiyStep("#00FF88", 950, 90),
            DiyStep("#00F0FF", 850, 100),
            DiyStep("#9B51FF", 950, 90),
        ),
    ),
)

fun defaultZones(): List<LedZone> = listOf(
    LedZone(id = 0, name = "Desk Left", enabled = true, colorHex = "#00F0FF", brightness = 90),
    LedZone(id = 1, name = "Monitor Halo", enabled = true, colorHex = "#9B51FF", brightness = 85),
    LedZone(id = 2, name = "Desk Right", enabled = true, colorHex = "#FF1F8E", brightness = 90),
    LedZone(id = 3, name = "Floor Accent", enabled = false, colorHex = "#2979FF", brightness = 60),
)
