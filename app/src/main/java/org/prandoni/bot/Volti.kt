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

    /** Cerca il viso più grande nel fotogramma NV21 [b]; [fatto] arriva sul thread principale con l'impronta, solo se il viso è di fronte e largo almeno [minimo]; vicino = abbastanza grande da fidarsene per i ricordi. */
    fun guarda(b: ByteArray, w: Int, h: Int, capovolto: Boolean, minimo: Int = MINIMO, fatto: (impronta: FloatArray, vicino: Boolean) -> Unit) {
        if (occupato || rotto) return
        occupato = true
        val copia = b.copyOf()
        lavoro.execute {
            val i = try { impronta(copia, w, h, capovolto, minimo) } catch (e: Throwable) { Diario.scrivi("volti: ${e.javaClass.simpleName} ${e.message}"); rotto = true; null }
            ui.post { occupato = false; if (i != null) fatto(i.first, i.second >= MINIMO) }
        }
    }

    private fun impronta(b: ByteArray, w: Int, h: Int, capovolto: Boolean, minimo: Int): Pair<FloatArray, Double>? {
        if (trova == null) {
            check(OpenCVLoader.initLocal()) { "OpenCV assente" }
            Core.setNumThreads(2)          // come in Cose: gli altri core servono per sentire
            trova = FaceDetectorYN.create(modello(ctx, "trova.onnx"), "", Size(w.toDouble(), h.toDouble()), .85f, .3f, 20)
            riconosce = FaceRecognizerSF.create(modello(ctx, "riconosce.onnx"), "")
        }
        val nv = Mat(h * 3 / 2, w, CvType.CV_8UC1); val foto = Mat(); val visi = Mat(); val ritaglio = Mat(); val f = Mat()
        try {
            nv.put(0, 0, b); Imgproc.cvtColor(nv, foto, Imgproc.COLOR_YUV2BGR_NV21)
            if (capovolto) Core.flip(foto, foto, -1)
            // prima una ricerca a metà misura, che costa un quarto: quasi sempre non c'è nessuno da guardare meglio
            conto[0]++
            Imgproc.resize(foto, ritaglio, Size(w / 2.0, h / 2.0), 0.0, 0.0, Imgproc.INTER_AREA)
            trova!!.scoreThreshold = .6f; trova!!.inputSize = Size(w / 2.0, h / 2.0); trova!!.detect(ritaglio, visi)
            if ((0 until visi.rows()).none { visi.get(it, 2)[0] >= minimo * .4 }) return null
            trova!!.scoreThreshold = .85f; trova!!.inputSize = Size(w.toDouble(), h.toDouble()); trova!!.detect(foto, visi)
            // riga: x, y, larghezza, altezza, occhio, occhio, naso, bocca, bocca (x e y), sicurezza
            val r = (0 until visi.rows()).maxByOrNull { visi.get(it, 2)[0] } ?: return null
            fun v(k: Int) = visi.get(r, k)[0]
            val occhi = abs(v(6) - v(4)); conto[1]++; conto[2] = maxOf(conto[2], v(2).toInt())
            if (v(2) < minimo || abs(v(8) - (v(4) + v(6)) / 2) > occhi * .35) return null      // lontano o di profilo: non ci si fida
            riconosce!!.alignCrop(foto, visi.row(r), ritaglio); riconosce!!.feature(ritaglio, f)
            return FloatArray(f.total().toInt()).also { f.reshape(1, 1).get(0, 0, it) } to v(2)
        } finally { listOf(nv, foto, visi, ritaglio, f).forEach { it.release() } }
    }

    fun impara(nome: String, impronte: List<FloatArray>) = archivio.impara(nome, impronte)
    fun dimentica(nome: String) = archivio.dimentica(nome)
    fun ricomincia() { conto = IntArray(3) }
    fun chiudi() { lavoro.shutdown() }

    companion object { const val LONTANO = 40; private const val MINIMO = 60 }      // punti di larghezza del viso: a 640×480 è circa un metro e mezzo
}

/** OpenCV vuole un file vero, non una risorsa dell'app. */
fun modello(ctx: Context, nome: String): String = synchronized(Volti::class.java) { File(ctx.noBackupFilesDir, nome).also { f ->
    if (f.length() == 0L) { val t = File(f.path + ".tmp"); ctx.assets.open("volti/$nome").use { i -> t.outputStream().use { i.copyTo(it); it.fd.sync() } }; check(t.renameTo(f)) { "$nome non copiato" } }
}.path }
