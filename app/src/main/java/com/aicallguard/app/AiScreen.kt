package com.aicallguard.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AiScreen() {
    val ctx = LocalContext.current
    var ai by remember { mutableStateOf(Prefs.aiMode(ctx)) }
    var name by remember { mutableStateOf(Prefs.name(ctx)) }
    var code by remember { mutableStateOf(Prefs.code(ctx)) }
    var showCode by remember { mutableStateOf(false) }
    var trusted by remember { mutableStateOf(Prefs.trusted(ctx)) }
    var modelReady by remember { mutableStateOf(ModelStore.ready(ctx)) }
    var progress by remember { mutableIntStateOf(-1) }
    var err by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(
        title = "AI असिस्टेंट", icon = Icons.Rounded.SmartToy, onBack = { Nav.back() },
        subtitle = "कॉल उठाए और कोड जाँचे"
    ) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SectionTitle(Icons.Rounded.SmartToy, "AI चालू", "चालू हो तो आने वाली कॉल AI उठाएगा")
                }
                Switch(checked = ai, onCheckedChange = { ai = it; Prefs.setAiMode(ctx, it) })
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; Prefs.setName(ctx, it) },
                label = { Text("आपका नाम (AI यही बोलेगा, चैट में भी दिखेगा)") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true, modifier = Modifier.fillMaxWidth(), colors = fieldColors()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { v ->
                    val d = v.filter { it.isDigit() }.take(8)
                    code = d
                    if (d.length >= 4) Prefs.setCode(ctx, d)
                },
                label = { Text("सीक्रेट कोड (कम से कम 4 अंक)") },
                leadingIcon = { Icon(Icons.Rounded.Key, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = if (showCode) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showCode = !showCode }) {
                        Icon(
                            if (showCode) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null, tint = Accent
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth(), colors = fieldColors()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = trusted,
                onValueChange = { trusted = it; Prefs.setTrusted(ctx, it) },
                label = { Text("भरोसेमंद IDs / Bluetooth नाम (कॉमा से अलग)") },
                leadingIcon = { Icon(Icons.Rounded.VerifiedUser, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(), colors = fieldColors()
            )
        }

        GlassCard {
            SectionTitle(Icons.Rounded.RecordVoiceOver, "आवाज़ पहचान मॉडल", "हिंदी, लगभग 42 MB")
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (modelReady) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                    contentDescription = null,
                    tint = if (modelReady) Green else Muted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (modelReady) "तैयार है — caller बोलकर भी कोड बता सकेगा"
                    else "डाउनलोड नहीं है — बिना इसके caller को कीपैड से कोड डालना पड़ेगा",
                    color = Muted, fontSize = 13.sp
                )
            }
            if (progress in 0..99) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
            }
            err?.let { Notice(Icons.Rounded.Warning, it, Danger) }
            if (!modelReady) {
                Spacer(Modifier.height(10.dp))
                IconTextButton(
                    Icons.Rounded.Download,
                    if (progress in 0..99) "डाउनलोड हो रहा है… $progress%" else "मॉडल डाउनलोड करो (WiFi पर)",
                    Violet
                ) {
                    if (progress < 0) {
                        err = null
                        progress = 0
                        ModelStore.download(ctx, { progress = it }) { e ->
                            err = e
                            progress = -1
                            modelReady = ModelStore.ready(ctx)
                        }
                    }
                }
            }
        }

        GlassCard {
            SectionTitle(Icons.Rounded.GraphicEq, "लाइव AI लॉग")
            Spacer(Modifier.height(8.dp))
            if (CallState.log.isEmpty()) {
                Text("अभी तक कोई AI कॉल नहीं हुई।", color = Muted)
            } else {
                CallState.log.take(25).forEach {
                    Text(it, color = Ink, fontSize = 14.sp, modifier = Modifier.padding(vertical = 3.dp))
                }
            }
        }
    }
}
