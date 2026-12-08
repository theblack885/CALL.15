package com.aicallguard.app

import android.app.Notification
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothServerSocket
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object BtState {
    var listening by mutableStateOf(false)
}

/** Peeche chalta hai aur Bluetooth par aane wali calls ka intezaar karta hai. */
class BtListenService : Service() {

    private val main = Handler(Looper.getMainLooper())
    @Volatile private var running = false
    @Volatile private var server: BluetoothServerSocket? = null

    private fun toast(msg: String) {
        main.post { Toast.makeText(applicationContext, msg, Toast.LENGTH_LONG).show() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Notifier.ensureChannels(this)
        val n = Notification.Builder(this, Notifier.CH_SERVICE)
            .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("Bluetooth कॉल चालू है")
            .setContentText("पास के paired फ़ोन की कॉल सुन रहा हूँ")
            .setOngoing(true)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(3, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
            } else {
                startForeground(3, n)
            }
        } catch (e: Exception) {
            toast("Bluetooth permission दीजिए (${e.message})")
            stopSelf()
            return START_NOT_STICKY
        }

        if (!running) {
            running = true
            BtState.listening = true
            Thread { acceptLoop() }.start()
        }
        return START_STICKY
    }

    @Suppress("DEPRECATION")
    private fun acceptLoop() {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        while (running) {
            try {
                if (adapter == null || !adapter.isEnabled) {
                    Thread.sleep(2000)
                    continue
                }
                val s = adapter.listenUsingRfcommWithServiceRecord("AICallGuard", BtLink.SERVICE_UUID)
                server = s
                val sock = s.accept()
                try { s.close() } catch (_: Exception) {}
                server = null
                val link = BtLink(sock, CallManager.btSink)
                main.post { CallManager.onBtIncoming(applicationContext, link) }
            } catch (e: SecurityException) {
                toast("Bluetooth permission चाहिए")
                running = false
                main.post { stopSelf() }
            } catch (e: Exception) {
                if (running) {
                    try { Thread.sleep(1500) } catch (_: InterruptedException) {}
                }
            }
        }
    }

    override fun onDestroy() {
        running = false
        try { server?.close() } catch (_: Exception) {}
        server = null
        BtState.listening = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
