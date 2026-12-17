package com.mindwave.pro.wellness

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/** Offline text-to-speech narrator using the device's built-in TTS engine. */
class Narrator(context: Context) : TextToSpeech.OnInitListener {

    @Volatile
    var ready = false
        private set

    private val pending = ConcurrentHashMap<String, CancellableContinuation<Unit>>()
    private val tts = TextToSpeech(context.applicationContext, this)

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        try {
            val r = tts.setLanguage(Locale.getDefault())
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.ENGLISH)
            }
        } catch (_: Exception) {
        }
        tts.setSpeechRate(0.85f)
        tts.setPitch(0.95f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = finish(utteranceId)

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finish(utteranceId)

            override fun onError(utteranceId: String?, errorCode: Int) = finish(utteranceId)
        })
        ready = true
    }

    private fun finish(id: String?) {
        if (id == null) return
        pending.remove(id)?.resume(Unit)
    }

    /** Speaks [text] and suspends until it has finished (or a reading-time estimate if TTS is unavailable). */
    suspend fun speak(text: String) {
        if (!ready) {
            delay(estimateMs(text))
            return
        }
        val id = UUID.randomUUID().toString()
        suspendCancellableCoroutine { cont ->
            pending[id] = cont
            cont.invokeOnCancellation {
                pending.remove(id)
                try { tts.stop() } catch (_: Exception) {}
            }
            val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
            if (result != TextToSpeech.SUCCESS) {
                pending.remove(id)?.resume(Unit)
            }
        }
    }

    fun stop() {
        try { tts.stop() } catch (_: Exception) {}
    }

    fun shutdown() {
        stop()
        try { tts.shutdown() } catch (_: Exception) {}
    }

    private fun estimateMs(text: String): Long = 600L + text.split(" ").size * 380L
}
