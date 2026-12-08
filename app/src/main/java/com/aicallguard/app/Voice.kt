package com.aicallguard.app

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

class VoiceRecorder(private val ctx: Context) {
    private var rec: MediaRecorder? = null
    private var file: File? = null
    private var startedAt = 0L

    @Suppress("DEPRECATION")
    private fun newRecorder(): MediaRecorder =
        if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else MediaRecorder()

    fun start(): Boolean {
        return try {
            val f = File(ctx.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            val r = newRecorder()
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            r.setAudioSamplingRate(22050)
            r.setAudioEncodingBitRate(48000)
            r.setMaxDuration(120_000)
            r.setOutputFile(f.absolutePath)
            r.prepare()
            r.start()
            rec = r
            file = f
            startedAt = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            cleanup()
            false
        }
    }

    /** File aur lambai (ms) lautata hai; bahut chhoti ho to null. */
    fun stop(): Pair<File, Long>? {
        val r = rec ?: return null
        val dur = System.currentTimeMillis() - startedAt
        return try {
            r.stop()
            r.release()
            rec = null
            val f = file
            file = null
            if (f != null && dur >= 700) f to dur else {
                f?.delete()
                null
            }
        } catch (e: Exception) {
            cleanup()
            null
        }
    }

    fun cancel() {
        try { rec?.stop() } catch (_: Exception) {}
        cleanup()
    }

    private fun cleanup() {
        try { rec?.release() } catch (_: Exception) {}
        rec = null
        try { file?.delete() } catch (_: Exception) {}
        file = null
    }
}

object VoicePlayer {
    var playingId by mutableStateOf("")
    var position by mutableIntStateOf(0)
    private var mp: MediaPlayer? = null
    private val h = Handler(Looper.getMainLooper())

    fun toggle(m: Msg) {
        if (playingId == m.id) {
            stop()
            return
        }
        stop()
        ChatRepo.fetchFile(m) { f ->
            if (f == null) return@fetchFile
            try {
                val p = MediaPlayer()
                p.setDataSource(f.path)
                p.prepare()
                p.setOnCompletionListener { stop() }
                p.start()
                mp = p
                playingId = m.id
                tick()
            } catch (e: Exception) {
                stop()
            }
        }
    }

    private fun tick() {
        val p = mp ?: return
        position = try { p.currentPosition } catch (e: Exception) { 0 }
        h.postDelayed({ if (mp === p) tick() }, 200)
    }

    fun stop() {
        try { mp?.release() } catch (_: Exception) {}
        mp = null
        playingId = ""
        position = 0
    }
}
