package com.aicallguard.app

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun HistoryScreen() {
    val ctx = LocalContext.current
    val hist = remember { Prefs.history(ctx) }

    ScreenScaffold(
        title = "हिस्ट्री", icon = Icons.Rounded.History, onBack = { Nav.back() },
        subtitle = "कॉल और रिकॉर्डिंग"
    ) {
        GlassCard {
            SectionTitle(Icons.Rounded.History, "कॉल हिस्ट्री")
            Spacer(Modifier.height(8.dp))
            if (hist.isEmpty()) {
                Text("अभी कोई कॉल नहीं।", color = Muted)
            } else {
                hist.forEach {
                    Text(it, color = Ink, modifier = Modifier.padding(vertical = 5.dp), fontSize = 14.sp)
                }
            }
        }
        RecordingsCard()
    }
}
