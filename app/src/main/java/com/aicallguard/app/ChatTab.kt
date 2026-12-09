package com.aicallguard.app

import android.content.Intent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Chat / group ki list ki ek line (dono screens mein kaam aati hai). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PeerRow(p: String, onClick: () -> Unit, onLong: () -> Unit) {
    val ctx = LocalContext.current
    val me = Prefs.myId(ctx)
    val group = ChatRepo.isGroup(p)
    val last = ChatRepo.conversation(p).lastOrNull()
    val unread = ChatRepo.unread(p)
    val name = ChatRepo.title(p)
    val pinned = p in Prefs.pinned(ctx)

    Row(
        Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Avatar(name, 46.dp, group)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pinned) {
                    Icon(Icons.Rounded.PushPin, null, tint = Accent, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(name, fontWeight = FontWeight.Medium, color = Ink)
            }
            Text(
                last?.let {
                    val who = if (group && it.from != me) Contacts.display(ctx, it.from, it.fromName) + ": "
                    else if (it.from == me) "आप: " else ""
                    who + ChatRepo.preview(it)
                } ?: if (group) "${ChatRepo.members(p).size} सदस्य" else "ID: $p",
                fontSize = 12.sp, color = Muted, maxLines = 1
            )
        }
        if (unread > 0) {
            Box(
                Modifier.size(24.dp).clip(CircleShape).background(Accent),
                contentAlignment = Alignment.Center
            ) { Text("$unread", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
fun ChatsScreen() {
    val ctx = LocalContext.current
    var newId by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var sounds by remember { mutableStateOf(Prefs.soundsOn(ctx)) }
    var menuFor by remember { mutableStateOf("") }
    var renameFor by remember { mutableStateOf("") }
    var renameText by remember { mutableStateOf("") }
    var ver by remember { mutableIntStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val tick = ChatRepo.readTick.intValue
    @Suppress("UNUSED_VARIABLE") val v = ver

    fun open(p: String) {
        Prefs.addExtraPeer(ctx, p)
        ctx.startActivity(Intent(ctx, ChatActivity::class.java).putExtra("peer", p))
    }

    val peers = ChatRepo.peers().filter {
        !ChatRepo.isGroup(it) && (query.isBlank() || ChatRepo.title(it).contains(query, ignoreCase = true))
    }

    ScreenScaffold(
        title = "चैट", icon = Icons.Rounded.Chat, onBack = { Nav.back() },
        subtitle = "फ़ोटो, वीडियो, फ़ाइल और आवाज़"
    ) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SectionTitle(
                        Icons.Rounded.VolumeUp, "आवाज़ें",
                        "डायल, चैट और कॉल की आवाज़ें. फ़ोन silent हो तो नहीं बजेंगी."
                    )
                }
                Switch(checked = sounds, onCheckedChange = {
                    sounds = it
                    Prefs.setSoundsOn(ctx, it)
                    Sounds.enabled = it
                    if (it) Sounds.play(Sounds.S.RECEIVE)
                })
            }
        }

        GlassCard {
            SectionTitle(Icons.Rounded.PersonAdd, "नई चैट")
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newId,
                    onValueChange = { newId = it.filter { c -> c.isDigit() }.take(12) },
                    label = { Text("सामने वाले का ID") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    colors = fieldColors()
                )
                Spacer(Modifier.width(8.dp))
                RoundIcon(Icons.Rounded.ArrowForward, Accent, 52.dp) {
                    if (newId.length >= 4) {
                        open(newId)
                        newId = ""
                    }
                }
            }
        }

        GlassCard {
            SectionTitle(Icons.Rounded.Forum, "आपकी चैट्स", "लंबा दबाओ: पिन / नाम बदलो / ब्लॉक")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("चैट खोजें") }, singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(), colors = fieldColors()
            )
            Spacer(Modifier.height(6.dp))
            if (peers.isEmpty()) {
                Text("कोई चैट नहीं मिली।", color = Muted, fontSize = 13.sp)
            }
            peers.forEach { p ->
                Box {
                    PeerRow(p, onClick = { open(p) }, onLong = { menuFor = p })
                    DropdownMenu(expanded = menuFor == p, onDismissRequest = { menuFor = "" }) {
                        val pinned = p in Prefs.pinned(ctx)
                        DropdownMenuItem(
                            text = { Text(if (pinned) "पिन हटाओ" else "पिन करो") },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                            onClick = {
                                Prefs.togglePin(ctx, p)
                                menuFor = ""
                                ver++
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("नाम बदलो") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                renameText = Contacts.nameOrNull(ctx, p) ?: ""
                                renameFor = p
                                menuFor = ""
                            }
                        )
                        val blocked = Prefs.isBlocked(ctx, p)
                        DropdownMenuItem(
                            text = { Text(if (blocked) "अनब्लॉक" else "ब्लॉक") },
                            leadingIcon = {
                                Icon(
                                    if (blocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                                    contentDescription = null
                                )
                            },
                            onClick = {
                                Prefs.setBlocked(ctx, p, !blocked)
                                menuFor = ""
                                ver++
                            }
                        )
                    }
                }
            }
        }
    }

    if (renameFor.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { renameFor = "" },
            title = { Text("कॉन्टैक्ट का नाम") },
            text = {
                OutlinedTextField(
                    value = renameText, onValueChange = { renameText = it },
                    label = { Text("नाम") }, singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Prefs.setContact(ctx, renameFor, renameText)
                    renameFor = ""
                    ChatRepo.bump()
                }) { Text("सेव") }
            },
            dismissButton = { TextButton(onClick = { renameFor = "" }) { Text("रद्द") } }
        )
    }
}
