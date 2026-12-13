package com.aicallguard.app

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap

enum class Phase { IDLE, OUTGOING, INCOMING, CONNECTING, ACTIVE }

object CallState {
    var phase by mutableStateOf(Phase.IDLE)
    var peerId by mutableStateOf("")
    var peerName by mutableStateOf("")
    var info by mutableStateOf("")
    var muted by mutableStateOf(false)
    var speaker by mutableStateOf(false)
    var aiHandling by mutableStateOf(false)
    var ownerRinging by mutableStateOf(false)
    var startedAt by mutableStateOf(0L)

    var onHold by mutableStateOf(false)
    var remoteHold by mutableStateOf(false)
    var recording by mutableStateOf(false)
    var remoteRecording by mutableStateOf(false)
    var note by mutableStateOf("")

    // video
    var isVideo by mutableStateOf(false)
    var cameraOn by mutableStateOf(true)
    var frontCamera by mutableStateOf(true)
    var remoteFrame by mutableStateOf<ImageBitmap?>(null)
    var localFrame by mutableStateOf<ImageBitmap?>(null)

    // "busy" / "no answer" ki announcement chal rahi hai
    var announcing by mutableStateOf(false)

    val log = mutableStateListOf<String>()

    fun addLog(s: String) {
        Handler(Looper.getMainLooper()).post {
            log.add(0, s)
            if (log.size > 60) log.removeAt(log.lastIndex)
        }
    }
}

object ServiceState {
    var listening by mutableStateOf(false)
}
