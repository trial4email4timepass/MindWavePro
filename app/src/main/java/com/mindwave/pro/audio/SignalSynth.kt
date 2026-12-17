package com.mindwave.pro.audio

import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class ToneMode(val label: String) {
    BINAURAL("Binaural"),
    ISOCHRONIC("Isochronic"),
    PURE_TONE("Pure tone"),
    OFF("No tone")
}

enum class NoiseType(val label: String) {
    NONE("None"),
    WHITE("White"),
    PINK("Pink"),
    BROWN("Brown")
}

enum class NatureSound(val label: String) {
    NONE("None"),
    RAIN("Rain"),
    OCEAN("Ocean"),
    WIND("Wind"),
    STREAM("Stream")
}

/**
 * Everything the engine needs to know to generate sound.
 * Volumes are relative (0..1). The final output is additionally capped by
 * [SignalSynth.MAX_AMPLITUDE] so the app can never produce full-scale audio.
 */
data class SoundConfig(
    val toneMode: ToneMode = ToneMode.BINAURAL,
    val carrierHz: Double = 200.0,
    val beatHz: Double = 10.0,
    /** If set, the beat frequency glides from [beatHz] to this value over the session. */
    val sweepToBeatHz: Double? = null,
    val toneVolume: Double = 0.7,
    val noiseType: NoiseType = NoiseType.NONE,
    val noiseVolume: Double = 0.3,
    val nature: NatureSound = NatureSound.NONE,
    val natureVolume: Double = 0.4,
    val masterVolume: Double = 0.5,
    /** 0 = play until stopped. */
    val durationMinutes: Int = 20,
    val fadeSeconds: Int = 10
) {
    val leftHz: Double get() = carrierHz
    val rightHz: Double
        get() = if (toneMode == ToneMode.BINAURAL) carrierHz + beatHz else carrierHz

    fun validated(): SoundConfig = copy(
        carrierHz = carrierHz.coerceIn(SignalSynth.MIN_CARRIER, SignalSynth.MAX_CARRIER),
        beatHz = beatHz.coerceIn(SignalSynth.MIN_BEAT, SignalSynth.MAX_BEAT),
        sweepToBeatHz = sweepToBeatHz?.coerceIn(SignalSynth.MIN_BEAT, SignalSynth.MAX_BEAT),
        toneVolume = toneVolume.coerceIn(0.0, 1.0),
        noiseVolume = noiseVolume.coerceIn(0.0, 1.0),
        natureVolume = natureVolume.coerceIn(0.0, 1.0),
        masterVolume = masterVolume.coerceIn(0.0, 1.0),
        durationMinutes = durationMinutes.coerceIn(0, 240),
        fadeSeconds = fadeSeconds.coerceIn(0, 120)
    )
}

fun brainwaveBand(hz: Double): String = when {
    hz < 4.0 -> "Delta range"
    hz < 8.0 -> "Theta range"
    hz < 13.0 -> "Alpha range"
    hz < 30.0 -> "Beta range"
    else -> "Gamma range"
}

/**
 * Pure DSP: renders interleaved 16-bit stereo PCM. No Android dependencies, so it is
 * unit-testable on the JVM.
 */
class SignalSynth(private val sampleRate: Int = 44100, seed: Long = 1234L) {

    companion object {
        const val MIN_CARRIER = 40.0
        const val MAX_CARRIER = 1000.0
        const val MIN_BEAT = 0.5
        const val MAX_BEAT = 40.0
        /** Hard ceiling on output level (fraction of full scale). */
        const val MAX_AMPLITUDE = 0.35
        private const val TWO_PI = 2.0 * PI
    }

    private val rng = java.util.Random(seed)

    private var phaseL = 0.0
    private var phaseR = 0.0
    private var phasePulse = 0.0
    private var timeSec = 0.0

    // Pink noise (Paul Kellet's refined filter)
    private var p0 = 0.0
    private var p1 = 0.0
    private var p2 = 0.0
    private var p3 = 0.0
    private var p4 = 0.0
    private var p5 = 0.0
    private var p6 = 0.0

    // Brown noise
    private var brown = 0.0

    // Nature generator state
    private var dropEnv = 0.0
    private var windLp = 0.0
    private var streamLp1 = 0.0
    private var streamLp2 = 0.0
    private var oceanBrown = 0.0

    private fun white(): Double = rng.nextDouble() * 2.0 - 1.0

    private fun pink(w: Double): Double {
        p0 = 0.99886 * p0 + w * 0.0555179
        p1 = 0.99332 * p1 + w * 0.0750759
        p2 = 0.96900 * p2 + w * 0.1538520
        p3 = 0.86650 * p3 + w * 0.3104856
        p4 = 0.55000 * p4 + w * 0.5329522
        p5 = -0.7616 * p5 - w * 0.0168980
        val out = p0 + p1 + p2 + p3 + p4 + p5 + p6 + w * 0.5362
        p6 = w * 0.115926
        return out * 0.11
    }

    private fun brownStep(w: Double): Double {
        brown = (brown + 0.02 * w) / 1.02
        return brown * 3.5
    }

    private fun noiseSample(type: NoiseType): Double {
        if (type == NoiseType.NONE) return 0.0
        val w = white()
        return when (type) {
            NoiseType.WHITE -> w * 0.5
            NoiseType.PINK -> pink(w)
            NoiseType.BROWN -> brownStep(w)
            NoiseType.NONE -> 0.0
        }
    }

    private fun natureSample(type: NatureSound): Double {
        if (type == NatureSound.NONE) return 0.0
        val w = white()
        return when (type) {
            NatureSound.RAIN -> {
                dropEnv *= 0.9965
                if (rng.nextDouble() < 0.0007) dropEnv = 0.4 + rng.nextDouble() * 0.6
                pink(w) * 0.6 + w * dropEnv * 0.35
            }
            NatureSound.OCEAN -> {
                oceanBrown = (oceanBrown + 0.02 * w) / 1.02
                val swell = 0.5 + 0.5 * sin(TWO_PI * 0.075 * timeSec)
                oceanBrown * 3.5 * (0.15 + 0.85 * swell * swell)
            }
            NatureSound.WIND -> {
                val gust = 0.5 + 0.5 * sin(TWO_PI * 0.05 * timeSec + sin(TWO_PI * 0.017 * timeSec) * 2.0)
                val a = 0.01 + 0.04 * gust
                windLp += a * (w - windLp)
                windLp * 6.0 * (0.3 + 0.7 * gust)
            }
            NatureSound.STREAM -> {
                streamLp1 += 0.25 * (w - streamLp1)
                streamLp2 += 0.04 * (streamLp1 - streamLp2)
                val ripple = 0.75 + 0.25 * sin(TWO_PI * 0.7 * timeSec + sin(TWO_PI * 0.31 * timeSec) * 3.0)
                (streamLp1 - streamLp2) * 2.2 * ripple
            }
            NatureSound.NONE -> 0.0
        }
    }

    /**
     * Renders [frames] stereo frames into [out] (size >= frames * 2).
     * Gain ramps linearly from [gainStart] to [gainEnd] across the buffer (used for fades).
     * Returns the left-channel samples as floats for visualisation (optional array).
     */
    fun render(
        out: ShortArray,
        frames: Int,
        cfg: SoundConfig,
        beatHz: Double,
        gainStart: Double,
        gainEnd: Double,
        visual: FloatArray? = null
    ) {
        val carrier = cfg.carrierHz
        val leftHz = carrier
        val rightHz = if (cfg.toneMode == ToneMode.BINAURAL) carrier + beatHz else carrier
        val incL = TWO_PI * leftHz / sampleRate
        val incR = TWO_PI * rightHz / sampleRate
        val incPulse = TWO_PI * beatHz / sampleRate
        val dt = 1.0 / sampleRate
        val visStep = if (visual != null && visual.isNotEmpty()) max(1, frames / visual.size) else Int.MAX_VALUE

        for (i in 0 until frames) {
            val g = gainStart + (gainEnd - gainStart) * (i.toDouble() / frames)

            var toneL = 0.0
            var toneR = 0.0
            when (cfg.toneMode) {
                ToneMode.BINAURAL -> {
                    toneL = sin(phaseL)
                    toneR = sin(phaseR)
                }
                ToneMode.ISOCHRONIC -> {
                    // Smoothed on/off pulse at the beat rate (avoids clicks).
                    val s = sin(phasePulse)
                    val env = if (s > 0) min(1.0, s * 4.0) else 0.0
                    toneL = sin(phaseL) * env
                    toneR = toneL
                }
                ToneMode.PURE_TONE -> {
                    toneL = sin(phaseL)
                    toneR = toneL
                }
                ToneMode.OFF -> Unit
            }

            val noise = noiseSample(cfg.noiseType) * cfg.noiseVolume
            val nature = natureSample(cfg.nature) * cfg.natureVolume

            // Limit the mix first, then apply gain and the hard safety ceiling.
            val mixL = (toneL * cfg.toneVolume * 0.6 + noise * 0.5 + nature * 0.5).coerceIn(-1.0, 1.0)
            val mixR = (toneR * cfg.toneVolume * 0.6 + noise * 0.5 + nature * 0.5).coerceIn(-1.0, 1.0)
            val l = mixL * g.coerceIn(0.0, 1.0) * MAX_AMPLITUDE
            val r = mixR * g.coerceIn(0.0, 1.0) * MAX_AMPLITUDE

            out[i * 2] = (l * 32767.0).toInt().toShort()
            out[i * 2 + 1] = (r * 32767.0).toInt().toShort()

            if (visual != null && i % visStep == 0) {
                val idx = i / visStep
                if (idx < visual.size) visual[idx] = ((l + r) * 0.5 / MAX_AMPLITUDE).toFloat()
            }

            phaseL += incL
            if (phaseL >= TWO_PI) phaseL -= TWO_PI
            phaseR += incR
            if (phaseR >= TWO_PI) phaseR -= TWO_PI
            phasePulse += incPulse
            if (phasePulse >= TWO_PI) phasePulse -= TWO_PI
            timeSec += dt
        }
    }
}
