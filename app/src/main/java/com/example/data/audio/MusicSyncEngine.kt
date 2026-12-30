package com.example.data.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import com.example.domain.model.MusicSyncMode
import com.example.domain.model.RgbColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AudioSpectrumState(
    val isActive: Boolean = false,
    val bass: Float = 0f,
    val mids: Float = 0f,
    val treble: Float = 0f,
    val energy: Float = 0f,
    val beatDetected: Boolean = false,
    val bars: List<Float> = List(24) { 0f },
    val errorMessage: String? = null,
)

/**
 * Real-time microphone FFT audio processor for Music Sync mode.
 *
 * Uses Android's [AudioRecord] with a 1024-point Radix-2 Cooley-Tukey FFT to extract
 * Bass (20-250 Hz), Mids (250-2000 Hz), and Treble (2-12 kHz) energy bands without
 * external audio dependencies.
 */
class MusicSyncEngine(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null

    private val _spectrum = MutableStateFlow(AudioSpectrumState())
    val spectrum: StateFlow<AudioSpectrumState> = _spectrum.asStateFlow()

    fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(
        onColorFrame: (RgbColor, Int) -> Unit,
        modeProvider: () -> MusicSyncMode,
        sensitivityProvider: () -> Float,
    ) {
        if (captureJob?.isActive == true) return
        if (!hasMicrophonePermission()) {
            _spectrum.value = AudioSpectrumState(errorMessage = "Microphone permission is required.")
            return
        }

        val minBuffer = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBuffer <= 0) {
            _spectrum.value = AudioSpectrumState(errorMessage = "Audio input unavailable on this device.")
            return
        }

        val record = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minBuffer, FFT_SIZE * 2),
            )
        }.getOrElse { err ->
            _spectrum.value = AudioSpectrumState(errorMessage = "Could not open microphone: ${err.message}")
            return
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            _spectrum.value = AudioSpectrumState(errorMessage = "Microphone initialization failed.")
            return
        }

        audioRecord = record
        runCatching { record.startRecording() }.onFailure { err ->
            record.release()
            audioRecord = null
            _spectrum.value = AudioSpectrumState(errorMessage = "Failed to start recording: ${err.message}")
            return
        }

        captureJob = scope.launch {
            val pcm = ShortArray(FFT_SIZE)
            val real = DoubleArray(FFT_SIZE)
            val imag = DoubleArray(FFT_SIZE)
            var smoothBass = 0f
            var smoothMids = 0f
            var smoothTreble = 0f
            var prevBass = 0f
            var huePhase = 190f
            var lastEmitMs = 0L

            try {
                while (isActive) {
                    val readCount = record.read(pcm, 0, FFT_SIZE)
                    if (readCount <= 0) continue

                    val sensitivity = sensitivityProvider().coerceIn(0.4f, 2.5f)
                    // Hann window to reduce spectral leakage
                    for (i in 0 until FFT_SIZE) {
                        val sample = if (i < readCount) pcm[i] / 32768.0 else 0.0
                        val window = 0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))
                        real[i] = sample * window
                        imag[i] = 0.0
                    }

                    fft(real, imag)

                    val binHz = SAMPLE_RATE.toFloat() / FFT_SIZE
                    val bassRaw = bandEnergy(real, imag, (20f / binHz).toInt(), (250f / binHz).toInt())
                    val midsRaw = bandEnergy(real, imag, (250f / binHz).toInt(), (2000f / binHz).toInt())
                    val trebleRaw = bandEnergy(real, imag, (2000f / binHz).toInt(), (10000f / binHz).toInt())

                    val bNorm = (bassRaw * sensitivity * 2.2f).coerceIn(0f, 1f)
                    val mNorm = (midsRaw * sensitivity * 3.0f).coerceIn(0f, 1f)
                    val tNorm = (trebleRaw * sensitivity * 4.0f).coerceIn(0f, 1f)

                    smoothBass = smoothBass * 0.55f + bNorm * 0.45f
                    smoothMids = smoothMids * 0.60f + mNorm * 0.40f
                    smoothTreble = smoothTreble * 0.65f + tNorm * 0.35f
                    val totalEnergy = (smoothBass * 0.5f + smoothMids * 0.3f + smoothTreble * 0.2f).coerceIn(0f, 1f)
                    val beat = (bNorm - prevBass) > 0.22f && bNorm > 0.38f
                    prevBass = bNorm

                    val barValues = List(24) { idx ->
                        val startBin = 1 + idx * 7
                        val endBin = min(startBin + 6, FFT_SIZE / 2 - 1)
                        (bandEnergy(real, imag, startBin, endBin) * sensitivity * 2.8f).coerceIn(0f, 1f)
                    }

                    _spectrum.value = AudioSpectrumState(
                        isActive = true,
                        bass = smoothBass,
                        mids = smoothMids,
                        treble = smoothTreble,
                        energy = totalEnergy,
                        beatDetected = beat,
                        bars = barValues,
                    )

                    val now = System.currentTimeMillis()
                    if (now - lastEmitMs >= EMIT_INTERVAL_MS) {
                        lastEmitMs = now
                        huePhase = (huePhase + 4f + smoothMids * 18f + if (beat) 45f else 0f) % 360f
                        val (frameColor, frameBrightness) = mapSpectrumToColor(
                            mode = modeProvider(),
                            bass = smoothBass,
                            mids = smoothMids,
                            treble = smoothTreble,
                            energy = totalEnergy,
                            beat = beat,
                            huePhase = huePhase,
                        )
                        onColorFrame(frameColor, frameBrightness)
                    }
                }
            } finally {
                stopRecordSafely()
                _spectrum.value = AudioSpectrumState(isActive = false)
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        stopRecordSafely()
        _spectrum.value = AudioSpectrumState(isActive = false)
    }

    fun dispose() {
        stop()
        scope.cancel()
    }

    private fun stopRecordSafely() {
        val r = audioRecord
        audioRecord = null
        if (r != null) {
            runCatching { r.stop() }
            runCatching { r.release() }
        }
    }

    private fun mapSpectrumToColor(
        mode: MusicSyncMode,
        bass: Float,
        mids: Float,
        treble: Float,
        energy: Float,
        beat: Boolean,
        huePhase: Float,
    ): Pair<RgbColor, Int> = when (mode) {
        MusicSyncMode.SPECTRUM_PULSE -> {
            val color = RgbColor.fromHsv(hue = huePhase, saturation = 0.95f, value = 1f)
            color to (15 + (energy * 85f).toInt()).coerceIn(10, 100)
        }
        MusicSyncMode.BASS_DROP -> {
            val hue = if (beat) 328f else 255f - bass * 75f
            val color = RgbColor.fromHsv(hue = hue, saturation = 1f, value = 1f)
            color to (12 + (bass * 88f).toInt()).coerceIn(10, 100)
        }
        MusicSyncMode.CYBER_STROBE -> {
            val color = if (beat) RgbColor.Cyan else RgbColor.Magenta.lerp(RgbColor.Purple, treble)
            val bright = if (beat) 100 else (energy * 55f).toInt().coerceIn(5, 60)
            color to bright
        }
        MusicSyncMode.AMBIENT_FLOW -> {
            val hue = (180f + mids * 140f + treble * 40f) % 360f
            val color = RgbColor.fromHsv(hue = hue, saturation = 0.85f, value = 1f)
            color to (25 + (energy * 75f).toInt()).coerceIn(20, 100)
        }
        MusicSyncMode.TRIPLE_BAND -> {
            val color = RgbColor(
                r = (bass * 255f).toInt().coerceIn(0, 255),
                g = (mids * 255f).toInt().coerceIn(0, 255),
                b = (treble * 255f).toInt().coerceIn(0, 255),
            )
            color to (18 + (energy * 82f).toInt()).coerceIn(15, 100)
        }
    }

    private fun bandEnergy(real: DoubleArray, imag: DoubleArray, startBin: Int, endBin: Int): Float {
        val lo = startBin.coerceIn(1, FFT_SIZE / 2 - 1)
        val hi = endBin.coerceIn(lo, FFT_SIZE / 2 - 1)
        var sumSq = 0.0
        for (i in lo..hi) {
            val mag = hypot(real[i], imag[i]) / (FFT_SIZE / 2.0)
            sumSq += mag * mag
        }
        return sqrt(sumSq / (hi - lo + 1)).toFloat()
    }

    /**
     * In-place iterative Radix-2 Cooley-Tukey FFT.
     */
    private fun fft(real: DoubleArray, imag: DoubleArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2.0 * PI / len
            val wLenR = cos(ang)
            val wLenI = sin(ang)
            var i = 0
            while (i < n) {
                var wR = 1.0
                var wI = 0.0
                for (k in 0 until len / 2) {
                    val uR = real[i + k]
                    val uI = imag[i + k]
                    val vR = real[i + k + len / 2] * wR - imag[i + k + len / 2] * wI
                    val vI = real[i + k + len / 2] * wI + imag[i + k + len / 2] * wR
                    real[i + k] = uR + vR
                    imag[i + k] = uI + vI
                    real[i + k + len / 2] = uR - vR
                    imag[i + k + len / 2] = uI - vI
                    val nextWR = wR * wLenR - wI * wLenI
                    wI = wR * wLenI + wI * wLenR
                    wR = nextWR
                }
                i += len
            }
            len = len shl 1
        }
    }

    companion object {
        private const val SAMPLE_RATE = 44100
        private const val FFT_SIZE = 1024
        private const val EMIT_INTERVAL_MS = 75L // ~13 Hz max for stable BLE MTU throughput
    }
}
