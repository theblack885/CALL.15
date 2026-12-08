package com.aicallguard.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Bundle
import android.util.Base64
import android.widget.MediaController
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ChatActivity : ComponentActivity() {
    private var peer = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Sounds.init(this)
        ChatRepo.start(this)
        AppLock.init(this)
        peer = intent.getStringExtra("peer") ?: ""
        if (peer.isBlank()) {
            finish()
            return
        }
        setContent { GuardTheme { LockGate(this) { ChatScreen(peer) { finish() } } } }
    }

    override fun onStart() {
        super.onStart()
        AppLock.onStart(this)
    }

    override fun onStop() {
        super.onStop()
        AppLock.onStop()
    }

    override fun onResume() {
        super.onResume()
        ChatRepo.activePeer = peer
        ChatRepo.markRead(peer)
        Notifier.cancelMessage(this, peer)
    }

    override fun onPause() {
        super.onPause()
        ChatRepo.activePeer = ""
    }
}

private fun decodeThumb(b64: String): ImageBitmap? = try {
    if (b64.isBlank()) null else {
        val b = Base64.decode(b64, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap()
    }
} catch (e: Exception) {
    null
}

private fun fmtSize(n: Long): String = when {
    n >= 1024 * 1024 -> "%.1f MB".format(n / 1024.0 / 1024.0)
    n >= 1024 -> "${n / 1024} KB"
    else -> "$n B"
}

private fun fmtDur(ms: Long): String {
    val s = (ms / 1000).toInt()
    return "%d:%02d".format(s / 60, s % 60)
}

private fun openFile(ctx: Context, m: Msg) {
    ChatRepo.fetchFile(m) { f ->
        if (f == null) return@fetchFile
        try {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
            ctx.startActivity(
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, m.mime.ifBlank { "*/*" })
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            Toast.makeText(ctx, "इस फ़ाइल को खोलने वाला ऐप नहीं मिला", Toast.LENGTH_LONG).show()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(peer: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val me = remember { Prefs.myId(ctx) }
    @Suppress("UNUSED_VARIABLE") val tick = ChatRepo.readTick.intValue
    val group = ChatRepo.isGroup(peer)
    val all = ChatRepo.conversation(peer)
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val list = if (query.isBlank()) all else all.filter {
        !it.deleted && (it.text.contains(query, ignoreCase = true) || it.name.contains(query, ignoreCase = true))
    }
    var text by remember { mutableStateOf("") }
    var attachMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<Msg?>(null) }
    var replyTo by remember { mutableStateOf<Msg?>(null) }
    var editing by remember { mutableStateOf<Msg?>(null) }
    var dialog by remember { mutableStateOf("") }   // name, addmember, members, leave
    var dialogText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val title = ChatRepo.title(peer)
    val blocked = !group && Prefs.isBlocked(ctx, peer)

    // ---- voice ----
    val recorder = remember { VoiceRecorder(ctx) }
    var recording by remember { mutableStateOf(false) }
    var recMs by remember { mutableLongStateOf(0L) }
    DisposableEffect(Unit) { onDispose { if (recording) recorder.cancel(); VoicePlayer.stop() } }
    LaunchedEffect(recording) {
        if (recording) {
            val t0 = System.currentTimeMillis()
            while (recording) {
                recMs = System.currentTimeMillis() - t0
                if (recMs >= 120_000) {
                    recorder.stop()?.let { ChatRepo.sendVoice(peer, it.first, it.second) }
                    recording = false
                }
                delay(200)
            }
        }
    }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val pickImg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) ChatRepo.sendUri(peer, u, "image")
    }
    val pickVid = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) ChatRepo.sendUri(peer, u, "video")
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) ChatRepo.sendUri(peer, u, "file")
    }

    LaunchedEffect(list.size) {
        if (list.isNotEmpty() && query.isBlank()) listState.animateScrollToItem(list.lastIndex)
        ChatRepo.markRead(peer)
    }

    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()

    fun sendNow() {
        val e = editing
        if (e != null) {
            ChatRepo.edit(e, text)
            editing = null
        } else {
            ChatRepo.sendText(peer, text, replyTo?.let { ChatRepo.quote(it) } ?: "")
            replyTo = null
        }
        text = ""
    }

    fun startVoice() {
        if (CallState.phase != Phase.IDLE) {
            toast("कॉल के दौरान वॉइस मैसेज नहीं भेज सकते")
            return
        }
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            micPerm.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        if (recorder.start()) {
            recMs = 0L
            recording = true
            Sounds.play(Sounds.S.TAP)
        } else {
            toast("रिकॉर्ड शुरू नहीं हो पाया")
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B1020), Bg)))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // ---- top bar ----
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "back")
                }
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Accent, Violet))),
                    contentAlignment = Alignment.Center
                ) { Text(if (group) "👥" else title.take(1), color = Bg, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(title + if (blocked) "  🚫" else "", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(
                        if (group) "${ChatRepo.members(peer).size} सदस्य" else "ID: $peer",
                        fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f)
                    )
                }
                if (!group) {
                    IconButton(onClick = { startInternetCall(ctx, peer) }) {
                        Icon(Icons.Rounded.Call, contentDescription = "call", tint = Green)
                    }
                }
                Box {
                    IconButton(onClick = { moreMenu = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "more")
                    }
                    DropdownMenu(expanded = moreMenu, onDismissRequest = { moreMenu = false }) {
                        DropdownMenuItem(text = { Text("🔍 चैट में खोजें") }, onClick = {
                            moreMenu = false
                            searching = !searching
                            if (!searching) query = ""
                        })
                        if (group) {
                            DropdownMenuItem(text = { Text("👥 सदस्य देखो") }, onClick = {
                                moreMenu = false
                                dialog = "members"
                            })
                            DropdownMenuItem(text = { Text("➕ सदस्य जोड़ो") }, onClick = {
                                moreMenu = false
                                dialogText = ""
                                dialog = "addmember"
                            })
                            DropdownMenuItem(text = { Text("🚪 ग्रुप छोड़ो") }, onClick = {
                                moreMenu = false
                                dialog = "leave"
                            })
                        } else {
                            DropdownMenuItem(text = { Text("✏️ कॉन्टैक्ट का नाम") }, onClick = {
                                moreMenu = false
                                dialogText = Contacts.nameOrNull(ctx, peer) ?: ""
                                dialog = "name"
                            })
                            DropdownMenuItem(
                                text = { Text(if (blocked) "✅ अनब्लॉक" else "🚫 ब्लॉक करो") },
                                onClick = {
                                    moreMenu = false
                                    Prefs.setBlocked(ctx, peer, !blocked)
                                    ChatRepo.bump()
                                }
                            )
                        }
                    }
                }
            }

            if (searching) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("मैसेज में खोजें") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    colors = fieldColors()
                )
            }

            // ---- messages ----
            if (list.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        if (query.isNotBlank()) "कुछ नहीं मिला" else "अभी कोई मैसेज नहीं।\nपहला मैसेज भेजिए 👋",
                        color = Color.White.copy(alpha = 0.45f), textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(list, key = { it.id }) { m ->
                        Bubble(
                            m = m, mine = m.from == me, showSender = group,
                            onOpen = { msg ->
                                when (msg.type) {
                                    "image", "video" -> viewer = msg
                                    "file" -> openFile(ctx, msg)
                                }
                            },
                            onReply = { replyTo = it; editing = null },
                            onEdit = { editing = it; replyTo = null; text = it.text }
                        )
                    }
                }
            }

            // ---- uploads ----
            ChatRepo.uploads.values.filter { it.peer == peer }.forEach { u ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text("⬆ ${u.name} • ${u.percent}%", fontSize = 12.sp, color = Accent)
                    LinearProgressIndicator(
                        progress = { u.percent / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // ---- reply / edit banner ----
            val banner = editing?.let { "✏️ संपादित कर रहे हैं" } ?: replyTo?.let { "↩ " + ChatRepo.quote(it) }
            if (banner != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(banner, fontSize = 12.sp, maxLines = 2, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        if (editing != null) text = ""
                        editing = null
                        replyTo = null
                    }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, null, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // ---- input bar ----
            if (recording) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        recorder.cancel()
                        recording = false
                    }) { Icon(Icons.Rounded.Close, contentDescription = "cancel", tint = Danger) }
                    Text("🔴 रिकॉर्ड हो रहा है  ${fmtDur(recMs)}", modifier = Modifier.weight(1f), color = Danger)
                    IconButton(onClick = {
                        val r = recorder.stop()
                        recording = false
                        if (r != null) ChatRepo.sendVoice(peer, r.first, r.second)
                        else toast("बहुत छोटा रिकॉर्ड, भेजा नहीं")
                    }) { Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "send", tint = Accent) }
                }
            } else {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        IconButton(onClick = { attachMenu = true }) {
                            Icon(Icons.Rounded.AttachFile, contentDescription = "attach", tint = Accent)
                        }
                        DropdownMenu(expanded = attachMenu, onDismissRequest = { attachMenu = false }) {
                            DropdownMenuItem(text = { Text("🖼  फ़ोटो") }, onClick = {
                                attachMenu = false
                                pickImg.launch("image/*")
                            })
                            DropdownMenuItem(text = { Text("🎥  वीडियो (8 MB तक)") }, onClick = {
                                attachMenu = false
                                pickVid.launch("video/*")
                            })
                            DropdownMenuItem(text = { Text("📎  फ़ाइल (8 MB तक)") }, onClick = {
                                attachMenu = false
                                pickFile.launch("*/*")
                            })
                        }
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        placeholder = { Text("मैसेज लिखिए") },
                        modifier = Modifier.weight(1f),
                        maxLines = 4,
                        shape = RoundedCornerShape(26.dp),
                        colors = fieldColors()
                    )
                    if (text.isBlank() && editing == null) {
                        IconButton(onClick = { startVoice() }) {
                            Icon(Icons.Rounded.Mic, contentDescription = "voice", tint = Accent)
                        }
                    } else {
                        IconButton(onClick = { sendNow() }, enabled = text.isNotBlank()) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send, contentDescription = "send",
                                tint = if (text.isNotBlank()) Accent else Color.White.copy(alpha = 0.3f)
                            )
                        }
                    }
                }
            }
        }

        viewer?.let { MediaViewer(it) { viewer = null } }
    }

    // ---- dialogs ----
    when (dialog) {
        "name" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("कॉन्टैक्ट का नाम") },
            text = {
                OutlinedTextField(
                    value = dialogText, onValueChange = { dialogText = it },
                    label = { Text("नाम") }, singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Prefs.setContact(ctx, peer, dialogText)
                    dialog = ""
                    ChatRepo.bump()
                }) { Text("सेव") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("रद्द") } }
        )
        "addmember" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("सदस्य की ID") },
            text = {
                OutlinedTextField(
                    value = dialogText,
                    onValueChange = { dialogText = it.filter { c -> c.isDigit() }.take(12) },
                    label = { Text("ID") }, singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (dialogText.length >= 4) {
                        ChatRepo.addMember(peer, dialogText)
                        dialog = ""
                    }
                }) { Text("जोड़ो") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("रद्द") } }
        )
        "members" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("सदस्य") },
            text = {
                Column {
                    ChatRepo.members(peer).forEach {
                        Text("• " + Contacts.display(ctx, it) + if (it == me) "  (आप)" else "")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = "" }) { Text("ठीक है") } }
        )
        "leave" -> AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("ग्रुप छोड़ें?") },
            text = { Text("आपको इस ग्रुप के नए मैसेज नहीं आएँगे।") },
            confirmButton = {
                TextButton(onClick = {
                    ChatRepo.leaveGroup(peer)
                    dialog = ""
                    onBack()
                }) { Text("छोड़ो", color = Danger) }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("रद्द") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Bubble(
    m: Msg,
    mine: Boolean,
    showSender: Boolean,
    onOpen: (Msg) -> Unit,
    onReply: (Msg) -> Unit,
    onEdit: (Msg) -> Unit
) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(
        topStart = 18.dp, topEnd = 18.dp,
        bottomStart = if (mine) 18.dp else 4.dp, bottomEnd = if (mine) 4.dp else 18.dp
    )
    val fg = if (mine) Bg else Color.White
    val time = remember(m.ts) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(m.ts)) }

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            Modifier
                .widthIn(max = 290.dp)
                .clip(shape)
                .background(if (mine) Accent else Color.White.copy(alpha = 0.09f))
                .combinedClickable(
                    onClick = { if (!m.deleted) onOpen(m) },
                    onLongClick = { menu = true }
                )
                .padding(8.dp)
        ) {
            if (m.deleted) {
                Text(
                    "🚫 यह मैसेज हटा दिया गया", color = fg.copy(alpha = 0.7f),
                    fontStyle = FontStyle.Italic, fontSize = 14.sp
                )
            } else {
                if (showSender && !mine) {
                    Text(
                        Contacts.display(ctx, m.from, m.fromName),
                        color = Accent, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                if (m.reply.isNotBlank()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(fg.copy(alpha = 0.12f))
                            .padding(6.dp)
                    ) { Text(m.reply, fontSize = 12.sp, color = fg.copy(alpha = 0.8f), maxLines = 2) }
                }
                when (m.type) {
                    "image", "video" -> {
                        val bmp = remember(m.id) { decodeThumb(m.thumb) }
                        Box(
                            Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bmp != null) {
                                Image(bmp, contentDescription = null, contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize())
                            } else {
                                Text(if (m.type == "image") "🖼 फ़ोटो" else "🎥 वीडियो", color = Color.White)
                            }
                            if (m.type == "video") {
                                Box(
                                    Modifier.size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(32.dp)) }
                            }
                        }
                        Text(
                            "${m.name} • ${fmtSize(m.size)}", color = fg.copy(alpha = 0.7f),
                            fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    "voice" -> {
                        val playing = VoicePlayer.playingId == m.id
                        val prog = if (playing && m.dur > 0)
                            (VoicePlayer.position.toFloat() / m.dur).coerceIn(0f, 1f) else 0f
                        Row(Modifier.width(210.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { VoicePlayer.toggle(m) }) {
                                Icon(
                                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "play", tint = fg
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                LinearProgressIndicator(
                                    progress = { prog },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = fg, trackColor = fg.copy(alpha = 0.25f)
                                )
                                Text(
                                    "🎤 " + fmtDur(m.dur), fontSize = 11.sp,
                                    color = fg.copy(alpha = 0.7f), modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                    "file" -> Row(
                        Modifier.padding(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Description, null, tint = fg, modifier = Modifier.size(34.dp))
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(m.name, color = fg, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 2)
                            Text(fmtSize(m.size) + " • खोलने के लिए टैप करें", color = fg.copy(alpha = 0.7f), fontSize = 11.sp)
                        }
                    }
                    else -> Text(m.text, color = fg, fontSize = 15.sp)
                }
            }
            Text(
                (if (m.edited && !m.deleted) "संपादित  " else "") + time +
                    if (mine) (if (m.pending) "  🕓" else "  ✓") else "",
                color = fg.copy(alpha = 0.6f), fontSize = 10.sp,
                modifier = Modifier.align(Alignment.End).padding(top = 2.dp)
            )

            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (!m.deleted) {
                    DropdownMenuItem(text = { Text("↩ जवाब दो") }, onClick = {
                        menu = false
                        onReply(m)
                    })
                    if (m.type == "text") {
                        DropdownMenuItem(text = { Text("📋 कॉपी") }, onClick = {
                            menu = false
                            val cm = ctx.getSystemService(ClipboardManager::class.java)
                            cm.setPrimaryClip(ClipData.newPlainText("msg", m.text))
                            Toast.makeText(ctx, "कॉपी हो गया", Toast.LENGTH_SHORT).show()
                        })
                    }
                    if (mine && m.type == "text") {
                        DropdownMenuItem(text = { Text("✏️ संपादित करो") }, onClick = {
                            menu = false
                            onEdit(m)
                        })
                    }
                    if (mine) {
                        DropdownMenuItem(text = { Text("🗑 सबके लिए हटाओ") }, onClick = {
                            menu = false
                            ChatRepo.deleteForAll(m)
                        })
                    }
                }
                DropdownMenuItem(text = { Text("🗑 सिर्फ़ मेरे लिए हटाओ") }, onClick = {
                    menu = false
                    ChatRepo.deleteForMe(m)
                })
            }
        }
    }
}

@Composable
fun MediaViewer(m: Msg, onClose: () -> Unit) {
    var file by remember { mutableStateOf<File?>(null) }
    var failed by remember { mutableStateOf(false) }

    LaunchedEffect(m.id) {
        ChatRepo.fetchFile(m) { f -> if (f == null) failed = true else file = f }
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f)),
            contentAlignment = Alignment.Center
        ) {
            val f = file
            when {
                failed -> Text("डाउनलोड नहीं हो पाया", color = Color.White)
                f == null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Accent)
                    Spacer(Modifier.height(12.dp))
                    Text("डाउनलोड हो रहा है…", color = Color.White)
                }
                m.type == "image" -> {
                    val bmp = remember(f) { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }
                    if (bmp != null) {
                        Image(bmp, contentDescription = null, contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize())
                    } else Text("फ़ोटो खुली नहीं", color = Color.White)
                }
                else -> AndroidView(
                    factory = { c ->
                        VideoView(c).apply {
                            setVideoPath(f.path)
                            val mc = MediaController(c)
                            mc.setAnchorView(this)
                            setMediaController(mc)
                            setOnPreparedListener { start() }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(320.dp)
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp)
            ) { Icon(Icons.Rounded.Close, contentDescription = "close", tint = Color.White) }
        }
    }
}
