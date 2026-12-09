package com.aicallguard.app

import android.bluetooth.BluetoothAdapter
import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import org.webrtc.DataChannel
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

/**
 * Poora calling system.
 * Do raaste: (1) Internet: Firebase se signaling + WebRTC DataChannel.
 *            (2) Bluetooth: seedha RFCOMM link (internet ke bina).
 */
object CallManager {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var app: Context

    private var pcf: PeerConnectionFactory? = null
    private var pc: PeerConnection? = null
    private var audioDc: DataChannel? = null
    private var ctlDc: DataChannel? = null
    private var callDoc: DocumentReference? = null
    private val regs = mutableListOf<ListenerRegistration>()

    private var isCaller = false
    private var isBt = false
    @Volatile private var btLink: BtLink? = null
    private var wasAi = false
    private var recordedThisCall = false
    @Volatile private var remoteSet = false
    @Volatile private var answerApplied = false
    private val pendingCands = mutableListOf<IceCandidate>()
    private var pendingOffer: Map<*, *>? = null
    @Volatile private var connectedOnce = false

    private var capture: MicCapture? = null
    private var playback: Playback? = null
    private var agent: AiAgent? = null
    @Volatile private var recorder: CallRecorder? = null
    @Volatile private var ringbackOn = false
    private var timeoutRunnable: Runnable? = null

    private fun db() = FirebaseFirestore.getInstance()

    private fun factory(): PeerConnectionFactory {
        pcf?.let { return it }
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(app).createInitializationOptions()
        )
        val f = PeerConnectionFactory.builder().createPeerConnectionFactory()
        pcf = f
        return f
    }

    private fun peerLabel(): String {
        val n = Contacts.display(app, CallState.peerId, CallState.peerName)
        return if (n == CallState.peerId) CallState.peerId else "$n (${CallState.peerId})"
    }

    private fun resetFlags() {
        remoteSet = false
        answerApplied = false
        pendingCands.clear()
        pendingOffer = null
        connectedOnce = false
        wasAi = false
        recordedThisCall = false
        isBt = false
        btLink = null
        CallState.muted = false
        CallState.speaker = false
        CallState.aiHandling = false
        CallState.ownerRinging = false
        CallState.startedAt = 0L
        CallState.info = ""
        CallState.onHold = false
        CallState.remoteHold = false
        CallState.recording = false
        CallState.remoteRecording = false
        CallState.note = ""
    }

    // ================= Bluetooth =================

    val btSink: BtSink = object : BtSink {
        override fun audio(l: BtLink, b: ByteArray) {
            if (l === btLink) onAudio(b)
        }

        override fun ctl(l: BtLink, s: String) {
            if (l === btLink) onCtl(s)
        }

        override fun closed(l: BtLink) {
            main.post {
                if (l === btLink && CallState.phase != Phase.IDLE) {
                    finishCall("Bluetooth कनेक्शन टूट गया")
                }
            }
        }
    }

    /** Error ho to message lautata hai, warna null. */
    @Suppress("DEPRECATION")
    fun startBtCall(ctx: Context, address: String): String? {
        app = ctx.applicationContext
        if (CallState.phase != Phase.IDLE) return "पहले से एक कॉल चल रही है"
        val adapter = BluetoothAdapter.getDefaultAdapter() ?: return "इस फ़ोन में Bluetooth नहीं है"
        if (!adapter.isEnabled) return "पहले Bluetooth चालू कीजिए"
        val dev = try {
            adapter.getRemoteDevice(address)
        } catch (e: Exception) {
            return "गलत device"
        }

        resetFlags()
        isCaller = true
        isBt = true
        callDoc = null
        CallState.phase = Phase.OUTGOING
        CallState.peerId = address
        CallState.peerName = try { dev.name ?: "" } catch (e: Exception) { "" }
        scheduleTimeout(Config.RING_TIMEOUT_MS + 15_000L, "कोई जवाब नहीं")

        Thread {
            try {
                try { adapter.cancelDiscovery() } catch (_: Exception) {}
                val sock = dev.createRfcommSocketToServiceRecord(BtLink.SERVICE_UUID)
                sock.connect()
                val link = BtLink(sock, btSink)
                main.post {
                    if (CallState.phase == Phase.OUTGOING && isBt) {
                        btLink = link
                        link.start()
                    } else {
                        link.closeGracefully()
                    }
                }
            } catch (e: Exception) {
                fail("जुड़ नहीं पाया — सामने वाले फ़ोन में Bluetooth रिसीव ON है और दोनों pair हैं?")
            }
        }.start()
        return null
    }

    fun onBtIncoming(ctx: Context, link: BtLink) {
        app = ctx.applicationContext
        val addr = link.deviceAddress
        val nm = link.deviceName

        // Block ki hui device ya busy: seedha mana kar do
        if (CallState.phase != Phase.IDLE ||
            Prefs.isBlocked(app, addr) || (nm.isNotBlank() && Prefs.isBlocked(app, nm))
        ) {
            link.start()
            link.sendCtl("BUSY")
            link.closeGracefully()
            return
        }

        resetFlags()
        isCaller = false
        isBt = true
        callDoc = null
        btLink = link
        CallState.peerId = addr.ifBlank { "Bluetooth" }
        CallState.peerName = nm
        CallState.phase = Phase.INCOMING
        link.start()
        scheduleTimeout(Config.RING_TIMEOUT_MS, "कॉल छूट गई")

        val trusted = Prefs.isTrusted(app, addr) || (nm.isNotBlank() && Prefs.isTrusted(app, nm))
        if (!trusted && Prefs.aiMode(app)) {
            acceptCall(true)
        } else {
            Ringer.start(app)
            Notifier.incoming(app, "Incoming call", peerLabel())
        }
    }

    private fun btAccept(asAi: Boolean) {
        Ringer.stop()
        Notifier.cancelIncoming(app)
        timeoutRunnable?.let { main.removeCallbacks(it) }
        CallState.aiHandling = asAi
        wasAi = asAi
        CallState.phase = Phase.CONNECTING
        sendCtl("ACCEPT")
        onConnected()
    }

    // ================= Internet: Outgoing =================

    /** Error ho to message lautata hai, warna null. */
    fun startCall(ctx: Context, toId: String): String? {
        app = ctx.applicationContext
        if (CallState.phase != Phase.IDLE) return "पहले से एक कॉल चल रही है"
        val me = Prefs.myId(app)
        if (toId == me) return "आप अपने आप को कॉल नहीं कर सकते"
        resetFlags()
        isCaller = true
        CallState.phase = Phase.OUTGOING
        CallState.peerId = toId
        CallState.peerName = Contacts.nameOrNull(app, toId) ?: ""

        val doc = db().collection("calls").document()
        callDoc = doc
        createPeer()
        val p = pc ?: return "कॉल शुरू नहीं हो पाई"

        val a = p.createDataChannel("audio", DataChannel.Init().apply {
            ordered = false
            maxRetransmits = 0
        })
        val c = p.createDataChannel("ctl", DataChannel.Init())
        audioDc = a
        ctlDc = c
        a.registerObserver(DcObs(a))
        c.registerObserver(DcObs(c))

        p.createOffer(sdpObs(onCreate = { sdp ->
            pc?.setLocalDescription(sdpObs(onSet = {
                doc.set(
                    mapOf(
                        "from" to me,
                        "fromName" to Prefs.name(app),
                        "to" to toId,
                        "status" to "ringing",
                        "offer" to mapOf("type" to "offer", "sdp" to sdp.description),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).addOnFailureListener { fail("Server से जुड़ नहीं पाया: ${it.message}") }
                main.post {
                    watchDoc(doc)
                    watchCandidates("calleeCandidates")
                    scheduleTimeout(Config.RING_TIMEOUT_MS, "कोई जवाब नहीं")
                }
            }), sdp)
        }), MediaConstraints())
        return null
    }

    private fun scheduleTimeout(ms: Long, msg: String) {
        timeoutRunnable?.let { main.removeCallbacks(it) }
        val r = Runnable {
            if (CallState.phase != Phase.IDLE && CallState.phase != Phase.ACTIVE) {
                hangup(msg)
            }
        }
        timeoutRunnable = r
        main.postDelayed(r, ms)
    }

    // ================= Internet: Incoming =================

    fun onIncoming(ctx: Context, callId: String, data: Map<String, Any>) {
        app = ctx.applicationContext
        val ts = (data["createdAt"] as? Timestamp)?.toDate()?.time
        if (ts != null && System.currentTimeMillis() - ts > 60_000) return

        val doc = db().collection("calls").document(callId)
        val from =
