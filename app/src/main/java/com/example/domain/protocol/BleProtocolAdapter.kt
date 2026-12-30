package com.example.domain.protocol

import com.example.domain.model.LightingEffect
import com.example.domain.model.RgbColor
import java.util.UUID

/**
 * Supported BLE LED controller protocol families.
 *
 * Different consumer RGB neon strip controllers use incompatible GATT UUIDs and
 * binary framing formats. Select the adapter matching your hardware, or configure
 * [CUSTOM_HEX] with your controller's exact UUIDs and frame template.
 */
enum class ProtocolType(
    val displayName: String,
    val shortCode: String,
    val defaultServiceUuid: String,
    val defaultWriteUuid: String,
    val defaultNotifyUuid: String,
    val supportsHardwareEffects: Boolean,
    val supportsZonePayload: Boolean,
    val documentationNote: String,
) {
    ELK_BLEDOM(
        displayName = "ELK-BLEDOM (7E…EF)",
        shortCode = "ELK",
        defaultServiceUuid = "0000fff0-0000-1000-8000-00805f9b34fb",
        defaultWriteUuid = "0000fff3-0000-1000-8000-00805f9b34fb",
        defaultNotifyUuid = "0000fff4-0000-1000-8000-00805f9b34fb",
        supportsHardwareEffects = true,
        supportsZonePayload = false,
        documentationNote = "Common ELK-BLEDOM / LotusLamp neon strips (9-byte 0x7E … 0xEF frames).",
    ),
    TRIONES(
        displayName = "Triones / HappyLighting",
        shortCode = "TRI",
        defaultServiceUuid = "0000ffd5-0000-1000-8000-00805f9b34fb",
        defaultWriteUuid = "0000ffd9-0000-1000-8000-00805f9b34fb",
        defaultNotifyUuid = "0000ffd4-0000-1000-8000-00805f9b34fb",
        supportsHardwareEffects = true,
        supportsZonePayload = false,
        documentationNote = "Triones / LEDBLE controllers using 0x56 RGB 0x00 0xF0 0xAA frames.",
    ),
    MAGIC_HOME(
        displayName = "Magic Home / Zengge",
        shortCode = "MGH",
        defaultServiceUuid = "0000ffe0-0000-1000-8000-00805f9b34fb",
        defaultWriteUuid = "0000ffe1-0000-1000-8000-00805f9b34fb",
        defaultNotifyUuid = "0000ffe2-0000-1000-8000-00805f9b34fb",
        supportsHardwareEffects = true,
        supportsZonePayload = true,
        documentationNote = "Magic Home BLE strips with 8-bit modular sum checksum.",
    ),
    CUSTOM_HEX(
        displayName = "Custom Hex Adapter",
        shortCode = "HEX",
        defaultServiceUuid = "0000fff0-0000-1000-8000-00805f9b34fb",
        defaultWriteUuid = "0000fff3-0000-1000-8000-00805f9b34fb",
        defaultNotifyUuid = "0000fff4-0000-1000-8000-00805f9b34fb",
        supportsHardwareEffects = false,
        supportsZonePayload = true,
        documentationNote = "Define custom byte templates using tokens: {RR} {GG} {BB} {WW} {BR} {PW} {SP} {ZN}.",
    ),
}

enum class ChecksumMode(val displayName: String) {
    NONE("None"),
    SUM8("Sum mod 256"),
    XOR("XOR Fold"),
}

enum class PreferredWriteType(val displayName: String) {
    AUTO("Auto (Inspect Characteristic)"),
    WRITE_WITHOUT_RESPONSE("Write Without Response"),
    WRITE_WITH_RESPONSE("Write With Response"),
}

data class ProtocolConfig(
    val protocolType: ProtocolType = ProtocolType.ELK_BLEDOM,
    val serviceUuid: String = ProtocolType.ELK_BLEDOM.defaultServiceUuid,
    val writeCharacteristicUuid: String = ProtocolType.ELK_BLEDOM.defaultWriteUuid,
    val notifyCharacteristicUuid: String = ProtocolType.ELK_BLEDOM.defaultNotifyUuid,
    val preferredWriteType: PreferredWriteType = PreferredWriteType.AUTO,
    val customColorTemplate: String = "56 {RR} {GG} {BB} {WW} F0 AA",
    val customPowerTemplate: String = "CC {PW} 33",
    val customBrightnessTemplate: String = "55 {BR} AA",
    val customZoneTemplate: String = "7A {ZN} {RR} {GG} {BB} {BR} 00",
    val checksumMode: ChecksumMode = ChecksumMode.NONE,
    val packetDelayMs: Long = 35L,
) {
    fun parsedServiceUuid(): UUID? = safeParseUuid(serviceUuid)
    fun parsedWriteUuid(): UUID? = safeParseUuid(writeCharacteristicUuid)
    fun parsedNotifyUuid(): UUID? = safeParseUuid(notifyCharacteristicUuid)

    companion object {
        fun forProtocol(type: ProtocolType): ProtocolConfig = ProtocolConfig(
            protocolType = type,
            serviceUuid = type.defaultServiceUuid,
            writeCharacteristicUuid = type.defaultWriteUuid,
            notifyCharacteristicUuid = type.defaultNotifyUuid,
        )

        fun safeParseUuid(raw: String): UUID? = runCatching {
            val trimmed = raw.trim()
            if (trimmed.length == 4) {
                UUID.fromString("0000$trimmed-0000-1000-8000-00805f9b34fb")
            } else {
                UUID.fromString(trimmed)
            }
        }.getOrNull()
    }
}

/**
 * Contract for encoding RGB LED control intents into BLE GATT payloads.
 *
 * To add support for a new physical controller protocol:
 * 1. Add an entry to [ProtocolType] with its documented GATT Service/Write UUIDs.
 * 2. Implement [BleProtocolAdapter] below with the controller's exact byte framing.
 * 3. Return it from [ProtocolAdapterFactory.create].
 */
interface BleProtocolAdapter {
    val protocolType: ProtocolType
    fun encodePower(isOn: Boolean): ByteArray
    fun encodeColor(color: RgbColor, brightnessPercent: Int, warmWhite: Int = 0): ByteArray
    fun encodeBrightness(brightnessPercent: Int): ByteArray
    fun encodeEffect(effect: LightingEffect, speedPercent: Int): ByteArray?
    fun encodeZoneColor(zoneIndex: Int, color: RgbColor, brightnessPercent: Int): ByteArray?
}

object ProtocolAdapterFactory {
    fun create(config: ProtocolConfig): BleProtocolAdapter = when (config.protocolType) {
        ProtocolType.ELK_BLEDOM -> ElkBledomProtocolAdapter()
        ProtocolType.TRIONES -> TrionesProtocolAdapter()
        ProtocolType.MAGIC_HOME -> MagicHomeProtocolAdapter()
        ProtocolType.CUSTOM_HEX -> CustomHexProtocolAdapter(config)
    }

    /**
     * Splits a command packet into chunks compatible with the negotiated BLE ATT MTU.
     * Standard BLE payload per write is (MTU - 3). Minimum safe payload is 20 bytes (MTU 23).
     */
    fun chunkForMtu(payload: ByteArray, negotiatedMtu: Int): List<ByteArray> {
        val maxChunk = (negotiatedMtu - 3).coerceAtLeast(20)
        if (payload.size <= maxChunk) return listOf(payload)
        return payload.toList().chunked(maxChunk).map { it.toByteArray() }
    }

    fun toHexString(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it) }
}

/**
 * ELK-BLEDOM 9-byte protocol (`7E 00 CMD ... EF`).
 */
class ElkBledomProtocolAdapter : BleProtocolAdapter {
    override val protocolType: ProtocolType = ProtocolType.ELK_BLEDOM

    override fun encodePower(isOn: Boolean): ByteArray {
        val flag = if (isOn) 0x01 else 0x00
        return byteArrayOf(0x7E, 0x00, 0x04, flag.toByte(), 0x00, 0x00, 0x00, 0x00, 0xEF.toByte())
    }

    override fun encodeColor(color: RgbColor, brightnessPercent: Int, warmWhite: Int): ByteArray {
        val scaled = color.scaledBy(brightnessPercent)
        return byteArrayOf(
            0x7E,
            0x00,
            0x05,
            0x03,
            scaled.r.toByte(),
            scaled.g.toByte(),
            scaled.b.toByte(),
            0x00,
            0xEF.toByte(),
        )
    }

    override fun encodeBrightness(brightnessPercent: Int): ByteArray {
        val level = brightnessPercent.coerceIn(0, 100)
        return byteArrayOf(0x7E, 0x00, 0x01, level.toByte(), 0x00, 0x00, 0x00, 0x00, 0xEF.toByte())
    }

    override fun encodeEffect(effect: LightingEffect, speedPercent: Int): ByteArray? {
        val modeCode = when (effect) {
            LightingEffect.RAINBOW -> 0x87
            LightingEffect.SMOOTH_CYCLE -> 0x8B
            LightingEffect.BREATHING -> 0x8C
            LightingEffect.FLASH -> 0x8D
            LightingEffect.STROBE -> 0x99
            LightingEffect.FADE -> 0x8E
            else -> return null
        }
        return byteArrayOf(
            0x7E,
            0x00,
            0x03,
            modeCode.toByte(),
            0x03,
            speedPercent.coerceIn(1, 100).toByte(),
            0x00,
            0x00,
            0xEF.toByte(),
        )
    }

    override fun encodeZoneColor(zoneIndex: Int, color: RgbColor, brightnessPercent: Int): ByteArray? = null
}

/**
 * Triones / HappyLighting protocol (`56 R G B 00 F0 AA`).
 */
class TrionesProtocolAdapter : BleProtocolAdapter {
    override val protocolType: ProtocolType = ProtocolType.TRIONES

    override fun encodePower(isOn: Boolean): ByteArray =
        byteArrayOf(0xCC.toByte(), if (isOn) 0x23 else 0x24, 0x33)

    override fun encodeColor(color: RgbColor, brightnessPercent: Int, warmWhite: Int): ByteArray {
        val scaled = color.scaledBy(brightnessPercent)
        return byteArrayOf(
            0x56,
            scaled.r.toByte(),
            scaled.g.toByte(),
            scaled.b.toByte(),
            warmWhite.coerceIn(0, 255).toByte(),
            0xF0.toByte(),
            0xAA.toByte(),
        )
    }

    override fun encodeBrightness(brightnessPercent: Int): ByteArray {
        val scaled = ((brightnessPercent.coerceIn(0, 100) / 100f) * 255f).toInt().coerceIn(0, 255)
        return byteArrayOf(0x56, 0x00, 0x00, 0x00, scaled.toByte(), 0x0F, 0xAA.toByte())
    }

    override fun encodeEffect(effect: LightingEffect, speedPercent: Int): ByteArray? {
        val modeCode = when (effect) {
            LightingEffect.RAINBOW -> 0x25
            LightingEffect.SMOOTH_CYCLE -> 0x37
            LightingEffect.BREATHING -> 0x26
            LightingEffect.FLASH -> 0x30
            LightingEffect.STROBE -> 0x31
            LightingEffect.FADE -> 0x38
            else -> return null
        }
        // Triones uses inverted delay (0x01 = fastest, 0x1F = slowest)
        val speedByte = (31 - ((speedPercent.coerceIn(1, 100) / 100f) * 30f).toInt()).coerceIn(1, 31)
        return byteArrayOf(0xBB.toByte(), modeCode.toByte(), speedByte.toByte(), 0x44)
    }

    override fun encodeZoneColor(zoneIndex: Int, color: RgbColor, brightnessPercent: Int): ByteArray? = null
}

/**
 * Magic Home / Zengge protocol with trailing 8-bit modular checksum.
 */
class MagicHomeProtocolAdapter : BleProtocolAdapter {
    override val protocolType: ProtocolType = ProtocolType.MAGIC_HOME

    override fun encodePower(isOn: Boolean): ByteArray =
        appendSum8(byteArrayOf(0x71, if (isOn) 0x23 else 0x24, 0x0F))

    override fun encodeColor(color: RgbColor, brightnessPercent: Int, warmWhite: Int): ByteArray {
        val scaled = color.scaledBy(brightnessPercent)
        return appendSum8(
            byteArrayOf(
                0x31,
                scaled.r.toByte(),
                scaled.g.toByte(),
                scaled.b.toByte(),
                warmWhite.coerceIn(0, 255).toByte(),
                0x00,
                0x0F,
            )
        )
    }

    override fun encodeBrightness(brightnessPercent: Int): ByteArray {
        val level = ((brightnessPercent.coerceIn(0, 100) / 100f) * 255f).toInt().coerceIn(0, 255)
        return appendSum8(byteArrayOf(0x31, level.toByte(), level.toByte(), level.toByte(), 0x00, 0x00, 0x0F))
    }

    override fun encodeEffect(effect: LightingEffect, speedPercent: Int): ByteArray? {
        val modeCode = when (effect) {
            LightingEffect.RAINBOW -> 0x25
            LightingEffect.SMOOTH_CYCLE -> 0x37
            LightingEffect.BREATHING -> 0x29
            LightingEffect.FLASH -> 0x30
            LightingEffect.STROBE -> 0x31
            LightingEffect.FADE -> 0x38
            else -> return null
        }
        val speedDelay = (31 - ((speedPercent.coerceIn(1, 100) / 100f) * 30f).toInt()).coerceIn(1, 31)
        return appendSum8(byteArrayOf(0x61, modeCode.toByte(), speedDelay.toByte(), 0x0F))
    }

    override fun encodeZoneColor(zoneIndex: Int, color: RgbColor, brightnessPercent: Int): ByteArray {
        val scaled = color.scaledBy(brightnessPercent)
        return appendSum8(
            byteArrayOf(
                0xB1.toByte(),
                zoneIndex.coerceIn(0, 255).toByte(),
                scaled.r.toByte(),
                scaled.g.toByte(),
                scaled.b.toByte(),
                0x00,
                0x0F,
            )
        )
    }

    companion object {
        fun appendSum8(raw: ByteArray): ByteArray {
            val sum = raw.fold(0) { acc, b -> (acc + (b.toInt() and 0xFF)) and 0xFF }
            return raw + sum.toByte()
        }
    }
}

/**
 * Configurable hex template adapter for custom or undocumented RGB neon controllers.
 *
 * Supported tokens (case-insensitive):
 * - `{RR}` `{GG}` `{BB}` — brightness-scaled RGB channels (00..FF)
 * - `{WW}` — warm white channel (00..FF)
 * - `{BR}` — brightness percentage (00..64)
 * - `{PW}` — power state (`23` = ON, `24` = OFF)
 * - `{SP}` — speed percentage (00..64)
 * - `{ZN}` — zone index (00..FF)
 */
class CustomHexProtocolAdapter(
    private val config: ProtocolConfig,
) : BleProtocolAdapter {
    override val protocolType: ProtocolType = ProtocolType.CUSTOM_HEX

    override fun encodePower(isOn: Boolean): ByteArray =
        compileTemplate(
            template = config.customPowerTemplate,
            replacements = mapOf("PW" to if (isOn) "23" else "24"),
        )

    override fun encodeColor(color: RgbColor, brightnessPercent: Int, warmWhite: Int): ByteArray {
        val scaled = color.scaledBy(brightnessPercent)
        return compileTemplate(
            template = config.customColorTemplate,
            replacements = mapOf(
                "RR" to byteHex(scaled.r),
                "GG" to byteHex(scaled.g),
                "BB" to byteHex(scaled.b),
                "WW" to byteHex(warmWhite),
                "BR" to byteHex(brightnessPercent.coerceIn(0, 100)),
            ),
        )
    }

    override fun encodeBrightness(brightnessPercent: Int): ByteArray =
        compileTemplate(
            template = config.customBrightnessTemplate,
            replacements = mapOf("BR" to byteHex(brightnessPercent.coerceIn(0, 100))),
        )

    override fun encodeEffect(effect: LightingEffect, speedPercent: Int): ByteArray? = null

    override fun encodeZoneColor(zoneIndex: Int, color: RgbColor, brightnessPercent: Int): ByteArray {
        val scaled = color.scaledBy(brightnessPercent)
        return compileTemplate(
            template = config.customZoneTemplate,
            replacements = mapOf(
                "ZN" to byteHex(zoneIndex.coerceIn(0, 255)),
                "RR" to byteHex(scaled.r),
                "GG" to byteHex(scaled.g),
                "BB" to byteHex(scaled.b),
                "BR" to byteHex(brightnessPercent.coerceIn(0, 100)),
            ),
        )
    }

    fun compileTemplate(template: String, replacements: Map<String, String>): ByteArray {
        var resolved = template.uppercase()
        replacements.forEach { (key, value) ->
            resolved = resolved.replace("{$key}", value.uppercase())
        }
        val tokens = resolved
            .replace(",", " ")
            .replace("0X", "")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val bytes = tokens.mapNotNull { token ->
            token.toIntOrNull(16)?.and(0xFF)?.toByte()
        }.toByteArray()

        return when (config.checksumMode) {
            ChecksumMode.NONE -> bytes
            ChecksumMode.SUM8 -> MagicHomeProtocolAdapter.appendSum8(bytes)
            ChecksumMode.XOR -> {
                val xor = bytes.fold(0) { acc, b -> acc xor (b.toInt() and 0xFF) }
                bytes + xor.toByte()
            }
        }
    }

    private fun byteHex(value: Int): String = "%02X".format(value.coerceIn(0, 255))
}
