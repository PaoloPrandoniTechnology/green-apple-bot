package org.prandoni.bot

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.json.JSONObject
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Il confronto fra due suoni: quali note spiccano, e quando. Un citofono suona sempre uguale, quindi si riconosce così molto meglio che con YAMNet, che sa solo dire «una suoneria»
 * (banco del 24/12/2026, da lontano, con eco e con l'aspirapolvere: 94% contro 26%). Misure in docs/ricerche/suoni.md.
 */
object Note {
    const val PASSO = 512; const val LARGA = 1024; const val TEMPI = 62; const val SICURO = .75f; const val FORSE = .55f
    /** Sotto questa [forza] una riga è silenzio o fruscio. */
    const val PIANO = 100_000
    private val fasce = generateSequence(0) { it + 1 }.map { 250 * 2.0.pow(it / 24.0) }.takeWhile { it <= 7300 }
        .map { f -> max(1, (f * 2.0.pow(-1 / 48.0) * LARGA / Rumori.HZ).toInt()) to kotlin.math.ceil(f * 2.0.pow(1 / 48.0) * LARGA / Rumori.HZ).toInt() }.toList()
    val NOTE = fasce.size
    private val finestra = DoubleArray(LARGA) { .5 - .5 * cos(2 * PI * it / LARGA) }

    /** Un attimo di suono (64 ms da [da]): per ogni nota quanto spicca sulle vicine, 0-240. Il volume e il fruscio non contano. */
    fun riga(s: ShortArray, da: Int): ByteArray {
        val re = DoubleArray(LARGA) { s[da + it] * finestra[it] }; val im = DoubleArray(LARGA); fft(re, im)
        val v = DoubleArray(NOTE) { b -> var m = 0.0; for (k in fasce[b].first..fasce[b].second) m = max(m, re[k] * re[k] + im[k] * im[k]); .5 * ln(m + LARGA * 40) }
        val r = DoubleArray(NOTE) { b -> val w = v.copyOfRange(max(0, b - 10), min(NOTE, b + 11)); w.sort(); (v[b] - w[w.size / 2] - .5).coerceIn(0.0, 3.0) }
        return ByteArray(NOTE) { b -> (80 * maxOf(r[b], if (b > 0) .7 * r[b - 1] else 0.0, if (b < NOTE - 1) .7 * r[b + 1] else 0.0)).toInt().toByte() }
    }
    fun righe(s: ShortArray) = if (s.size < LARGA) emptyList() else (0..s.size - LARGA step PASSO).map { riga(s, it) }

    /** I due secondi che contano, dall'attacco del pezzo più forte. Null se non ha note: solo fruscio. */
    fun impronta(righe: List<ByteArray>): ByteArray? {
        val q = righe.map { forza(it) }; val picco = q.maxOrNull() ?: return null
        if (picco < PIANO) return null
        val da = max(0, q.indexOfFirst { it > picco / 4 } - 1); val x = ByteArray(TEMPI * NOTE)
        for (i in 0 until min(TEMPI, righe.size - da)) righe[da + i].copyInto(x, i * NOTE)
        return x
    }
    fun forza(r: ByteArray): Int { var s = 0; for (b in r) { val x = b.toInt() and 255; s += x * x }; return s }

    private fun fft(re: DoubleArray, im: DoubleArray) {
        val n = LARGA; var j = 0
        for (i in 1 until n) { var b = n shr 1; while (j and b != 0) { j = j xor b; b = b shr 1 }; j = j xor b; if (i < j) { val t = re[i]; re[i] = re[j]; re[j] = t } }
        var l = 2
        while (l <= n) {
            val wr = cos(-2 * PI / l); val wi = sin(-2 * PI / l)
            for (i in 0 until n step l) { var r = 1.0; var m = 0.0; for (k in 0 until l / 2) { val u = i + k; val v = u + l / 2; val x = re[v] * r - im[v] * m; val y = re[v] * m + im[v] * r; re[v] = re[u] - x; im[v] = im[u] - y; re[u] += x; im[u] += y; val q = r * wr - m * wi; m = r * wi + m * wr; r = q } }
            l = l shl 1
        }
    }

    /** Un esempio pronto per il confronto: solo le note che ci sono. */
    class Esempio(x: ByteArray) {
        private val dove = x.indices.filter { x[it].toInt() != 0 }.toIntArray(); private val quanto = IntArray(dove.size) { x[dove[it]].toInt() and 255 }
        private val norma = sqrt(quanto.sumOf { (it * it).toDouble() })
        /** Quanto [righe] somiglia a questo esempio, 0-1. [energia] = [forza] di ogni riga. Con [vivo] guarda solo quello che è appena finito o sta ancora suonando. */
        fun voto(righe: List<ByteArray>, energia: IntArray, vivo: Boolean): Float {
            var meglio = 0.0; val da = if (vivo) max(-20, righe.size - TEMPI - 18) else -20
            for (o in da..max(0, righe.size - 20)) {
                var n = 0.0; for (t in max(0, o) until min(righe.size, o + TEMPI)) n += energia[t]
                if (n == 0.0) continue
                var d = 0L; for (i in dove.indices) { val t = o + dove[i] / NOTE; if (t >= righe.size) break; if (t >= 0) d += quanto[i] * (righe[t][dove[i] % NOTE].toInt() and 255) }
                meglio = max(meglio, d / (norma * sqrt(n)))
            }
            return meglio.toFloat()
        }
    }

    /** Quanto [x] somiglia al più vicino di [esempi]. */
    fun somiglia(x: ByteArray, esempi: List<Esempio>): Float { val r = List(TEMPI) { x.copyOfRange(it * NOTE, (it + 1) * NOTE) }; val en = IntArray(TEMPI) { forza(r[it]) }; return esempi.maxOfOrNull { it.voto(r, en, false) } ?: 0f }

    /** 2 = è lui, 1 = forse, 0 = no. [no] è la somiglianza con quello che qualcuno ha già corretto. */
    fun decide(si: Float, no: Float) = if (si >= SICURO && si > no + .03f) 2 else if (si >= FORSE && si > no) 1 else 0
}

/** Un suono dell'elenco in plancia. [tipo] = quelli che il bot sa da solo ([Rumore]), "" = insegnato. [reazione] la esegue Home Assistant. */
class Suono(val id: Int, val tipo: String, val nome: String, val reazione: String, val si: List<Note.Esempio>, val no: List<Note.Esempio>) {
    companion object {
        fun leggi(j: JSONObject): List<Suono> = j.getJSONArray("suoni").let { l -> (0 until l.length()).map { l.getJSONObject(it) } }.map { s ->
            val e = s.getJSONArray("esempi").let { l -> (0 until l.length()).map { l.getJSONObject(it) } }
            fun quali(g: Int) = e.filter { it.getInt("giusto") == g }.map { Note.Esempio(android.util.Base64.decode(it.getString("impronta"), 0)) }
            Suono(s.getInt("id"), s.getString("tipo"), s.getString("nome"), s.getJSONObject("reazione").toString(), quali(1), quali(0))
        }
    }
}

/** Riconosce i suoni insegnati e ne impara di nuovi, mezzo secondo alla volta. Senza microfono e senza Android: si prova sul PC. */
class Udito(private val sentito: (Suono, sicuro: Boolean) -> Unit, private val imparato: () -> Unit, private val ignoto: () -> Unit = {}) {
    @Volatile var suoni = emptyList<Suono>()
    private val righe = ArrayDeque<ByteArray>()
    private val certi = HashMap<Int, Long>(); private val incerti = HashMap<Int, Long>(); private var dubbio: Suono? = null; private var quanto = 0f; private var quando = 0L
    private var attacco = 0; private var zitto = 0; private var capito = 0L; private var chiesto = -10_000L
    /** Sta imparando: ogni suono che comincia dopo un po' di silenzio è un esempio. */
    var insegna = false; set(v) { field = v; daCapo() }

    fun daCapo() { righe.clear(); attacco = 0; zitto = 0; dubbio = null }

    fun guarda(nuove: List<ByteArray>, ora: Long) {
        righe.addAll(nuove); while (righe.size > Note.TEMPI + 34) righe.removeFirst()
        if (insegna) return studia(nuove)
        val en = IntArray(righe.size) { Note.forza(righe[it]) }
        if (en.takeLast(Note.TEMPI).any { it > Note.PIANO }) {
            var s: Suono? = null; var p = 0f
            for (x in suoni) for (e in x.si) { val q = e.voto(righe, en, true); if (q > p) { p = q; s = x } }
            if (s != null && p >= Note.FORSE) { capito = ora; when (Note.decide(p, s.no.maxOfOrNull { it.voto(righe, en, true) } ?: 0f)) {
                2 -> { dubbio = null; if (nuovo(certi, s, ora)) sentito(s, true) }
                1 -> if (certi[s.id]?.let { ora - it < PAUSA } != true) { if (dubbio == null) { quando = ora; quanto = 0f }; if (p > quanto) { dubbio = s; quanto = p } }
            } }
        }
        // un suono cominciato dopo il silenzio, e finito senza somigliare a nessuno
        if (attacco > 0) { if (++attacco >= 6) { attacco = 0; zitto = 0; if (ora - capito > 4000 && ora - chiesto > 10_000) { chiesto = ora; ignoto() } } }
        else if (nuove.none { Note.forza(it) > Note.PIANO }) zitto++ else { if (zitto > 1) attacco = 1; zitto = 0 }
        // un dubbio aspetta due secondi: di solito, a suono finito, è diventato una certezza
        dubbio?.let { if (ora - quando >= 2000) { dubbio = null; if (nuovo(incerti, it, ora)) sentito(it, false) } }
    }
    /** Il citofono suonato tre volte di fila è una notizia sola: finché continua, si aspetta. Un «forse» però non zittisce una certezza. */
    private fun nuovo(m: HashMap<Int, Long>, s: Suono, ora: Long): Boolean { val prima = m.put(s.id, ora); return prima == null || ora - prima >= PAUSA }

    private fun studia(nuove: List<ByteArray>) {
        if (attacco == 0) { if (nuove.none { Note.forza(it) > Note.PIANO }) zitto++ else if (zitto > 0) attacco = 1; return }
        if (++attacco == 6) { attacco = 0; zitto = 0; imparato() }          // tre secondi dall'attacco
    }
    companion object { const val PAUSA = 45_000L }
}

/** Un suono che torna e che nessuno gli ha ancora spiegato. [chiesto]: l'ha già domandato, non insiste. */
class Ignoto(val impronte: MutableList<ByteArray>, var volte: Int, var ultimo: Long, var chiesto: Boolean) { val esempi = impronte.map { Note.Esempio(it) }.toMutableList() }

/** Tiene a mente i suoni sconosciuti: alla terza volta, in momenti diversi, vale la pena di chiedere che cosa sono. [ora] in millisecondi veri. */
class Ignoti(val gruppi: MutableList<Ignoto> = ArrayList()) {
    /** Il gruppo, se è il momento di chiedere. */
    fun sente(x: ByteArray, ora: Long): Ignoto? {
        gruppi.removeAll { ora - it.ultimo > 30 * 86_400_000L }
        val g = gruppi.map { it to Note.somiglia(x, it.esempi) }.maxByOrNull { it.second }?.takeIf { it.second >= Note.SICURO }?.first
        if (g == null) { gruppi.add(Ignoto(arrayListOf(x), 1, ora, false)); if (gruppi.size > 30) gruppi.remove(gruppi.minByOrNull { it.volte * 86_400_000L + it.ultimo }); return null }
        val nuova = ora - g.ultimo >= 10 * 60_000; g.ultimo = ora          // tre squilli di fila sono una volta sola
        if (!nuova) return null
        g.volte++; if (g.impronte.size < 3) { g.impronte.add(x); g.esempi.add(Note.Esempio(x)) }
        return g.takeIf { it.volte >= 3 && !it.chiesto }
    }
}

/**
 * [Udito] attaccato al microfono: sul thread dell'audio fa solo il giro dei campioni, il resto su un thread suo.
 * [sentito] e [imparato] ricevono gli ultimi secondi e la loro impronta, null se c'era una voce ([voce]): quello che si dice in casa non si registra e non si impara mai.
 */
class Campioni(private val voce: (ShortArray) -> Boolean, private val sentito: (Suono, sicuro: Boolean, wav: ByteArray?, impronta: ByteArray?) -> Unit, private val imparato: (wav: ByteArray?, impronta: ByteArray?, simile: Float) -> Unit,
               private val strano: (ShortArray) -> Boolean, private val ignoto: (wav: ByteArray, impronta: ByteArray) -> Unit) {
    private val lavoro = Executors.newSingleThreadExecutor { Thread(it, "campioni") }; private val ui = Handler(Looper.getMainLooper())
    private val giro = ShortArray(Rumori.HZ * 5); private var scritti = 0L; private var visti = 0L
    @Volatile private var occupato = false
    @Volatile private var daCapo = false
    private var coda = ShortArray(0); private val presi = ArrayList<Note.Esempio>()
    private val udito: Udito = Udito({ s, sicuro -> val (w, i) = pulito(); ui.post { sentito(s, sicuro, w, i) } }, { studiato() }, { if (strano(coda)) Note.impronta(Note.righe(coda))?.let { i -> val w = Logica.wav(coda, Rumori.HZ); ui.post { ignoto(w, i) } } })
    var suoni by udito::suoni

    fun chiudi() { lavoro.shutdown() }
    fun ricomincia() { daCapo = true }
    fun impara(si: Boolean) = lavoro.execute { udito.insegna = si; presi.clear() }

    fun sente(b: ByteArray, n: Int) {
        if (daCapo) { daCapo = false; scritti = 0; visti = 0; lavoro.execute { udito.daCapo() } }
        for (i in 0 until n / 2) giro[((scritti + i) % giro.size).toInt()] = ((b[2 * i].toInt() and 255) or (b[2 * i + 1].toInt() shl 8)).toShort()
        scritti += n / 2
        if (occupato || scritti - visti < Rumori.HZ / 2) return
        // se è rimasto indietro recupera al massimo quello che c'è ancora nel giro
        val nuovi = (scritti - visti) / Note.PASSO * Note.PASSO; visti += nuovi
        val quanti = min(min(visti, (nuovi + Note.LARGA - Note.PASSO)), giro.size.toLong() - n).toInt()
        val w = pezzo(visti, quanti); val c = pezzo(visti, min(visti, giro.size.toLong() - n).toInt())
        occupato = true
        lavoro.execute { try { coda = c; udito.guarda(Note.righe(w), SystemClock.elapsedRealtime()) } catch (e: Throwable) { Diario.scrivi("campioni: ${e.javaClass.simpleName} ${e.message}") } finally { occupato = false } }
    }
    private fun pezzo(fino: Long, n: Int) = ShortArray(n) { giro[((fino - n + it) % giro.size).toInt()] }
    private fun pulito(): Pair<ByteArray?, ByteArray?> = if (voce(coda)) null to null else Logica.wav(coda, Rumori.HZ) to Note.impronta(Note.righe(coda))

    private fun studiato() {
        val (w, i) = pulito(); var simile = 1f
        if (i != null) { val r = Note.righe(coda); val en = IntArray(r.size) { Note.forza(r[it]) }; simile = presi.maxOfOrNull { it.voto(r, en, false) } ?: 1f; presi.add(Note.Esempio(i)) }
        ui.post { imparato(w, i, simile) }
    }
}
