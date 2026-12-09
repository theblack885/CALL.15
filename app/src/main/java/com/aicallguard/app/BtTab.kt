package com.aicallguard.app

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

@Suppress("DEPRECATION")
fun loadBtDevices(ctx: Context): List<Pair<String, String>> = try {
    BluetoothAdapter.getDefaultAdapter()?.bondedDevices
        ?.map { (it.name ?: "Unknown") to it.address }
        ?.sortedBy { it.first }
        ?: emptyList()
} catch (e: SecurityException) {
    emptyList()
}

@Composable
fun BluetoothScreen() {
    val ctx = LocalContext.current
    var devices by remember { mutableStateOf(loadBtDevices(ctx)) }
    val listening = BtState.listening

    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()

    val perm = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { devices = loadBtDevices(ctx) }

    fun needBtPerm(): Boolean {
        if (Build.VERSION.SDK_INT >= 31 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT)
            != PackageManager.PERMISSION_GRANTED
        ) {
            perm.launch(arrayOf(Manifest.permission.BLUETOOTH_CONNECT))
            return true
        }
        return false
    }

    fun setBtListening(on: Boolean) {
        val i = Intent(ctx, BtListenService::class.java)
        if (on) {
            if (needBtPerm()) return
            Prefs.setBtListenOn(ctx, true)
            try {
                ContextCompat.startForegroundService(ctx, i)
            } catch (e: Exception) {
                toast("शुरू नहीं हुआ: ${e.message}")
            }
        } else {
            Prefs.setBtListenOn(ctx, false)
            ctx.stopService(i)
        }
    }

    ScreenScaffold(
        title = "ब्लूटूथ", icon = Icons.Rounded.Bluetooth, onBack = { Nav.back() },
        subtitle = "बिना इंटरनेट पास के फ़ोन से कॉल"
    ) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SectionTitle(
                        Icons.Rounded.Bluetooth, "Bluetooth कॉल रिसीव करना",
                        if (listening) "चालू • पास के paired फ़ोन कॉल कर सकते हैं" else "बंद"
                    )
                }
                Switch(checked = listening, onCheckedChange = { setBtListening(it) })
            }
        }

        GlassCard {
            SectionTitle(Icons.Rounded.Smartphone, "Paired फ़ोन")
            Spacer(Modifier.height(4.dp))
            Text(
                "सामने वाले फ़ोन में भी ये ऐप चालू हो और उसमें \"Bluetooth कॉल रिसीव करना\" ON हो।",
                color = Muted, fontSize = 12.sp
            )
            Spacer(Modifier.height(8.dp))
            if (devices.isEmpty()) {
                Text("कोई paired device नहीं मिला (या Bluetooth permission बाकी है)।", color = Muted, fontSize = 13.sp)
            } else {
                devices.forEach { (name, address) ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconTile(Icons.Rounded.Smartphone, size = 42.dp)
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.Medium, color = Ink)
                            Text(address, fontSize = 11.sp, color = Muted)
                        }
                        RoundIcon(Icons.Rounded.Call, Green, 48.dp) {
                            if (needBtPerm()) return@RoundIcon
                            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO)
                                != PackageManager.PERMISSION_GRANTED
                            ) {
                                toast("माइक की permission दीजिए")
                                perm.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                                return@RoundIcon
                            }
                            val err = CallManager.startBtCall(ctx, address)
                            if (err != null) toast(err)
                            else ctx.startActivity(Intent(ctx, CallActivity::class.java))
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            IconTextButton(Icons.Rounded.BluetoothSearching, "नया फ़ोन pair करो (Bluetooth settings)", Violet) {
                devices = loadBtDevices(ctx)
                ctx.startActivity(
                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            Spacer(Modifier.height(6.dp))
            IconTextButton(Icons.Rounded.Refresh, "लिस्ट रिफ्रेश करो", Chip, Ink) {
                devices = loadBtDevices(ctx)
            }
        }
    }
}
