package com.example

import com.example.domain.model.CustomDiyEffect
import com.example.domain.model.DiyDirection
import com.example.domain.model.DiyStep
import com.example.domain.model.DiyTransitionMode
import com.example.domain.model.LightingEffect
import com.example.domain.model.RgbColor
import com.example.domain.protocol.ChecksumMode
import com.example.domain.protocol.CustomHexProtocolAdapter
import com.example.domain.protocol.ElkBledomProtocolAdapter
import com.example.domain.protocol.MagicHomeProtocolAdapter
import com.example.domain.protocol.ProtocolAdapterFactory
import com.example.domain.protocol.ProtocolConfig
import com.example.domain.protocol.ProtocolType
import com.example.domain.protocol.TrionesProtocolAdapter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RgbAndProtocolUnitTest {

    @Test
    fun hexRoundTripAndShorthandParsing() {
        val cyan = RgbColor.fromHex("#00F0FF")
        assertNotNull(cyan)
        assertEquals(0, cyan!!.r)
        assertEquals(240, cyan.g)
        assertEquals(255, cyan.b)
        assertEquals("#00F0FF", cyan.toHex())
        assertEquals("00F0FF", cyan.toHex(includeHash = false))

        val shortWhite = RgbColor.fromHex("fff")
        assertEquals(RgbColor(255, 255, 255), shortWhite)

        assertNull(RgbColor.fromHex("NOT_A_COLOR"))
        assertNull(RgbColor.fromHex("#12345"))
    }

    @Test
    fun hsvRoundTripPreservesPrimaryColors() {
        val samples = listOf(
            RgbColor(255, 0, 0),
            RgbColor(0, 255, 0),
            RgbColor(0, 0, 255),
            RgbColor(0, 240, 255),
            RgbColor(155, 81, 255),
            RgbColor(255, 31, 142),
        )
        samples.forEach { original ->
            val hsv = original.toHsv()
            val reconstructed = RgbColor.fromHsv(hsv.hue, hsv.saturation, hsv.value)
            assertTrue(
                "Expected $original close to $reconstructed",
                kotlin.math.abs(original.r - reconstructed.r) <= 1 &&
                    kotlin.math.abs(original.g - reconstructed.g) <= 1 &&
                    kotlin.math.abs(original.b - reconstructed.b) <= 1,
            )
        }
    }

    @Test
    fun brightnessScalingAndKelvinCurve() {
        val bright = RgbColor(200, 100, 50)
        assertEquals(RgbColor(100, 50, 25), bright.scaledBy(50))
        assertEquals(RgbColor.Black, bright.scaledBy(0))
        assertEquals(bright, bright.scaledBy(100))

        val warm = RgbColor.fromKelvin(2200)
        val cool = RgbColor.fromKelvin(9000)
        assertTrue("Warm light should have higher red than blue", warm.r > warm.b)
        assertTrue("Cool light should have higher blue than red", cool.b >= cool.r)
    }

    @Test
    fun elkBledomProtocolEncodesFramesCorrectly() {
        val adapter = ElkBledomProtocolAdapter()
        assertArrayEquals(
            byteArrayOf(0x7E, 0x00, 0x04, 0x01, 0x00, 0x00, 0x00, 0x00, 0xEF.toByte()),
            adapter.encodePower(true),
        )
        assertArrayEquals(
            byteArrayOf(0x7E, 0x00, 0x05, 0x03, 0x00, 0xF0.toByte(), 0xFF.toByte(), 0x00, 0xEF.toByte()),
            adapter.encodeColor(RgbColor(0, 240, 255), brightnessPercent = 100),
        )
        assertArrayEquals(
            byteArrayOf(0x7E, 0x00, 0x01, 0x50, 0x00, 0x00, 0x00, 0x00, 0xEF.toByte()),
            adapter.encodeBrightness(80),
        )
        val rainbow = adapter.encodeEffect(LightingEffect.RAINBOW, speedPercent = 60)
        assertNotNull(rainbow)
        assertEquals(0x87.toByte(), rainbow!![3])
        assertEquals(60.toByte(), rainbow[5])
        assertNull(adapter.encodeEffect(LightingEffect.COLOR_WAVE, 50))
    }

    @Test
    fun trionesProtocolEncodesPowerColorAndEffect() {
        val adapter = TrionesProtocolAdapter()
        assertArrayEquals(byteArrayOf(0xCC.toByte(), 0x23, 0x33), adapter.encodePower(true))
        assertArrayEquals(byteArrayOf(0xCC.toByte(), 0x24, 0x33), adapter.encodePower(false))
        assertArrayEquals(
            byteArrayOf(0x56, 128.toByte(), 0x00, 64, 0x00, 0xF0.toByte(), 0xAA.toByte()),
            adapter.encodeColor(RgbColor(255, 0, 128), brightnessPercent = 50),
        )
        val strobe = adapter.encodeEffect(LightingEffect.STROBE, speedPercent = 100)
        assertNotNull(strobe)
        assertEquals(0xBB.toByte(), strobe!![0])
        assertEquals(0x31.toByte(), strobe[1])
        assertEquals(0x01.toByte(), strobe[2]) // fastest
    }

    @Test
    fun magicHomeAppendsSum8Checksum() {
        val adapter = MagicHomeProtocolAdapter()
        val powerOn = adapter.encodePower(true)
        assertArrayEquals(
            byteArrayOf(0x71, 0x23, 0x0F, ((0x71 + 0x23 + 0x0F) and 0xFF).toByte()),
            powerOn,
        )
        val zone = adapter.encodeZoneColor(2, RgbColor(10, 20, 30), 100)
        assertEquals(8, zone.size)
        assertEquals(0xB1.toByte(), zone[0])
        assertEquals(0x02.toByte(), zone[1])
    }

    @Test
    fun customHexAdapterTemplatesAndChecksums() {
        val cfg = ProtocolConfig(
            protocolType = ProtocolType.CUSTOM_HEX,
            customColorTemplate = "AA {RR} {GG} {BB} {BR} 55",
            checksumMode = ChecksumMode.XOR,
        )
        val adapter = CustomHexProtocolAdapter(cfg)
        val frame = adapter.encodeColor(RgbColor(0x10, 0x20, 0x30), brightnessPercent = 100)
        val expectedXor = 0xAA xor 0x10 xor 0x20 xor 0x30 xor 0x64 xor 0x55
        assertArrayEquals(
            byteArrayOf(0xAA.toByte(), 0x10, 0x20, 0x30, 0x64, 0x55, expectedXor.toByte()),
            frame,
        )
    }

    @Test
    fun mtuChunkingRespectsAttOverheadAndMinimum() {
        val payload = ByteArray(45) { it.toByte() }
        val defaultChunks = ProtocolAdapterFactory.chunkForMtu(payload, negotiatedMtu = 23)
        assertEquals(3, defaultChunks.size)
        assertEquals(20, defaultChunks[0].size)
        assertEquals(20, defaultChunks[1].size)
        assertEquals(5, defaultChunks[2].size)

        val largeMtuChunks = ProtocolAdapterFactory.chunkForMtu(payload, negotiatedMtu = 247)
        assertEquals(1, largeMtuChunks.size)
        assertEquals(45, largeMtuChunks[0].size)
    }

    @Test
    fun customDiyEffectSamplesMirrorDirectionAndBrightness() {
        val effect = CustomDiyEffect(
            id = "test_mirror",
            name = "Test Mirror",
            colorsHex = listOf("#FF0000", "#0000FF"),
            transitionMode = DiyTransitionMode.JUMP,
            direction = DiyDirection.MIRROR,
            steps = listOf(
                DiyStep("#FF0000", durationMs = 500, brightnessPercent = 50),
                DiyStep("#0000FF", durationMs = 500, brightnessPercent = 100),
            ),
        )
        val segments = effect.sampleStripSegments(progress = 0.0f, segmentCount = 8)
        assertEquals(8, segments.size)
        // Outer symmetric ends match under MIRROR mode
        assertEquals(segments.first(), segments.last())
        // Step 1 brightness scaling (50% of 255 -> 128)
        assertEquals(RgbColor(128, 0, 0), effect.sampleColorAt(0.0f))
        assertEquals(0, effect.activeStepIndexAt(0.1f))
        assertEquals(1, effect.activeStepIndexAt(1.1f))
    }
}
