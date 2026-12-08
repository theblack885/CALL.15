package com.aicallguard.app

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
            Column(Modifier.weight(1f)) {
                Text("आवाज़ें (sounds)", fontWeight = FontWeight.SemiBold)
                Text(
                    "डायल, चैट और कॉल की आवाज़ें. फ़ोन silent हो तो नहीं बजेंगी.",
                    fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f)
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
        Text("नई चैट", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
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
            Spacer(Modifier.size(8.dp))
            Button(
                onClick = {
                    if (newId.length >= 4) {
                        open(newId)
                        newId = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)
            ) { Text("चैट") }
        }
    }

    GlassCard {
        Text("👥 नया ग्रुप", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = gName, onValueChange = { gName = it },
            label = { Text("ग्रुप का नाम") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), colors = fieldColors()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = gMembers, onValueChange = { gMembers = it },
            label = { Text("सदस्यों की IDs (कॉमा से अलग)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), colors = fieldColors()
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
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
            },
            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) { Text("ग्रुप बनाओ") }
    }

    GlassCard {
        Text("आपकी चैट्स", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "लंबा दबाओ: पिन / नाम बदलो / ब्लॉक",
            fontSize = 11.sp, color = Color.White.copy(alpha = 0.45f)
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("चैट खोजें") }, singleLine = true,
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
                            Text(if (group) "👥" else name.take(1), color = Bg, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        }
                        Column(Modifier.weight(1f)) {
                            Text((if (p in pinned) "📌 " else "") + name, fontWeight = FontWeight.Medium)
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
                            text = { Text(if (p in pinned) "📌 पिन हटाओ" else "📌 पिन करो") },
                            onClick = {
                                Prefs.togglePin(ctx, p)
                                menuFor = ""
                                ver++
                            }
                        )
                        if (!group) {
                            DropdownMenuItem(
                                text = { Text("✏️ नाम बदलो") },
                                onClick = {
                                    renameText = Contacts.nameOrNull(ctx, p) ?: ""
                                    renameFor = p
                                    menuFor = ""
                                }
                            )
                            val blocked = Prefs.isBlocked(ctx, p)
                            DropdownMenuItem(
                                text = { Text(if (blocked) "✅ अनब्लॉक" else "🚫 ब्लॉक") },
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
