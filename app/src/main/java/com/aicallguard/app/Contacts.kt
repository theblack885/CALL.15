package com.aicallguard.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.background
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
fun ContactsTab() {
    val ctx = LocalContext.current
    var ver by remember { mutableIntStateOf(0) }
    var newId by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var blockId by remember { mutableStateOf("") }
    val contacts = remember(ver) { Prefs.contacts(ctx).toList().sortedBy { it.second.lowercase() } }
    val blocked = remember(ver) { Prefs.blocked(ctx).toList().sorted() }

    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()

    GlassCard {
        Text("नया कॉन्टैक्ट", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = newId,
            onValueChange = { newId = it.filter { c -> c.isDigit() }.take(12) },
            label = { Text("ID") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            label = { Text("नाम") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = fieldColors()
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (newId.length < 4 || newName.isBlank()) {
                    toast("ID और नाम दोनों डालिए")
                } else {
                    Prefs.setContact(ctx, newId, newName)
                    newId = ""
                    newName = ""
                    ver++
                    ChatRepo.bump()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg),
            modifier = Modifier.fillMaxWidth()
        ) { Text("सेव करो") }
    }

    GlassCard {
        Text("कॉन्टैक्ट्स", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.height(6.dp))
        if (contacts.isEmpty()) {
            Text("अभी कोई कॉन्टैक्ट नहीं।", color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp)
        }
        contacts.forEach { (id, name) ->
            val isBlocked = Prefs.isBlocked(ctx, id)
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Accent, Violet))),
                        contentAlignment = Alignment.Center
                    ) { Text(name.take(1), color = Bg, fontWeight = FontWeight.Bold) }
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(name + if (isBlocked) "  🚫" else "", fontWeight = FontWeight.Medium)
                        Text("ID: $id", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    TextButton(onClick = {
                        ctx.startActivity(
                            Intent(ctx, ChatActivity::class.java).putExtra("peer", id)
                        )
                    }) { Text("चैट", fontSize = 12.sp) }
                    TextButton(onClick = { startInternetCall(ctx, id) }) { Text("कॉल", fontSize = 12.sp) }
                    TextButton(onClick = {
                        Prefs.setBlocked(ctx, id, !isBlocked)
                        ver++
                    }) { Text(if (isBlocked) "अनब्लॉक" else "ब्लॉक", fontSize = 12.sp, color = Danger) }
                    TextButton(onClick = {
                        Prefs.setContact(ctx, id, "")
                        ver++
                        ChatRepo.bump()
                    }) { Text("हटाओ", fontSize = 12.sp, color = Danger) }
                }
            }
        }
    }

    GlassCard {
        Text("ब्लॉक की गई IDs", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "इनकी कॉल busy हो जाती है और चैट मैसेज नहीं आते।",
            fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = blockId,
                onValueChange = { blockId = it.filter { c -> c.isDigit() }.take(12) },
                label = { Text("ID") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.weight(1f),
                colors = fieldColors()
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = {
                    if (blockId.length >= 4) {
                        Prefs.setBlocked(ctx, blockId, true)
                        blockId = ""
                        ver++
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Danger, contentColor = Color.White)
            ) { Text("ब्लॉक") }
        }
        blocked.forEach { id ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                Text("🚫 " + Contacts.display(ctx, id), modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    Prefs.setBlocked(ctx, id, false)
                    ver++
                }) { Text("हटाओ") }
            }
        }
    }
}
