package com.mindwave.pro.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real-time audio engine. Generates stereo PCM with [SignalSynth] on a background thread
 * and streams it to an [AudioTrack]. Supports live parameter changes, pause/resume,
 * fade-in, fade-out, beat sweeps and an automatic stop timer.
 */
class AudioEngine {

    data class State(
        val playing: Boolean = false,
        val paused: Boolean = false,
        val label: String = "",
        val elapsedSec: Int = 0,
        val totalSec: Int = 0,
        val currentBeatHz: Double = 0.0,
        val config: SoundConfig = SoundConfig()
    )

    private val sampleRate = 44100
    private val bufferFrames = 1024

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Latest output samples (normalised) for the waveform visualiser. */
    @Volatile
    var waveform: FloatArray = FloatArray(128)
        private set

    @Volatile
    private var config: SoundConfig = SoundConfig()

    @Volatile
    private var running = false

    @Volatile
    private var paused = false

    @Volatile
    private var stopRequested = false

    /** Safety ceiling for master volume (0..1), set from user settings. */
    @Volatile
    var maxMasterVolume: Double = 0.6

    private var worker: Thread? = null

    @Volatile
    private var generation = 0

    /** Called on the audio thread when a session ends: label, config, listened seconds. */
    var onSessionFinished: ((String, SoundConfig, Int) -> Unit)? = null

    private fun safe(cfg: SoundConfig): SoundConfig {
        val v = cfg.validated()
        return v.copy(masterVolume = minOf(v.masterVolume, maxMasterVolume))
    }

    @Synchronized
    fun start(cfg: SoundConfig, label: String) {
        stopImmediately()
        config = safe(cfg)
        generation += 1
        val gen = generation
        running = true
        paused = false
        stopRequested = false
        val totalSec = config.durationMinutes * 60
        _state.value = State(
            playing = true,
            label = label,
            totalSec = totalSec,
            currentBeatHz = config.beatHz,
            config = config
        )
        val t = Thread({ runLoop(label, gen) }, "MindWaveAudio")
        t.priority = Thread.MAX_PRIORITY
        worker = t
        t.start()
    }

    /** Apply new settings to the running session without restarting it. */
    fun update(cfg: SoundConfig) {
        if (!running) return
        val keepDuration = config.durationMinutes
        config = safe(cfg).copy(durationMinutes = keepDuration)
        _state.value = _state.value.copy(config = config)
    }

    fun pause() {
        if (running) {
            paused = true
            _state.value = _state.value.copy(paused = true)
        }
    }

    fun resume() {
        if (running) {
            paused = false
            _state.value = _state.value.copy(paused = false)
        }
    }

    /** Stop with a short fade-out (finishes within ~2 seconds). */
    fun stop() {
        if (running) {
            paused = false
            stopRequested = true
        }
    }

    @Synchronized
    fun stopImmediately() {
        generation += 1
        running = false
        val w = worker
        worker = null
        if (w != null && w != Thread.currentThread()) {
            try {
                w.join(1500)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }
        _state.value = _state.value.copy(playing = false, paused = false)
    }

    private fun buildTrack(): AudioTrack {
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuffer, bufferFrames * 4 * 4))
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
    }

    private fun runLoop(label: String, gen: Int) {
        val synth = SignalSynth(sampleRate, System.nanoTime())
        val buffer = ShortArray(bufferFrames * 2)
        val visual = FloatArray(128)
        var track: AudioTrack? = null
        var framesWritten = 0L
        var trackPaused = false
        var fadeOutTotal = 0L
        var fadeOutLeft = -1L
        var lastPublished = -1L

        try {
            track = buildTrack()
            track.play()

            while (running && gen == generation) {
                if (paused) {
                    if (!trackPaused) {
                        track.pause()
                        trackPaused = true
                    }
                    Thread.sleep(40)
                    continue
                } else if (trackPaused) {
                    track.play()
                    trackPaused = false
                }

                val cfg = config
                val totalFrames = cfg.durationMinutes * 60L * sampleRate
                val fadeFrames = cfg.fadeSeconds * sampleRate.toLong()

                // Start fade-out: user stop (short) or end of timer (configured fade).
                if (fadeOutLeft < 0) {
                    if (stopRequested) {
                        fadeOutTotal = minOf(2L * sampleRate, maxOf(fadeFrames, sampleRate / 4L))
                        fadeOutLeft = fadeOutTotal
                    } else if (totalFrames > 0 && framesWritten >= totalFrames - fadeFrames) {
                        fadeOutTotal = maxOf(1L, totalFrames - framesWritten)
                        fadeOutLeft = fadeOutTotal
                    }
                }

                // Beat (with optional sweep across the session).
                val sweepTo = cfg.sweepToBeatHz
                val beat = if (sweepTo != null && totalFrames > 0) {
                    val p = (framesWritten.toDouble() / totalFrames).coerceIn(0.0, 1.0)
                    cfg.beatHz + (sweepTo - cfg.beatHz) * p
                } else cfg.beatHz

                fun fadeInGain(f: Long): Double =
                    if (fadeFrames <= 0) 1.0 else (f.toDouble() / fadeFrames).coerceIn(0.0, 1.0)

                fun fadeOutGain(left: Long): Double =
                    if (fadeOutLeft < 0) 1.0 else (left.toDouble() / fadeOutTotal).coerceIn(0.0, 1.0)

                val g0 = cfg.masterVolume * fadeInGain(framesWritten) * fadeOutGain(fadeOutLeft)
                val nextLeft = if (fadeOutLeft < 0) -1L else maxOf(0L, fadeOutLeft - bufferFrames)
                val g1 = cfg.masterVolume * fadeInGain(framesWritten + bufferFrames) *
                    (if (fadeOutLeft < 0) 1.0 else (nextLeft.toDouble() / fadeOutTotal).coerceIn(0.0, 1.0))

                synth.render(buffer, bufferFrames, cfg, beat, g0, g1, visual)
                waveform = visual.copyOf()
                track.write(buffer, 0, buffer.size)
                framesWritten += bufferFrames

                if (fadeOutLeft >= 0) {
                    fadeOutLeft = nextLeft
                    if (fadeOutLeft <= 0L) break
                }

                val elapsed = framesWritten / sampleRate
                if (elapsed != lastPublished) {
                    lastPublished = elapsed
                    _state.value = _state.value.copy(
                        elapsedSec = elapsed.toInt(),
                        currentBeatHz = beat
                    )
                }
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: Exception) {
            // Audio device errors: end the session cleanly.
        } finally {
            try {
                track?.pause()
                track?.flush()
                track?.stop()
            } catch (_: Exception) {
            }
            track?.release()
            val seconds = (framesWritten / sampleRate).toInt()
            val finalCfg = config
            if (gen == generation) {
                running = false
                paused = false
                stopRequested = false
                waveform = FloatArray(128)
                _state.value = _state.value.copy(playing = false, paused = false)
            }
            try {
                onSessionFinished?.invoke(label, finalCfg, seconds)
            } catch (_: Exception) {
            }
        }
    }
}
