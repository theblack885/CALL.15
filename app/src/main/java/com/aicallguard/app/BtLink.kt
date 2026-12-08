package com.aicallguard.app

import android.bluetooth.BluetoothSocket
import java.io.DataInputStream
import java.util.UUID
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

interface BtSink {
    fun audio(l: BtLink, b: ByteArray)
    fun ctl(l: BtLink, s: String)
    fun closed(l: BtLink)
}

/**
 * Bluetooth (RFCOMM) par call ka link.
 * Har packet: [type 1 byte][length 2 bytes][data]. type 0 = awaaz, type 1 = control text.
 */
class BtLink(private val socket: BluetoothSocket, private val sink: BtSink) {

    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("7a1c2f7e-5b0d-4f0e-9a52-3c1b8d6e41aa")
        private val POISON = ByteArray(0)
    }

    private val queue = LinkedBlockingQueue<ByteArray>(400)
    private val dead = AtomicBoolean(false)
    @Volatile private var silent = false
    @Volatile private var started = false

    val deviceAddress: String
        get() = try { socket.remoteDevice.address ?: "" } catch (e: Exception) { "" }

    val deviceName: String
        get() = try { socket.remoteDevice.name ?: "" } catch (e: Exception) { "" }

    fun start() {
        if (started) return
        started = true
        Thread { readLoop() }.start()
        Thread { writeLoop() }.start()
    }

    private fun readLoop() {
        try {
            val inp = DataInputStream(socket.inputStream)
            while (!dead.get()) {
                val type = inp.readUnsignedByte()
                val len = inp.readUnsignedShort()
                val buf = ByteArray(len)
                inp.readFully(buf)
                if (type == 0) sink.audio(this, buf) else sink.ctl(this, String(buf))
            }
        } catch (_: Exception) {
        }
        shutdown(true)
    }

    private fun writeLoop() {
        try {
            val out = socket.outputStream
            while (true) {
                val b = queue.poll(500, TimeUnit.MILLISECONDS)
                if (b == null) {
                    if (dead.get()) break else continue
                }
                if (b === POISON) break
                out.write(b)
                out.flush()
            }
        } catch (_: Exception) {
            shutdown(true)
            return
        }
        shutdown(false)
    }

    private fun shutdown(notify: Boolean) {
        if (dead.getAndSet(true)) return
        try { socket.close() } catch (_: Exception) {}
        if (notify && !silent) sink.closed(this)
    }

    private fun frame(type: Int, p: ByteArray): ByteArray {
        val f = ByteArray(3 + p.size)
        f[0] = type.toByte()
        f[1] = (p.size shr 8).toByte()
        f[2] = (p.size and 0xFF).toByte()
        System.arraycopy(p, 0, f, 3, p.size)
        return f
    }

    fun sendAudio(b: ByteArray) {
        if (dead.get() || queue.size > 40) return
        queue.offer(frame(0, b))
    }

    fun sendCtl(s: String) {
        if (dead.get()) return
        queue.offer(frame(1, s.toByteArray()))
    }

    /** Pehle bachi hui cheezein (jaise "BYE") bhejta hai, phir band karta hai. */
    fun closeGracefully() {
        silent = true
        if (!started) {
            shutdown(false)
        } else if (!queue.offer(POISON)) {
            shutdown(false)
        }
    }
}
