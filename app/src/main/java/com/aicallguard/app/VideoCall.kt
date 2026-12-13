package com.aicallguard.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.max

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Video call lagao (camera + mic ki permission chahiye). */
fun startVideoCall(ctx: Context, id: String) {
    val need = mutableListOf<String>()
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
        need.add(Manifest.permission.CAMERA)
    }
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
        need.add(Manifest.permission.RECORD_AUDIO)
    }
    if (need.isNotEmpty()) {
        ctx.findActivity()?.requestPermissions(need.toTypedArray(), 77)
        Toast.makeText(ctx, "कैमरा/माइक की permission देकर दोबारा वीडियो दबाइए", Toast.LENGTH_LONG).show()
        return
    }
    val err = CallManager.startCall(ctx, id, video = true)
    if (err != null) Toast.makeText(ctx, err, Toast.LENGTH_LONG).show()
    else ctx.startActivity(Intent(ctx, CallActivity::class.java))
}

/** Camera se chhoti JPEG frames (320 px, ~8 fps) nikalta hai. */
object VideoCapture {
    private var provider: ProcessCameraProvider? = null
    private var executor: ExecutorService? = null
    @Volatile private var generation = 0

    fun start(activity: ComponentActivity, front: Boolean, onFrame: (ByteArray, Bitmap) -> Unit) {
        stop()
        val gen = ++generation
        val future = ProcessCameraProvider.getInstance(activity)
        future.addListener({
            if (gen != generation) return@addListener
            try {
                val p = future.get()
                provider = p
                val ex = Executors.newSingleThreadExecutor()
                executor = ex
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .build()
                var last = 0L
                analysis.setAnalyzer(ex) { image ->
                    try {
                        val now = SystemClock.elapsedRealtime()
                        if (now - last >= 120) {
                            last = now
                            val raw = image.toBitmap()
                            val small = shrink(raw, image.imageInfo.rotationDegrees)
                            val out = ByteArrayOutputStream()
                            small.compress(Bitmap.CompressFormat.JPEG, 50, out)
                            onFrame(out.toByteArray(), small)
                        }
                    } catch (_: Exception) {
                    } finally {
                        image.close()
                    }
                }
                val sel = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                p.unbindAll()
                p.bindToLifecycle(activity, sel, analysis)
            } catch (e: Exception) {
                CallState.info = "⚠️ कैमरा शुरू नहीं हुआ: ${e.message}"
            }
        }, ContextCompat.getMainExecutor(activity))
    }

    private fun shrink(src: Bitmap, rotation: Int): Bitmap {
        val m = Matrix()
        if (rotation != 0) m.postRotate(rotation.toFloat())
        val s = 320f / max(src.width, src.height)
        m.postScale(s, s)
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }

    fun stop() {
        generation++
        try { provider?.unbindAll() } catch (_: Exception) {}
        provider = null
        try { executor?.shutdown() } catch (_: Exception) {}
        executor = null
    }
}
