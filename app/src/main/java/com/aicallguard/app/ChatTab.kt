package com.aicallguard.app

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatTab() {
    val ctx = LocalContext.current
    var newId by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var sounds by remember { mutableStateOf(Prefs.soundsOn(ctx)) }
    var gName by remember { mutableStateOf("") }
    var gMembers by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf("") }
    var renameFor by remember { mutableStateOf("") }
    var renameText by remember { mutableStateOf("") }
    var ver by remember { mutableIntStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val tick = ChatRepo.readTick.intValue
    @Suppress("UNUSED_VARIABLE") val v = ver

    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()

    fun open(p: String) {
        if (!ChatRepo.isGroup(p)) Prefs.addExtraPeer(ctx, p)
        ctx.startActivity(Intent(ctx, ChatActivity::class.java).putExtra("peer", p))
    }

    val peers = ChatRepo.peers().filter { query.isBlank() || ChatRepo.title(it).contains(query, ignoreCase = true) }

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
        SectionTitle(Icons.Rounded.Chat, "नई चैट")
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
            RoundIcon(Icons.Rounded.ArrowForward, Accent, 52.dp, Bg) {
                if (newId.length >= 4) {
                    open(newId)
                    newId = ""
                }
            }
        }
    }

    GlassCard {
        SectionTitle(Icons.Rounded.GroupAdd, "नया ग्रुप")
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = gName, onValueChange = { gName = it },
            label = { Text("ग्रुप का नाम") }, singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.Group, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(), colors = fieldColors()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = gMembers, onValueChange = { gMembers = it },
            label = { Text("सदस्यों की IDs (कॉमा से अलग)") }, singleLine = true,
            leadingIcon = { Icon(Icons.Rounded.PersonAdd, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(), colors = fieldColors()
        )
        Spacer(Modifier.height(10.dp))
        IconTextButton(Icons.Rounded.Group, "ग्रुप बनाओ", Violet, Color.White) {
            val ids = gMembers.split(",").map { it.trim() }.filter { it.length >= 4 }
            if (gName.isBlank() || ids.isEmpty()) {
                toast("ग्रुप का नाम और कम से कम एक ID डालिए")
            } else {
                ChatRepo.createGroup(gName, ids) { p ->
                    if (p != null) {
                        gName = ""
                        gMembers = ""
                        open(p)
                    }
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
            Text("कोई चैट नहीं मिली।", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
        } else {
            val pinned = Prefs.pinned(ctx)
            peers.forEach { p ->
                val last = ChatRepo.conversation(p).lastOrNull()
                val unread = ChatRepo.unread(p)
                val name = ChatRepo.title(p)
                val group = ChatRepo.isGroup(p)
                Box {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .combinedClickable(onClick = { open(p) }, onLongClick = { menuFor = p })
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Accent, Violet))),
                            contentAlignment = Alignment.Center
                        ) {
                            if (group) Icon(Icons.Rounded.Group, null, tint = Bg, modifier = Modifier.size(24.dp))
                            else Text(name.take(1), color = Bg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (p in pinned) {
                                    Icon(Icons.Rounded.PushPin, null, tint = Accent, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(name, fontWeight = FontWeight.Medium)
                            }
                            Text(
                                last?.let {
                                    val who = if (group && it.from != Prefs.myId(ctx))
                                        Contacts.display(ctx, it.from, it.fromName) + ": "
                                    else if (it.from == Prefs.myId(ctx)) "आप: " else ""
                                    who + ChatRepo.preview(it)
                                } ?: if (group) "${ChatRepo.members(p).size} सदस्य" else "ID: $p",
                                fontSize = 12.sp, color = Color.White.copy(alpha = 0.55f), maxLines = 1
                            )
                        }
                        if (unread > 0) {
                            Box(
                                Modifier.size(24.dp).clip(CircleShape).background(Accent),
                                contentAlignment = Alignment.Center
                            ) { Text("$unread", color = Bg, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    DropdownMenu(expanded = menuFor == p, onDismissRequest = { menuFor = "" }) {
                        DropdownMenuItem(
                            text = { Text(if (p in pinned) "पिन हटाओ" else "पिन करो") },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                            onClick = {
                                Prefs.togglePin(ctx, p)
                                menuFor = ""
                                ver++
                            }
                        )
                        if (!group) {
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
