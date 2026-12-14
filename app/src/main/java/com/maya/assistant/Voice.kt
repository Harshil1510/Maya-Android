package com.maya.assistant

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/** Maya's voice (Android Text-to-Speech). */
object Voice {
    private var tts: TextToSpeech? = null
    private var ready = false
    private val pending = mutableListOf<String>()
    private val queued = AtomicInteger(0)
    @Volatile private var lastSayAt = 0L

    private fun dec() { queued.updateAndGet { if (it > 0) it - 1 else 0 } }

    fun init(ctx: Context) {
        if (tts != null) return
        tts = TextToSpeech(ctx.applicationContext) { status ->
            val engine = tts
            if (status == TextToSpeech.SUCCESS && engine != null) {
                val r = engine.setLanguage(Locale("en", "IN"))
                if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
                engine.setPitch(1.1f)
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { dec() }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { dec() }
                })
                synchronized(pending) {
                    ready = true
                    pending.forEach { speakNow(engine, it) }
                    pending.clear()
                }
            }
        }
    }

    fun say(text: String) {
        lastSayAt = System.currentTimeMillis()
        queued.incrementAndGet()
        synchronized(pending) {
            val e = tts
            if (ready && e != null) speakNow(e, text) else pending.add(text)
        }
    }

    private fun speakNow(e: TextToSpeech, text: String) {
        val rc = e.speak(text, TextToSpeech.QUEUE_ADD, null, "maya-" + System.nanoTime())
        if (rc != TextToSpeech.SUCCESS) dec()
    }

    /** True while Maya is talking, so the microphone does not hear her own voice. */
    fun isSpeaking(): Boolean =
        queued.get() > 0 && System.currentTimeMillis() - lastSayAt < 20000

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        ready = false
        queued.set(0)
    }
}
