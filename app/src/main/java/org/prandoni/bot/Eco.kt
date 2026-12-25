package org.prandoni.bot

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTimestamp
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Trasformata di Fourier su [n] punti, potenza di due. */
class Fft(private val n: Int) {
    private val c = FloatArray(n / 2) { cos(2 * PI * it / n).toFloat() }; private val s = FloatArray(n / 2) { sin(2 * PI * it / n).toFloat() }
    fun fai(re: FloatArray, im: FloatArray, indietro: Boolean = false) {
        var j = 0
        for (i in 1 until n) { var b = n shr 1; while (j and b != 0) { j = j xor b; b = b shr 1 }; j = j xor b; if (i < j) { val a = re[i]; re[i] = re[j]; re[j] = a; val d = im[i]; im[i] = im[j]; im[j] = d } }
        var l = 2
        while (l <= n) {
            val p = n / l; val m = l / 2
            for (i in 0 until n step l) for (k in 0 until m) {
                val w = if (indietro) s[k * p] else -s[k * p]; val v = c[k * p]; val a = i + k; val b = a + m
                val r = re[b] * v - im[b] * w; val q = re[b] * w + im[b] * v
                re[b] = re[a] - r; im[b] = im[a] - q; re[a] += r; im[a] += q
            }
            l *= 2
        }
        if (indietro) for (i in 0 until n) { re[i] /= n; im[i] /= n }
    }
}

/**
 * Mentre il bot parla, toglie la sua voce da quello che sente il microfono e si accorge se qualcuno gli parla sopra.
 * Un filtro impara come la voce gli torna indietro nella stanza; quello che resta, se supera l'eco prevista in tante bande insieme, è una persona.
 * Metodo e misure in docs/ricerche/parlare-sopra.md.
 */
class Eco {
    private val f = Fft(N)
    private val wr = Array(P) { FloatArray(N) }; private val wi = Array(P) { FloatArray(N) }          // il filtro: resta da una frase all'altra
    private val xr = Array(P) { FloatArray(N) }; private val xi = Array(P) { FloatArray(N) }
    private val pw = FloatArray(N); private val prima = FloatArray(B); private val eo = FloatArray(B); private val yo = FloatArray(B)
    private val g = FloatArray(BANDE) { 1f }; private val yb = FloatArray(BANDE); private val eb = FloatArray(BANDE); private val amb = FloatArray(BANDE) { 200f }
    private val mic = ArrayDeque<Float>(); private val rif = ArrayDeque<Float>()
    private var giro = 0; private var passi = 0; private var punti = 0f; private var sd = 1f; private var se = 1f
    /** Secondi di voce sua sentiti da quando l'app è partita. */
    private var imparato = 0f
    /** Di quanto riesce ad abbassare la sua voce, in decibel. */
    val resa get() = 10 * log10(sd / se)
    /** Qualcuno gli parla sopra. */
    var sopra = false; private set
    /** Quanto ci è andato vicino in questa frase: da [SOGLIA] in su si ferma. Per il diario. */
    var massimo = 0f; private set
    /** Falso finché in questa frase voce e microfono non sono allineati: imparare fuori posto rovina quello che sa. */
    var pronto = true
    /** Il ritardo è cambiato: quello che aveva imparato non vale più. */
    fun dimentica() { for (p in 0 until P) { wr[p].fill(0f); wi[p].fill(0f) }; pw.fill(0f); g.fill(1f); imparato = 0f; sd = 1f; se = 1f; inizia() }

    /** Comincia una frase, o riprende: il filtro resta, il resto riparte. */
    fun inizia() { for (p in 0 until P) { xr[p].fill(0f); xi[p].fill(0f) }; prima.fill(0f); eo.fill(0f); yo.fill(0f); yb.fill(0f); eb.fill(0f); mic.clear(); rif.clear(); punti = 0f; passi = 0; sopra = false; massimo = 0f }

    /** Impara da un pezzo già sentito. */
    fun studia(mic: FloatArray, voce: FloatArray) { inizia(); for (i in 0..mic.size - B step B) passo(mic.copyOfRange(i, i + B), voce.copyOfRange(i, i + B)); inizia() }

    /** [b] = [n] byte dal microfono, [voce] = quello che usciva dall'altoparlante negli stessi istanti. Mette in [b] quello che resta tolta la sua voce. */
    fun togli(b: ByteArray, n: Int, voce: FloatArray) {
        for (i in 0 until n / 2) { mic.add(((b[2 * i + 1].toInt() shl 8) or (b[2 * i].toInt() and 255)).toFloat()); rif.add(voce[i]) }
        sopra = false          // vale per tutto il pezzo: guardando solo alla fine gli scatti brevi si vedevano a caso
        val d = FloatArray(B); val x = FloatArray(B); val resto = ArrayDeque<Float>()
        while (mic.size >= B) { for (i in 0 until B) { d[i] = mic.removeFirst(); x[i] = rif.removeFirst() }; passo(d, x); d.forEach(resto::add) }
        for (i in 0 until n / 2 - resto.size) resto.addFirst(0f)          // i pezzi sono da 128 campioni: ogni tanto ne manca uno
        while (resto.size > n / 2) resto.removeFirst()
        for (i in 0 until n / 2) { val v = resto.removeFirst().toInt().coerceIn(-32768, 32767); b[2 * i] = v.toByte(); b[2 * i + 1] = (v shr 8).toByte() }
    }

    private fun passo(d: FloatArray, x: FloatArray) {
        giro = (giro + P - 1) % P; val r0 = xr[giro]; val i0 = xi[giro]
        for (i in 0 until B) { r0[i] = prima[i]; r0[i + B] = x[i]; prima[i] = x[i] }; i0.fill(0f); f.fai(r0, i0)
        val yr = FloatArray(N); val yi = FloatArray(N); val somma = FloatArray(N)
        for (p in 0 until P) { val a = xr[(giro + p) % P]; val c = xi[(giro + p) % P]; val u = wr[p]; val v = wi[p]
            for (k in 0 until N) { yr[k] += a[k] * u[k] - c[k] * v[k]; yi[k] += a[k] * v[k] + c[k] * u[k]; somma[k] += a[k] * a[k] + c[k] * c[k] } }
        f.fai(yr, yi, true)
        val e = FloatArray(B) { d[it] - yr[it + B] }; val y = FloatArray(B) { yr[it + B] }
        val er = FloatArray(N); val ei = FloatArray(N)          // resto nella parte vera, eco nell'immaginaria: una trasformata per due
        for (i in 0 until B) { er[i] = eo[i] * FIN[i]; ei[i] = yo[i] * FIN[i]; er[i + B] = e[i] * FIN[i + B]; ei[i + B] = y[i] * FIN[i + B]; eo[i] = e[i]; yo[i] = y[i] }
        f.fai(er, ei)
        var quante = 0; var sommaE = 1f; var sommaY = 0f; var sommaD = 1f; var sommaR = 1f          // prima e dopo, solo nelle bande che guarda: a volume alto il microfono sente soprattutto fischi sopra i 5 kHz
        for (q in 0 until BANDE) {
            var pe = 0f; var py = 0f
            for (k in LIMITI[q] until LIMITI[q + 1]) { val m = N - k; val a = (er[k] + er[m]) / 2; val c = (ei[k] - ei[m]) / 2; val u = (ei[k] + ei[m]) / 2; val v = (er[m] - er[k]) / 2; pe += a * a + c * c; py += u * u + v * v; sommaD += (a + u) * (a + u) + (c + v) * (c + v); sommaR += a * a + c * c }
            val l = LIMITI[q + 1] - LIMITI[q]; pe /= l; py /= l; sommaE += pe; sommaY += py
            yb[q] = max(py, yb[q] * .88f); eb[q] += .35f * (pe - eb[q])
            if (eb[q] > MARGINE * g[q] * yb[q] + max(PIANO, 4 * amb[q])) quante++
        }
        if (sommaE.isNaN()) return dimentica()
        if (!pronto) return
        val parla = x.fold(0f) { s, v -> s + v * v } / B > 100f          // adesso dall'altoparlante esce qualcosa
        punti = (punti + (quante - 4) / BANDE.toFloat() * .8f).coerceIn(0f, 4f); if (++passi < 50) punti = 0f          // i primi quattro decimi: la voce attacca di colpo e il filtro si sta assestando
        if (punti < .5f) {
            for (q in 0 until BANDE) if (yb[q] > 1e5f) { if (eb[q] > g[q] * yb[q]) g[q] = min(g[q] * 1.04f, 3f) else g[q] *= .99f } else if (!parla) amb[q] += .003f * (eb[q] - amb[q])
        }
        if (parla) { imparato += B / 16000f; if (punti < .2f || imparato < 3) { sd += .02f * (sommaD - sd); se += .02f * (sommaR - se) } }          // chi parla sopra non dice niente su quanto filtra bene
        // finché non toglie bene la sua voce non può dire se ce n'è un'altra
        val muto = !parla && yb.all { it < 1e3f }
        massimo = max(massimo, punti)
        sopra = sopra || punti > SOGLIA && (muto || imparato > 3 && resa > 5)
        if (!parla && !yb.any { it > 1e4f }) return
        // se resta più di quello che l'eco spiega c'è una persona: intanto impara piano
        val mu = .4f * if (imparato > 3 && resa > 5) min(1f, sommaY / sommaE) else 1f
        er.fill(0f); ei.fill(0f); for (i in 0 until B) er[i + B] = e[i]; f.fai(er, ei)
        for (k in 0 until N) pw[k] = max(somma[k], pw[k] * .9f)
        val a = FloatArray(N); val c = FloatArray(N)
        for (p in 0 until P) { val u = xr[(giro + p) % P]; val v = xi[(giro + p) % P]
            for (k in 0 until N) { val h = min(k, N - k); val m = if (h in 2..56) mu / (pw[k] + 1e6f) else 0f; a[k] = m * (u[k] * er[k] + v[k] * ei[k]); c[k] = m * (u[k] * ei[k] - v[k] * er[k]) }
            f.fai(a, c, true); for (i in B until N) a[i] = 0f; c.fill(0f); f.fai(a, c)
            for (k in 0 until N) { wr[p][k] += a[k]; wi[p][k] += c[k] } }
    }

    /** Dove il filtro trova l'eco, in millisecondi: per il diario. */
    fun ritardo() = (0 until P).maxByOrNull { p -> wr[p].fold(0f) { s, v -> s + v * v } + wi[p].fold(0f) { s, v -> s + v * v } }!! * B / 16

    private companion object {
        const val B = 128; const val N = 2 * B; const val P = 16          // 128 ms di stanza
        const val MARGINE = 2.5f; const val SOGLIA = 3f; const val PIANO = 6e4f
        val LIMITI = intArrayOf(3, 6, 8, 11, 14, 18, 22, 27, 34, 42, 51); val BANDE = LIMITI.size - 1          // da 190 a 3200 Hz
        val FIN = FloatArray(N) { (.5 - .5 * cos(2 * PI * it / (N - 1))).toFloat() }
    }
}

/**
 * Di quanto la sua voce arriva al microfono fuori tempo rispetto agli orari dell'audio di Android, che non sono affidabili.
 * Confronta un secondo di microfono con quello che stava dicendo, da 0,4 secondi prima a 0,4 dopo.
 */
object Ritardo {
    const val DURA = 16000; const val INTORNO = 6400; private const val N = 65536
    private val f by lazy { Fft(N) }
    /** Campioni a 16 kHz (negativi = la voce risulta in ritardo sul microfono), o null se non si capisce. [voce] comincia [INTORNO] campioni prima di [mic]. */
    fun trova(mic: FloatArray, voce: FloatArray): Int? {
        // una trasformata per due segnali veri: microfono nella parte vera, voce nell'immaginaria
        val a = FloatArray(N); val b = FloatArray(N); mic.copyInto(a); voce.copyInto(b); f.fai(a, b)
        val re = FloatArray(N); val im = FloatArray(N)
        for (k in 200 * N / 16000..3400 * N / 16000) { val m = N - k
            val mr = (a[k] + a[m]) / 2; val mi = (b[k] - b[m]) / 2; val vr = (b[k] + b[m]) / 2; val vi = (a[m] - a[k]) / 2
            val r = vr * mr + vi * mi; val i = vi * mr - vr * mi; val q = kotlin.math.sqrt(r * r + i * i)          // conta solo la fase, se no vince il ritmo della voce
            if (q > 0) { re[k] = r / q; im[k] = i / q; re[m] = re[k]; im[m] = -im[k] } }
        f.fai(re, im, true)
        val dove = (0..2 * INTORNO).maxByOrNull { kotlin.math.abs(re[it]) }!!
        val media = kotlin.math.sqrt((0..2 * INTORNO).fold(0f) { s, i -> s + re[i] * re[i] } / (2 * INTORNO))
        return if (kotlin.math.abs(re[dove]) > 8 * media) INTORNO - dove else null
    }
}

/** Una frase da far sentire: arriva a pezzi mentre Google la prepara, si può fermare e riprendere, e sa che cosa sta uscendo in ogni istante. */
class Frase(private val hz: Int, private val sessione: Int, private val volume: Float, private val finita: () -> Unit) {
    private var pcm = ShortArray(hz * 8); @Volatile private var quanti = 0; @Volatile private var completa = false
    @Volatile private var da = 0; @Volatile private var fino = Int.MAX_VALUE          // da dove è ripartita, e dove si è fermata
    @Volatile private var traccia: AudioTrack? = null; @Volatile private var giro = 0
    @Volatile private var sposta = Long.MIN_VALUE          // campione della frase = istante del microfono + sposta
    private var letto = 0L          // quando l'ha controllato l'ultima volta

    @Synchronized fun aggiungi(b: ByteArray) {
        if (quanti + b.size / 2 > pcm.size) pcm = pcm.copyOf(max(pcm.size * 2, quanti + b.size / 2))
        for (i in 0 until b.size / 2) pcm[quanti + i] = ((b[2 * i + 1].toInt() shl 8) or (b[2 * i].toInt() and 255)).toShort()
        quanti += b.size / 2
    }
    fun tutta() { completa = true }
    val muta get() = volume == 0f

    fun suona() {
        val mio = ++giro; val inizio = da; sposta = Long.MIN_VALUE; fino = Int.MAX_VALUE
        val t = AudioTrack(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
            AudioFormat.Builder().setSampleRate(hz).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build(), hz / 2, AudioTrack.MODE_STREAM, sessione)
        traccia = t; t.play()
        Thread({
            try {
                var i = inizio; val passo = hz / 50
                while (giro == mio) {
                    val n = min(passo, quanti - i)
                    if (n > 0) { val scritti = t.write(synchronized(this) { pcm.copyOfRange(i, i + n) }, 0, n); if (scritti < 0) break; i += scritti }
                    else if (!completa) Thread.sleep(10)
                    else { t.stop(); var gira = 0; while (giro == mio && t.playbackHeadPosition < i - inizio && gira++ < 100) Thread.sleep(10); break }
                }
            } catch (e: IllegalStateException) { Diario.scrivi("voce interrotta", e) }
            t.release()
            if (giro == mio) { giro++; traccia = null; finita() }
        }, "voce").start()
    }

    /** Si ferma subito; quando riprende torna all'inizio delle parole che stava dicendo. */
    fun ferma() {
        val t = traccia ?: return; traccia = null; giro++
        val qui = try { t.pause(); da + t.playbackHeadPosition } catch (_: IllegalStateException) { da }
        fino = min(qui, quanti); da = synchronized(this) { riprendi(pcm, fino, hz) }
    }

    /** Quello che usciva dall'altoparlante mentre il microfono sentiva [n] campioni a 16 kHz, dall'istante [nano] in poi. Null = non lo sa ancora. */
    fun usciva(nano: Long, n: Int): FloatArray? {
        if (volume == 0f) return FloatArray(n)
        if (sposta == Long.MIN_VALUE || nano - letto > 1_000_000_000) {          // se la rete fa arrivare la voce a singhiozzo, da lì in poi esce più tardi
            val t = traccia; val ts = AudioTimestamp(); letto = nano
            if (t != null && try { t.getTimestamp(ts) && ts.framePosition >= hz / 10 } catch (_: IllegalStateException) { false }) {
                val ora = da + ts.framePosition - ts.nanoTime / 1000 * hz / 1_000_000; val salto = if (sposta == Long.MIN_VALUE) 0 else (ora - sposta) * 1000 / hz
                if (salto !in -10..10) Diario.scrivi("eco: la voce ha saltato di $salto ms")
                if (sposta == Long.MIN_VALUE || salto !in -10..10) sposta = ora
            }
            if (sposta == Long.MIN_VALUE) return null
        }
        // 20 ms in anticipo: gli orologi dell'audio non sono precisi, e il filtro sa solo guardare indietro
        val primo = nano / 1000 * hz / 1_000_000 + sposta + hz / 50
        synchronized(this) { return a16k(pcm, primo, n, hz, da.coerceAtMost(fino), min(quanti, fino)).also { for (i in it.indices) it[i] *= volume } }
    }

    companion object {
        /** Filtro che lascia passare fino a 4 kHz, per una voce a [hz] (48 kHz quella del telefono, 24 quella naturale); [mezzo]: a metà fra due campioni. */
        private val FILTRI = java.util.concurrent.ConcurrentHashMap<Int, FloatArray>()
        private fun filtro(hz: Int, mezzo: Boolean) = FILTRI.getOrPut(if (mezzo) -hz else hz) { FloatArray(49) { val r = hz / 8000.0; val d = it - 24 - (if (mezzo) .5 else .0); val x = d / r; ((if (x == 0.0) 1.0 else sin(PI * x) / (PI * x)) * (.5 + .5 * cos(PI * d / 25)) / r).toFloat() } }

        /** [n] campioni a 16 kHz di [pcm], dal campione [primo]. Da 24 kHz uno su due cade a metà fra due campioni: preso il più vicino, l'eco non si toglieva bene. */
        fun a16k(pcm: ShortArray, primo: Long, n: Int, hz: Int, da: Int, fino: Int): FloatArray {
            val intero = filtro(hz, false); val mezzo = filtro(hz, true)
            return FloatArray(n) { i ->
                val c = (primo + i.toLong() * hz / 16000).toInt(); val f = if (i.toLong() * hz % 16000 >= 4000) mezzo else intero; var s = 0f
                if (c - 24 >= da && c + 24 < fino) for (j in f.indices) s += f[j] * pcm[c + j - 24]
                s
            }
        }

        /** La pausa fra due parole prima di [qui], al massimo due secondi indietro; se non c'è, un secondo prima. */
        fun riprendi(pcm: ShortArray, qui: Int, hz: Int): Int {
            val pezzo = hz / 50; var i = qui - hz * 3 / 10; var zitti = 0          // almeno le ultime parole, che nessuno ha sentito bene
            while (i - pezzo >= max(0, qui - 2 * hz)) {
                var m = 0L; for (k in i - pezzo until i) m += pcm[k] * pcm[k]
                if (m / pezzo < 100 * 100) { if (++zitti == 4) return i } else zitti = 0
                i -= pezzo
            }
            return max(0, if (qui < 2 * hz) 0 else qui - hz)
        }
    }
}
