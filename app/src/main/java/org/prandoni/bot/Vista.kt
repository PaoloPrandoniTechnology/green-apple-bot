@file:Suppress("DEPRECATION")
package org.prandoni.bot

import android.graphics.ImageFormat
import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.os.SystemClock

/**
 * Telecamera frontale: si accorge di chi passa (movimento) e dove sta il viso (riconoscitore del telefono, se c'è).
 * Le immagini non vengono salvate né mandate fuori: esce solo la foto di [scatta], quando gliela chiedono e la plancia lo permette. Camera1 apposta: su Android 9 dà visi e fotogrammi in poche righe.
 */
class Vista(private val luce: (griglia: IntArray, colonne: Int) -> Unit, private val visto: (x: Float, y: Float, viso: Boolean) -> Unit) {
    private var cam: Camera? = null
    private var prima: IntArray? = null
    private var ultimo = 0L
    private var confronto = 0L
    private var ultimoViso = 0L
    private val quadro = SurfaceTexture(0).apply { detachFromGLContext() }

    /** Se c'è, riceve i fotogrammi interi (NV21) per riconoscere chi è. Valgono solo durante la chiamata. */
    var foto: ((ByteArray, Int, Int) -> Unit)? = null

    val accesa get() = cam != null

    fun accendi() {
        if (cam != null || scatto) return
        val info = Camera.CameraInfo()
        val n = (0 until Camera.getNumberOfCameras()).firstOrNull { Camera.getCameraInfo(it, info); info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT } ?: return
        try {
            val c = Camera.open(n).also { cam = it }
            val p = c.parameters
            val s = p.supportedPreviewSizes.filter { it.width >= 640 }.minByOrNull { it.width * it.height } ?: p.previewSize
            p.setPreviewSize(s.width, s.height)
            p.previewFormat = ImageFormat.NV21
            p.supportedPreviewFpsRange.minByOrNull { it[1] }?.let { p.setPreviewFpsRange(it[0], it[1]) }   // meno calore
            c.parameters = p
            c.setPreviewTexture(quadro)
            c.addCallbackBuffer(ByteArray(s.width * s.height * 3 / 2))
            c.setPreviewCallbackWithBuffer { b, k -> guarda(b, s.width, s.height); k.addCallbackBuffer(b) }
            c.setFaceDetectionListener { visi, _ ->
                visi.maxByOrNull { it.rect.width() }?.let {
                    ultimoViso = SystemClock.elapsedRealtime()
                    visto(it.rect.exactCenterX() / 1000, it.rect.exactCenterY() / 1000, true)
                }
            }
            c.setErrorCallback { e, _ -> Diario.scrivi("telecamera caduta: $e"); spegni() }
            c.startPreview()
            if (p.maxNumDetectedFaces > 0) c.startFaceDetection()
        } catch (e: Exception) { Diario.scrivi("telecamera", e); spegni() }
    }

    fun spegni() { cam?.apply { setPreviewCallbackWithBuffer(null); stopPreview(); release() }; cam = null; prima = null }

    private var scatto = false
    var finta: ByteArray? = null          // solo per le prove: una foto da usare al posto della telecamera
    private val ui = android.os.Handler(android.os.Looper.getMainLooper())

    /** Una foto grande, da davanti o da [dietro]; [poi] la riceve con i gradi (in senso orario) che servono a raddrizzarla, null se non riesce. Dopo la telecamera va riaccesa. */
    fun scatta(dietro: Boolean, schermo: Int, zitta: Boolean, poi: (ByteArray?, Int) -> Unit) {
        if (scatto) return poi(null, 0)
        finta?.let { finta = null; return poi(it, 0) }
        spegni(); scatto = true
        val info = Camera.CameraInfo(); val verso = if (dietro) Camera.CameraInfo.CAMERA_FACING_BACK else Camera.CameraInfo.CAMERA_FACING_FRONT
        var c: Camera? = null
        fun fine(foto: ByteArray?) {
            if (!scatto) return
            scatto = false; ui.removeCallbacksAndMessages(null)
            try { c?.release() } catch (_: RuntimeException) {}
            poi(foto, if (dietro) (info.orientation - schermo + 360) % 360 else (info.orientation + schermo) % 360)
        }
        try {
            val n = (0 until Camera.getNumberOfCameras()).first { Camera.getCameraInfo(it, info); info.facing == verso }
            c = Camera.open(n)
            val p = c.parameters
            p.supportedPictureSizes.filter { it.width >= 1600 }.minByOrNull { it.width * it.height }?.let { p.setPictureSize(it.width, it.height) }
            if (Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE in p.supportedFocusModes) p.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            c.parameters = p
            if (zitta) c.enableShutterSound(false)
            c.setPreviewTexture(quadro); c.startPreview()
            ui.postDelayed({ try { c.takePicture(null, null) { foto, _ -> fine(foto) } } catch (e: RuntimeException) { Diario.scrivi("scatto", e); fine(null) } }, 1300)          // il tempo di regolare luce e fuoco
            ui.postDelayed({ fine(null) }, 6000)
        } catch (e: Exception) { Diario.scrivi("scatto", e); fine(null) }
    }

    private fun guarda(b: ByteArray, w: Int, h: Int) {
        val ora = SystemClock.elapsedRealtime()
        if (ora - ultimo < 140) return
        ultimo = ora
        val nitida = IntArray(NITIDA * NITIDA * 3 / 4) { i ->
            val o = (i / NITIDA) * h / (NITIDA * 3 / 4) * w + (i % NITIDA) * w / NITIDA
            ((b[o].toInt() and 255) + (b[o + 1].toInt() and 255) + (b[o + w].toInt() and 255) + (b[o + w + 1].toInt() and 255)) / 4
        }
        luce(nitida, NITIDA)
        foto?.invoke(b, w, h)
        if (ora - confronto < 200) return      // il movimento si cerca cinque volte al secondo
        confronto = ora
        val g = IntArray(COLONNE * RIGHE) { i ->
            // media di 16 punti per cella, contro il rumore al buio
            val x0 = (i % COLONNE) * w / COLONNE; val y0 = (i / COLONNE) * h / RIGHE
            var s = 0
            for (k in 0 until 16) s += b[(y0 + (k / 4) * h / RIGHE / 4) * w + x0 + (k % 4) * w / COLONNE / 4].toInt() and 255
            s / 16
        }
        prima?.let { Logica.movimento(it, g, COLONNE) }?.let { (x, y) -> if (ora - ultimoViso > 1500) visto(x, y, false) }
        prima = g
    }

    private companion object { const val COLONNE = 32; const val RIGHE = 24; const val NITIDA = 80 }
}
