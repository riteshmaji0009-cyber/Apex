package com.example.domain.model

import androidx.compose.ui.graphics.Color
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Device-independent RGB color model with full HEX, HSV, Kelvin color temperature,
 * and brightness scaling conversions.
 */
data class RgbColor(
    val r: Int,
    val g: Int,
    val b: Int,
) {
    init {
        require(r in 0..255) { "Red channel must be 0..255, got $r" }
        require(g in 0..255) { "Green channel must be 0..255, got $g" }
        require(b in 0..255) { "Blue channel must be 0..255, got $b" }
    }

    fun toComposeColor(alpha: Float = 1f): Color = Color(
        red = r / 255f,
        green = g / 255f,
        blue = b / 255f,
        alpha = alpha.coerceIn(0f, 1f),
    )

    fun toHex(includeHash: Boolean = true): String {
        val hex = "%02X%02X%02X".format(r, g, b)
        return if (includeHash) "#$hex" else hex
    }

    fun toArgbInt(): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    /**
     * Scales RGB channels linearly by [brightnessPercent] (0..100).
     */
    fun scaledBy(brightnessPercent: Int): RgbColor {
        val factor = brightnessPercent.coerceIn(0, 100) / 100f
        return RgbColor(
            r = (r * factor).roundToInt().coerceIn(0, 255),
            g = (g * factor).roundToInt().coerceIn(0, 255),
            b = (b * factor).roundToInt().coerceIn(0, 255),
        )
    }

    /**
     * Converts RGB to HSV: hue in [0, 360), saturation in [0, 1], value in [0, 1].
     */
    fun toHsv(): HsvColor {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val max = maxOf(rf, gf, bf)
        val min = minOf(rf, gf, bf)
        val delta = max - min

        val hue = when {
            delta == 0f -> 0f
            max == rf -> 60f * (((gf - bf) / delta) % 6f)
            max == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }

        val sat = if (max == 0f) 0f else delta / max
        return HsvColor(hue = hue, saturation = sat, value = max)
    }

    /**
     * Linearly blends this color toward [other] by [fraction] in 0..1.
     */
    fun lerp(other: RgbColor, fraction: Float): RgbColor {
        val t = fraction.coerceIn(0f, 1f)
        return RgbColor(
            r = (r + (other.r - r) * t).roundToInt().coerceIn(0, 255),
            g = (g + (other.g - g) * t).roundToInt().coerceIn(0, 255),
            b = (b + (other.b - b) * t).roundToInt().coerceIn(0, 255),
        )
    }

    companion object {
        val Black = RgbColor(0, 0, 0)
        val White = RgbColor(255, 255, 255)
        val WarmWhite = RgbColor(255, 214, 170)
        val Red = RgbColor(255, 24, 68)
        val Green = RgbColor(0, 255, 136)
        val Blue = RgbColor(24, 120, 255)
        val Cyan = RgbColor(0, 240, 255)
        val Purple = RgbColor(155, 81, 255)
        val Magenta = RgbColor(255, 31, 142)

        fun clamped(r: Int, g: Int, b: Int): RgbColor =
            RgbColor(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))

        /**
         * Parses `#RRGGBB`, `RRGGBB`, or short `#RGB` strings. Returns null if invalid.
         */
        fun fromHex(input: String): RgbColor? {
            val clean = input.trim().removePrefix("#").uppercase()
            val expanded = when (clean.length) {
                3 -> buildString {
                    clean.forEach { ch ->
                        append(ch)
                        append(ch)
                    }
                }
                6 -> clean
                else -> return null
            }
            val parsed = expanded.toIntOrNull(16) ?: return null
            return RgbColor(
                r = (parsed shr 16) and 0xFF,
                g = (parsed shr 8) and 0xFF,
                b = parsed and 0xFF,
            )
        }

        /**
         * Converts HSV (hue [0,360), saturation [0,1], value [0,1]) to RGB.
         */
        fun fromHsv(hue: Float, saturation: Float, value: Float): RgbColor {
            val h = ((hue % 360f) + 360f) % 360f
            val s = saturation.coerceIn(0f, 1f)
            val v = value.coerceIn(0f, 1f)

            val c = v * s
            val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
            val m = v - c

            val (rf, gf, bf) = when {
                h < 60f -> Triple(c, x, 0f)
                h < 120f -> Triple(x, c, 0f)
                h < 180f -> Triple(0f, c, x)
                h < 240f -> Triple(0f, x, c)
                h < 300f -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }

            return RgbColor(
                r = ((rf + m) * 255f).roundToInt().coerceIn(0, 255),
                g = ((gf + m) * 255f).roundToInt().coerceIn(0, 255),
                b = ((bf + m) * 255f).roundToInt().coerceIn(0, 255),
            )
        }

        /**
         * Approximates correlated color temperature (Kelvin 1800K..10000K) to RGB
         * using Tanner Helland's curve.
         */
        fun fromKelvin(kelvin: Int): RgbColor {
            val temp = kelvin.coerceIn(1800, 10000) / 100.0
            val r = if (temp <= 66.0) {
                255.0
            } else {
                329.698727446 * (temp - 60.0).pow(-0.1332047592)
            }
            val g = if (temp <= 66.0) {
                99.4708025861 * ln(temp) - 161.1195681661
            } else {
                288.1221695283 * (temp - 60.0).pow(-0.0755148492)
            }
            val b = when {
                temp >= 66.0 -> 255.0
                temp <= 19.0 -> 0.0
                else -> 138.5177312231 * ln(temp - 10.0) - 305.0447927307
            }
            return RgbColor(
                r = r.roundToInt().coerceIn(0, 255),
                g = g.roundToInt().coerceIn(0, 255),
                b = b.roundToInt().coerceIn(0, 255),
            )
        }
    }
}

data class HsvColor(
    val hue: Float,
    val saturation: Float,
    val value: Float,
)

enum class LightingEffect(
    val displayName: String,
    val subtitle: String,
    val supportsSpeed: Boolean,
    val hardwareDrivenWhenAvailable: Boolean,
    val previewColors: List<RgbColor>,
) {
    STATIC(
        displayName = "Static Color",
        subtitle = "Pure locked RGB output",
        supportsSpeed = false,
        hardwareDrivenWhenAvailable = true,
        previewColors = listOf(RgbColor.Cyan, RgbColor.Cyan),
    ),
    RAINBOW(
        displayName = "Rainbow",
        subtitle = "Full 360° prism sweep",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = true,
        previewColors = listOf(
            RgbColor(255, 0, 85),
            RgbColor(255, 190, 0),
            RgbColor(0, 255, 140),
            RgbColor(0, 220, 255),
            RgbColor(155, 81, 255),
        ),
    ),
    SMOOTH_CYCLE(
        displayName = "Smooth RGB Cycle",
        subtitle = "Continuous cross-fade loop",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = true,
        previewColors = listOf(RgbColor.Cyan, RgbColor.Purple, RgbColor.Magenta, RgbColor.Blue),
    ),
    BREATHING(
        displayName = "Breathing",
        subtitle = "Organic luminance pulse",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = true,
        previewColors = listOf(RgbColor(10, 25, 45), RgbColor.Cyan, RgbColor(10, 25, 45)),
    ),
    FLASH(
        displayName = "Flash",
        subtitle = "Crisp rhythmic bursts",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = true,
        previewColors = listOf(RgbColor.Magenta, RgbColor.Black, RgbColor.Cyan, RgbColor.Black),
    ),
    STROBE(
        displayName = "Strobe",
        subtitle = "High-energy club flicker",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = true,
        previewColors = listOf(RgbColor.White, RgbColor.Black, RgbColor.White, RgbColor.Black),
    ),
    FADE(
        displayName = "Fade",
        subtitle = "Soft ambient dissolve",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = true,
        previewColors = listOf(RgbColor.Purple, RgbColor(20, 10, 35), RgbColor.Blue),
    ),
    GRADIENT(
        displayName = "Gradient",
        subtitle = "Dual-tone neon drift",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = false,
        previewColors = listOf(RgbColor.Cyan, RgbColor.Purple, RgbColor.Magenta),
    ),
    COLOR_WAVE(
        displayName = "Color Wave",
        subtitle = "Rolling harmonic surge",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = false,
        previewColors = listOf(RgbColor.Blue, RgbColor.Cyan, RgbColor.Green, RgbColor.Cyan),
    ),
    CHASE(
        displayName = "Chase",
        subtitle = "Scanning LED runner",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = false,
        previewColors = listOf(RgbColor.Black, RgbColor.Cyan, RgbColor.Magenta, RgbColor.Black),
    ),
    PARTY(
        displayName = "Party Mode",
        subtitle = "Vivid beat-cut transitions",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = false,
        previewColors = listOf(
            RgbColor.Magenta,
            RgbColor.Cyan,
            RgbColor(255, 220, 0),
            RgbColor.Green,
            RgbColor.Purple,
        ),
    ),
    CUSTOM_DIY(
        displayName = "Custom DIY",
        subtitle = "Your keyframe sequence",
        supportsSpeed = true,
        hardwareDrivenWhenAvailable = false,
        previewColors = listOf(RgbColor.Cyan, RgbColor.Magenta, RgbColor.Purple),
    ),
}

enum class DiyTransitionMode(val displayName: String) {
    SMOOTH("Smooth Fade"),
    JUMP("Hard Cut"),
    BREATHE("Pulse Fade"),
    STROBE("Strobe Cut"),
    WAVE("Wave Flow"),
}

enum class DiyDirection(val displayName: String) {
    FORWARD("Forward →"),
    REVERSE("← Reverse"),
    PING_PONG("Bounce ↔"),
    MIRROR("Mirror ◈"),
}

/**
 * Single keyframe step inside a user-authored custom effect timeline.
 */
data class DiyStep(
    val colorHex: String,
    val durationMs: Int = 800,
    val brightnessPercent: Int = 100,
) {
    fun color(): RgbColor = RgbColor.fromHex(colorHex) ?: RgbColor.Cyan
    fun effectiveColor(): RgbColor = color().scaledBy(brightnessPercent)
}

data class CustomDiyEffect(
    val id: String,
    val name: String,
    val colorsHex: List<String>,
    val transitionMode: DiyTransitionMode = DiyTransitionMode.SMOOTH,
    val speed: Int = 55,
    val brightness: Int = 90,
    val direction: DiyDirection = DiyDirection.FORWARD,
    val loop: Boolean = true,
    val steps: List<DiyStep> = colorsHex.map { DiyStep(colorHex = it, durationMs = 800, brightnessPercent = 100) },
) {
    fun resolvedSteps(): List<DiyStep> =
        steps.filter { RgbColor.fromHex(it.colorHex) != null }
            .ifEmpty {
                colorsHex.mapNotNull { hex ->
                    RgbColor.fromHex(hex)?.let { DiyStep(it.toHex(), 800, 100) }
                }
            }
            .ifEmpty {
                listOf(
                    DiyStep(RgbColor.Cyan.toHex(), 800, 100),
                    DiyStep(RgbColor.Magenta.toHex(), 800, 100),
                )
            }

    fun colors(): List<RgbColor> = resolvedSteps().map { it.effectiveColor() }

    /**
     * Evaluates a single color at normalized [progress] (cycles through steps respecting direction & transition).
     */
    fun sampleColorAt(progress: Float): RgbColor {
        val stepList = resolvedSteps()
        if (stepList.size == 1) return stepList.first().effectiveColor()
        val pos = resolveDirectedPosition(progress, stepList.size)
        val idx = pos.toInt().coerceIn(0, stepList.size - 1)
        val nextIdx = (idx + 1) % stepList.size
        val frac = (pos - pos.toInt()).coerceIn(0f, 1f)
        val cur = stepList[idx].effectiveColor()
        val nxt = stepList[nextIdx].effectiveColor()

        return when (transitionMode) {
            DiyTransitionMode.SMOOTH -> cur.lerp(nxt, frac)
            DiyTransitionMode.JUMP -> cur
            DiyTransitionMode.BREATHE -> {
                val pulse = kotlin.math.sin(frac * kotlin.math.PI.toFloat()).coerceIn(0.08f, 1f)
                RgbColor.Black.lerp(cur, pulse)
            }
            DiyTransitionMode.STROBE -> {
                if (frac < 0.35f) cur else RgbColor.Black
            }
            DiyTransitionMode.WAVE -> {
                val eased = (0.5f - 0.5f * kotlin.math.cos(frac * kotlin.math.PI.toFloat())).coerceIn(0f, 1f)
                cur.lerp(nxt, eased)
            }
        }
    }

    /**
     * Computes the active step index (0..steps.lastIndex) for live timeline highlighting.
     */
    fun activeStepIndexAt(progress: Float): Int {
        val stepList = resolvedSteps()
        if (stepList.size <= 1) return 0
        val pos = resolveDirectedPosition(progress, stepList.size)
        return pos.toInt().coerceIn(0, stepList.size - 1)
    }

    /**
     * Samples [segmentCount] addressable LED beads across the neon strip for live visual preview.
     */
    fun sampleStripSegments(progress: Float, segmentCount: Int = 16): List<RgbColor> {
        val count = segmentCount.coerceAtLeast(2)
        val stepList = resolvedSteps()
        val span = if (transitionMode == DiyTransitionMode.WAVE) 1.35f else 0.75f
        return List(count) { i ->
            val norm = i.toFloat() / (count - 1).coerceAtLeast(1)
            val spatial = when (direction) {
                DiyDirection.FORWARD -> norm * span
                DiyDirection.REVERSE -> (1f - norm) * span
                DiyDirection.PING_PONG -> norm * span
                DiyDirection.MIRROR -> kotlin.math.abs(norm - 0.5f) * 2f * span
            }
            val effectiveProgress = when {
                !loop && progress >= stepList.size.toFloat() -> (stepList.size - 0.001f)
                else -> progress + spatial
            }
            sampleColorAt(effectiveProgress)
        }
    }

    private fun resolveDirectedPosition(progress: Float, size: Int): Float {
        if (size <= 1) return 0f
        return when (direction) {
            DiyDirection.FORWARD, DiyDirection.MIRROR -> {
                if (loop) ((progress % size) + size) % size
                else progress.coerceIn(0f, size - 0.001f)
            }
            DiyDirection.REVERSE -> {
                val fwd = if (loop) ((progress % size) + size) % size else progress.coerceIn(0f, size - 0.001f)
                ((size - 0.001f) - fwd).coerceIn(0f, size - 0.001f)
            }
            DiyDirection.PING_PONG -> {
                val period = (size - 1) * 2f
                val m = if (loop) ((progress % period) + period) % period else progress.coerceIn(0f, period)
                if (m <= size - 1) m else (period - m).coerceIn(0f, size - 0.001f)
            }
        }
    }
}

data class LightingPreset(
    val id: String,
    val name: String,
    val colorHex: String,
    val brightness: Int,
    val saturation: Int,
    val kelvin: Int = 6500,
    val effect: LightingEffect = LightingEffect.STATIC,
    val speed: Int = 50,
    val isFavorite: Boolean = false,
    val customDiyId: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
) {
    fun color(): RgbColor = RgbColor.fromHex(colorHex) ?: RgbColor.Cyan
}

enum class MusicSyncMode(val displayName: String, val description: String) {
    SPECTRUM_PULSE("Spectrum Pulse", "Full-band color & brightness reactive flow"),
    BASS_DROP("Bass Drop", "Sub-bass transients trigger neon punch"),
    CYBER_STROBE("Cyber Strobe", "Sharp electric flashes on beat peaks"),
    AMBIENT_FLOW("Ambient Flow", "Smooth mid-range harmonic drift"),
    TRIPLE_BAND("Triple Band", "Bass→Red, Mids→Green, Treble→Blue mapping"),
}

data class LedZone(
    val id: Int,
    val name: String,
    val enabled: Boolean,
    val colorHex: String,
    val brightness: Int,
) {
    fun color(): RgbColor = RgbColor.fromHex(colorHex) ?: RgbColor.Cyan
}
