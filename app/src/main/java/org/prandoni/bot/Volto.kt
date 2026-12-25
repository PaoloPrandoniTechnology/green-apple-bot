package org.prandoni.bot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Il volto: disegnato a mano, si adatta allo stato, alla voce e a dove sta la persona. */
class Volto(ctx: Context) : View(ctx) {
    var stato = Stato.SCOLLEGATO; set(v) {
        if (v == Stato.SONNO && field != v) avvia(1)
        else if (field == Stato.SONNO && v != field) { if (scena == 1) { scena = 0; momento(Umore.SORPRESO, 1300) } else avvia(2, if (v == Stato.ASCOLTO) 2f else 1f) }
        else if (v == Stato.PARLO) scena = 0
        if (field == Stato.PARLO && v == Stato.RIPOSO) momento(risposta, 2500)              // l'espressione resta un attimo dopo la frase
        if (v != field) when (v) {
            Stato.ASCOLTO -> lampo(CHIAMATO); Stato.PARLO -> if (field == Stato.PENSO) lampo(CAPITO); Stato.ERRORE -> lampo(SPIAZZATO); else -> {}
        }
        field = v; postInvalidateOnAnimation()
    }
    // microespressione: un lampo sotto il mezzo secondo che si somma all'espressione del momento (docs/espressioni.md)
    private var lampo = CAPITO; private var lampoDa = 0L
    /** Secondi per le animazioni: ripartono ogni ora, se no dopo qualche giorno di accensione i decimali non bastano più e tutto va a scatti. */
    private fun secondi(ms: Long = SystemClock.uptimeMillis()) = ms % 3_600_000 / 1000f
    private fun lampo(v: FloatArray) { lampo = v; lampoDa = SystemClock.uptimeMillis() }
    private fun forzaLampo(ora: Long): Float { val ms = (ora - lampoDa).toFloat(); return if (lampoDa == 0L || ms > 450) 0f else dolce(ms, 0f, 120f) * (1 - dolce(ms, 200f, 450f)) }
    /** Espressione con cui dice la risposta. */
    var risposta = Umore.CONTENTO
    var tema = "Occhi"; set(v) { field = v; postInvalidateOnAnimation() }
    var colore = Color.rgb(124, 255, 107)
    var livello: () -> Float = { 0f }
    /** Chiamata quando cambia l'emozione che si vede. */
    var emozione: (Umore) -> Unit = {}
    private var sentito: Umore? = null
    /** Chi è in casa deve sempre saperlo: 1 = fa la guardia, 2 = qualcuno guarda o ascolta in diretta. */
    var segno = 0; set(v) { if (v != field) { field = v; postInvalidateOnAnimation() } }
    var scritta = ""; set(v) { field = v; postInvalidateOnAnimation() }

    private var guardaX = 0f; private var guardaY = 0f; private var guardaFino = 0L
    private var x = 0f; private var y = 0f; private var voce = 0f; private var lati = 0f
    private var tinta = floatArrayOf(124f, 255f, 107f)
    private var sbatti = 0L; private var battito = 270L; private var distoglie = 0L; private var altrove = .4f; private var prima = 0L
    private var saltaA = 0L; private var saltoX = 0f; private var saltoY = 0f       // sguardo a riposo, a piccoli scatti come gli occhi veri
    private var gira = 0f; private var capoX = 0f; private var capoY = 0f
    private var medita = 0f; private var meditaDa = 0L          // quanto si vedono i puntini di chi pensa, e da quando
    private var tende = 0f; private val onda = FloatArray(3)          // quanto si vede l'onda di chi ascolta, e le sue barre dal centro in fuori
    // espressione: a riposo cambia da sola ogni tanto; i valori scivolano da una all'altra
    private var capriccio = Umore.NORMALE; private var capriccioFino = 0L
    private val e = Umore.NORMALE.v.copyOf()
    private var occhiolino = 0L
    // scenette, tutte con lo sguardo: 1 = sbadiglia, ciondola e si addormenta; 2 = si sveglia, strizza gli occhi e mette a fuoco;
    // 3 = qualcuno ha urtato la mensola; 4 = lo hanno sollevato; 5 = lo hanno scosso e gli gira la testa
    private var scena = 0; private var scenaDa = 0L; private var passo = 1f
    private var sbadiglio = 0f; private var carica = 0f; private var giro = 0f
    private val apre = floatArrayOf(1f, 1f)          // palpebre di sinistra e di destra
    private val posa = FloatArray(10); private val inizio = FloatArray(10)

    /** Parte dal primo fotogramma, così a schermo appena acceso non se ne perde l'inizio. Chi l'ha chiamato aspetta: [svelto] accelera. */
    fun avvia(quale: Int, svelto: Float = 1f) { scena = quale; scenaDa = 0L; passo = svelto; postInvalidateOnAnimation() }
    fun reagisci(m: Mossa) {
        if (scena > 2 && m.ordinal + 3 <= scena) return          // la sta già facendo, o ne sta facendo una più forte
        avvia(m.ordinal + 3)
        momento(if (m == Mossa.URTO) Umore.SORPRESO else if (m == Mossa.SOLLEVATO) Umore.CURIOSO else Umore.ASSONNATO, if (m == Mossa.SCOSSO) 4200 else 3400)
    }

    // il dito sullo schermo: una carezza gli chiude gli occhi contento, un dito nell'occhio glielo fa chiudere e arrabbiare
    private var carezzaFino = 0L; private var coccola = 0f; private var ditoX = 0f
    private var ditoSu = 0; private val punto = FloatArray(2)
    /** [px] nelle misure di questa vista. */
    fun carezza(px: Float) { carezzaFino = SystemClock.uptimeMillis() + 700; ditoX = (px / width * 2 - 1).coerceIn(-1f, 1f); if (capriccio != Umore.CONTENTO) momento(Umore.CONTENTO, 3000); capriccioFino = SystemClock.uptimeMillis() + 2000; postInvalidateOnAnimation() }
    /** Il dito preme sull'occhio [lato] (-1 sinistra, 1 destra); 0 = tolto. Resta chiuso ancora un po'. */
    fun dito(lato: Int) { ditoSu = lato; if (lato != 0) punto[(lato + 1) / 2] = 1.6f; postInvalidateOnAnimation() }
    fun protesta() = momento(Umore.ARRABBIATO, 2500)
    /** Quale occhio c'è sotto il dito: -1, 1, oppure 0 se nessuno. */
    fun occhio(px: Float, py: Float): Int {
        if (!tema.startsWith("Occhi")) return 0
        val u = min(width / 2f, height.toFloat()) / 100; val f = misure(); val cy = height / 2f + f[1] * u
        for (lato in intArrayOf(-1, 1)) { val dx = (px - width / 2f - lato * f[0] * u) / (f[2] * u); val dy = (py - cy) / (f[2] * .85f * u); if (dx * dx + dy * dy < 1) return lato }
        return 0
    }

    private fun recita(ora: Long) {
        apre.fill(1f); sbadiglio = 0f; carica = 0f; giro = 0f
        if (scena == 0) return
        if (scenaDa == 0L) {
            scenaDa = ora
            floatArrayOf(0f, e[0], e[0], e[1], e[2], e[3], e[4], e[6], x, y).copyInto(inizio)
        }
        val s = (ora - scenaDa) / 1000f * passo
        val pose = when (scena) { 1 -> SONNO; 2 -> RISVEGLIO; 3 -> URTO; 4 -> SOLLEVATO; else -> SCOSSO }
        val i = pose.indexOfFirst { it[0] > s }
        if (i < 0) { e[0] = pose.last()[1]; if (scena == 2) momento(Umore.CONTENTO, 2500); scena = 0; return }
        val da = if (i == 0) inizio else pose[i - 1]; val a = pose[i]
        val f = ((s - da[0]) / (a[0] - da[0])).let { it * it * (3 - 2 * it) }
        for (k in posa.indices) posa[k] = da[k] + (a[k] - da[k]) * f
        // strizza e strofina: gli occhi serrati girano piano, come sotto due pugni
        val strofina = if (scena == 2) onda(s, 1.3f, 3.1f) else 0f
        e[0] = 1f; e[1] = posa[3]; e[2] = posa[4] + sin(s * 13) * .3f * strofina; e[3] = posa[5]; e[4] = posa[6]; e[6] = posa[7]; e[TILT] = posa[5] * .4f; e[GUA] = posa[3] * .7f
        apre[0] = posa[1]; apre[1] = posa[2]
        x = posa[8] + cos(s * 13) * .3f * strofina; y = posa[9] + sin(s * 13) * .35f * strofina
        // gli occhi girano in tondo, sempre più piano, e la testa dondola
        if (scena == 5) { val f = 1 - s / pose.last()[0]; x = cos(s * 8) * .75f * f; y = sin(s * 8) * .6f * f; testa = sin(s * 5) * 6 * f; giro = onda(s, 0f, 3.2f) }
        sbadiglio = when (scena) { 1 -> onda(s, 1.1f, 3.4f); 2 -> onda(s, 3.7f, 5f) * .3f; else -> 0f }
        carica = when (scena) { 1 -> 1 - s / 5.5f; 2 -> onda(s, 0f, 4f); else -> onda(s, 0f, pose.last()[0]) }
        carica = carica.coerceAtLeast(0f)
    }
    private fun dolce(s: Float, da: Float, a: Float) = ((s - da) / (a - da)).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
    private fun onda(s: Float, da: Float, a: Float) = dolce(s, da, (da * 2 + a) / 3) * (1 - dolce(s, (da + a * 2) / 3, a))
    private val dorme get() = stato == Stato.SONNO && scena == 0

    private fun momento(u: Umore, ms: Long) { capriccio = u; capriccioFino = SystemClock.uptimeMillis() + ms }

    /** Batteria quasi finita: a riposo ha la faccia di chi non ce la fa più. */
    var stanco = false
    /** Umore di oggi, dal server: sceglie le facce a riposo. */
    var fondo = .15f

    private fun umore(ora: Long): Umore {
        if (ora > capriccioFino) {
            momento(if (stanco) (if (capriccio == Umore.ASSONNATO) Umore.PREOCCUPATO else Umore.ASSONNATO) else if (capriccio == Umore.NORMALE) Logica.facce(fondo).random() else Umore.NORMALE, Random.nextLong(3000, 9000))
            if (capriccio == Umore.FURBO) occhiolino = ora + 1200
        }
        return when (stato) {
            Stato.SONNO -> Umore.DORME; Stato.RIPOSO -> capriccio; Stato.ASCOLTO -> Umore.ATTENTO; Stato.PENSO -> Umore.PENSOSO
            Stato.PARLO -> risposta; Stato.ERRORE -> Umore.DISPIACIUTO; Stato.SCOLLEGATO -> Umore.ASSONNATO
        }
    }
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val curva = Path(); private val tondo = Path()

    // Si disegna a metà risoluzione e si ingrandisce: a 520 punti per pollice non si nota, e il processore resta libero per ascoltare.
    init { setLayerType(LAYER_TYPE_HARDWARE, null); pivotX = 0f; pivotY = 0f; scaleX = 2f; scaleY = 2f }
    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension((MeasureSpec.getSize(w) + 1) / 2, (MeasureSpec.getSize(h) + 1) / 2)

    fun guarda(gx: Float, gy: Float) { guardaX = gx.coerceIn(-1f, 1f); guardaY = gy.coerceIn(-1f, 1f); guardaFino = SystemClock.uptimeMillis() + 4000 }

    // ascolto: guarda chi parla con la testa un po' inclinata, annuisce, e le sopracciglia seguono la voce. La bocca resta chiusa: parla l'altro
    private var udito = 0f; private var testa = 0f; private var testaMeta = 0f; private var testaA = 0L
    private var cennoDa = 0L; private var cenno = 0f
    private fun ascolta(ora: Long, dt: Float, k: Float) {
        val si = stato == Stato.ASCOLTO
        udito += ((if (si) livello() else 0f) - udito) * (1 - exp(-dt * 5))
        if (si && ora > testaA) { testaA = ora + Random.nextLong(2200, 4200); testaMeta = if (testaMeta > 0) -3.2f else 3.2f; if (Random.nextFloat() < .6f) { cennoDa = ora + 700; sbatti = ora + 760; battito = 480 } }          // col cenno un battito lungo: «ti seguo»
        if (!si) { testaMeta = 0f; testaA = 0L; if (stato != Stato.PENSO) cennoDa = 0L }
        testa += (testaMeta - testa) * k * .35f
        // due cenni, il secondo più piccolo
        val c = (ora - cennoDa) / 900f
        cenno = if (cennoDa > 0 && c in 0f..1f) sin(c * 2 * PI.toFloat()).let { it * it } * (1 - c * .6f) else 0f
        if (si) e[2] += (udito * .7f + cenno * .4f) * k
    }

    // luce della stanza vista dalla telecamera: dove sta (-1..1) e quanta ce n'è (0..1)
    /** Luce della stanza in lux, dal sensore vero: la telecamera si regola da sola e vede quasi uguali il buio e il sole. */
    var lux = 80f; set(v) { if (abs(v - field) > 2 + field * .15f) { field = v; postInvalidateOnAnimation() } }      // il sensore trema: senza margine le pupille non starebbero mai ferme
    /** Colore della luce della stanza: 1 calda, -1 fredda (Logica.calore). Bianco degli occhi e ciglia lo prendono, come una cosa vera sotto quella lampada. */
    var calore = 0f
    private var tiepido = 0f
    private var abituato = 1.9f; private var iridePupilla = 1f; private var abbagliato = 0f; private var alBuio = 0f
    private val tieni = FloatArray(e.size); private var vita = 0f; private var ombra = 0f

    // quello che la telecamera vede, 80×60 punti, si specchia nella cornea: resta in memoria e basta
    private var specchio: Bitmap? = null; private var versoSpecchio = 1; private var punti = IntArray(0)
    /** Specchio sferico (fisheye): il quadrato diventa un disco, il centro si ingrandisce e i bordi si schiacciano. */
    private val cornea = FloatArray((MAGLIE_X + 1) * (MAGLIE_Y + 1) * 2).also { m ->
        for (i in 0 until m.size / 2) {
            val gu = (i % (MAGLIE_X + 1)) * 2f / MAGLIE_X - 1; val gv = (i / (MAGLIE_X + 1)) * 2f / MAGLIE_Y - 1
            val dx = gu * kotlin.math.sqrt(1 - gv * gv / 2); val dy = gv * kotlin.math.sqrt(1 - gu * gu / 2)
            val r = kotlin.math.hypot(dx, dy); val f = if (r < .001f) PI.toFloat() / 2 else sin(min(1f, r) * PI.toFloat() / 2) / r
            m[i * 2] = dx * f; m[i * 2 + 1] = dy * f
        }
    }
    private var esposizione = 0f; private var riflessoDa = 0L     // si adatta in qualche secondo, come un occhio
    fun rifletti(g: IntArray, colonne: Int, verso: Int) {
        if (punti.size != g.size) { punti = IntArray(g.size); specchio = Bitmap.createBitmap(colonne, g.size / colonne, Bitmap.Config.ARGB_8888) }
        // un velo di morbidezza (media dei 9 punti vicini): un viso si riconosce senza sembrare una maschera
        val ora = SystemClock.uptimeMillis(); val giusta = Logica.esposizione(g, kotlin.math.log10(max(1f, lux)))
        esposizione = if (esposizione == 0f) giusta else esposizione + (giusta - esposizione) * (1 - exp(-(ora - riflessoDa) / 2500f))
        riflessoDa = ora
        val netto = Logica.riflesso(g, colonne, esposizione); val righe = g.size / colonne
        val nuovo = IntArray(g.size) { i ->
            val x = i % colonne; val y = i / colonne
            if (x == 0 || y == 0 || x == colonne - 1 || y == righe - 1) 0
            else { var s = 0; for (dy in -1..1) for (dx in -1..1) s += netto[i + dy * colonne + dx]; s / 9 }
        }
        // un terzo del fotogramma prima: niente scatti
        for (i in punti.indices) punti[i] = Color.argb(((punti[i] ushr 24) * .35f + nuovo[i] * .65f).toInt(), 255, 255, 255)
        specchio?.setPixels(punti, 0, colonne, 0, 0, colonne, g.size / colonne); versoSpecchio = verso
    }
    fun senzaSpecchio() { punti = IntArray(0); specchio = null; esposizione = 0f }

    private val ridisegna = Runnable { invalidate() }
    /** Un solo appuntamento alla volta: con postInvalidateDelayed ogni ritocco da fuori ne aggiungeva uno che non finiva più, e si disegnava il doppio. */
    private fun fra(ms: Long) { removeCallbacks(ridisegna); postDelayed(ridisegna, ms) }

    override fun onDraw(c: Canvas) {
        val ora = SystemClock.uptimeMillis()
        val dt = min(100L, ora - prima) / 1000f; prima = ora
        val t = secondi(ora)
        val k = 1 - exp(-dt * 9)

        // dove guarda: la persona se la vede, altrimenti si guarda un po' intorno
        recita(ora)
        val vedo = ora < guardaFino && scena == 0
        if (ora > saltaA) {
            saltaA = ora + Random.nextLong(900, 3800)
            if (stato == Stato.RIPOSO && Random.nextFloat() < .3f) lampo(GUIZZO)
            val centro = Random.nextFloat() < .4f
            saltoX = if (centro) 0f else Random.nextFloat() * 1.2f - .6f; saltoY = if (centro) 0f else Random.nextFloat() * .6f - .3f
        }
        val via = stato == Stato.PARLO && ora >= distoglie
        // ogni espressione ha il suo sguardo; chi è imbarazzato ogni tanto sbircia, chi è preoccupato cerca di qua e di là
        val um = umore(ora)
        val verso = if (scena != 0 || stato != Stato.PARLO && stato != Stato.RIPOSO || um == Umore.IMBARAZZATO && sin(t * .9f) > .8f) 0f else 1f
        val mx = when { stato == Stato.PENSO -> .45f + sin(t * 1.3f) * .2f; via -> altrove; vedo -> guardaX; stato == Stato.ASCOLTO -> saltoX * .08f; stato == Stato.RIPOSO -> saltoX; else -> saltoX * .25f } +
            verso * (if (um == Umore.PREOCCUPATO) (if (sin(t * 1.9f) > 0) .4f else -.4f) else um.v[GX])
        val my = when { stato == Stato.PENSO -> -.75f; via -> .2f; vedo -> guardaY; stato == Stato.RIPOSO -> saltoY; else -> saltoY * .25f } +
            verso * um.v[GY]
        // gli occhi scattano, la testa li segue piano
        val ks = 1 - exp(-dt * 24)
        val gx = mx.coerceIn(-1f, 1f); val gy = my.coerceIn(-1f, 1f)
        if (scena == 0) { if (abs(gx - x) > .5f && ora < sbatti && Random.nextFloat() < .3f) sbatti = ora; x += (gx - x) * ks; y += (gy - y) * ks }
        capoX += (x - capoX) * (1 - exp(-dt * 3.5f)); capoY += (y - capoY) * (1 - exp(-dt * 3.5f))

        if (ora > sbatti + battito) { sbatti = ora + Random.nextLong(2000, 6500); battito = 270 }
        // chi parla distoglie lo sguardo un attimo ogni 3-5 secondi: fisso addosso mette a disagio
        if (ora > distoglie + 700) { distoglie = ora + Random.nextLong(3000, 5000); altrove = if (Random.nextBoolean()) .45f else -.45f }
        // la palpebra scende in 80 millisecondi e risale con calma
        val chiude = if (ora >= sbatti && stato != Stato.SONNO && scena == 0) (ora - sbatti).toFloat().let { dolce(it, 0f, 80f) * (1 - dolce(it, battito - 180f, battito.toFloat())) } else 0f
        val meta = um.v
        if (um != sentito) { sentito = um; emozione(um) }
        // ogni emozione ha il suo passo (la sorpresa scatta, il sorriso vero si apre piano) e ogni muscolo il suo: prima le sopracciglia, per ultima la pupilla
        val passo = when (um) { Umore.SORPRESO -> 15f; Umore.ATTENTO -> 9f; Umore.RIDE -> 7f; Umore.ARRABBIATO -> 12f; Umore.PREOCCUPATO -> 11f; Umore.CONTENTO, Umore.NORMALE -> 4f; Umore.DISPIACIUTO, Umore.ASSONNATO, Umore.DORME -> 3f; else -> 6f }
        for (i in e.indices) if (scena == 0 || i == SOR || i > GUA || i in BOC..SMO) e[i] += ((if (i == LAC && stato != Stato.PARLO) 0f else meta[i]) - e[i]) * (1 - exp(-dt * passo * MUSCOLI[i]))
        // il riflesso scivola verso la luce vera; al buio la pupilla si allarga
        val kl = 1 - exp(-dt * 1.6f)
        // come negli occhi veri la pupilla si stringe in fretta e si allarga con calma; a una luce nuova ci si abitua in qualche secondo
        val log = kotlin.math.log10(max(1f, lux)); val pupilla = Logica.pupilla(log)
        iridePupilla += (pupilla - iridePupilla) * (1 - exp(-dt * if (pupilla < iridePupilla) 5f else .9f))
        val strizza = Logica.abbaglio(log, abituato); abituato += (log - abituato) * (1 - exp(-dt * .5f))
        abbagliato += (strizza - abbagliato) * (1 - exp(-dt * if (strizza > abbagliato) 12f else 2f))
        tiepido += (calore - tiepido) * (1 - exp(-dt * .8f))
        val buio = ((1.1f - log) / .8f).coerceIn(0f, 1f); alBuio += (buio - alBuio) * kl
        val l = if (stato == Stato.PARLO) livello() else 0f
        ascolta(ora, dt, k); vita += ((if (stato == Stato.PARLO) 1f else 0f) - vita) * k
        val scatto = tema == "Supercar"      // le lineette saltano su e giù con le sillabe, la bocca resta più morbida
        voce += (l - voce) * (1 - exp(-dt * if (l > voce) (if (scatto) 70 else 30) else (if (scatto) 24 else 12)))
        lati += (voce - lati) * (1 - exp(-dt * 26))

        if (stato == Stato.PENSO) { gira += dt * 14; if (medita < .02f) meditaDa = ora }
        medita += ((if (stato == Stato.PENSO && scena == 0) 1f else 0f) - medita) * (1 - exp(-dt * if (stato == Stato.PENSO) 5f else 12f))

        // la voce di chi parla entra al centro dell'onda e scorre verso i lati
        tende += ((if (stato == Stato.ASCOLTO && scena == 0) 1f else 0f) - tende) * (1 - exp(-dt * if (stato == Stato.ASCOLTO) 9f else 14f))
        for (i in onda.lastIndex downTo 1) onda[i] += (onda[i - 1] - onda[i]) * (1 - exp(-dt * 13))
        onda[0] += ((if (stato == Stato.ASCOLTO) kotlin.math.sqrt(livello() * 1.8f).coerceAtMost(1f) else 0f) - onda[0]) * (1 - exp(-dt * 20))

        val vera = when (stato) { Stato.ERRORE -> if (tema.startsWith("Occhi")) colore else Color.rgb(255, 70, 60); Stato.SCOLLEGATO -> Color.rgb(110, 110, 110); else -> colore }
        val luce = if (dorme) .4f else 1f
        tinta[0] += (Color.red(vera) * luce - tinta[0]) * k; tinta[1] += (Color.green(vera) * luce - tinta[1]) * k; tinta[2] += (Color.blue(vera) * luce - tinta[2]) * k

        modella(l, ora, dt)
        ombra += ((if (dorme) .62f else if (stato == Stato.SCOLLEGATO) .35f else 0f) - ombra) * kl; val fusa = tingi(vera, dt)
        // lampo e luce si sommano solo per disegnare
        val fl = forzaLampo(ora); e.copyInto(tieni); for (i in lampo.indices) e[i] += lampo[i] * fl
        if (vita > .02f && scena == 0) gesto(um, t)
        if (scena == 0 && stato != Stato.SONNO && e[0] > .3f) {
            e[0] += .17f * alBuio * (1 - abbagliato); e[2] += .35f * alBuio
            e[0] *= 1 - .5f * abbagliato; e[1] += .5f * abbagliato; e[2] -= .5f * abbagliato; e[3] -= .45f * abbagliato
        }
        val quanta = if (ora < carezzaFino) 1f else 0f; coccola += (quanta - coccola) * (1 - exp(-dt * if (quanta > coccola) 5f else 2.5f))
        for (i in 0..1) if (ditoSu != i * 2 - 1) punto[i] = max(0f, punto[i] - dt)
        if (coccola > .01f) { for (i in COCCOLA.indices) e[i] += (COCCOLA[i] - e[i]) * coccola; e[ROS] += (1 - e[ROS]) * coccola }
        val preme = punto[0] + punto[1] > 0 || coccola > .01f
        c.drawColor(Color.BLACK)
        val u = min(width / 2f, height.toFloat()) / 100       // unità: 100 = altezza utile
        c.save()
        // spostamento lentissimo: lo schermo AMOLED non resta segnato
        c.translate(width / 2f + sin(ora / 47000.0).toFloat() * 3 * u, height / 2f + cos(ora / 61000.0).toFloat() * 3 * u)
        if (tema != "Supercar") { c.translate(capoX * 3.4f * u, (cenno * 5 + capoY * 2 + e[TY] * .8f) * u); c.rotate(testa + e[TESTA] * .72f + ditoX * coccola * 5); (1 + e[ZOO] * .06f).let { c.scale(it, it) } }         // con la carezza la testa va verso la mano
        when (tema) {
            "Supercar" -> supercar(c, u, t)
            "Bocca" -> bocca(c, 0f, 36f, u)
            "Occhi e bocca" -> { pelle(c, u); occhi(c, chiude, u); bocca(c, 28f, 20f, u) }
            else -> occhi(c, chiude, u)
        }
        if (scritta.isNotEmpty()) {       // qui dentro, così si sposta anche lei e non segna lo schermo
            p.shader = null; p.style = Paint.Style.FILL; p.color = tinta(140); p.textSize = 5 * u; p.textAlign = Paint.Align.CENTER
            c.drawText(scritta, 0f, height / 2f - 7 * u, p)
        }
        c.restore()
        if (ombra > .01f && tema != "Supercar") c.drawColor(Color.argb((ombra * 255).toInt(), 0, 0, 0))
        if (segno > 0) insegna(c, u, ora)
        tieni.copyInto(e)
        // addormentato e fermo: un fotogramma al secondo basta
        if (dorme && abs(e[0]) < .01f && ombra > .6f) fra(1000) else {
            // a riposo quasi sempre è fermo: si ridisegna in fretta solo se qualcosa si muove, così il processore resta libero per ascoltare
            val muove = stato != Stato.RIPOSO || preme || fl > 0 || abs(pupilla - iridePupilla) > .05f || abs(strizza - abbagliato) > .03f || abs(buio - alBuio) > .05f || scena != 0 || chiude > 0 || ora - occhiolino in -50..750 || vita > .02f || fusa || abs(e[LAC]) > .05f || abs(gx - x) + abs(gy - y) > .02f || abs(testaMeta - testa) > .1f || e.indices.any { abs(meta[it] - e[it]) > .015f }
            // pupilla che si adatta, coda di un'espressione, sguardo che insegue di pochi punti: così piano che 13 disegni al secondo non si notano
            val piano = stato == Stato.RIPOSO && scena == 0 && !preme && fl <= 0 && chiude <= 0 && ora - occhiolino !in -50..750 && vita <= .02f && abs(gx - x) + abs(gy - y) < .06f && abs(testaMeta - testa) < .4f && e.indices.none { abs(meta[it] - e[it]) > .08f }
            // lo schermo aggiunge fino a 16 ms suoi: così vengono 30 disegni al secondo quando c'è da guardarlo, 20 a riposo e 13 se si muove piano
            val resta = max(1L, (if (piano) 60 else if (scatto && stato == Stato.PARLO) 8 else if (stato == Stato.RIPOSO && scena == 0) 38 else 22) - (SystemClock.uptimeMillis() - ora))
            val battera = max(1L, sbatti - ora)          // il battito delle palpebre non aspetta
            fra(if (!muove) min(150L, max(10L, battera)) else if (piano) min(resta, battera) else resta)
        }
    }

    /** Sopra l'ombra del sonno, così si vede anche mentre dorme; si sposta piano come il volto. */
    private fun insegna(c: Canvas, u: Float, ora: Long) {
        val diretta = segno >= 2; val g = if (diretta) 7f * u else 4.2f * u; val x = width - 9 * u + sin(ora / 53000.0).toFloat() * 3 * u; val y = 12 * u + cos(ora / 71000.0).toFloat() * 3 * u
        val testo = when (segno) { 3 -> "IMPARO"; 2 -> "IN DIRETTA"; else -> "guardia" }
        p.shader = null; p.style = Paint.Style.FILL; p.textAlign = Paint.Align.RIGHT; p.textSize = g
        p.color = if (diretta) Color.rgb(255, 72, 60) else Color.rgb(150, 112, 40)
        c.drawText(testo, x, y, p); c.drawCircle(x - p.measureText(testo) - g * .75f, y - g * .35f, g * .32f, p)
    }

    private fun tinta(alfa: Int) = Color.argb(alfa, tinta[0].toInt(), tinta[1].toInt(), tinta[2].toInt())

    /** Piccolo movimento tipico di ogni emozione, solo mentre parla: a riposo costerebbe processore. */
    private fun gesto(u: Umore, t: Float) {
        when (u) {
            Umore.RIDE -> { val q = abs(sin(t * 11)) * vita; e[TY] -= q * 2.6f; e[BOC] -= q * .22f }
            Umore.CONTENTO -> e[TESTA] += sin(t * 3.2f) * 2.4f * vita
            Umore.PREOCCUPATO -> e[TESTA] += sin(t * 23) * .7f * vita
            Umore.CONFUSO -> e[TESTA] += sin(t * 1.3f) * 5 * vita
            Umore.AFFETTO -> e[PUP] += .07f * max(0f, sin(t * 5)).pow(3) * vita
            Umore.FIERO -> e[TY] -= 1.2f * max(0f, sin(t * 1.8f)) * vita
            Umore.TENEREZZA -> e[TESTA] += sin(t * 1.1f) * 2 * vita
            else -> {}
        }
    }

    /** Il viso c'è solo con occhi e bocca insieme; gli altri volti stanno sul nero (dal 24/12/2026). */
    private val viso get() = tema == "Occhi e bocca"
    private fun misure() = if (viso) VISO else OCCHI

    // Sfumature in unità del raggio, fatte una volta e riusate spostando la tela
    private val buco = RadialGradient(0f, 0f, 1f, intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT), floatArrayOf(0f, .86f, 1f), Shader.TileMode.CLAMP)
    private val penombra = LinearGradient(0f, 0f, 0f, .67f, intArrayOf(Color.argb(224, 10, 3, 4), Color.argb(107, 10, 3, 4), Color.argb(0, 10, 3, 4)), floatArrayOf(0f, .35f, 1f), Shader.TileMode.CLAMP)
    private val cuore = LinearGradient(0f, -.9f, 0f, .9f, Color.rgb(236, 84, 112), Color.rgb(150, 18, 52), Shader.TileMode.CLAMP)
    private val labbroSu = LinearGradient(0f, -1f, 0f, .08f, intArrayOf(Color.rgb(136, 88, 92), Color.rgb(116, 68, 76), Color.rgb(66, 32, 42)), floatArrayOf(0f, .55f, 1f), Shader.TileMode.CLAMP)
    private val labbroGiu = LinearGradient(0f, -.02f, 0f, .25f, intArrayOf(Color.rgb(94, 50, 60), Color.rgb(158, 100, 102), Color.rgb(132, 78, 84), Color.rgb(76, 44, 54)), floatArrayOf(0f, .34f, .7f, 1f), Shader.TileMode.CLAMP)
    private val smalto = LinearGradient(0f, 0f, 0f, .2f, intArrayOf(Color.rgb(150, 138, 130), Color.rgb(220, 212, 202), Color.rgb(186, 176, 168)), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP)
    private val dove = RectF()

    /** Bianco dell'occhio, appena caldo o freddo come la luce della stanza. */
    private var biancoFatto = 99; private lateinit var bianco: Shader
    private fun bianco(): Shader {
        val k = (tiepido * 10).toInt()
        if (k != biancoFatto) {
            biancoFatto = k; val q = k / 10f
            fun v(r: Int, g: Int, b: Int) = Color.rgb((r + 12 * q).toInt(), (g - 4 * abs(q)).toInt(), (b - 32 * q).toInt().coerceIn(0, 255))
            bianco = RadialGradient(0f, .09f, 1.12f, intArrayOf(v(212, 204, 196), v(190, 178, 170), v(128, 112, 118), Color.rgb(50, 38, 50)), floatArrayOf(.08f, .5f, .8f, 1f), Shader.TileMode.CLAMP)
        }
        return bianco
    }

    /** Macchia morbida in bianco e trasparente: il colore lo dà il pennello, così una sola immagine serve per tutto. */
    private fun macchia(vararg s: Float): Bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ALPHA_8).also { b ->
        val f = Paint().apply { shader = RadialGradient(32f, 32f, 32f, IntArray(s.size / 2) { Color.argb((s[it * 2 + 1] * 255).toInt(), 0, 0, 0) }, FloatArray(s.size / 2) { s[it * 2] }, Shader.TileMode.CLAMP) }
        Canvas(b).drawRect(0f, 0f, 64f, 64f, f)
    }
    private val soffio = macchia(0f, 1f, .5f, .45f, 1f, 0f); private val velo = macchia(0f, 1f, .45f, .9f, .8f, .5f, 1f, 0f)
    private fun alone(c: Canvas, x: Float, y: Float, rx: Float, ry: Float, colore: Int, a: Float, forma: Bitmap = soffio) {
        val f = (a * 255).toInt().coerceIn(0, 255); if (f == 0) return
        p.shader = null; p.style = Paint.Style.FILL; p.isFilterBitmap = true; p.color = colore and 0xffffff or (f shl 24)
        dove.set(x - rx, y - ry, x + rx, y + ry); c.drawBitmap(forma, null, dove, p)
    }

    /** Colore di ciglia, palpebre e sopracciglia sul nero: avorio in penombra con un'ombra del colore scelto. */
    private fun tratto(f: Float, alfa: Float = 1f): Int {
        fun v(base: Float, i: Int) = ((base * .88f + tinta[i] * .12f) * f).toInt().coerceIn(0, 255)
        return Color.argb((alfa * 255).toInt().coerceIn(0, 255), v(218f + 12 * tiepido, 0), v(206f - 6 * abs(tiepido), 1), v(194f - 40 * tiepido, 2))
    }

    // iride già dipinta, una per colore: cambiando colore la nuova appare sopra la vecchia
    private var iride: Bitmap? = null; private var iridePrima: Bitmap? = null; private var irideColore = 0; private var fusione = 1f
    /** Vero finché il cambio non è finito. */
    private fun tingi(colore: Int, dt: Float): Boolean {
        if (colore != irideColore) { irideColore = colore; iridePrima = iride; iride = dipingi(colore); fusione = if (iridePrima == null) 1f else 0f }
        fusione = min(1f, fusione + dt * 2.5f); if (fusione == 1f) iridePrima = null
        return fusione < 1
    }

    /** L'iride: fibre più lunghe in cinque direzioni, la stella che si vede tagliando una mela, e un anello caldo intorno alla pupilla. */
    private fun dipingi(colore: Int): Bitmap {
        val lato = 300; val b = Bitmap.createBitmap(lato, lato, Bitmap.Config.ARGB_8888); val caso = Random(11)
        val c = Canvas(b).apply { translate(lato / 2f, lato / 2f); scale(lato / 2f, lato / 2f) }
        val base = floatArrayOf(Color.red(colore).toFloat(), Color.green(colore).toFloat(), Color.blue(colore).toFloat()); val grigio = base.sum() / 3
        for (i in base.indices) base[i] += (grigio - base[i]) * .3f                  // smorzato verso il naturale: tinge, non illumina
        fun k(f: Float, a: Float = 1f) = Color.argb((a * 255).toInt(), (base[0] * f).toInt(), (base[1] * f).toInt(), (base[2] * f).toInt())
        fun chiaro(f: Float, a: Float) = Color.argb((a * 255).toInt(), (base[0] + (255 - base[0]) * f).toInt(), (base[1] + (244 - base[1]) * f).toInt(), (base[2] + (214 - base[2]) * f).toInt())
        val f = Paint(Paint.ANTI_ALIAS_FLAG); val via = Path()
        fun disco(r: Float, s: Shader) { f.style = Paint.Style.FILL; f.color = Color.BLACK; f.shader = s; c.drawCircle(0f, 0f, r, f); f.shader = null }
        disco(.985f, RadialGradient(0f, .05f, 1f, intArrayOf(k(.5f), k(.56f), k(.36f), k(.16f), k(.05f)), floatArrayOf(0f, .42f, .72f, .9f, 1f), Shader.TileMode.CLAMP))
        f.strokeCap = Paint.Cap.ROUND
        repeat(560) {
            val a = caso.nextFloat() * 2 * PI.toFloat(); val stella = abs(cos(a * 2.5f + PI.toFloat() / 4)).pow(4)
            val da = .3f + caso.nextFloat() * .14f; val fino = min(.9f, da + .15f + caso.nextFloat() * .3f + stella * .28f); val piega = a + (caso.nextFloat() - .5f) * .16f
            f.style = Paint.Style.STROKE; f.color = if (caso.nextFloat() < .3f) k(.12f, .3f) else chiaro(.15f + caso.nextFloat() * .3f, .1f + caso.nextFloat() * .22f + stella * .26f)
            f.strokeWidth = .004f + caso.nextFloat() * .012f
            via.rewind(); via.moveTo(cos(a) * da, sin(a) * da); via.quadTo(cos(piega) * (da + fino) / 2, sin(piega) * (da + fino) / 2, cos(a) * fino, sin(a) * fino); c.drawPath(via, f)
        }
        disco(.9f, RadialGradient(0f, 0f, .62f, intArrayOf(Color.argb(128, 236, 176, 92), Color.argb(128, 236, 176, 92), Color.argb(51, 226, 170, 90), Color.argb(0, 226, 170, 90)), floatArrayOf(0f, .48f, .74f, 1f), Shader.TileMode.CLAMP))
        f.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        disco(1f, RadialGradient(.1f, .58f, .75f, intArrayOf(chiaro(.4f, .5f), chiaro(.2f, .2f), chiaro(.2f, 0f)), floatArrayOf(0f, .5f, 1f), Shader.TileMode.CLAMP))      // luce che attraversa
        disco(1f, RadialGradient(0f, 0f, 1f, intArrayOf(0, 0, Color.argb(115, 0, 0, 0), Color.argb(235, 0, 0, 0)), floatArrayOf(0f, .74f, .9f, 1f), Shader.TileMode.CLAMP))
        return b
    }

    /** La pelle in penombra: una sola immagine sfocata, preparata una volta e poi copiata. */
    private val pelleFatta by lazy {
        val b = Bitmap.createBitmap(630, 390, Bitmap.Config.ARGB_8888); val c = Canvas(b).apply { scale(3f, 3f); translate(105f, 65f) }; val f = Paint()
        fun m(x: Float, y: Float, rx: Float, ry: Float, r: Int, g: Int, bl: Int, vararg s: Float) {
            f.shader = RadialGradient(0f, 0f, 1f, IntArray(s.size / 2) { Color.argb((s[it * 2 + 1] * 255).toInt(), r, g, bl) }, FloatArray(s.size / 2) { s[it * 2] }, Shader.TileMode.CLAMP)
            c.save(); c.translate(x, y); c.scale(rx, ry); c.drawRect(-1f, -1f, 1f, 1f, f); c.restore()
        }
        val (ex, ey, r) = VISO; val my = 28f; val l = 20f
        m(0f, ey + r * .3f, ex + r * 1.75f, r * 2.5f, 104, 90, 104, 0f, .62f, .45f, .5f, .75f, .2f, 1f, 0f)
        for (s in intArrayOf(-1, 1)) {
            m(s * ex * 1.02f, ey - r * 1.32f, r * 1.7f, r * .85f, 158, 128, 122, 0f, .62f, .45f, .36f, 1f, 0f)             // arcata illuminata
            m(s * (ex + r * .05f), ey + r * 1.3f, r * 1.45f, r * .95f, 158, 128, 122, 0f, .4f, .5f, .18f, 1f, 0f)          // zigomo
            m(s * (ex - r * 1.02f), ey - r * .12f, r * .62f, r * .85f, 9, 5, 12, 0f, .6f, .6f, .25f, 1f, 0f)               // conca verso il naso
            m(s * ex, ey, r * 1.34f, r * 1.12f, 14, 8, 16, 0f, .5f, .6f, .32f, 1f, 0f)
        }
        m(0f, ey + r * .62f, r * .34f, r * .8f, 158, 128, 122, 0f, .2f, 1f, 0f)
        m(0f, my, l * 2.3f, l * 1.25f, 104, 90, 104, 0f, .6f, .5f, .42f, 1f, 0f)
        m(0f, my + l * .72f, l * .85f, l * .34f, 120, 104, 120, 0f, .5f, 1f, 0f); m(0f, my + l * .5f, l * .6f, l * .15f, 9, 5, 12, 0f, .55f, 1f, 0f)
        b
    }
    private fun pelle(c: Canvas, u: Float) {
        c.save(); c.scale(u, u); p.shader = null; p.color = Color.BLACK; p.isFilterBitmap = true; dove.set(-105f, -65f, 105f, 65f); c.drawBitmap(pelleFatta, null, dove, p)
        val (ex, ey, r) = VISO; for (s in intArrayOf(-1, 1)) alone(c, s * (ex + r * 1.12f), ey + r * .35f, r * .8f, r * 1.9f, tinta(255), if (s < 0) .15f else .08f)     // luce del colore scelto
        c.restore()
    }

    private fun occhi(c: Canvas, chiude: Float, u: Float) {
        val (ex, ey, r) = misure()
        val ammicca = (SystemClock.uptimeMillis() - occhiolino).let { if (occhiolino > 0 && it in 0..420) sin(it / 420f * PI.toFloat()) else 0f }
        for (lato in intArrayOf(-1, 1)) {
            c.save(); c.translate((lato * ex + capoX * 1.2f) * u, (ey + capoY) * u); c.scale(r * u * lato, r * u)
            val male = dolce(punto[(lato + 1) / 2], 0f, .35f)          // sotto il dito si chiude subito e si riapre con calma
            occhio(c, lato, max(male, max(chiude, if (lato == 1) ammicca else 0f)))
            c.restore()
        }
    }

    // un occhio: angoli e linee delle palpebre, per calcolare i punti lungo il bordo
    private fun bez(a: Float, b: Float, c: Float, d: Float, t: Float): Float { val k = 1 - t; return k * k * k * a + 3 * k * k * t * b + 3 * k * t * t * c + t * t * t * d }

    /** Un occhio di raggio 1, sempre con l'esterno a destra: quello di sinistra è allo specchio. [chiude]: 1 = battito al culmine. */
    private fun occhio(c: Canvas, lato: Int, chiude: Float) {
        val nero = !viso; val uno = -e[ASI] * lato; val tl = e[TILT]; val gx = x * lato; val gy = y
        val a = ((e[AP] + if (uno > 0) uno * .08f else uno * .3f) * (1 - chiude) * apre[(lato + 1) / 2]).coerceIn(0f, 1.3f)
        val giu = (e[GIU] + max(0f, -uno) * .16f + chiude * .12f + e[GUA] * .08f).coerceIn(-.2f, 1f)
        // seguono anche lo sguardo in su e in giù; da chiuse fanno una conca se dorme e un arco, ^ ^, se la guancia sale
        val arco = max(0f, giu - .5f) * 2 * (1 - min(1f, e[AP] * apre[(lato + 1) / 2]))
        val ix0 = -1.03f; val iy0 = .2f - tl * .05f + arco * .16f; val ox = 1.05f; val oy = -.05f + tl * .16f + arco * .32f
        val bs = 1.02f - giu * 1.42f + gy * .1f; val b1 = bs + .02f - arco * .26f; val b2 = bs + tl * .1f - arco * .26f
        val su = -1.16f + gy * .3f; val f = min(1f, a); val sgrana = max(0f, a - 1) * .5f
        val a1 = b1 + (su - tl * .1f - b1) * f - sgrana; val a2 = b2 + (su + tl * .5f - b2) * f - sgrana
        fun sx(t: Float) = bez(ix0, -.78f, .66f, ox, t)
        fun sy(t: Float) = bez(iy0, a1, a2, oy, t)
        fun linea(larga: Float, colore: Int) { p.shader = null; p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = larga; p.color = colore; c.drawPath(curva, p); p.style = Paint.Style.FILL }

        val umido = max(e[LAC].coerceIn(0f, 1f), min(1f, sbadiglio * 1.5f)); val t = secondi()
        if (a > .1f) {
            c.save(); curva.rewind(); curva.moveTo(ix0, iy0); curva.cubicTo(-.78f, a1, .66f, a2, ox, oy); curva.cubicTo(.7f, b2, -.7f, b1, ix0, iy0); curva.close(); c.clipPath(curva)
            p.style = Paint.Style.FILL; p.color = Color.BLACK; p.shader = bianco(); c.drawRect(-1.2f, -1.4f, 1.2f, 1.2f, p); p.shader = null
            alone(c, -1.02f, .2f, .22f, .16f, Color.rgb(168, 92, 92), .5f)          // angolo rosa
            val r = .655f; val ix = gx * .36f; val iy = gy * .27f - .02f
            c.save(); c.translate(ix, iy); c.scale(1 - abs(gx) * .06f, 1 - abs(gy) * .05f)
            alone(c, 0f, .03f, r * 1.16f, r * 1.16f, Color.rgb(20, 8, 8), .8f)
            c.save(); c.scale(lato.toFloat(), 1f); c.rotate(gira * lato); p.isFilterBitmap = true; dove.set(-r, -r, r, r)
            iridePrima?.let { p.color = Color.BLACK; c.drawBitmap(it, null, dove, p) }
            iride?.let { p.color = Color.argb((fusione * 255).toInt(), 0, 0, 0); c.drawBitmap(it, null, dove, p) }; c.restore()
            if (giro > .03f) {          // gira la testa: la spirale dei manga al posto della pupilla
                p.color = Color.argb((150 * giro).toInt(), 0, 0, 0); c.drawCircle(0f, 0f, r, p)
                c.save(); c.rotate(SystemClock.uptimeMillis() * .35f % 360); curva.rewind(); curva.moveTo(0f, 0f)
                for (i in 1..60) { val q = i / 60f * .58f; curva.lineTo(cos(i * .3f) * q, sin(i * .3f) * q) }
                linea(.065f, Color.argb((235 * giro).toInt(), 244, 240, 228)); c.restore()
            } else {
                val pu = r * (e[PUP] * iridePupilla + voce * .03f).let { it + (max(it, .72f) - it) * max(medita, tende) }.coerceIn(.2f, .88f); val cu = e[CUO].coerceIn(0f, 1.2f); val resta = pu * max(0f, 1 - cu)
                if (resta > .02f) { c.save(); c.scale(resta, resta); p.shader = buco; p.color = Color.BLACK; c.drawCircle(0f, 0f, 1f, p); p.shader = null; c.restore() }
                if (cu > .05f) {
                    c.save(); (pu * 1.12f * cu).let { c.scale(it * lato, it) }; alone(c, 0f, 0f, 1.25f, 1.25f, Color.rgb(30, 0, 10), .75f)
                    curva.rewind(); curva.moveTo(0f, .92f); curva.cubicTo(-1.35f, 0f, -.95f, -.95f, -.42f, -.82f); curva.quadTo(-.1f, -.76f, 0f, -.4f)
                    curva.quadTo(.1f, -.76f, .42f, -.82f); curva.cubicTo(.95f, -.95f, 1.35f, 0f, 0f, .92f); p.shader = cuore; p.color = Color.BLACK; c.drawPath(curva, p); p.shader = null; c.restore()
                }
            }
            c.restore()
            if (e[STE] > .05f) {
                val k = .4f * e[STE] * (1 + .1f * sin(t * 6)); c.save(); c.translate(ix, iy); c.rotate(sin(t * 1.5f) * 9); alone(c, 0f, 0f, k * 1.7f, k * 1.7f, Color.rgb(255, 200, 90), .5f)
                curva.rewind(); for (i in 0..9) { val q = (i - 2.5f) * PI.toFloat() / 5; val d = if (i % 2 == 0) k else k * .46f; if (i == 0) curva.moveTo(cos(q) * d, sin(q) * d) else curva.lineTo(cos(q) * d, sin(q) * d) }
                curva.close(); p.color = Color.rgb(255, 226, 142); c.drawPath(curva, p); c.restore()
            }
            // ombra della palpebra e delle ciglia sul bulbo
            c.save(); c.translate(0f, sy(.5f) - .05f); p.shader = penombra; p.color = Color.BLACK; c.drawRect(-1.2f, -1.6f, 1.2f, 3f, p); p.shader = null; c.restore()
            // riflesso: solo la stanza vera specchiata nella cornea, e niente se è buia; resta quasi fermo mentre l'occhio si muove, e trema se è umido
            specchio?.let { b ->
                val trema = .004f + umido * .02f
                c.save(); tondo.rewind(); tondo.addCircle(ix, iy, r * .98f, Path.Direction.CW); c.clipPath(tondo); c.scale(lato.toFloat(), 1f)
                c.translate(x * .16f + sin(t * (1.3f + umido * 12)) * trema, y * .12f + cos(t * (1.7f + umido * 9)) * trema); c.scale(-.52f * versoSpecchio, .52f * versoSpecchio)
                p.color = Color.WHITE; p.isFilterBitmap = true; c.drawBitmapMesh(b, MAGLIE_X, MAGLIE_Y, cornea, 0, null, 0, p); c.restore()
            }
            // sta pensando: i tre puntini dei manga si accendono uno dopo l'altro, sopra il riflesso. Si capisce anche a volume spento
            if (medita > .02f && giro <= .03f) {
                val sotto = (sy(.5f) - iy + r * .34f).coerceIn(0f, r * .42f)          // nell'occhio socchiuso scendono, se no la palpebra ne taglia uno
                c.save(); c.translate(ix, iy + sotto); c.scale(lato.toFloat(), 1f)
                val giroPunti = (SystemClock.uptimeMillis() - meditaDa) % 1500 / 1500f
                for (i in 0..2) {
                    val q = (giroPunti - i * .2f + 1) % 1; val su = dolce(q, 0f, .14f) * (1 - dolce(q, .3f, .62f))
                    alone(c, (i - 1) * r * .4f, 0f, r * .26f, r * .26f, Color.BLACK, .6f * medita)          // stacca dal riflesso
                    p.shader = null; p.style = Paint.Style.FILL; p.color = Color.argb(((70 + 165 * su) * medita).toInt(), 244, 240, 228)
                    c.drawCircle((i - 1) * r * .4f, -su * r * .08f, r * (.095f + .035f * su), p)
                }
                c.restore()
            }
            // sta ascoltando: un'onda che si muove con la voce di chi parla. Finché c'è, si può continuare; anche nel silenzio restano barre, mai puntini: quelli sono di chi pensa
            if (tende > .02f && giro <= .03f) {
                c.save(); c.translate(ix, iy); alone(c, 0f, 0f, r * .78f, r * .62f, Color.BLACK, .75f * tende)
                for (i in -2..2) {
                    val q = abs(i); val h = r * (.19f - q * .025f + .025f * sin(t * 3f - q) + .32f * onda[q] * (1 - q * .17f)) * tende
                    p.shader = null; p.style = Paint.Style.FILL; p.color = Color.argb((235 * tende).toInt(), 244, 240, 228)
                    c.drawRoundRect(i * r * .23f - r * .062f, -h, i * r * .23f + r * .062f, h, r * .062f, r * .062f, p)
                }
                c.restore()
            }
            // occhi lucidi: una riga di luce appoggiata sulla palpebra di sotto
            val luc = max(e[LUC], umido)
            curva.rewind(); curva.moveTo(ox - .22f, oy + (b2 - oy) * .36f - .05f); curva.cubicTo(.42f, b2 * .985f - .035f, -.42f, b1 * .985f - .035f, ix0 + .3f, iy0 + (b1 - iy0) * .42f - .05f)
            linea(.02f + luc * .028f, Color.argb(((.2f + luc * .5f).coerceIn(0f, 1f) * 255).toInt(), 255, 240, 232))
            c.restore()
        }

        // palpebra di sopra: una cupola con la piega, in luce verso l'alto
        val pi = -1.42f + (1 - f) * .26f + gy * .1f - sgrana; val lb = max(sy(.5f), pi * .74f + .12f); val lm = pi * .74f + (lb - pi * .74f) * .42f; val alta = max(.42f, (lb - pi * .74f) * .8f)
        c.save(); curva.rewind(); curva.moveTo(ix0 - .03f, iy0); curva.cubicTo(-.86f, pi + .02f, .66f, pi - .02f + tl * .2f, ox + .07f, oy + .01f); curva.cubicTo(.66f, a2, -.78f, a1, ix0, iy0); curva.close(); c.clipPath(curva)
        val luce = if (nero) .34f else 1f; alone(c, .02f, lm, 1.12f, alta, Color.rgb(116, 94, 99), .85f * luce, velo); alone(c, -.07f, lm - alta * .22f, .8f, alta * .7f, Color.rgb(160, 132, 128), .5f * luce); c.restore()
        curva.rewind(); curva.moveTo(ix0 + .1f, iy0 - .24f); curva.cubicTo(-.8f, pi + .04f, .66f, pi + tl * .2f, ox + .1f, oy - .1f)
        if (nero) { linea(.05f, tratto(.64f, .1f)); linea(.022f, tratto(.64f, .34f)) } else { linea(.11f, Color.argb(36, 12, 6, 14)); linea(.06f, Color.argb(56, 12, 6, 14)); linea(.026f, Color.argb(128, 12, 6, 14)) }
        if (!nero) { curva.rewind(); curva.moveTo(ix0 + .06f, iy0); curva.cubicTo(-.78f, a1 - .05f, .66f, a2 - .05f, ox, oy); linea(.2f, Color.argb(26, 12, 6, 14)); linea(.11f, Color.argb(41, 12, 6, 14)) }
        // palpebra di sotto: prima rifila il bordo del ritaglio, che non è sfumato
        if (a > .1f) { curva.rewind(); curva.moveTo(ix0, iy0 + .015f); curva.cubicTo(-.7f, b1 + .02f, .7f, b2 + .02f, ox, oy + .015f); linea(.03f, if (nero) Color.rgb(20, 15, 17) else Color.rgb(58, 44, 52)) }
        curva.rewind(); curva.moveTo(ix0 + .08f, iy0 + .05f); curva.cubicTo(-.56f, b1 + .045f, .56f, b2 + .045f, ox - .02f, oy + .06f); linea(.045f, Color.argb(((.12f + .38f * f) * 255).toInt(), 166, 134, 132))
        // guancia che sale quando sorride
        val bg = max(bs, .45f); val gu = (e[GUA] + giu * .3f).coerceIn(0f, 1.2f)
        curva.rewind(); curva.moveTo(-.74f, bg * .78f + .27f); curva.cubicTo(-.4f, bg * .8f + .42f, .4f, bg * .8f + .42f, .84f, bg * .72f + .2f)
        if (nero) { linea(.12f, tratto(.74f, .06f * gu)); linea(.05f, tratto(.74f, .13f * gu)) } else { linea(.12f, Color.argb((31 * (.35f + gu)).toInt(), 12, 6, 14)); linea(.05f, Color.argb((66 * (.35f + gu)).toInt(), 12, 6, 14)) }
        if (!nero) alone(c, .14f, 1.08f - e[GUA] * .12f, 1.05f, .42f, Color.rgb(184, 150, 142), .1f + .2f * e[GUA])
        // gote: si accendono piano quando si emoziona, più alte se sorride
        val ros = e[ROS] * if (nero) .85f else 1f; val yg = (if (nero) 1.26f else 1.38f) - e[GUA] * .1f
        if (ros > .03f) { alone(c, .42f, yg, 1.15f, .76f, Color.rgb(196, 58, 72), .36f * ros); alone(c, .42f, yg, .8f, .52f, Color.rgb(214, 82, 90), .19f * ros); alone(c, .3f, yg - .14f, .22f, .1f, Color.rgb(255, 208, 200), .1f * ros) }

        // bordo delle ciglia, a spessore variabile, e ciglia che si assottigliano
        val sottile = if (nero) .55f else 1f; val giuC = 1 - f
        curva.rewind(); curva.moveTo(ix0, iy0); curva.cubicTo(-.78f, a1, .66f, a2, ox, oy); curva.lineTo(ox + .1f, oy - .05f)
        curva.cubicTo(.68f, a2 - (.11f + giuC * .07f) * sottile, -.74f, a1 - (.06f + giuC * .08f) * sottile, ix0, iy0)
        for (i in 0..12) {
            val q = .16f + .84f * i / 12; val x0 = sx(q); val y0 = sy(q); val fu = q.pow(1.6f); val l = (if (nero) 1.45f else 1f) * (.1f + .23f * fu) * (if (i % 2 == 1) 1f else .82f) * if (q > .97f) .8f else 1f
            val dx = -.12f + fu * .95f; val dy = -1 + 2.05f * giuC + fu * .3f * (1 - giuC); val sp = .017f + .008f * fu
            val cx = x0 + dx * l * .3f; val cy = y0 + dy * l * .2f + (if (giuC > .5f) .06f else .02f) * l * 4
            curva.moveTo(x0 - sp, y0); curva.quadTo(cx - sp * .5f, cy, x0 + dx * l, y0 + dy * l); curva.quadTo(cx + sp, cy + sp, x0 + sp, y0 + .01f); curva.close()
        }
        p.shader = null; p.style = Paint.Style.FILL; p.color = if (nero) tratto(.68f) else Color.rgb(14, 6, 6); c.drawPath(curva, p)
        curva.rewind()
        for (i in 0..6) { val q = .1f + .5f * i / 6; val x0 = bez(ox, .7f, -.7f, ix0, q); val y0 = bez(oy, b2, b1, iy0, q) + .02f; curva.moveTo(x0, y0); curva.lineTo(x0 + .05f - q * .06f, y0 + .075f) }
        linea(.014f, if (nero) tratto(.56f, .6f) else Color.argb(128, 16, 7, 7))
        sopracciglio(c, uno, nero)

        if (umido > .03f && scena in 1..2) goccia(c, ox - .02f, oy + .1f, .07f, umido)              // sbadiglio: una perla all'angolo
        else if (e[LAC] > .03f && lato == -1) {
            // nasce dalla palpebra e le resta attaccata: una riga lucida che si allunga sulla guancia, con la goccia in fondo
            val s = t % 3.4f / 3.4f; val x0 = bez(ox, .7f, -.7f, ix0, .34f); val y0 = bez(oy, b2, b1, iy0, .34f); val y1 = y0 + .12f + .62f * dolce(s, .1f, .8f); val via = e[LAC] * (1 - dolce(s, .86f, 1f))
            curva.rewind(); curva.moveTo(x0 - .03f, y0); curva.quadTo(x0 - .02f, (y0 + y1) / 2, x0 - .05f, y1); curva.lineTo(x0 + .05f, y1); curva.quadTo(x0 + .02f, (y0 + y1) / 2, x0 + .03f, y0); curva.close()
            p.color = Color.argb((185 * via.coerceIn(0f, 1f)).toInt(), 176, 216, 244); c.drawPath(curva, p); goccia(c, x0, y1, .125f, via)
        }
        if (e[SUD] > .05f && lato == 1) { val s = t % 2.8f / 2.8f; goccia(c, 1.42f, -1 + s * .75f, .15f * dolce(s, 0f, .2f), e[SUD] * (1 - dolce(s, .75f, 1f))) }     // sulla tempia, lontana dagli occhi: non è una lacrima
    }

    private fun goccia(c: Canvas, x: Float, y: Float, r: Float, a: Float) {
        val f = a.coerceIn(0f, 1f); if (f < .02f || r < .01f) return
        curva.rewind(); curva.moveTo(x, y - 1.9f * r); curva.cubicTo(x + .35f * r, y - .9f * r, x + r, y - .4f * r, x + r, y + .15f * r)
        curva.cubicTo(x + r, y + 1.45f * r, x - r, y + 1.45f * r, x - r, y + .15f * r); curva.cubicTo(x - r, y - .4f * r, x - .35f * r, y - .9f * r, x, y - 1.9f * r); curva.close()
        p.shader = null; p.style = Paint.Style.FILL; p.color = Color.argb((215 * f).toInt(), 156, 204, 240); c.drawPath(curva, p)
        p.color = Color.argb((230 * f).toInt(), 255, 255, 255); c.drawOval(x - .55f * r, y - .24f * r, x - .15f * r, y + .44f * r, p)
    }

    /** Sopracciglio: massa morbida più qualche pelo, con tre muscoli (punta interna, arco, coda). Sul nero è una pennellata sola. */
    private fun sopracciglio(c: Canvas, uno: Float, nero: Boolean) {
        val den = e[DEN]; val b = -1.28f - e[SOP] * .26f - max(0f, uno) * .34f + max(0f, -uno) * .2f - (if (stato == Stato.PARLO) voce * .1f else 0f)      // parlando accompagnano le sillabe
        val y0 = b + .13f - den * if (den > 0) .3f else .42f; val y1 = b - .1f - max(0f, uno) * .1f + den * .03f; val y2 = b + .22f + max(-.2f, den) * .2f - max(0f, uno) * .1f
        val cx = .2f - .17f; val cy = 2 * y1 - (y0 + y2) / 2
        fun px(t: Float): Float { val k = 1 - t; return -.86f * k * k + 2 * k * t * cx + 1.2f * t * t }
        fun py(t: Float): Float { val k = 1 - t; return y0 * k * k + 2 * k * t * cy + y2 * t * t }
        fun massa(grossa: Float, colore: Int) {
            curva.rewind()
            for (i in 0..14) { val t = i / 14f; if (i == 0) curva.moveTo(px(t), py(t) - PELO[i] * grossa) else curva.lineTo(px(t), py(t) - PELO[i] * grossa) }
            for (i in 14 downTo 0) { val t = i / 14f; curva.lineTo(px(t), py(t) + PELO[i] * grossa) }
            curva.close(); p.shader = null; p.style = Paint.Style.FILL; p.color = colore; c.drawPath(curva, p)
        }
        if (nero) return massa(.8f, tratto(.56f))
        massa(1.35f, Color.argb(61, 20, 11, 16)); massa(1f, Color.argb(168, 18, 10, 14)); massa(.62f, Color.argb(235, 12, 6, 10))
        curva.rewind()
        for (i in 1..12) { val t = i / 14f; val s = min(1f, t + .12f); curva.moveTo(px(t), py(t) + PELO[i] * .8f); curva.lineTo(px(s), py(s) - PELO[min(14, i + 2)]) }
        p.style = Paint.Style.STROKE; p.strokeWidth = .011f; p.color = Color.argb(60, 128, 100, 96); c.drawPath(curva, p); p.style = Paint.Style.FILL
    }

    /** Riempie lo spazio fra due linee, da -[largo] a [largo]; q va da -1 a 1. */
    private fun fascia(c: Canvas, largo: Float, sopra: (Float) -> Float, sotto: (Float) -> Float) {
        curva.rewind()
        for (i in 0..PASSI) { val q = COS[i]; if (i == 0) curva.moveTo(q * largo, sopra(q)) else curva.lineTo(q * largo, sopra(q)) }
        for (i in PASSI downTo 0) { val q = COS[i]; curva.lineTo(q * largo, sotto(q)) }
        curva.close(); c.drawPath(curva, p)
    }

    // a ogni sillaba le labbra cambiano vocale: larghezza, apertura, quanto è tonda
    private val suono = floatArrayOf(1f, 1f, 0f); private var suonoMeta = SUONI[0]; private var suonoDa = 0L
    private fun modella(l: Float, ora: Long, dt: Float) {
        if (l > .12f && ora - suonoDa > (if (l > voce + .12f) 90 else 190)) { suonoDa = ora; suonoMeta = SUONI.random() }
        val parla = stato == Stato.PARLO
        for (i in suono.indices) suono[i] += ((if (parla) suonoMeta[i] else SUONI[0][i]) - suono[i]) * (1 - exp(-dt * 20))
    }

    /** Bocca con le labbra, larga [m] unità, all'altezza [oy]. */
    private fun bocca(c: Canvas, oy: Float, m: Float, u: Float) {
        c.save(); c.translate((capoX * 1.4f + e[SMO] * m * .06f) * u, (oy + capoY * .6f) * u); c.scale(m * u, m * u); c.rotate(-e[SMO] * 2.9f)
        val r = e[SOR]; val smo = e[SMO]; val gri = e[GRI].coerceIn(0f, 1f); val forte = min(1f, voce * 1.6f); val t = secondi()
        val ap = sbadiglio * .8f + min(1.05f, max(0f, e[BOC] * (1 - voce * .55f) + voce * .72f * suono[1])); val w = (1 - sbadiglio * .36f + r * .15f + e[LAR] * .7f) * (1 + (suono[0] - 1) * forte * .4f)
        val tondo = max(max(0f, -e[LAR] * 1.4f), max(suono[2] * forte * .5f, sbadiglio)).coerceIn(0f, 1f); val gonfia = 2.2f + .4f * r.coerceIn(0f, 1f)
        fun gb(q: Float, n: Float) = max(0f, 1 - abs(q).pow(n))
        fun giro(q: Float) = kotlin.math.sqrt(max(0f, 1 - q * q))
        fun base(q: Float) = r * .42f * (.42f - q * q) - smo * q * .13f * (if ((q > 0) == (smo > 0)) 1.4f else .4f) + e[OND] * .085f * sin(q * 9.4f + if (vita > .02f) sin(t * 9) * .5f * vita else 0f)
        fun su(q: Float) = base(q) - ap * (.27f * gb(q, 2.2f) * (1 - tondo) + .42f * giro(q) * tondo)
        fun giu(q: Float) = base(q) + (ap * .74f + .014f) * (gb(q, gonfia) * (1 - tondo) + giro(q) * .85f * tondo)
        // fossette e ombre agli angoli: danno volume al sorriso
        if (viso) for (l in intArrayOf(-1, 1)) alone(c, l * w * 1.04f, base(l.toFloat()) + .01f, .26f, .2f, Color.rgb(10, 4, 12), (.5f + .25f * r.coerceIn(0f, 1f)) * (1 - tondo * .7f))
        p.shader = null; p.style = Paint.Style.FILL; p.color = Color.rgb(20, 5, 8); fascia(c, w * .985f, ::su, ::giu)
        if (ap > .07f) {
            c.save(); curva.rewind()
            for (i in 0..PASSI) { val q = COS[i]; if (i == 0) curva.moveTo(q * w * .97f, su(q)) else curva.lineTo(q * w * .97f, su(q)) }
            for (i in PASSI downTo 0) { val q = COS[i]; curva.lineTo(q * w * .97f, giu(q)) }
            curva.close(); c.clipPath(curva); val fondo = giu(0f)
            val denti = 1 - max(tondo * .85f, sbadiglio * .6f)
            c.save(); c.translate(0f, su(0f)); p.shader = smalto; p.color = Color.argb((denti.coerceIn(0f, 1f) * 255).toInt(), 0, 0, 0); val s0 = su(0f)
            fascia(c, w * .8f, { q -> su(q * .8f) - s0 - .02f }) { q -> su(q * .8f) - s0 + (.085f + ap * (.13f + gri * 1.1f)) * gb(q, 5f) }; p.shader = null; c.restore()
            if (gri > .3f) {          // denti stretti
                curva.rewind(); for (i in 0..20) { val q = -.8f + i * .08f; val y = (su(q) + giu(q)) / 2; if (i == 0) curva.moveTo(q * w, y) else curva.lineTo(q * w, y) }
                for (i in -3..3) { val q = i * .21f; curva.moveTo(q * w, su(q)); curva.lineTo(q * w, giu(q)) }
                p.style = Paint.Style.STROKE; p.strokeWidth = .022f; p.color = Color.argb((178 * gri).toInt(), 60, 30, 36); c.drawPath(curva, p); p.style = Paint.Style.FILL
            }
            alone(c, 0f, fondo + .02f, w * .56f, ap * .42f, Color.rgb(190, 74, 80), 1 - gri)          // lingua
            c.restore()
        }
        // labbra: le sfumature seguono la bocca spostando la tela
        val b0 = base(0f); val alto = .24f + ap * .25f; val tw = 1 + tondo * .25f
        fun arco(q: Float) = .175f * tw * (gb(q, 1.75f) * (1 - .3f * exp(-(q / .12f).pow(2))) + .13f * exp(-((abs(q) - .2f) / .13f).pow(2)))
        c.save(); c.translate(0f, b0); c.scale(1f, alto); p.shader = labbroSu; p.color = Color.BLACK; fascia(c, w, { q -> (su(q) - arco(q) - b0) / alto }) { q -> (su(q) + .012f - b0) / alto }; c.restore()
        val g0 = giu(0f); val polpa = .235f * (1 + tondo * .2f - ap * .1f)
        c.save(); c.translate(0f, g0); p.shader = labbroGiu; fascia(c, w * .97f, { q -> giu(q) - .006f - g0 }) { q -> giu(q) + polpa * gb(q, 2.3f).pow(.85f) - g0 }; c.restore(); p.shader = null
        // luci umide, morbide
        val umida = Color.rgb(255, 226, 214)
        alone(c, -.17f, giu(-.17f) + .1f, .26f, .05f, umida, .34f); alone(c, .24f, giu(.24f) + .105f, .14f, .035f, umida, .2f); alone(c, -.22f, su(-.22f) - .15f, .17f, .03f, umida, .22f); alone(c, .22f, su(.22f) - .15f, .15f, .028f, umida, .24f)
        c.restore()
    }

    /** Tre colonne di lineette che si aprono con la voce; quando pensa, la luce che va avanti e indietro; quando ascolta si allarga dal centro con la voce di chi parla. */
    private fun supercar(c: Canvas, u: Float, t: Float) {
        p.style = Paint.Style.FILL
        val righe = 9
        for (col in -1..1) for (r in -righe..righe) {
            // al centro la voce, ai lati un attimo dopo e più bassa; l'ultima lineetta si accende in proporzione
            // si addormenta e si sveglia come una macchina: le colonne si scaricano o si caricano pulsando
            val alto = (if (scena != 0) carica * (.8f + .2f * sin(t * 5 + col)) else if (col == 0) voce else lati * .72f) * (righe + .5f)
            val acceso = if (r == 0) 1f else if (stato == Stato.PARLO || scena != 0) (alto - abs(r) + 1).coerceIn(0f, 1f) else 0f
            p.color = tinta((28 + 227 * acceso).toInt())
            val ox = col * 27 * u; val oy = r * 3.9f * u - 6 * u
            c.drawRoundRect(ox - 10 * u, oy - 1.3f * u, ox + 10 * u, oy + 1.3f * u, u, u, p)
        }
        val n = 16
        val muove = stato == Stato.ASCOLTO || stato == Stato.PENSO || scena != 0
        val pos = (sin(t * if (stato == Stato.PENSO) 6f else 3f) + 1) / 2 * (n - 1)
        for (i in 0 until n) {
            p.color = tinta(if (tende > .5f) (if (abs(i - (n - 1) / 2f) < 1 + onda[0] * n / 2f) 255 else 28) else if (muove) (255 * exp(-abs(i - pos) * .8f)).toInt().coerceAtLeast(28) else 28)
            val ox = (i - (n - 1) / 2f) * 5.2f * u
            c.drawRoundRect(ox - 2.1f * u, 38 * u, ox + 2.1f * u, 42 * u, u, u, p)
        }
    }

    companion object {
        private const val PASSI = 40
        private const val MAGLIE_X = 14; private const val MAGLIE_Y = 12
        // nell'ordine di Umore.v
        private val MUSCOLI = floatArrayOf(1.1f, .9f, 1.4f, 1.4f, 1.3f, .8f, .4f,
            1.1f, 1f, .8f, .8f, .9f, .3f, .4f, .7f, .7f, 1f, 1f, .5f, .8f, 1.3f, 1.3f, .8f, .9f, .7f)       // le gote si accendono piano
        private val CHIAMATO = floatArrayOf(.08f, 0f, .9f, 0f, 0f, .15f, .05f)
        private val CAPITO = floatArrayOf(.1f, 0f, .7f, .1f, 0f, .1f, .06f)
        private val GUIZZO = floatArrayOf(.03f, 0f, .8f, 0f, 0f, 0f, 0f)
        private val SPIAZZATO = floatArrayOf(.25f, 0f, 1f, .3f, 0f, -.2f, -.1f)
        // A, E, I, O, U: larghezza, apertura, quanto sono tonde
        private val SUONI = arrayOf(floatArrayOf(1f, 1f, .1f), floatArrayOf(1.12f, .62f, 0f), floatArrayOf(1.2f, .38f, 0f), floatArrayOf(.62f, .85f, 1f), floatArrayOf(.46f, .5f, 1f))
        /** Mezza altezza del sopracciglio, dal naso alla coda. */
        private val PELO = FloatArray(15) { val t = it / 14f; (.095f + .045f * sin(t * PI.toFloat() * .9f)) * (1 - t.pow(2.6f)).pow(.8f) * min(1f, .3f + kotlin.math.sqrt(t) * 1.9f) }
        private val COS = FloatArray(PASSI + 1) { -cos(PI.toFloat() * it / PASSI) }
        /** Quanto dura l'addormentamento, in millisecondi. */
        const val ADDORMENTA = 7000L
        // Secondi, palpebra sinistra e destra, guance, sopracciglia su, tristezza (+) o fronte aggrottata (-), un sopracciglio solo, pupilla, sguardo x e y.
        private val SONNO = arrayOf(
            floatArrayOf(.9f, .6f, .55f, .1f, -.1f, .4f, 0f, .52f, 0f, .2f),            // palpebre pesanti
            floatArrayOf(1.5f, .55f, .52f, .35f, .8f, .4f, 0f, .5f, 0f, -.15f),         // lo sbadiglio parte dalle sopracciglia
            floatArrayOf(2.1f, .1f, .1f, 1f, 1.7f, .9f, 0f, .42f, 0f, -.45f),           // al culmine strizza
            floatArrayOf(2.8f, .04f, .04f, 1.1f, 1.6f, 1f, 0f, .42f, 0f, -.4f),
            floatArrayOf(3.4f, .56f, .48f, .35f, .2f, .5f, 0f, .58f, 0f, .1f),          // occhi lucidi e larghi di pupilla
            floatArrayOf(4.4f, .1f, .07f, .1f, -.7f, .5f, 0f, .54f, 0f, .8f),           // ciondola
            floatArrayOf(4.6f, 1f, .92f, 0f, 1.1f, .1f, 0f, .36f, 0f, -.05f),           // si riscuote di colpo
            floatArrayOf(5f, .82f, .74f, 0f, .4f, .2f, .6f, .42f, .4f, 0f),             // «non dormivo!»
            floatArrayOf(5.8f, .36f, .25f, .1f, -.3f, .5f, 0f, .54f, .1f, .45f),
            floatArrayOf(6.1f, .4f, .3f, .1f, -.2f, .5f, 0f, .54f, .05f, .5f),
            floatArrayOf(6.95f, 0f, 0f, 0f, -.4f, .2f, 0f, .46f, 0f, .6f))
        private val RISVEGLIO = arrayOf(
            floatArrayOf(.1f, 0f, 0f, 0f, -.4f, .2f, 0f, .46f, 0f, .5f),
            floatArrayOf(.5f, 0f, 0f, .35f, .5f, .4f, 0f, .5f, 0f, .4f),                // prima si muovono le sopracciglia
            floatArrayOf(.95f, .32f, 0f, .3f, .7f, .4f, -.9f, .62f, -.1f, .2f),         // sbircia con un occhio solo
            floatArrayOf(1.25f, .22f, 0f, .7f, -.2f, -.2f, -.5f, .4f, 0f, .15f),        // troppa luce
            floatArrayOf(1.6f, 0f, 0f, 1.2f, -1f, -.6f, 0f, .4f, 0f, 0f),               // strizza forte
            floatArrayOf(2.8f, 0f, 0f, 1.2f, -.9f, -.5f, 0f, .4f, 0f, 0f),
            floatArrayOf(3.1f, .5f, .32f, .5f, .2f, .3f, 0f, .6f, 0f, .15f),
            floatArrayOf(3.22f, 0f, 0f, .4f, .1f, .3f, 0f, .6f, 0f, .1f),               // batte le palpebre per mettere a fuoco
            floatArrayOf(3.42f, .7f, .58f, .3f, .4f, .2f, 0f, .52f, 0f, .05f),
            floatArrayOf(3.54f, 0f, 0f, .2f, .5f, .2f, 0f, .5f, 0f, 0f),
            floatArrayOf(3.8f, 1.13f, 1.13f, 0f, 1.6f, .1f, 0f, .34f, 0f, -.15f),       // spalanca: è sveglio
            floatArrayOf(4.15f, 1.05f, 1.05f, 0f, 1f, .1f, 0f, .42f, -.7f, 0f),         // dove sono?
            floatArrayOf(4.4f, 1.02f, 1.02f, 0f, .9f, .1f, .4f, .44f, -.65f, 0f),
            floatArrayOf(4.75f, 1f, 1f, .05f, .7f, .1f, .5f, .46f, .6f, .05f),
            floatArrayOf(5.2f, .9f, .9f, .15f, .5f, .1f, 0f, .5f, 0f, 0f))
        private val URTO = arrayOf(
            floatArrayOf(.08f, 1.16f, 1.16f, 0f, 1.9f, .2f, 0f, .26f, 0f, -.1f),        // sobbalza
            floatArrayOf(.55f, 1.14f, 1.14f, 0f, 1.7f, .2f, 0f, .28f, 0f, 0f),
            floatArrayOf(.68f, 1.1f, 1.1f, 0f, 1.3f, .3f, 0f, .34f, -.85f, .1f),        // chi è stato?
            floatArrayOf(1.15f, 1.08f, 1.08f, 0f, 1.2f, .3f, 0f, .36f, -.8f, .1f),
            floatArrayOf(1.3f, 1.08f, 1.08f, 0f, 1.2f, .3f, 0f, .38f, .85f, .1f),
            floatArrayOf(1.8f, 1.02f, 1.02f, 0f, 1f, .2f, 0f, .42f, .8f, .1f),
            floatArrayOf(2f, 0f, 0f, 0f, .5f, .2f, 0f, .46f, .2f, .1f),                 // un battito, ed è passata
            floatArrayOf(2.3f, .9f, .9f, .05f, .4f, .2f, 0f, .46f, 0f, 0f))
        private val SOLLEVATO = arrayOf(
            floatArrayOf(.15f, 1.1f, 1.1f, 0f, 1.3f, .2f, 0f, .4f, 0f, .7f),            // il pavimento si allontana
            floatArrayOf(.6f, 1.06f, 1.06f, 0f, 1f, .2f, .3f, .42f, 0f, .75f),
            floatArrayOf(.75f, 1.02f, 1.02f, 0f, .8f, .1f, .8f, .46f, -.9f, .25f),      // di qua
            floatArrayOf(1.2f, 1f, 1f, 0f, .7f, .1f, .8f, .48f, -.85f, .2f),
            floatArrayOf(1.35f, 1.02f, 1.02f, 0f, .8f, .1f, -.8f, .46f, .9f, .2f),      // di là
            floatArrayOf(1.8f, 1f, 1f, 0f, .7f, .1f, -.8f, .48f, .85f, .15f),
            floatArrayOf(1.95f, 1.05f, 1.05f, 0f, 1.1f, .1f, 0f, .44f, .1f, -.7f),      // e di sopra
            floatArrayOf(2.4f, 1.02f, 1.02f, 0f, .9f, .1f, 0f, .46f, 0f, -.6f),
            floatArrayOf(2.7f, .95f, .95f, .1f, .4f, .1f, 0f, .48f, 0f, 0f))
        private val SCOSSO = arrayOf(
            floatArrayOf(.12f, 1.05f, 1.05f, 0f, 1.2f, .6f, 0f, .4f, 0f, 0f),
            floatArrayOf(1.6f, .92f, .8f, 0f, .7f, .8f, .3f, .46f, 0f, 0f),
            floatArrayOf(3f, .7f, .6f, 0f, .2f, .7f, 0f, .5f, 0f, 0f),
            floatArrayOf(3.25f, 0f, 0f, .3f, -.2f, .2f, 0f, .46f, 0f, 0f),              // strizza per rimettere a posto il mondo
            floatArrayOf(3.7f, .75f, .75f, 0f, .2f, .3f, 0f, .48f, 0f, 0f))
        /** Carezza: occhi chiusi ad arco, guance su, sopracciglia distese. */
        private val COCCOLA = floatArrayOf(0f, 1f, .5f, .25f, 0f, 1.1f)
        // Fra occhi e centro, altezza degli occhi, raggio
        private val OCCHI = floatArrayOf(36f, 2.5f, 27.5f); private val VISO = floatArrayOf(32f, -6f, 22f)
        val COLORI = mapOf("Verde" to Color.rgb(124, 255, 107), "Azzurro" to Color.rgb(80, 200, 255), "Rosso" to Color.rgb(255, 45, 35),
            "Ambra" to Color.rgb(255, 176, 40), "Viola" to Color.rgb(180, 120, 255), "Bianco" to Color.rgb(235, 240, 245))
    }
}
