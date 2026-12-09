package com.aicallguard.app

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GroupsScreen() {
    val ctx = LocalContext.current
    var gName by remember { mutableStateOf("") }
    var gMembers by remember { mutableStateOf("") }
    var menuFor by remember { mutableStateOf("") }
    var ver by remember { mutableIntStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val tick = ChatRepo.readTick.intValue
    @Suppress("UNUSED_VARIABLE") val v = ver

    fun open(p: String) {
        ctx.startActivity(Intent(ctx, ChatActivity::class.java).putExtra("peer", p))
    }

    val groups = ChatRepo.peers().filter { ChatRepo.isGroup(it) }

    ScreenScaffold(
        title = "ग्रुप", icon = Icons.Rounded.Groups, onBack = { Nav.back() },
        subtitle = "कई लोगों से एक साथ चैट"
    ) {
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
            IconTextButton(Icons.Rounded.Group, "ग्रुप बनाओ", Violet) {
                val ids = gMembers.split(",").map { it.trim() }.filter { it.length >= 4 }
                if (gName.isBlank() || ids.isEmpty()) {
                    Toast.makeText(ctx, "ग्रुप का नाम और कम से कम एक ID डालिए", Toast.LENGTH_LONG).show()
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
            SectionTitle(Icons.Rounded.Groups, "आपके ग्रुप", "लंबा दबाओ: पिन")
            Spacer(Modifier.height(6.dp))
            if (groups.isEmpty()) {
                Text("अभी कोई ग्रुप नहीं।", color = Muted, fontSize = 13.sp)
            }
            groups.forEach { p ->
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
                    }
                }
            }
        }
    }
}
