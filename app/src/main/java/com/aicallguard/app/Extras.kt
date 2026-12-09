package com.aicallguard.app

import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun NotesTab() {
    val ctx = LocalContext.current
    var notes by remember { mutableStateOf(Prefs.notes(ctx)) }
    var text by remember { mutableStateOf("") }

    GlassCard {
        SectionTitle(Icons.Rounded.EditNote, "नया नोट")
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text("यहाँ लिखिए") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            colors = fieldColors()
        )
        Spacer(Modifier.height(10.dp))
        IconTextButton(Icons.Rounded.Save, "नोट सेव करो", Accent, Bg) {
            if (text.isNotBlank()) {
                val t = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date())
                Prefs.addNote(ctx, "$t\n${text.trim()}")
                text = ""
                notes = Prefs.notes(ctx)
            }
        }
    }

    GlassCard {
        SectionTitle(Icons.Rounded.Description, "सेव किए हुए नोट्स")
        Spacer(Modifier.height(8.dp))
        if (notes.isEmpty()) {
            Text("अभी कोई नोट नहीं।", color = Color.White.copy(alpha = 0.5f))
        } else {
            notes.forEachIndexed { i, n ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(n, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        Prefs.deleteNote(ctx, i)
                        notes = Prefs.notes(ctx)
                    }) { Icon(Icons.Rounded.Delete, contentDescription = "delete", tint = Danger) }
                }
            }
        }
    }
}

@Composable
fun RecordingsCard() {
    val ctx = LocalContext.current
    var files by remember { mutableStateOf(listRecordings(ctx)) }
    var playing by remember { mutableStateOf("") }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try { player?.release() } catch (_: Exception) {}
        }
    }

    GlassCard {
        SectionTitle(Icons.Rounded.Mic, "कॉल रिकॉर्डिंग्स")
        Spacer(Modifier.height(8.dp))
        if (files.isEmpty()) {
            Text(
                "अभी कोई रिकॉर्डिंग नहीं। कॉल के दौरान रिकॉर्ड बटन दबाइए।",
                color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp
            )
        } else {
            files.forEach { f ->
                val secs = ((f.length() - 44) / 32000).coerceAtLeast(0)
                val isPlaying = playing == f.name
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(f.name.removePrefix("call_").removeSuffix(".wav"), fontSize = 13.sp)
                        Text("$secs सेकंड", fontSize = 11.sp, color = Color.White.copy(alpha = 0.5f))
                    }
                    IconButton(onClick = {
                        try { player?.release() } catch (_: Exception) {}
                        player = null
                        if (isPlaying) {
                            playing = ""
                        } else {
                            try {
                                val mp = MediaPlayer()
                                mp.setDataSource(f.absolutePath)
                                mp.prepare()
                                mp.setOnCompletionListener { playing = "" }
                                mp.start()
                                player = mp
                                playing = f.name
                            } catch (_: Exception) {
                                playing = ""
                            }
                        }
                    }) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = "play", tint = Accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    IconButton(onClick = {
                        if (isPlaying) {
                            try { player?.release() } catch (_: Exception) {}
                            player = null
                            playing = ""
                        }
                        f.delete()
                        files = listRecordings(ctx)
                    }) { Icon(Icons.Rounded.Delete, contentDescription = "delete", tint = Danger) }
                }
            }
        }
    }
}
