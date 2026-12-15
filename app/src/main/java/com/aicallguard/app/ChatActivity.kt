package com.aicallguard.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class CallActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lightEdge()
        Sounds.init(this)
        handleAction(intent)
        setContent { GuardTheme { CallScreen(onClose = { finish() }) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAction(intent)
    }

    /** Banner ka hara button dabane par call yahin se uthti hai. */
    private fun handleAction(i: Intent?) {
        if (i?.getStringExtra(Notifier.EXTRA_ACT) == "answer") {
            i.removeExtra(Notifier.EXTRA_ACT)
            when {
                CallState.phase == Phase.INCOMING -> CallManager.acceptCall(false)
                CallState.ownerRinging -> CallManager.takeOver()
            }
            Notifier.cancelIncoming(this)
        }
    }
}

@Composable
private fun ActionBtn(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color = Accent,
    labelColor: Color = Muted,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RoundIcon(
            icon = icon,
            bg = if (active) activeColor else Chip,
            boxSize = 58.dp,
            tint = if (active) Color.White else Ink,
            onClick = {
                Sounds.play(Sounds.S.TAP)
                onClick()
            }
        )
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 11.sp, color = labelColor)
    }
}

@Composable
private fun VideoStage(label: String, timer: String) {
    Box(Modifier.fillMaxSize().background(Color(0xFF0B0F14))) {
        val rf = CallState.remoteFrame
        if (rf != null) {
            Image(
                bitmap = rf, contentDescription = null, contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(label, 96.dp)
                Spacer(Modifier.height(12.dp))
                Text("वीडियो जुड़ रहा है…", color = Color.White.copy(alpha = 0.7f))
            }
        }
        Column(
            Modifier.align(Alignment.TopStart).statusBarsPadding().padding(16.dp)
        ) {
            Text(label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(timer, color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
            if (CallState.remoteHold) Notice(Icons.Rounded.Pause, "सामने वाले ने होल्ड पर रखा है", Amber)
        }
        val lf = CallState.localFrame
        if (lf != null && CallState.cameraOn) {
            Image(
                bitmap = lf, contentDescription = null, contentScale = ContentScale.Crop,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .size(width = 100.dp, height = 140.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .graphicsLayer { scaleX = if (CallState.frontCamera) -1f else 1f }
            )
        }
    }
}

@Composable
fun CallScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx.findActivity() as? ComponentActivity
    val phase = CallState.phase
    val ringingOwner = CallState.aiHandling && CallState.ownerRinging
    val videoLive = CallState.isVideo && phase == Phase.ACTIVE && !CallState.aiHandling
    var showPad by remember { mutableStateOf(false) }
    var showNote by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    var prev by remember { mutableStateOf(phase) }

    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (!ok) {
            CallState.cameraOn = false
            CallState.info = "कैमरे की permission नहीं मिली"
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    LaunchedEffect(phase) {
        if (phase == Phase.IDLE) onClose()
        if (phase == Phase.ACTIVE && prev != Phase.ACTIVE) Sounds.play(Sounds.S.CALL_CONNECT)
        if (phase == Phase.IDLE && prev != Phase.IDLE) Sounds.play(Sounds.S.CALL_END)
        prev = phase
    }
    // Ring ("tu... tu...") jab tak announcement shuru na ho
    LaunchedEffect(phase == Phase.OUTGOING) {
        while (CallState.phase == Phase.OUTGOING && !CallState.announcing) {
            Sounds.play(Sounds.S.RINGBACK)
            delay(4000)
        }
    }
    // Video call mein speaker pehle se ON
    LaunchedEffect(videoLive) {
        if (videoLive && !CallState.speaker) CallManager.toggleSpeaker()
    }
    // Camera chalu / band / badlo
    LaunchedEffect(videoLive, CallState.cameraOn, CallState.frontCamera) {
        val act = activity
        if (act != null && videoLive && CallState.cameraOn) {
            if (ContextCompat.checkSelfPermission(act, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED
            ) {
                VideoCapture.start(act, CallState.frontCamera) { b, bmp -> CallManager.sendVideoFrame(b, bmp) }
            } else {
                camPerm.launch(Manifest.permission.CAMERA)
            }
        } else {
            VideoCapture.stop()
        }
    }
    DisposableEffect(Unit) { onDispose { VideoCapture.stop() } }

    val secs = if (CallState.startedAt > 0) ((now - CallState.startedAt) / 1000).toInt() else 0
    val timer = "%02d:%02d".format(secs / 60, secs % 60)
    val status = when {
        phase == Phase.OUTGOING ->
            if (CallState.isVideo) "वीडियो कॉल लगाई जा रही है…" else "कॉल लगाई जा रही है…"
        phase == Phase.INCOMING ->
            if (CallState.isVideo) "आपको वीडियो कॉल आ रही है" else "आपको कॉल आ रही है"
        phase == Phase.CONNECTING -> "कनेक्ट हो रहा है…"
        ringingOwner -> "कोड सही — लाइन पर है"
        phase == Phase.ACTIVE && CallState.aiHandling -> "AI असिस्टेंट बात कर रहा है • $timer"
        phase == Phase.ACTIVE -> timer
        else -> ""
    }
    val label = if (CallState.peerName.isNotBlank()) CallState.peerName else CallState.peerId
    val humanActive = phase == Phase.ACTIVE && !CallState.aiHandling

    if (videoLive) {
        Box(Modifier.fillMaxSize()) {
            VideoStage(label, timer)
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (CallState.info.isNotBlank()) {
                    Text(CallState.info, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    Spacer(Modifier.height(8.dp))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ActionBtn(
                        if (CallState.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        "म्यूट", CallState.muted, labelColor = Color.White
                    ) { CallManager.toggleMute() }
                    ActionBtn(
                        Icons.Rounded.VolumeUp, "स्पीकर", CallState.speaker, labelColor = Color.White
                    ) { CallManager.toggleSpeaker() }
                    ActionBtn(
                        if (CallState.cameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        "कैमरा", !CallState.cameraOn, Danger, Color.White
                    ) { CallManager.toggleCamera() }
                    ActionBtn(
                        Icons.Rounded.FlipCameraAndroid, "पलटो", false, labelColor = Color.White
                    ) { CallManager.flipCamera() }
                }
                Spacer(Modifier.height(16.dp))
                RoundIcon(Icons.Rounded.CallEnd, Danger, 72.dp) { CallManager.hangup() }
            }
        }
    } else {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFD9F2EE), Bg)))
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(24.dp))
                    Box(
                        Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Accent, Violet))),
                        contentAlignment = Alignment.Center
                    ) {
                        if (CallState.aiHandling) {
                            Icon(Icons.Rounded.SmartToy, null, tint = Color.White, modifier = Modifier.size(56.dp))
                        } else {
                            Text(
                                label.take(1).ifEmpty { "?" }, fontSize = 44.sp,
                                fontWeight = FontWeight.Bold, color = Color.White
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(label, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Ink)
                    if (CallState.peerName.isNotBlank()) {
                        Text(CallState.peerId, color = Muted, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(status, color = Accent, fontSize = 16.sp, textAlign = TextAlign.Center)
                    if (CallState.info.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(CallState.info, color = Muted, textAlign = TextAlign.Center)
                    }
                    if (CallState.remoteHold) Notice(Icons.Rounded.Pause, "सामने वाले ने आपको होल्ड पर रखा है", Amber)
                    if (CallState.onHold) Notice(Icons.Rounded.Pause, "आपने कॉल होल्ड पर रखी है", Amber)
                    if (CallState.recording) Notice(Icons.Rounded.FiberManualRecord, "रिकॉर्डिंग चालू", Danger)
                    if (CallState.remoteRecording) Notice(Icons.Rounded.FiberManualRecord, "सामने वाला कॉल रिकॉर्ड कर रहा है", Danger)

                    if (humanActive && showNote) {
                        Spacer(Modifier.height(16.dp))
                        OutlinedTextField(
                            value = CallState.note,
                            onValueChange = { CallState.note = it },
                            label = { Text("कॉल का नोट (कॉल खत्म होने पर सेव होगा)") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            colors = fieldColors()
                        )
                    }

                    if (humanActive && showPad) {
                        Spacer(Modifier.height(16.dp))
                        listOf(
                            listOf('1', '2', '3'), listOf('4', '5', '6'),
                            listOf('7', '8', '9'), listOf('*', '0', '#')
                        ).forEach { row ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                row.forEach { k ->
                                    Box(
                                        Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(Chip)
                                            .clickable {
                                                Sounds.dtmf(k)
                                                CallManager.sendDigit(k)
                                            },
                                        contentAlignment = Alignment.Center
                                    ) { Text(k.toString(), fontSize = 22.sp, color = Ink) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                when {
                    phase == Phase.INCOMING -> Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        RoundIcon(Icons.Rounded.CallEnd, Danger, 76.dp) { CallManager.decline() }
                        RoundIcon(
                            if (CallState.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                            Green, 76.dp
                        ) { CallManager.acceptCall(false) }
                    }

                    ringingOwner -> Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        RoundIcon(Icons.Rounded.CallEnd, Danger, 76.dp) { CallManager.hangup() }
                        RoundIcon(Icons.Rounded.Call, Green, 76.dp) { CallManager.takeOver() }
                    }

                    humanActive -> Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            ActionBtn(
                                if (CallState.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                                "म्यूट", CallState.muted
                            ) { CallManager.toggleMute() }
                            ActionBtn(Icons.Rounded.VolumeUp, "स्पीकर", CallState.speaker) { CallManager.toggleSpeaker() }
                            ActionBtn(
                                if (CallState.onHold) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                "होल्ड", CallState.onHold, Amber
                            ) { CallManager.toggleHold() }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            ActionBtn(Icons.Rounded.FiberManualRecord, "रिकॉर्ड", CallState.recording, Danger) {
                                CallManager.toggleRecord()
                            }
                            ActionBtn(Icons.Rounded.Dialpad, "कीपैड", showPad) { showPad = !showPad }
                            ActionBtn(Icons.Rounded.EditNote, "नोट", showNote) { showNote = !showNote }
                        }
                        Spacer(Modifier.height(18.dp))
                        RoundIcon(Icons.Rounded.CallEnd, Danger, 72.dp) { CallManager.hangup() }
                    }

                    else -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        RoundIcon(Icons.Rounded.CallEnd, Danger, 76.dp) { CallManager.hangup() }
                    }
                }
            }
        }
    }
}
