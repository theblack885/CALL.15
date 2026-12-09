package com.aicallguard.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** SIM wale number par phone ke apne dialer se normal call. */
private fun placeSimCall(ctx: Context, number: String, direct: Boolean) {
    try {
        val uri = Uri.parse("tel:" + Uri.encode(number))
        val action = if (direct) Intent.ACTION_CALL else Intent.ACTION_DIAL
        ctx.startActivity(Intent(action, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val time = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date())
        Prefs.addHistory(ctx, "↗ SIM • $number • $time")
    } catch (e: Exception) {
        Toast.makeText(ctx, "कॉल नहीं लग पाई: ${e.message}", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun DialKey(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(70.dp)
            .clip(CircleShape)
            .background(Chip)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, fontSize = 26.sp, fontWeight = FontWeight.Medium, color = Ink) }
}

@Composable
fun DialScreen() {
    val ctx = LocalContext.current
    var number by remember { mutableStateOf("") }
    var pendingSim by remember { mutableStateOf("") }

    fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_LONG).show()

    val simPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        val n = pendingSim
        pendingSim = ""
        if (n.isNotEmpty()) placeSimCall(ctx, n, ok)
    }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun simCall() {
        if (number.length < 5) {
            toast("सही नंबर डालिए")
            return
        }
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CALL_PHONE)
            == PackageManager.PERMISSION_GRANTED
        ) {
            placeSimCall(ctx, number, true)
        } else {
            pendingSim = number
            simPerm.launch(Manifest.permission.CALL_PHONE)
        }
    }

    fun netCall() {
        if (number.length < 4) {
            toast("सही ID डालिए")
            return
        }
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            toast("माइक की permission दीजिए")
            micPerm.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        val err = CallManager.startCall(ctx, number)
        if (err != null) toast(err) else ctx.startActivity(Intent(ctx, CallActivity::class.java))
    }

    ScreenScaffold(
        title = "डायल", icon = Icons.Rounded.Dialpad, onBack = { Nav.back() },
        subtitle = "ID या मोबाइल नंबर"
    ) {
        GlassCard {
            Text(
                if (number.isEmpty()) "ID या मोबाइल नंबर डालिए" else number,
                fontSize = if (number.isEmpty()) 16.sp else if (number.length > 10) 26.sp else 34.sp,
                fontWeight = FontWeight.Bold,
                color = if (number.isEmpty()) Faint else Ink,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                textAlign = TextAlign.Center
            )
            Text(
                "8 अंक का ID = ऐप-से-ऐप कॉल (इंटरनेट) • मोबाइल नंबर = SIM से normal कॉल",
                fontSize = 11.sp, color = Muted, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { k ->
                        DialKey(k) {
                            Sounds.dtmf(k[0])
                            if (number.length < 15) number += k
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(70.dp).clip(CircleShape).background(Chip).clickable {
                        Sounds.play(Sounds.S.TAP)
                        number = number.dropLast(1)
                    },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Backspace, contentDescription = "delete", tint = Ink, modifier = Modifier.size(26.dp)) }
                DialKey("0") {
                    Sounds.dtmf('0')
                    if (number.length < 15) number += "0"
                }
                RoundIcon(Icons.Rounded.Call, Green, 70.dp) {
                    Sounds.play(Sounds.S.TAP)
                    netCall()
                }
            }
            Spacer(Modifier.height(8.dp))
            IconTextButton(Icons.Rounded.SimCard, "SIM नंबर पर कॉल (normal कॉल)", Violet) { simCall() }
        }
    }
}
