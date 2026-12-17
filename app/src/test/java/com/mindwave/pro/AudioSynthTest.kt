package com.mindwave.pro

import com.mindwave.pro.audio.NatureSound
import com.mindwave.pro.audio.NoiseType
import com.mindwave.pro.audio.Presets
import com.mindwave.pro.audio.SignalSynth
import com.mindwave.pro.audio.SoundConfig
import com.mindwave.pro.audio.ToneMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class AudioSynthTest {

    private val rate = 44100

    private fun render(cfg: SoundConfig, seconds: Int = 1, gain: Double = 1.0): ShortArray {
        val frames = rate * seconds
        val out = ShortArray(frames * 2)
        SignalSynth(rate, 7L).render(out, frames, cfg, cfg.beatHz, gain, gain)
        return out
    }

    private fun channel(buf: ShortArray, ch: Int) = ShortArray(buf.size / 2) { buf[it * 2 + ch] }

    /** Estimates frequency by counting upward zero crossings over one second. */
    private fun frequency(samples: ShortArray): Int {
        var crossings = 0
        for (i in 1 until samples.size) if (samples[i - 1] < 0 && samples[i] >= 0) crossings++
        return crossings
    }

    @Test
    fun binauralProducesDifferentLeftAndRightFrequencies() {
        val buf = render(SoundConfig(toneMode = ToneMode.BINAURAL, carrierHz = 200.0, beatHz = 10.0, masterVolume = 1.0))
        assertTrue(abs(frequency(channel(buf, 0)) - 200) <= 1)
        assertTrue(abs(frequency(channel(buf, 1)) - 210) <= 1)
    }

    @Test
    fun pureToneIsSameInBothEars() {
        val buf = render(SoundConfig(toneMode = ToneMode.PURE_TONE, carrierHz = 432.0, masterVolume = 1.0))
        assertTrue(abs(frequency(channel(buf, 0)) - 432) <= 1)
        assertTrue(abs(frequency(channel(buf, 1)) - 432) <= 1)
    }

    @Test
    fun outputNeverExceedsSafetyCeiling() {
        val cfg = SoundConfig(toneMode = ToneMode.BINAURAL, toneVolume = 1.0, noiseType = NoiseType.WHITE, noiseVolume = 1.0,
            nature = NatureSound.RAIN, natureVolume = 1.0, masterVolume = 1.0)
        val buf = render(cfg, 2)
        val peak = buf.maxOf { abs(it.toInt()) } / 32767.0
        assertTrue("peak $peak", peak <= SignalSynth.MAX_AMPLITUDE + 1e-3)
    }

    @Test
    fun zeroGainIsSilent() {
        val buf = render(SoundConfig(masterVolume = 1.0), gain = 0.0)
        assertTrue(buf.all { it.toInt() == 0 })
    }

    @Test
    fun isochronicPulsesAtBeatRate() {
        val buf = render(SoundConfig(toneMode = ToneMode.ISOCHRONIC, carrierHz = 300.0, beatHz = 5.0, masterVolume = 1.0))
        val left = channel(buf, 0)
        // Count "on" bursts: windows of 10 ms with energy.
        val win = rate / 100
        var bursts = 0
        var wasOn = false
        for (w in 0 until left.size / win) {
            val e = (0 until win).maxOf { abs(left[w * win + it].toInt()) }
            val on = e > 1000
            if (on && !wasOn) bursts++
            wasOn = on
        }
        assertEquals(5, bursts)
    }

    @Test
    fun noiseAndNatureLayersProduceSound() {
        NoiseType.values().filter { it != NoiseType.NONE }.forEach { n ->
            val buf = render(SoundConfig(toneMode = ToneMode.OFF, noiseType = n, noiseVolume = 1.0, masterVolume = 1.0))
            assertTrue("$n silent", buf.any { abs(it.toInt()) > 500 })
        }
        NatureSound.values().filter { it != NatureSound.NONE }.forEach { n ->
            val buf = render(SoundConfig(toneMode = ToneMode.OFF, nature = n, natureVolume = 1.0, masterVolume = 1.0), 3)
            assertTrue("$n silent", buf.any { abs(it.toInt()) > 300 })
        }
    }

    @Test
    fun validationClampsUnsafeValues() {
        val v = SoundConfig(carrierHz = 5000.0, beatHz = 100.0, masterVolume = 5.0).validated()
        assertEquals(SignalSynth.MAX_CARRIER, v.carrierHz, 0.0)
        assertEquals(SignalSynth.MAX_BEAT, v.beatHz, 0.0)
        assertEquals(1.0, v.masterVolume, 0.0)
    }

    @Test
    fun thereAreMoreThanThirtyProgrammesWithUniqueIds() {
        assertTrue(Presets.all.size >= 30)
        assertEquals(Presets.all.size, Presets.all.map { it.id }.toSet().size)
        Presets.goals.forEach { assertTrue(it.presetId, Presets.byId(it.presetId) != null) }
    }
}
