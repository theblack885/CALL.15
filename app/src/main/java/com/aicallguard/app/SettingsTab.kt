package com.aicallguard.app

import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsTab() {
    val ctx = LocalContext.current
    var lockOn by remember { mutableStateOf(AppLock.enabled(ctx)) }
    var bio by remember { mutableStateOf(Prefs.bioOn(ctx)) }
    var dialog by remember { mutableStateOf("") }   // "set" ya "off"
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }

    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()

    fun open(i: Intent) {
        try {
            ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            try {
                ctx.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.parse("package:${ctx.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
                toast("सेटिंग खुल नहीं पाई")
            }
        }
    }

    GlassCard {
        Text("🔒 ऐप लॉक", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "ऐप खोलने के लिए 4 अंक का PIN. आने वाली कॉल उठाने के लिए PIN नहीं लगता।",
            fontSize = 12.sp, color = Color.White.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PIN लॉक", modifier = Modifier.weight(1f))
            Switch(checked = lockOn, onCheckedChange = {
                pin1 = ""
                pin2 = ""
                dialog = if (it) "set" else "off"
            })
        }
        if (lockOn && AppLock.canBiometric(ctx)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("फ़िंगरप्रिंट से खोलना", modifier = Modifier.weight(1f))
                Switch(checked = bio, onCheckedChange = {
                    bio = it
                    Prefs.setBioOn(ctx, it)
                })
            }
        }
    }

    GlassCard {
        Text("📲 लॉक स्क्रीन पर कॉल", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "फ़ोन लॉक होने पर भी कॉल की पूरी स्क्रीन (हरा/लाल बटन) दिखे, इसके लिए ये सब चालू करें:",
            fontSize = 12.sp, color = Color.White.copy(alpha = 0.55f)
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                open(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) { Text("1. नोटिफ़िकेशन सेटिंग (Incoming call: Floating + Lock screen ON)") }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                if (Build.VERSION.SDK_INT >= 34) {
                    val nm = ctx.getSystemService(NotificationManager::class.java)
                    if (nm.canUseFullScreenIntent()) toast("पहले से चालू है ✅")
                    else open(
                        Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                            .setData(Uri.parse("package:${ctx.packageName}"))
                    )
                } else {
                    toast("इस फ़ोन (Android ${Build.VERSION.RELEASE}) पर ये अलग से नहीं चाहिए ✅")
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) { Text("2. पूरी स्क्रीन वाली कॉल की अनुमति (Android 14+)") }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) },
            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) { Text("3. बैटरी: AI Call Guard को \"Don't optimize\" करें") }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = {
                val miui = Intent("miui.intent.action.APP_PERM_EDITOR")
                    .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
                    .putExtra("extra_pkgname", ctx.packageName)
                open(miui)
            },
            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) { Text("4. Xiaomi / Redmi: ऐप की अनुमतियाँ") }
        Spacer(Modifier.height(6.dp))
        Text(
            "Redmi में चालू करें:\n• Show on lock screen\n• Display pop-up windows while running in background\n" +
                "• Start in background (Autostart)\nऔर Recent apps में ऐप को लॉक करें (🔒)।",
            fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f)
        )
    }

    if (dialog == "set") {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("नया PIN (4 अंक)") },
            text = {
                Column {
                    OutlinedTextField(
                        value = pin1, onValueChange = { pin1 = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("PIN") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pin2, onValueChange = { pin2 = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("PIN दोबारा") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (pin1.length == 4 && pin1 == pin2) {
                        AppLock.setPin(ctx, pin1)
                        lockOn = true
                        dialog = ""
                        toast("PIN लॉक चालू हो गया")
                    } else {
                        toast("PIN 4 अंक का हो और दोनों बार एक जैसा")
                    }
                }) { Text("सेव") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("रद्द") } }
        )
    }

    if (dialog == "off") {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("लॉक बंद करने के लिए PIN डालें") },
            text = {
                OutlinedTextField(
                    value = pin1, onValueChange = { pin1 = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("PIN") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (AppLock.check(ctx, pin1)) {
                        AppLock.clear(ctx)
                        lockOn = false
                        bio = false
                        dialog = ""
                        toast("लॉक बंद हो गया")
                    } else {
                        toast("गलत PIN")
                    }
                }) { Text("बंद करो") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("रद्द") } }
        )
    }
}
