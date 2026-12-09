package com.aicallguard.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

object Contacts {
    fun nameOrNull(c: Context, id: String): String? =
        Prefs.contacts(c)[id]?.takeIf { it.isNotBlank() }

    /** Naam: pehle aapka rakha hua, phir fallback, phir ID. */
    fun display(c: Context, id: String, fallback: String = ""): String =
        nameOrNull(c, id) ?: fallback.ifBlank { id }
}

fun startInternetCall(ctx: Context, id: String) {
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO)
        != PackageManager.PERMISSION_GRANTED
    ) {
        Toast.makeText(ctx, "माइक की permission दीजिए (मुख्य स्क्रीन पर)", Toast.LENGTH_LONG).show()
        return
    }
    val err = CallManager.startCall(ctx, id)
    if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_LONG).show()
    else ctx.startActivity(Intent(ctx, CallActivity::class.java))
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, tint: Color = Accent, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 8.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 12.sp, color = tint)
    }
}

@Composable
fun ContactsScreen() {
    val ctx = LocalContext.current
    var ver by remember { mutableIntStateOf(0) }
    var newId by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var blockId by remember { mutableStateOf("") }
    @Suppress("UNUSED_VARIABLE") val v = ver
    val contacts = Prefs.contacts(ctx).toList().sortedBy { it.second.lowercase() }
    val blocked = Prefs.blocked(ctx).toList().sorted()

    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()

    ScreenScaffold(
        title = "कॉन्टैक्ट", icon = Icons.Rounded.Contacts, onBack = { Nav.back() },
        subtitle = "नाम, कॉल और ब्लॉक"
    ) {
        GlassCard {
            SectionTitle(Icons.Rounded.PersonAdd, "नया कॉन्टैक्ट")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = newId,
                onValueChange = { newId = it.filter { c -> c.isDigit() }.take(12) },
                label = { Text("ID") },
                leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(), colors = fieldColors()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = newName, onValueChange = { newName = it },
                label = { Text("नाम") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(), colors = fieldColors()
            )
            Spacer(Modifier.height(10.dp))
            IconTextButton(Icons.Rounded.Save, "सेव करो", Accent) {
                if (newId.length < 4 || newName.isBlank()) {
                    toast("ID और नाम दोनों डालिए")
                } else {
                    Prefs.setContact(ctx, newId, newName)
                    newId = ""
                    newName = ""
                    ver++
                    ChatRepo.bump()
                }
            }
        }

        GlassCard {
            SectionTitle(Icons.Rounded.Contacts, "कॉन्टैक्ट्स")
            Spacer(Modifier.height(6.dp))
            if (contacts.isEmpty()) {
                Text("अभी कोई कॉन्टैक्ट नहीं।", color = Muted, fontSize = 13.sp)
            }
            contacts.forEach { (id, name) ->
                val isBlocked = Prefs.isBlocked(ctx, id)
                Column(Modifier.padding(vertical = 6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(name, 42.dp)
                        Column(Modifier.padding(start = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(name, fontWeight = FontWeight.Medium, color = Ink)
                                if (isBlocked) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(Icons.Rounded.Block, null, tint = Danger, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text("ID: $id", fontSize = 11.sp, color = Muted)
                        }
                    }
                    Row {
                        SmallAction(Icons.Rounded.Chat, "चैट") {
                            ctx.startActivity(Intent(ctx, ChatActivity::class.java).putExtra("peer", id))
                        }
                        SmallAction(Icons.Rounded.Call, "कॉल", Green) { startInternetCall(ctx, id) }
                        SmallAction(Icons.Rounded.Videocam, "वीडियो", Violet) { startVideoCall(ctx, id) }
                    }
                    Row {
                        SmallAction(
                            if (isBlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Block,
                            if (isBlocked) "अनब्लॉक" else "ब्लॉक", Danger
                        ) {
                            Prefs.setBlocked(ctx, id, !isBlocked)
                            ver++
                        }
                        SmallAction(Icons.Rounded.Delete, "हटाओ", Danger) {
                            Prefs.setContact(ctx, id, "")
                            ver++
                            ChatRepo.bump()
                        }
                    }
                }
            }
        }

        GlassCard {
            SectionTitle(
                Icons.Rounded.Block, "ब्लॉक की गई IDs",
                "इनकी कॉल busy हो जाती है और चैट मैसेज नहीं आते।"
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = blockId,
                    onValueChange = { blockId = it.filter { c -> c.isDigit() }.take(12) },
                    label = { Text("ID") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f), colors = fieldColors()
                )
                Spacer(Modifier.width(8.dp))
                RoundIcon(Icons.Rounded.Block, Danger, 52.dp) {
                    if (blockId.length >= 4) {
                        Prefs.setBlocked(ctx, blockId, true)
                        blockId = ""
                        ver++
                    }
                }
            }
            blocked.forEach { id ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Icon(Icons.Rounded.Block, null, tint = Danger, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(Contacts.display(ctx, id), modifier = Modifier.weight(1f), color = Ink)
                    SmallAction(Icons.Rounded.Close, "हटाओ") {
                        Prefs.setBlocked(ctx, id, false)
                        ver++
                    }
                }
            }
        }
    }
}
