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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
fun BtTab() {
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

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Bluetooth से कॉल रिसीव करना", fontWeight = FontWeight.SemiBold)
                Text(
                    if (listening) "चालू • पास के paired फ़ोन कॉल कर सकते हैं"
                    else "बंद • Bluetooth कॉल नहीं आएगी",
                    color = if (listening) Accent else Color.White.copy(alpha = 0.5f),
                    fontSize = 12.sp
                )
            }
            Switch(checked = listening, onCheckedChange = { setBtListening(it) })
        }
    }

    GlassCard {
        Text("Paired फ़ोन", fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Spacer(Modifier.height(4.dp))
        Text(
            "सामने वाले फ़ोन में भी ये ऐप चालू हो और उसमें \"Bluetooth से कॉल रिसीव करना\" ON हो।",
            color = Color.White.copy(alpha = 0.55f), fontSize = 12.sp
        )
        Spacer(Modifier.height(8.dp))
        if (devices.isEmpty()) {
            Text(
                "कोई paired device नहीं मिला (या Bluetooth permission बाकी है)।",
                color = Color.White.copy(alpha = 0.5f), fontSize = 13.sp
            )
        } else {
            devices.forEach { (name, address) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(name, fontWeight = FontWeight.Medium)
                        Text(address, fontSize = 11.sp, color = Color.White.copy(alpha = 0.45f))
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
        Button(
            onClick = {
                devices = loadBtDevices(ctx)
                ctx.startActivity(
                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth()
        ) { Text("नया फ़ोन pair करो (Bluetooth settings)") }
        Spacer(Modifier.height(6.dp))
        Button(
            onClick = { devices = loadBtDevices(ctx) },
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White.copy(alpha = 0.1f), contentColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth()
        ) { Text("लिस्ट रिफ्रेश करो") }
    }
}
