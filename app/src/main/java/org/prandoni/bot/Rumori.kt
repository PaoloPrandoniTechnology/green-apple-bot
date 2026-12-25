package org.prandoni.bot

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.opencv.android.OpenCVLoader
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.dnn.Dnn
import org.opencv.dnn.Net
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.sqrt

/**
 * I rumori di casa mentre è a riposo: vetri, allarmi, colpi, miagolii. Li riconosce il telefono da solo (YAMNet) e tiene solo gli ultimi secondi, in memoria.
 * Se nel pezzo si sente una voce, [fatto] riceve l'evento senza audio: quello che si dice in casa non si registra mai. Senza tipo = solo voci.
 */
class Rumori(private val ctx: Context, private val musica: () -> Unit = {}, private val fatto: (tipo: Rumore?, wav: ByteArray?, voci: Boolean, impronta: ByteArray?) -> Unit) {
    private val lavoro = Executors.newSingleThreadExecutor { Thread(it, "rumori") }
    private val ui = Handler(Looper.getMainLooper())
    private var rete: Net? = null
    @Volatile private var occupato = false
    @Volatile private var rotto = false
    private val giro = ShortArray(HZ * 6); private var scritti = 0L; private var esaminati = 0L
    private var trovato: Rumore? = null; private var quanto = 0f; private var chiude = 0L; private var parole = 0
    private val insiste = Insiste(); val suona = Suona()

    fun ricomincia() { scritti = 0; esaminati = 0; trovato = null }
    fun chiudi() { lavoro.shutdown() }

    /** Audio del microfono com'è, prima di ogni regolazione. Sempre dallo stesso thread. [eventi] = no: dice solo se c'è musica o se qualcuno parla. */
    fun sente(b: ByteArray, n: Int, eventi: Boolean = true) {
        if (rotto) return
        for (i in 0 until n / 2) giro[((scritti + i) % giro.size).toInt()] = ((b[2 * i].toInt() and 255) or (b[2 * i + 1].toInt() shl 8)).toShort()
        scritti += n / 2
        if (!eventi) trovato = null
        val t = trovato
        if (t != null && scritti >= chiude && !occupato) { trovato = null; val pezzo = ultimi(minOf(scritti, giro.size.toLong()).toInt()); return fai { consegna(t, pezzo) } }
        if (scritti < FINESTRA || scritti - esaminati < HZ / 2 || occupato) return
        esaminati = scritti
        val w = ultimi(FINESTRA)
        if (Logica.volume(w) < SILENZIO) return
        val fino = scritti
        fai {
            val v = voti(w, 0)
            if (suona.sente(v, SystemClock.elapsedRealtime())) ui.post(musica)
            if (!eventi) return@fai
            // parlano: due finestre di fila, e una volta sola ogni tanto
            if (v[0] >= .5f) { if (++parole == 2) ui.post { fatto(null, null, true, null) } } else parole = 0
            if (insiste.sente(v, SystemClock.elapsedRealtime())) ui.post { fatto(Rumore.INSISTE, null, false, null) }
            val (r, s) = Logica.rumore(v) ?: return@fai
            if (trovato == null) { trovato = r; quanto = s; chiude = fino + 2 * HZ } else if (s > quanto) { trovato = r; quanto = s }
        }
    }

    private fun ultimi(n: Int) = ShortArray(n) { giro[((scritti - n + it) % giro.size).toInt()] }
    private fun fai(cosa: () -> Unit) {
        occupato = true
        lavoro.execute { try { cosa() } catch (e: Throwable) { rotto = true; Diario.scrivi("rumori: ${e.javaClass.simpleName} ${e.message}") } finally { occupato = false } }
    }

    /** Si riascolta tutto il pezzo: basta un dubbio di voce e l'audio si butta. */
    private fun consegna(t: Rumore, pezzo: ShortArray) {
        val tutti = (0..pezzo.size - FINESTRA step HZ / 2).map { voti(pezzo, it) }
        val r = Logica.davvero(t, tutti) ?: return
        val voce = tutti.isEmpty() || tutti.any { Logica.voce(it) }
        val wav = if (voce) null else Logica.wav(pezzo, HZ); val i = if (voce) null else Note.impronta(Note.righe(pezzo))
        ui.post { fatto(r, wav, voce, i) }
    }
    /** C'è una voce in questo pezzo? Nel dubbio sì. Aspetta la risposta: mai dal thread principale. */
    fun voce(s: ShortArray): Boolean = rotto || try { lavoro.submit<Boolean> { (0..s.size - FINESTRA step HZ / 2).any { Logica.voce(voti(s, it)) } }.get() } catch (_: Exception) { true }

    /** Un suono che vale la pena di chiedere: niente voci né musica (la sigla di un programma si ripete tutti i giorni), e non uno che sa già dire. */
    fun ignoto(s: ShortArray): Boolean = !rotto && try { lavoro.submit<Boolean> { (0..s.size - FINESTRA step HZ / 2).map { voti(s, it) }.let { l -> l.none { v -> Logica.voce(v) || v[132] >= .3f || Logica.rumore(v)?.first.let { it != null && it !in Rumore.VAGHI } } } }.get() } catch (_: Exception) { false }

    private fun voti(s: ShortArray, da: Int): FloatArray {
        val n = rete ?: run { check(OpenCVLoader.initLocal()) { "OpenCV assente" }; Dnn.readNetFromONNX(modello(ctx, "suoni.onnx")).also { rete = it } }
        val m = Mat(intArrayOf(1, 1, 1, FINESTRA), CvType.CV_32F)
        m.put(intArrayOf(0, 0, 0, 0), FloatArray(FINESTRA) { s[da + it] / 32768f })
        n.setInput(m); val u = n.forward()
        return FloatArray(521).also { val r = u.reshape(1, 1); r.get(0, 0, it); r.release(); u.release(); m.release() }
    }

    /** Banco di prova (solo debug): ogni wav della cartella (16 kHz mono) passa da qui come dal microfono. */
    fun prova(cartella: File, scrivi: (String) -> Unit) = lavoro.execute {
        for (f in cartella.listFiles()!!.sorted()) {
            val b = f.readBytes(); val s = ShortArray((b.size - 44) / 2) { ((b[44 + 2 * it].toInt() and 255) or (b[45 + 2 * it].toInt() shl 8)).toShort() }
            val da = SystemClock.elapsedRealtime(); val tutti = (0..s.size - FINESTRA step HZ / 2).filter { Logica.volume(s.copyOfRange(it, it + FINESTRA)) >= SILENZIO }.map { voti(s, it) }
            val alti = FloatArray(521) { k -> tutti.maxOfOrNull { it[k] } ?: 0f }
            scrivi("${f.name} ${tutti.mapNotNull { Logica.rumore(it) }.maxByOrNull { it.second / it.first.soglia }?.let { "${Logica.davvero(it.first, tutti) ?: "niente (${it.first})"} %.2f".format(it.second) } ?: "-"} voce ${tutti.any { Logica.voce(it) }} | " +
                alti.indices.sortedByDescending { alti[it] }.take(6).joinToString(" ") { "$it:%.2f".format(alti[it]) } + " | ${(SystemClock.elapsedRealtime() - da) / maxOf(1, tutti.size)} ms")
        }
        scrivi("fine rumori")
    }

    companion object { const val HZ = 16000; const val FINESTRA = 15600; const val SILENZIO = 40.0 }
}

/** [classi] sono i numeri di YAMNet; [soglia] dal banco di prova. [forte] = importante sempre, e l'avviso parte subito. */
enum class Rumore(val detto: String, val soglia: Float, val importanza: Int, vararg val classi: Int) {
    VETRO("un vetro che si rompe", .4f, 3, 437, 464), ALLARME("una sirena o un allarme", .4f, 3, 390, 391, 393, 394),
    /** Vetro sicuro ma rottura incerta: può essere una stoviglia. Lo segna e chiede in plancia, senza reazioni né allarmi. */
    FORSE_VETRO("qualcosa che somiglia a un vetro che si rompe", 1f, 2),
    /** Sveglie, forni, lavatrici: per il modello sono «allarmi» anche loro (banco del 24/12/2026: 14 su 14). Diventa importante solo se non smette. */
    SEGNALE("una sveglia o un segnale acustico", .4f, 1, 382, 389, 392), INSISTE("un segnale acustico che non smette da un minuto", 1f, 3),
    URLO("un urlo", .4f, 2, 11),
    GATTO("un gatto che miagola", .4f, 1, 76, 77, 78, 80), CANE("un cane che abbaia", .4f, 1, 69, 70, 71, 73), PIANTO("qualcuno che piange", .5f, 2, 19, 20),
    CAMPANELLO("il campanello", .4f, 1, 349, 350), TELEFONO("un telefono che squilla", .4f, 1, 384, 385), PORTA("una porta, o qualcuno che bussa", .4f, 1, 348, 352, 353),
    COLPO("un colpo forte", .4f, 2, 454, 460, 463, 420, 421, 430);
    val forte get() = importanza == 3
    /** Il suo nome nell'elenco dei suoni in plancia: «gatto» è già quello visto. */
    val chiave get() = if (this == GATTO) "gatto_voce" else if (this == FORSE_VETRO) "vetro" else name.lowercase()
    /** Sa che cosa sono in generale, ma non di chi: il forno, la lavatrice o la sveglia. */
    companion object { val VAGHI = setOf(SEGNALE, CAMPANELLO, TELEFONO) }
}

/** Un segnale che continua: il rilevatore di fumo suona per minuti, la lavatrice no. Le pause fra un bip e l'altro non contano. */
class Insiste {
    private var da = -1L; private var ultimo = 0L; private var detto = false
    /** Vero una volta sola, quando dura da un minuto. [ora] in millisecondi. */
    fun sente(voti: FloatArray, ora: Long): Boolean {
        // un rilevatore di fumo in un'altra stanza è appena un bip (475) o un allarme molto incerto
        val suona = Rumore.SEGNALE.classi.any { voti[it] >= .3f } || Rumore.ALLARME.classi.any { voti[it] >= .25f } || voti[475] >= .6f
        if (!suona || voti[132] >= .3f) return false
        if (da < 0 || ora - ultimo > 8000) { da = ora; detto = false }
        ultimo = ora
        return (!detto && ora - da >= 60_000).also { if (it) detto = true }
    }
}
