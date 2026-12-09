package com.aicallguard.app

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lightEdge()
        Notifier.ensureChannels(this)
        Sounds.init(this)
        ChatRepo.start(this)
        AppLock.init(this)
        setContent { GuardTheme { LockGate(this) { AppRoot() } } }
    }

    override fun onStart() {
        super.onStart()
        AppLock.onStart(this)
    }

    override fun onStop() {
        super.onStop()
        AppLock.onStop()
    }
}

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        val p = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT >= 31) p.add(Manifest.permission.BLUETOOTH_CONNECT)
        permLauncher.launch(p.toTypedArray())
        if (Prefs.listenOn(ctx) && !ServiceState.listening) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, ListenService::class.java))
            } catch (_: Exception) {
            }
        }
        if (Prefs.btListenOn(ctx) && !BtState.listening) {
            try {
                ContextCompat.startForegroundService(ctx, Intent(ctx, BtListenService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    val s = Nav.current
    BackHandler(enabled = s != Screen.HOME) { Nav.back() }

    when (s) {
        Screen.HOME -> HomeScreen()
        Screen.DIAL -> DialScreen()
        Screen.CHATS -> ChatsScreen()
        Screen.GROUPS -> GroupsScreen()
        Screen.CONTACTS -> ContactsScreen()
        Screen.AI -> AiScreen()
        Screen.HISTORY -> HistoryScreen()
        Screen.NOTES -> NotesScreen()
        Screen.BLUETOOTH -> BluetoothScreen()
        Screen.SETTINGS -> SettingsScreen()
    }
}

private data class Dept(
    val screen: Screen,
    val title: String,
    val sub: String,
    val icon: ImageVector,
    val colors: List<Color>
)

private val DEPTS = listOf(
    Dept(Screen.DIAL, "डायल", "ID या नंबर पर कॉल", Icons.Rounded.Dialpad,
        listOf(Color(0xFF0F9D8A), Color(0xFF34D3B8))),
    Dept(Screen.CHATS, "चैट", "फ़ोटो, वीडियो, फ़ाइल, आवाज़", Icons.Rounded.Chat,
        listOf(Color(0xFF2563EB), Color(0xFF60A5FA))),
    Dept(Screen.GROUPS, "ग्रुप", "कई लोगों से एक साथ", Icons.Rounded.Groups,
        listOf(Color(0xFF7C3AED), Color(0xFFA78BFA))),
    Dept(Screen.CONTACTS, "कॉन्टैक्ट", "नाम, ब्लॉक, कॉल", Icons.Rounded.Contacts,
        listOf(Color(0xFFEA580C), Color(0xFFFB923C))),
    Dept(Screen.AI, "AI असिस्टेंट", "कॉल उठाए, कोड जाँचे", Icons.Rounded.SmartToy,
        listOf(Color(0xFF0891B2), Color(0xFF22D3EE))),
    Dept(Screen.HISTORY, "हिस्ट्री", "कॉल और रिकॉर्डिंग", Icons.Rounded.History,
        listOf(Color(0xFF475569), Color(0xFF94A3B8))),
    Dept(Screen.NOTES, "नोट्स", "कॉल के नोट", Icons.Rounded.EditNote,
        listOf(Color(0xFFCA8A04), Color(0xFFFACC15))),
    Dept(Screen.BLUETOOTH, "ब्लूटूथ", "बिना इंटरनेट कॉल", Icons.Rounded.Bluetooth,
        listOf(Color(0xFF1D4ED8), Color(0xFF3B82F6))),
    Dept(Screen.SETTINGS, "सेटिंग", "लॉक, परमिशन", Icons.Rounded.Settings,
        listOf(Color(0xFFBE185D), Color(0xFFF472B6)))
)

@Composable
private fun DeptCard(d: Dept, badge: Int, modifier: Modifier) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .shadow(3.dp, shape, ambientColor = Color(0x1A0F172A), spotColor = Color(0x1A0F172A))
            .clip(shape)
            .background(CardBg)
            .border(1.dp, Line, shape)
            .clickable {
                Sounds.play(Sounds.S.TAP)
                Nav.go(d.screen)
            }
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(d.icon, 46.dp, d.colors)
            Spacer(Modifier.weight(1f))
            if (badge > 0) {
                Box(
                    Modifier.size(24.dp).clip(CircleShape).background(Danger),
                    contentAlignment = Alignment.Center
                ) { Text("$badge", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(d.title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Ink)
        Text(d.sub, fontSize = 11.sp, color = Muted, maxLines = 2)
    }
}

@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val myId = remember { Prefs.myId(ctx) }
    val listening = ServiceState.listening
    @Suppress("UNUSED_VARIABLE") val tick = ChatRepo.readTick.intValue

    val peers = ChatRepo.peers()
    val chatUnread = peers.filter { !ChatRepo.isGroup(it) }.sumOf { ChatRepo.unread(it) }
    val groupUnread = peers.filter { ChatRepo.isGroup(it) }.sumOf { ChatRepo.unread(it) }

    fun setListening(on: Boolean) {
        Prefs.setListenOn(ctx, on)
        val i = Intent(ctx, ListenService::class.java)
        if (on) ContextCompat.startForegroundService(ctx, i) else ctx.stopService(i)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.Shield, 48.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("AI Call Guard", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Ink)
                Text("कॉल • चैट • AI रिसेप्शनिस्ट", color = Muted, fontSize = 12.sp)
            }
        }

        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("आपका ID", color = Muted, fontSize = 12.sp)
                    Text(myId, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Accent)
                }
                IconButton(onClick = {
                    val cm = ctx.getSystemService(ClipboardManager::class.java)
                    cm.setPrimaryClip(ClipData.newPlainText("id", myId))
                    Toast.makeText(ctx, "ID कॉपी हो गया", Toast.LENGTH_SHORT).show()
                }) { Icon(Icons.Rounded.ContentCopy, contentDescription = "copy", tint = Accent) }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Wifi, contentDescription = null,
                    tint = if (listening) Accent else Faint, modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("इंटरनेट से कॉल रिसीव करना", fontWeight = FontWeight.SemiBold, color = Ink)
                    Text(
                        if (listening) "चालू • कॉल और चैट नोटिफ़िकेशन आएँगे" else "बंद • इंटरनेट कॉल नहीं आएगी",
                        color = if (listening) Accent else Muted, fontSize = 12.sp
                    )
                }
                Switch(checked = listening, onCheckedChange = { setListening(it) })
            }
        }

        Text("विभाग", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Muted)

        DEPTS.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { d ->
                    val badge = when (d.screen) {
                        Screen.CHATS -> chatUnread
                        Screen.GROUPS -> groupUnread
                        else -> 0
                    }
                    DeptCard(d, badge, Modifier.weight(1f))
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
