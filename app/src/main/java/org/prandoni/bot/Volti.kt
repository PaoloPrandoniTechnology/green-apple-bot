package org.prandoni.bot

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.FaceDetectorYN
import org.opencv.objdetect.FaceRecognizerSF
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.abs

/**
 * Riconosce le persone, tutto nel telefono: di un viso si tengono solo 128 numeri (l'impronta), mai la foto.
 * Le impronte stanno nella cartella privata dell'app: non vanno in rete, in Home Assistant o su GitHub.
 */
class Volti(private val ctx: Context) {
    private val lavoro = Executors.newSingleThreadExecutor { Thread(it, "volti") }
    private val ui = Handler(Looper.getMainLooper())
    private val archivio = Impronte(File(ctx.filesDir, "volti.json"))
    private var trova: FaceDetectorYN? = null
    private var riconosce: FaceRecognizerSF? = null
    private var occupato = false
    private var rotto = false
    /** Per il diario: quanti fotogrammi guardati, quanti visi, quanto era largo il più grande. */
    @Volatile var conto = IntArray(3); private set

    /** Nome → impronte. */
    val noti get() = archivio.note

    /** Cerca il viso più grande nel fotogramma NV21 [b]; [fatto] arriva sul thread principale con l'impronta, solo se il viso è grande e di fronte. */
    fun guarda(b: ByteArray, w: Int, h: Int, capovolto: Boolean, fatto: (FloatArray) -> Unit) {
        if (occupato || rotto) return
        occupato = true
        val copia = b.copyOf()
        lavoro.execute {
            val i = try { impronta(copia, w, h, capovolto) } catch (e: Throwable) { Diario.scrivi("volti: ${e.javaClass.simpleName} ${e.message}"); rotto = true; null }
            ui.post { occupato = false; if (i != null) fatto(i) }
        }
    }

    private fun impronta(b: ByteArray, w: Int, h: Int, capovolto: Boolean): FloatArray? {
        if (trova == null) {
            check(OpenCVLoader.initLocal()) { "OpenCV assente" }
            trova = FaceDetectorYN.create(modello(ctx, "trova.onnx"), "", Size(w.toDouble(), h.toDouble()), .85f, .3f, 20)
            riconosce = FaceRecognizerSF.create(modello(ctx, "riconosce.onnx"), "")
        }
        val nv = Mat(h * 3 / 2, w, CvType.CV_8UC1); val foto = Mat(); val visi = Mat(); val ritaglio = Mat(); val f = Mat()
        try {
            nv.put(0, 0, b); Imgproc.cvtColor(nv, foto, Imgproc.COLOR_YUV2BGR_NV21)
            if (capovolto) Core.flip(foto, foto, -1)
            trova!!.inputSize = Size(w.toDouble(), h.toDouble()); trova!!.detect(foto, visi)
            // riga: x, y, larghezza, altezza, occhio, occhio, naso, bocca, bocca (x e y), sicurezza
            conto[0]++
            val r = (0 until visi.rows()).maxByOrNull { visi.get(it, 2)[0] } ?: return null
            fun v(k: Int) = visi.get(r, k)[0]
            val occhi = abs(v(6) - v(4)); conto[1]++; conto[2] = maxOf(conto[2], v(2).toInt())
            if (v(2) < MINIMO || abs(v(8) - (v(4) + v(6)) / 2) > occhi * .35) return null      // lontano o di profilo: non ci si fida
            riconosce!!.alignCrop(foto, visi.row(r), ritaglio); riconosce!!.feature(ritaglio, f)
            return FloatArray(f.total().toInt()).also { f.reshape(1, 1).get(0, 0, it) }
        } finally { listOf(nv, foto, visi, ritaglio, f).forEach { it.release() } }
    }

    fun impara(nome: String, impronte: List<FloatArray>) = archivio.impara(nome, impronte)
    fun dimentica(nome: String) = archivio.dimentica(nome)
    fun ricomincia() { conto = IntArray(3) }
    fun chiudi() { lavoro.shutdown() }

    private companion object { const val MINIMO = 60 }      // punti di larghezza del viso: a 640×480 è circa un metro e mezzo
}

/** OpenCV vuole un file vero, non una risorsa dell'app. */
fun modello(ctx: Context, nome: String): String = synchronized(Volti::class.java) { File(ctx.noBackupFilesDir, nome).also { f ->
    if (f.length() == 0L) { val t = File(f.path + ".tmp"); ctx.assets.open("volti/$nome").use { i -> t.outputStream().use { i.copyTo(it); it.fd.sync() } }; check(t.renameTo(f)) { "$nome non copiato" } }
}.path }
