package com.aicallguard.app

import android.content.Context
import android.widget.Toast

/** Abhi sirf jagah-ghera hai. Asli video call agle update mein aayegi. */
fun startVideoCall(ctx: Context, id: String) {
    Toast.makeText(ctx, "वीडियो कॉल अगले अपडेट में आ रही है", Toast.LENGTH_LONG).show()
}
