package com.aicallguard.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Asli phone jaisi "vyast hai" announcement.
 * res/raw/ann_busy.wav aur ann_noanswer.wav mil jaayein to wahi bajti hain
 * (company jaisi awaaz + music). Na milein to phone ki apni awaaz se bolta hai.
 */
object Announcer {
    private val main = Handler(Looper.getMainLooper())
    private var mp: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    @Volatile private var finished = true

    private val FALLBACK = mapOf(
        "busy" to "आपके द्वारा डायल किया गया नंबर अभी व्यस्त है। कृपया कुछ समय बाद प्रयास करें।",
        "noanswer" to "आप जिस व्यक्ति से संपर्क करना चाहते हैं, वे अभी व्यस्त हैं और कॉल का उत्तर नहीं दे रहे हैं। " +
            "कृपया कुछ समय बाद प्रयास करें।"
    )

    @Suppress("DEPRECATION")
    private fun route(ctx: Context, on: Boolean) {
        try {
            val am = ctx.getSystemService(AudioManager::class.java)
            am.mode = if (on) AudioManager.MODE_IN_COMMUNICATION else AudioManager.MODE_NORMAL
            am.isSpeakerphoneOn = false
        } catch (_: Exception) {
        }
    }

    fun play(ctx: Context, kind: String, onDone: () -> Unit) {
        stop(ctx)
        finished = false
        val done: () -> Unit = {
            if (!finished) {
                finished = true
                route(ctx, false)
                main.post { onDone() }
            }
        }
        route(ctx, true)

        val id = ctx.resources.getIdentifier("ann_$kind", "raw", ctx.packageName)
        if (id != 0) {
            try {
                val afd = ctx.resources.openRawResourceFd(id)
                val p = MediaPlayer()
                p.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                p.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                p.setOnCompletionListener { done() }
                p.setOnErrorListener { _, _, _ -> done(); true }
                p.prepare()
                p.start()
                mp = p
                return
            } catch (e: Exception) {
                try { mp?.release() } catch (_: Exception) {}
                mp = null
            }
        }

        // audio file nahi mili: phone ki apni awaaz
        val text = FALLBACK[kind] ?: FALLBACK["busy"]!!
        var t: TextToSpeech? = null
        t = TextToSpeech(ctx.applicationContext) { st ->
            if (st == TextToSpeech.SUCCESS && !finished) {
                t?.language = Locale("hi", "IN")
                t?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                t?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        done()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        done()
                    }
                })
                t?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ann")
            } else {
                done()
            }
        }
        tts = t
    }

    fun stop(ctx: Context) {
        finished = true
        try { mp?.stop() } catch (_: Exception) {}
        try { mp?.release() } catch (_: Exception) {}
        mp = null
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        route(ctx, false)
    }
}
