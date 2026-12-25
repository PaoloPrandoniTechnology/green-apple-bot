package org.prandoni.bot

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.opencv.android.OpenCVLoader
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.MatOfByte
import org.opencv.core.MatOfInt
import org.opencv.core.Rect
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.dnn.Dnn
import org.opencv.dnn.Net
import org.opencv.imgcodecs.Imgcodecs
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.FaceDetectorYN
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Quello che non è una persona. I gatti li riconosce il telefono da solo; le foto da far vedere a Gemini escono da qui solo coi visi già coperti. */
class Cose(private val ctx: Context) {
    private val lavoro = Executors.newSingleThreadExecutor { Thread(it, "cose") }
    private val ui = Handler(Looper.getMainLooper())
    private var rete: Net? = null
    private var visi: FaceDetectorYN? = null
    private var occupato = false
    private var rotto = false

    /** Un gatto: dov'è (centro, da -1 a 1), quanto è sicuro (0..1) e i colori del mantello. */
    class Gatto(val x: Float, val y: Float, val sicuro: Float, val colori: FloatArray)

    /** Un'occhiata: i gatti (se sicuri), quanto è probabile che ci sia una persona, gli oggetti riconosciuti e la foto dritta, che resta in casa. [vestiti] = i colori addosso alla persona, null se non si vede bene o se sono in più di una. */
    class Scena(val gatti: List<Gatto>, val persona: Float, val oggetti: Set<Int>, val foto: ByteArray?, val vestiti: FloatArray?)

    /** Nome → colori del mantello: li tiene il server della memoria, vedi MainActivity.usa. */
    var noti: Map<String, List<FloatArray>> = emptyMap()
    var falsi: List<FloatArray> = emptyList()          // «non è un gatto», detto in plancia
    fun chiudi() { lavoro.shutdown() }

    /** Guarda il fotogramma NV21; [fatto] arriva sul thread principale. Falso se sta ancora guardando quello di prima. */
    fun guarda(b: ByteArray, w: Int, h: Int, capovolto: Boolean, conFoto: Boolean, fatto: (Scena) -> Unit): Boolean {
        if (occupato || rotto) return false
        occupato = true
        val copia = b.copyOf()
        lavoro.execute {
            val scena = try { sciogli { m ->
                val nv = m(Mat(h * 3 / 2, w, CvType.CV_8UC1)); val foto = m(Mat())
                nv.put(0, 0, copia); Imgproc.cvtColor(nv, foto, Imgproc.COLOR_YUV2BGR_NV21)
                if (capovolto) Core.flip(foto, foto, -1)
                val alti = FloatArray(COSE); val v = arrayOfNulls<FloatArray>(1); val g = gatti(foto, alti, v)
                Scena(g, alti[0], alti.indices.filter { alti[it] >= .55f && it in Vedetta.OGGETTI }.toSet(), if (conFoto) jpeg(foto, m) else null, v[0])
            } } catch (e: Throwable) { Diario.scrivi("gatti: ${e.javaClass.simpleName} ${e.message}"); rotto = true; null }
            ui.post { occupato = false; if (scena != null) fatto(scena) }
        }
        return true
    }

    private fun jpeg(foto: Mat, m: Raccolta): ByteArray? = m(MatOfByte()).let { if (Imgcodecs.imencode(".jpg", foto, it, m(MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, 82)))) it.toArray() else null }

    /** [foto] rimpicciolita e quello che ci trova il modello: per ogni ingrandimento due tabelle, una riga per casella: quanto somiglia a ognuna delle 80 cose, e dove sono i quattro bordi. */
    private fun oggetti(foto: Mat, m: Raccolta): Pair<Mat, List<Mat>> {
        val n = rete ?: run { check(OpenCVLoader.initLocal()) { "OpenCV assente" }; Core.setNumThreads(2); Dnn.readNetFromONNX(modello(ctx, "oggetti.onnx")).also { rete = it } }       // due core: gli altri servono per sentire
        val scala = LATO / maxOf(foto.width(), foto.height()).toDouble()
        val piccola = m(Mat()); Imgproc.resize(foto, piccola, Size(foto.width() * scala, foto.height() * scala), 0.0, 0.0, Imgproc.INTER_AREA)
        val quadro = m(Mat(LATO, LATO, CvType.CV_8UC3, Scalar(0.0, 0.0, 0.0))); piccola.copyTo(m(quadro.submat(0, piccola.rows(), 0, piccola.cols())))
        // media e scala di NanoDet; il modello di OpenCV Zoo vuole i colori in ordine RGB
        n.setInput(m(Dnn.blobFromImage(quadro, 1 / 57.6, Size(LATO.toDouble(), LATO.toDouble()), Scalar(103.53, 116.28, 123.675), true, false)))
        val uscite = ArrayList<Mat>(); n.forward(uscite, n.unconnectedOutLayersNames); uscite.forEach { m(it) }
        return piccola to uscite
    }
    private fun tabella(t: Mat, colonne: Int, m: Raccolta) = FloatArray(t.total().toInt()).also { m(t.reshape(1, (t.total() / colonne).toInt())).get(0, 0, it) }
    private fun persona(foto: Mat) = sciogli { m -> oggetti(foto, m).second.filter { it.size(it.dims() - 1) == COSE }.maxOf { t -> tabella(t, COSE, m).let { v -> (v.indices step COSE).maxOf { v[it] } } } }

    /** I gatti di [foto] (colori BGR), dal più evidente. Al buio nessuno; e nessuno dove c'è anche una persona: capelli e maglioni scuri «somigliano» a un gatto (docs/ricerche/gatti.md). */
    private fun gatti(foto: Mat, alti: FloatArray = FloatArray(COSE), vestiti: Array<FloatArray?>? = null): List<Gatto> = sciogli { m ->
        val (piccola, uscite) = oggetti(foto, m)
        var cane = 0f
        val gente = ArrayList<Pair<Float, FloatArray>>(); val tutti = ArrayList<Pair<Float, FloatArray>>()
        for (t in uscite.filter { it.size(it.dims() - 1) == COSE }) {
            val voti = tabella(t, COSE, m); val caselle = voti.size / COSE; val fila = sqrt(caselle.toFloat()).roundToInt(); val passo = listOf(8, 16, 32, 64).minByOrNull { kotlin.math.abs(LATO / it - fila) }!!
            val bordi = uscite.first { it.size(it.dims() - 1) == BORDI && it.total().toInt() / BORDI == caselle }.let { tabella(it, BORDI, m) }
            for (i in 0 until caselle) {
                val v = voti[i * COSE + GATTO]; cane = maxOf(cane, voti[i * COSE + GATTO + 1]); for (k in 0 until COSE) if (voti[i * COSE + k] > alti[k]) alti[k] = voti[i * COSE + k]
                val uno = voti[i * COSE] >= .33f; val gatto = v >= SICURO && (0 until COSE).none { voti[i * COSE + it] > v }
                if (!uno && !gatto) continue
                fun lontano(lato: Int): Float { var s = 0f; var p = 0f; for (k in 0..7) { val e = exp(bordi[i * BORDI + lato * 8 + k]); s += e; p += e * k }; return p / s * passo }
                val cx = (i % fila) * passo + (passo - 1) / 2f; val cy = (i / fila) * passo + (passo - 1) / 2f
                val q = floatArrayOf(cx - lontano(0), cy - lontano(1), cx + lontano(2), cy + lontano(3))
                if (uno) gente.add(voti[i * COSE] to q)
                if (gatto) tutti.add(v to q)
            }
        }
        // il busto della persona più evidente; se ce n'è un'altra accanto non si sa di chi sono i vestiti
        val certi = gente.filter { it.first >= .5f }
        if (vestiti != null) certi.maxByOrNull { it.first }?.second?.let { p -> if (p[2] - p[0] >= 40 && p[3] - p[1] >= 60 && certi.all { (_, q) -> (q[0] + q[2]) / 2 in p[0]..p[2] && (q[1] + q[3]) / 2 in p[1]..p[3] }) vestiti[0] = colori(piccola, p, .25f, .4f, .85f, m) }
        if (Core.mean(piccola).`val`.take(3).average() < BUIO || cane > (tutti.maxOfOrNull { it.first } ?: 0f)) return@sciogli emptyList()
        val soli = ArrayList<Pair<Float, FloatArray>>()
        for (t in tutti.sortedByDescending { it.first }) if (soli.none { Logica.sovrapposti(it.second, t.second) > .4f } && gente.none { Logica.sovrapposti(it.second, t.second) > .35f }) soli.add(t)
        // solo il centro del riquadro: ai bordi c'è il pavimento
        soli.take(3).map { (v, r) -> Gatto(((r[0] + r[2]) / piccola.cols() - 1).coerceIn(-1f, 1f), ((r[1] + r[3]) / piccola.rows() - 1).coerceIn(-1f, 1f), v, colori(piccola, r, .22f, .22f, .78f, m)) }
    }

    /** I colori dentro il riquadro [r], senza i lati (una parte [lati] per lato) e solo fra [su] e [giu] della sua altezza. */
    private fun colori(piccola: Mat, r: FloatArray, lati: Float, su: Float, giu: Float, m: Raccolta): FloatArray {
        val x0 = r[0].coerceIn(0f, piccola.cols() - 2f); val y0 = r[1].coerceIn(0f, piccola.rows() - 2f); val x1 = r[2].coerceIn(x0 + 1, piccola.cols().toFloat()); val y1 = r[3].coerceIn(y0 + 1, piccola.rows().toFloat())
        val dentro = m(piccola.submat(Rect((x0 + (x1 - x0) * lati).toInt(), (y0 + (y1 - y0) * su).toInt(), ((x1 - x0) * (1 - 2 * lati)).toInt().coerceAtLeast(1), ((y1 - y0) * (giu - su)).toInt().coerceAtLeast(1))))
        // la stanza dice com'è la luce: riportandola a un grigio medio lo stesso gatto resta uguale di sera e di giorno
        val luce = Core.mean(piccola); val pari = m(Mat()); Core.multiply(dentro, Scalar(105 / maxOf(8.0, luce.`val`[0]), 105 / maxOf(8.0, luce.`val`[1]), 105 / maxOf(8.0, luce.`val`[2])), pari)
        val hsv = m(Mat()); Imgproc.cvtColor(pari, hsv, Imgproc.COLOR_BGR2HSV)
        val punti = ByteArray((hsv.total() * 3).toInt()); hsv.get(0, 0, punti)
        return Logica.mantello(punti)
    }

    /** [jpeg] raddrizzata di [gradi] in senso orario, rimpicciolita e coi visi coperti. null se qualcosa va storto: una foto non controllata non deve uscire. */
    fun copri(jpeg: ByteArray, gradi: Int, fatto: (ByteArray?) -> Unit) = lavoro.execute {
        val r = try { sciogli { m ->
            check(OpenCVLoader.initLocal()) { "OpenCV assente" }
            val intera = m(Imgcodecs.imdecode(m(MatOfByte(*jpeg)), Imgcodecs.IMREAD_COLOR or Imgcodecs.IMREAD_IGNORE_ORIENTATION)); check(!intera.empty()) { "foto illeggibile" }
            val s = minOf(1.0, 1280.0 / maxOf(intera.width(), intera.height()))
            var foto = m(Mat()); Imgproc.resize(intera, foto, Size(intera.width() * s, intera.height() * s), 0.0, 0.0, Imgproc.INTER_AREA)
            fun gira(quarti: Int) { if (quarti % 4 != 0) foto = m(Mat()).also { Core.rotate(foto, it, listOf(Core.ROTATE_90_CLOCKWISE, Core.ROTATE_180, Core.ROTATE_90_COUNTERCLOCKWISE)[quarti % 4 - 1]) } }
            gira(gradi / 90)
            var coperti = 0
            repeat(4) {          // in tutti e quattro i versi: il telefono in mano può essere girato comunque
                val d = visi ?: FaceDetectorYN.create(modello(ctx, "trova.onnx"), "", Size(1.0, 1.0), .5f, .3f, 50).also { visi = it }
                d.inputSize = Size(foto.width().toDouble(), foto.height().toDouble())
                val t = m(Mat()); d.detect(foto, t)
                // un piatto di spaghetti «somiglia» a un viso all'81%: se non è evidentissimo ci dev'essere anche una persona. Nel dubbio si copre
                val gente = t.rows() > 0 && persona(foto) >= .35f
                for (i in 0 until t.rows()) { val (x, y, w, h) = (0..3).map { t.get(i, it)[0] }
                    if (!gente && t.get(i, 14)[0] < .9) continue
                    Imgproc.rectangle(foto, org.opencv.core.Point(x - w * .2, y - h * .25), org.opencv.core.Point(x + w * 1.2, y + h * 1.2), Scalar(128.0, 128.0, 128.0), -1); coperti++ }
                gira(1)
            }
            val b = m(MatOfByte()); check(Imgcodecs.imencode(".jpg", foto, b, m(MatOfInt(Imgcodecs.IMWRITE_JPEG_QUALITY, 85)))) { "foto non salvata" }
            Diario.scrivi("foto pronta: ${b.total() / 1024} kB, visi coperti $coperti")
            b.toArray()
        } } catch (e: Throwable) { Diario.scrivi("foto: ${e.javaClass.simpleName} ${e.message}"); null }
        ui.post { fatto(r) }
    }

    /** Banco di prova (solo debug): ogni foto della cartella, com'è, più buia, più chiara e con luce calda. */
    fun prova(cartella: File, scrivi: (String) -> Unit) = lavoro.execute {
        check(OpenCVLoader.initLocal()); val visti = LinkedHashMap<String, FloatArray>()
        for (f in cartella.listFiles()!!.sorted()) for ((nome, k) in listOf("" to Scalar(1.0, 1.0, 1.0), " buia" to Scalar(.45, .45, .45), " chiara" to Scalar(1.4, 1.4, 1.4), " calda" to Scalar(.7, .9, 1.1), " spostata" to Scalar(1.0, 1.0, 1.0))) {
            var foto = Imgcodecs.imread(f.path); if (nome == " spostata") { foto = foto.submat(foto.rows() / 8, foto.rows(), 0, foto.cols() * 7 / 8); Core.flip(foto, foto, 1) }; Core.multiply(foto, k, foto)
            val da = System.nanoTime(); val g = gatti(foto).firstOrNull()
            scrivi("${f.name}$nome gatto ${"%.2f".format(g?.sicuro ?: 0f)} in ${(System.nanoTime() - da) / 1_000_000} ms, centro ${g?.x} ${g?.y}"); if (g != null) visti[f.name + nome] = g.colori
        }
        for (f in cartella.listFiles()!!.sorted()) { val x = Imgcodecs.imread(f.path); scrivi("persona in ${f.name} ${"%.2f".format(persona(x))}") }
        for ((a, x) in visti) scrivi("$a: " + visti.map { (b, y) -> "$b ${"%.2f".format(Logica.simili(x, y))}" }.joinToString(" "))
    }

    /** Chi lavora con OpenCV deve liberare la memoria da solo: tutto quello che passa da [m] si libera alla fine. */
    private inline fun <T> sciogli(f: (m: Raccolta) -> T): T { val r = Raccolta(); try { return f(r) } finally { r.tutte.forEach { it.release() } } }
    private class Raccolta { val tutte = ArrayList<Mat>(); operator fun <M : Mat> invoke(x: M): M { tutte.add(x); return x } }

    private companion object { const val LATO = 416; const val COSE = 80; const val BORDI = 32; const val GATTO = 15; const val SICURO = .4f; const val BUIO = 20 }
}
