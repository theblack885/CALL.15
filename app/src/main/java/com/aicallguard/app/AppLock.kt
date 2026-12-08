package com.aicallguard.app

import android.content.pm.PackageManager
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.security.MessageDigest
import java.util.UUID

object AppLock {
    var locked by mutableStateOf(false)
    private var inited = false
    private var leftAt = 0L

    fun enabled(c: android.content.Context) = Prefs.lockHash(c).isNotEmpty()

    fun init(c: android.content.Context) {
        if (!inited) {
            inited = true
            if (enabled(c)) locked = true
        }
    }

    fun onStop() {
        leftAt = SystemClock.elapsedRealtime()
    }

    fun onStart(c: android.content.Context) {
        if (enabled(c) && leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > 15_000) locked = true
    }

    private fun hash(salt: String, pin: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }

    fun setPin(c: android.content.Context, pin: String) {
        val salt = UUID.randomUUID().toString()
        Prefs.setLock(c, salt, hash(salt, pin))
    }

    fun check(c: android.content.Context, pin: String): Boolean =
        enabled(c) && hash(Prefs.lockSalt(c), pin) == Prefs.lockHash(c)

    fun clear(c: android.content.Context) {
        Prefs.setLock(c, "", "")
        Prefs.setBioOn(c, false)
        locked = false
    }

    fun unlock() {
        locked = false
    }

    fun canBiometric(c: android.content.Context): Boolean =
        Build.VERSION.SDK_INT >= 28 &&
            c.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)

    fun promptBiometric(activity: ComponentActivity) {
        if (Build.VERSION.SDK_INT < 28) return
        try {
            val exec = activity.mainExecutor
            val prompt = android.hardware.biometrics.BiometricPrompt.Builder(activity)
                .setTitle("AI Call Guard खोलें")
                .setNegativeButton("PIN डालें", exec) { _, _ -> }
                .build()
            prompt.authenticate(
                CancellationSignal(), exec,
                object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult?
                    ) {
                        unlock()
                    }
                }
            )
        } catch (_: Exception) {
        }
    }
}

@Composable
fun LockGate(activity: ComponentActivity, content: @Composable () -> Unit) {
    if (AppLock.locked) LockScreen(activity) else content()
}

@Composable
fun LockScreen(activity: ComponentActivity) {
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val bio = Prefs.bioOn(ctx) && AppLock.canBiometric(ctx)

    LaunchedEffect(Unit) { if (bio) AppLock.promptBiometric(activity) }

    fun press(d: String) {
        if (pin.length >= 4) return
        pin += d
        error = false
        if (pin.length == 4) {
            if (AppLock.check(ctx, pin)) {
                AppLock.unlock()
            } else {
                error = true
                Sounds.play(Sounds.S.ERROR)
            }
            pin = ""
        }
    }

    @Composable
    fun Key(label: String, onClick: () -> Unit) {
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) { Text(label, fontSize = 26.sp, fontWeight = FontWeight.Medium) }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0B1020), Bg)))
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("🔒 AI Call Guard", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                if (error) "गलत PIN, दोबारा डालिए" else "PIN डालिए",
                color = if (error) Danger else Color.White.copy(alpha = 0.6f)
            )
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { i ->
                    Box(
                        Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (i < pin.length) Accent else Color.White.copy(alpha = 0.2f))
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    row.forEach { k -> Key(k) { press(k) } }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                if (bio) {
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .clickable { AppLock.promptBiometric(activity) },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Fingerprint, null, tint = Accent, modifier = Modifier.size(34.dp)) }
                } else {
                    Spacer(Modifier.size(72.dp))
                }
                Key("0") { press("0") }
                Key("⌫") {
                    if (pin.isNotEmpty()) pin = pin.dropLast(1)
                }
            }
        }
    }
}
