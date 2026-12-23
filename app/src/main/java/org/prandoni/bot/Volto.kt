package org.prandoni.bot

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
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
    var scritta = ""; set(v) { field = v; postInvalidateOnAnimation() }

    private var guardaX = 0f; private var guardaY = 0f; private var guardaFino = 0L
    private var x = 0f; private var y = 0f; private var voce = 0f; private var lati = 0f
    private var tinta = floatArrayOf(124f, 255f, 107f)
    private var sbatti = 0L; private var battito = 270L; private var distoglie = 0L; private var altrove = .4f; private var prima = 0L
    private var saltaA = 0L; private var saltoX = 0f; private var saltoY = 0f       // sguardo a riposo, a piccoli scatti come gli occhi veri
    private var gira = 0f; private var capoX = 0f; private var capoY = 0f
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
        val u = min(width / 2f, height.toFloat()) / 100; val s = if (tema == "Occhi") 1f else .72f; val cy = height / 2f + (if (tema == "Occhi") 9f else -8f) * u
        for (lato in intArrayOf(-1, 1)) { val dx = (px - width / 2f - lato * 45 * u * s) / (32 * u * s); val dy = (py - cy) / (25 * u * s); if (dx * dx + dy * dy < 1) return lato }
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
        e[0] = 1f; e[1] = posa[3]; e[2] = posa[4] + sin(s * 13) * .3f * strofina; e[3] = posa[5]; e[4] = posa[6]; e[6] = posa[7]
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

    private fun umore(ora: Long): Umore {
        if (ora > capriccioFino) {
            momento(if (capriccio == Umore.NORMALE) listOf(Umore.CONTENTO, Umore.CURIOSO, Umore.FURBO, Umore.PENSOSO, Umore.CONTENTO).random() else Umore.NORMALE, Random.nextLong(3000, 9000))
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
        if (!si) { testaMeta = if (stato == Stato.RIPOSO && capriccio == Umore.CURIOSO) 2.4f else 0f; testaA = 0L; if (stato != Stato.PENSO) cennoDa = 0L }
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
    private val tieni = FloatArray(7)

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
        val mx = when { stato == Stato.PENSO -> .45f + sin(t * 1.3f) * .2f; via -> altrove; vedo -> guardaX; stato == Stato.ASCOLTO -> saltoX * .08f; stato == Stato.RIPOSO -> saltoX; else -> saltoX * .25f }
        val my = when { stato == Stato.PENSO -> -.75f; via -> .2f; vedo -> guardaY; stato == Stato.RIPOSO -> saltoY; else -> saltoY * .25f } +
            (if (stato == Stato.PARLO && risposta == Umore.DISPIACIUTO) .3f else 0f)        // chi è triste guarda in basso
        // gli occhi scattano, la testa li segue piano
        val ks = 1 - exp(-dt * 24)
        if (scena == 0) { if (abs(mx - x) > .5f && ora < sbatti && Random.nextFloat() < .3f) sbatti = ora; x += (mx - x) * ks; y += (my - y) * ks }
        capoX += (x - capoX) * (1 - exp(-dt * 3.5f)); capoY += (y - capoY) * (1 - exp(-dt * 3.5f))

        if (ora > sbatti + battito) { sbatti = ora + Random.nextLong(2000, 6500); battito = 270 }
        // chi parla distoglie lo sguardo un attimo ogni 3-5 secondi: fisso addosso mette a disagio
        if (ora > distoglie + 700) { distoglie = ora + Random.nextLong(3000, 5000); altrove = if (Random.nextBoolean()) .45f else -.45f }
        // la palpebra scende in 80 millisecondi e risale con calma
        val chiude = if (ora >= sbatti && stato != Stato.SONNO && scena == 0) (ora - sbatti).toFloat().let { dolce(it, 0f, 80f) * (1 - dolce(it, battito - 180f, battito.toFloat())) } else 0f
        val um = umore(ora); val meta = um.v
        if (um != sentito) { sentito = um; emozione(um) }
        // ogni emozione ha il suo passo (la sorpresa scatta, il sorriso vero si apre piano) e ogni muscolo il suo: prima le sopracciglia, per ultima la pupilla
        val passo = when (um) { Umore.SORPRESO -> 15f; Umore.ATTENTO -> 9f; Umore.RIDE -> 7f; Umore.ARRABBIATO -> 12f; Umore.CONTENTO, Umore.NORMALE -> 4f; Umore.DISPIACIUTO, Umore.ASSONNATO, Umore.DORME -> 3f; else -> 6f }
        for (i in e.indices) if (scena == 0 || i == 5) e[i] += (meta[i] - e[i]) * (1 - exp(-dt * passo * MUSCOLI[i]))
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
        ascolta(ora, dt, k); segna(ora, um, k)
        val scatto = tema == "Supercar"      // le lineette saltano su e giù con le sillabe, la bocca resta più morbida
        voce += (l - voce) * (1 - exp(-dt * if (l > voce) (if (scatto) 70 else 30) else (if (scatto) 24 else 12)))
        lati += (voce - lati) * (1 - exp(-dt * 26))

        if (stato == Stato.PENSO) gira += dt * 40

        val vera = when (stato) { Stato.ERRORE -> if (tema.startsWith("Occhi")) colore else Color.rgb(255, 70, 60); Stato.SCOLLEGATO -> Color.rgb(110, 110, 110); else -> colore }
        val luce = if (dorme) .4f else 1f
        tinta[0] += (Color.red(vera) * luce - tinta[0]) * k; tinta[1] += (Color.green(vera) * luce - tinta[1]) * k; tinta[2] += (Color.blue(vera) * luce - tinta[2]) * k

        modella(um, l, ora, dt)
        // lampo e luce si sommano solo per disegnare
        val fl = forzaLampo(ora); e.copyInto(tieni); for (i in e.indices) e[i] += lampo[i] * fl
        if (scena == 0 && stato != Stato.SONNO && e[0] > .3f) {
            e[0] += .17f * alBuio * (1 - abbagliato); e[2] += .35f * alBuio
            e[0] *= 1 - .5f * abbagliato; e[1] += .5f * abbagliato; e[2] -= .5f * abbagliato; e[3] -= .45f * abbagliato
        }
        val quanta = if (ora < carezzaFino) 1f else 0f; coccola += (quanta - coccola) * (1 - exp(-dt * if (quanta > coccola) 5f else 2.5f))
        for (i in 0..1) if (ditoSu != i * 2 - 1) punto[i] = max(0f, punto[i] - dt)
        if (coccola > .01f) for (i in COCCOLA.indices) e[i] += (COCCOLA[i] - e[i]) * coccola
        val preme = punto[0] + punto[1] > 0 || coccola > .01f
        c.drawColor(Color.BLACK)
        val u = min(width / 2f, height.toFloat()) / 100       // unità: 100 = altezza utile
        c.save()
        // spostamento lentissimo: lo schermo AMOLED non resta segnato
        c.translate(width / 2f + sin(ora / 47000.0).toFloat() * 3 * u, height / 2f + cos(ora / 61000.0).toFloat() * 3 * u)
        if (tema != "Supercar") { c.translate(0f, cenno * 5 * u); c.rotate(testa + ditoX * coccola * 5) }         // con la carezza la testa va verso la mano
        when (tema) {
            "Supercar" -> supercar(c, u, t)
            "Bocca" -> bocca(c, 0f, -8 * u, 1.8f, u)
            "Occhi e bocca" -> { occhi(c, -8 * u, .72f, chiude, u); bocca(c, capoX * 9 * u, (32 + capoY * 4) * u, .72f, u) }
            else -> occhi(c, (9 + 4 * max(e[2], abs(e[4])).coerceIn(0f, 1.2f)) * u, 1f, chiude, u)       // fa posto alle sopracciglia alzate
        }
        if (scritta.isNotEmpty()) {       // qui dentro, così si sposta anche lei e non segna lo schermo
            p.shader = null; p.style = Paint.Style.FILL; p.color = tinta(140); p.textSize = 5 * u; p.textAlign = Paint.Align.CENTER
            c.drawText(scritta, 0f, height / 2f - 7 * u, p)
        }
        c.restore()
        tieni.copyInto(e)
        // addormentato e fermo: un fotogramma al secondo basta
        if (dorme && abs(e[0]) < .01f) postInvalidateDelayed(1000) else {
            // a riposo quasi sempre è fermo: si ridisegna in fretta solo se qualcosa si muove, così il processore resta libero per ascoltare
            val muove = stato != Stato.RIPOSO || preme || fl > 0 || abs(pupilla - iridePupilla) > .05f || abs(strizza - abbagliato) > .03f || abs(buio - alBuio) > .05f || scena != 0 || chiude > 0 || ora - occhiolino in -50..750 || segni[LACRIMA] + segni[STELLE] > .05f || abs(mx - x) + abs(my - y) > .02f || abs(testaMeta - testa) > .1f || e.indices.any { abs(meta[it] - e[it]) > .015f }
            postInvalidateDelayed(if (muove) (if (scatto && stato == Stato.PARLO) 16 else 33) else min(150L, max(10L, sbatti - ora)))
        }
    }

    private fun tinta(alfa: Int) = Color.argb(alfa, tinta[0].toInt(), tinta[1].toInt(), tinta[2].toInt())

    /** [tinta] schiarita verso il bianco ([f] > 0) o scurita verso il nero ([f] < 0). */
    private fun tono(f: Float, alfa: Int = 255): Int {
        fun v(i: Int) = (if (f >= 0) tinta[i] + (255 - tinta[i]) * f else tinta[i] * (1 + f)).toInt().coerceIn(0, 255)
        return Color.argb(alfa, v(0), v(1), v(2))
    }

    // Occhi: sfumature e iride in unità del raggio (1 = bordo dell'occhio), rifatte solo quando cambia il colore.
    private var tonoFatto = 0
    private lateinit var gemma: Shader; private lateinit var fondo: Shader
    private val buco = RadialGradient(0f, 0f, 1f, intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT), floatArrayOf(0f, .86f, 1f), Shader.TileMode.CLAMP)
    private val bordo = RadialGradient(0f, 0f, 1f, intArrayOf(0, 0, Color.argb(150, 0, 0, 0), Color.argb(245, 0, 0, 0)), floatArrayOf(0f, .74f, .9f, 1f), Shader.TileMode.CLAMP)
    private lateinit var filtro: PorterDuffColorFilter
    private val iride by lazy { fibre(400) }
    private val dove = RectF()

    private fun colora() {
        if (tonoFatto == tinta(255)) return
        tonoFatto = tinta(255)
        gemma = RadialGradient(0f, .42f, 1.45f, intArrayOf(tono(-.12f), tono(-.36f), tono(-.6f), tono(-.88f)), floatArrayOf(0f, .3f, .62f, 1f), Shader.TileMode.CLAMP)
        fondo = RadialGradient(0f, .95f, .75f, tono(.3f, 45), tono(.45f, 0), Shader.TileMode.CLAMP)
        filtro = PorterDuffColorFilter(tono(.4f), PorterDuff.Mode.SRC_IN)
    }

    /** Bianco dell'occhio e dei denti: avorio smorzato, piatto come nei disegni, con appena un'ombra del colore scelto. */
    private fun avorio(f: Float): Int {
        val q = if (dorme) f * .4f else f
        return Color.rgb(((184 + tinta[0] * .04f + 16 * tiepido) * q).toInt(), ((181 + tinta[1] * .04f - 5 * abs(tiepido)) * q).toInt(), ((172 + tinta[2] * .04f - 42 * tiepido) * q).toInt())
    }

    /** Colore di ciglia, palpebre e sopracciglia: avorio in penombra con un'ombra del colore scelto. Il resto del viso è nero: si vedono solo gli occhi. */
    private fun tratto(f: Float): Int {
        val q = if (dorme) f * .6f else f
        fun v(base: Float, i: Int) = ((base * .88f + tinta[i] * .12f) * q).toInt().coerceIn(0, 255)
        return Color.rgb(v(236f + 12 * tiepido, 0), v(230f - 6 * abs(tiepido), 1), v(216f - 46 * tiepido, 2))
    }

    /** Fibre dell'iride, più lunghe in cinque direzioni: la stella che si vede tagliando una mela. */
    private fun fibre(lato: Int): Bitmap {
        val b = Bitmap.createBitmap(lato, lato, Bitmap.Config.ARGB_8888)
        val c = Canvas(b).apply { translate(lato / 2f, lato / 2f); scale(lato / 2f, lato / 2f) }
        val f = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; color = Color.WHITE }
        val caso = Random(5)
        repeat(420) {
            val a = caso.nextFloat() * 2 * PI.toFloat()
            val stella = abs(cos(a * 2.5f + PI.toFloat() / 4)).let { it * it * it }
            val da = .3f + caso.nextFloat() * .12f
            val fino = min(.95f, da + .16f + caso.nextFloat() * .26f + stella * .3f)
            val piega = a + (caso.nextFloat() - .5f) * .12f
            f.alpha = (22 + caso.nextInt(60) + stella * 70).toInt(); f.strokeWidth = .004f + caso.nextFloat() * .011f
            curva.rewind(); curva.moveTo(cos(a) * da, sin(a) * da)
            curva.quadTo(cos(piega) * (da + fino) / 2, sin(piega) * (da + fino) / 2, cos(a) * fino, sin(a) * fino)
            c.drawPath(curva, f)
        }
        return b
    }

    private fun occhi(c: Canvas, cy: Float, scala: Float, chiude: Float, u: Float) {
        colora()
        val raggio = 33 * u * scala
        val ammicca = (SystemClock.uptimeMillis() - occhiolino).let { if (occhiolino > 0 && it in 0..420) sin(it / 420f * PI.toFloat()) else 0f }
        for (lato in intArrayOf(-1, 1)) {
            c.save()
            c.translate(lato * 45 * u * scala + capoX * 7 * u, cy + capoY * 5 * u)
            c.scale(raggio, raggio)
            c.save()
            // la sorpresa li ingrandisce, la stanchezza li rimpicciolisce
            val gonfia = 1 + voce * .04f + (e[0] * apre[(lato + 1) / 2] - .92f).coerceIn(-.5f, .25f) * .16f
            c.scale(gonfia, gonfia)
            val male = dolce(punto[(lato + 1) / 2], 0f, .35f)          // sotto il dito si chiude subito e si riapre con calma
            occhio(c, lato, (1 - male) * (e[0] - e[4] * lato * .13f).coerceIn(0f, 1.15f) * (1 - max(chiude, if (lato == 1) ammicca else 0f)) * apre[(lato + 1) / 2])
            c.restore()
            effetti(c, lato)
            c.restore()
        }
    }

    /** Un occhio da manga, di raggio 1: tratto a pennello, ombra netta, iride viva. [aperto]: 0 chiuso, 1 aperto. */
    private fun occhio(c: Canvas, lato: Int, aperto: Float) {
        fun disco(s: Shader, r: Float) { p.style = Paint.Style.FILL; p.color = Color.BLACK; p.shader = s; c.drawCircle(0f, 0f, r, p); p.shader = null }
        val a = aperto.coerceIn(0f, 1.1f); val a1 = min(1f, a); val chiuso = 1 - a1
        // occhi serrati: ognuno diventa una freccia che punta al naso, > <
        val serra = ((e[1] - .7f) / .4f).coerceIn(0f, 1f) * ((-e[3] - .15f) / .4f).coerceIn(0f, 1f) * ((chiuso - .8f) / .2f).coerceIn(0f, 1f)
        // linee delle palpebre, da un angolo all'altro (q = -1..1), un po' più alte verso l'esterno.
        // Da chiuse fanno una conca se dorme e un arco, ^ ^, se la guancia sale: è il sorriso degli occhi
        fun arco(q: Float) = ARCO[(abs(q - .14f * lato * (1 - q * q)).coerceAtMost(1f) * 128).toInt()]
        fun sotto(q: Float): Float {
            val k = arco(q)
            val s = .06f - .05f * q * lato + y * .07f * k * a1 + k * ((.3f - .72f * e[1]) * chiuso + (.68f - .42f * e[1]) * a1)
            return s + (.44f * (q * lato + 1) / 2 + .02f - s) * serra
        }
        fun sopra(q: Float): Float {
            val k = arco(q); val s = sotto(q)
            val o = min(s, s + (.04f - .1f * q * lato - k * (.88f - y * .2f) + e[3] * q * lato * k * .42f - s) * a)
            return o + (-.44f * (q * lato + 1) / 2 + .02f - o) * serra
        }
        val w = 1.04f
        /** Pennellata lungo [y]: [g] dà la mezza larghezza in ogni punto. */
        fun pennello(colore: Int, largo: Float, g: (Float) -> Float, y: (Float) -> Float) {
            p.style = Paint.Style.FILL; p.shader = null; p.color = colore
            fascia(c, largo, { q -> y(q) - g(q) }) { q -> y(q) + g(q) }
        }

        if (a > .03f) {
            c.save()
            curva.rewind()
            for (i in 0..PASSI) { val q = COS[i]; if (i == 0) curva.moveTo(q * w, sopra(q)) else curva.lineTo(q * w, sopra(q)) }
            for (i in PASSI downTo 0) { val q = COS[i]; curva.lineTo(q * w, sotto(q)) }
            curva.close(); c.clipPath(curva)
            p.color = avorio(1f); c.drawRect(-1.2f, -1.2f, 1.2f, 1.2f, p)
            c.save(); c.translate(x * .3f, .02f + y * .2f); c.scale(.6f, .74f)
            disco(gemma, 1f)
            c.save(); c.rotate(gira * lato); p.color = Color.BLACK; p.colorFilter = filtro
            dove.set(-.97f, -.97f, .97f, .97f); c.drawBitmap(iride, null, dove, p); p.colorFilter = null; c.restore()
            disco(fondo, 1f); disco(bordo, 1.01f)
            if (giro > .03f) {          // gira la testa: la spirale dei manga al posto della pupilla
                p.color = Color.argb((150 * giro).toInt(), 0, 0, 0); c.drawCircle(0f, 0f, .97f, p)
                c.save(); c.rotate(SystemClock.uptimeMillis() * .35f % 360 * lato); curva.rewind(); curva.moveTo(0f, 0f)
                for (i in 1..60) { val r = i / 60f * .88f; curva.lineTo(cos(i * .3f) * r, sin(i * .3f) * r) }
                p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = .1f; p.color = Color.argb((235 * giro).toInt(), 244, 240, 228); c.drawPath(curva, p); p.style = Paint.Style.FILL; c.restore()
            } else {
            c.save(); (e[6] * iridePupilla + voce * .05f).coerceIn(.17f, .8f).let { c.scale(it, it) }; disco(buco, 1f); c.restore() }
            c.restore()
            // ombra della palpebra: un bordo netto, come il retino
            p.color = Color.argb(118, 0, 0, 0); fascia(c, w, { q -> sopra(q) - .1f }) { q -> sopra(q) + (.2f + .05f * chiuso) * arco(q) + .03f }
            // riflesso: solo la stanza vera specchiata nella cornea, e niente se è buia; resta al loro posto mentre l'occhio si muove, come nell'acqua
            val t = secondi(); val umido = segni[LACRIMA]
            val trema = .004f + umido * .02f; val dx = sin(t * (1.3f + umido * 12)) * trema; val dy = cos(t * (1.7f + umido * 9)) * trema
            specchio?.let { b ->
                c.save(); tondo.rewind(); tondo.addOval(x * .3f - .585f, .02f + y * .2f - .725f, x * .3f + .585f, .02f + y * .2f + .725f, Path.Direction.CW); c.clipPath(tondo)     // mai sul bianco
                c.translate(x * .12f + dx, .02f + y * .08f + dy); c.scale(-.47f * versoSpecchio, .58f * versoSpecchio)
                p.color = Color.argb(if (dorme) 70 else 255, 255, 255, 255); p.isFilterBitmap = true; c.drawBitmapMesh(b, MAGLIE_X, MAGLIE_Y, cornea, 0, null, 0, p); c.restore()
            }
            // lacrime: prima riempiono l'occhio lungo la palpebra di sotto
            if (umido > .03f) {
                p.color = Color.argb((120 * umido).toInt(), 170, 214, 236); fascia(c, w, { q -> sotto(q) - .15f * umido * (1 - q.pow(4)) - .012f * sin(q * 6 + t * 3) }, ::sotto)
                pennello(Color.argb((210 * umido).toInt(), 236, 248, 252), w * .8f, { q -> .012f * (1 - q * q) }) { q -> sotto(q * .8f) - .15f * umido * (1 - (q * .8f).pow(4)) - .012f * sin(q * .8f * 6 + t * 3) }
            }
            c.restore()
        }

        // piega della palpebra: un filo staccato dal tratto, che si allontana quando la palpebra pesa
        if (serra < .5f) pennello(tratto(.42f * (1 - chiuso * min(1f, e[1]))), w * .74f, { q -> .013f * (1 - q * q) }) { q -> val z = q * .74f + .1f * lato; min(sopra(z) - .15f, .04f - arco(z) * (.99f - chiuso * .34f)) + e[3] * z * lato * .1f }
        // palpebra di sotto: solo verso l'esterno, il resto lo immagina chi guarda
        if (serra > 0f) pennello(tratto(.95f), w, { q -> (.022f + .03f * (q * lato + 1) / 2) * serra }, ::sotto)
        else if (a > .03f) {
            pennello(Color.BLACK, w * 1.01f, { .022f }) { q -> sotto(q) + .018f }          // rifila il bordo del ritaglio, che non è sfumato
            pennello(tratto(.6f), w, { q -> val d = q * lato; .006f + .012f * ((d + .35f) / .6f).coerceIn(0f, 1f) }) { q -> sotto(q) + .006f }
        }
        // guancia che sale
        if (e[1] > .2f && serra < .5f) pennello(tratto(.5f * min(1f, e[1])), w * .5f, { q -> .014f * (1 - q * q) }) { q -> sotto(q * .5f) + .17f + .05f * (1 - q * q) }

        // tratto della palpebra di sopra: sottile al naso, pieno verso l'esterno, con la coda
        val inchiostro = tratto(.95f)
        pennello(inchiostro, w, { q -> val d = (q * lato + 1) / 2; .02f + .05f * d.pow(1.3f) * (1 - .25f * chiuso) * (1 - .55f * d.pow(9)) }) { q -> sopra(q) - .012f }
        // ciglia a ciuffi, sempre meno verso il naso: in su da aperte e quando ride, in giù quando dorme
        val giu = chiuso * (1 - min(1f, e[1] * 1.3f))
        curva.rewind()
        for ((q0, l) in CIGLIA) {
            val q = q0 * lato
            ciglio(q * w, sopra(q) - .03f, lato * (.25f + .85f * q0.coerceAtLeast(0f)), -1f + .55f * max(0f, q0).pow(3) + giu * 1.6f, l * (1 - serra * .8f), .036f * (.5f + l))
        }
        if (a > .25f) for ((q0, l) in CIGLIA_SOTTO) ciglio(q0 * lato * w, sotto(q0 * lato) + .01f, lato * .75f, .8f, l * a1, .016f)
        p.color = inchiostro; c.drawPath(curva, p)

        val umido = segni[LACRIMA]
        if (umido > .03f) {
            val t = secondi(); val acqua = Color.argb((205 * umido).toInt(), 176, 218, 238)
            if (scena in 1..2) { p.color = acqua; c.drawOval(lato * .95f - .07f, sotto(lato * .9f) - .06f, lato * .95f + .07f, sotto(lato * .9f) + .12f, p) }     // sbadiglio: una perla all'angolo
            else {
                // una riga lucida che parte dalla palpebra e si allunga sulla guancia, con la testa più grossa
                val q0 = lato * .52f; val y0 = sotto(q0) - .02f; val f = ((t + if (lato == 1) 1.1f else 0f) % 3.4f) / 3.4f
                val y1 = y0 + .08f + .72f * dolce(f, .1f, .8f); val largo = .045f; val testa = .075f; val x0 = q0 * w
                curva.rewind(); curva.moveTo(x0 - largo, y0); curva.cubicTo(x0 - largo * .5f, (y0 + y1) / 2, x0 - testa, y1 - testa * 1.6f, x0 - testa, y1)
                curva.cubicTo(x0 - testa, y1 + testa * 1.3f, x0 + testa, y1 + testa * 1.3f, x0 + testa, y1); curva.cubicTo(x0 + testa, y1 - testa * 1.6f, x0 + largo * .5f, (y0 + y1) / 2, x0 + largo, y0); curva.close()
                val via = 1 - dolce(f, .86f, 1f)
                p.color = Color.argb((205 * umido * via).toInt(), 150, 202, 228); c.drawPath(curva, p)
                p.color = Color.argb((240 * umido * via).toInt(), 246, 252, 255); c.drawOval(x0 - testa * .55f, y1 - testa * .5f, x0 - testa * .05f, y1 + testa * .4f, p)
            }
        }

        // sopracciglio: una pennellata sola, ma con tre muscoli. La punta interna sale da sola quando è triste, scende verso il naso
        // quando si acciglia (e la linea si raddrizza); tutto l'arco si alza e si incurva quando è stupito, uno solo quando è curioso
        val triste = e[3].coerceIn(0f, 1.2f); val cruccio = (-e[3]).coerceIn(0f, 1.2f); val uno = -e[4] * lato
        val su = e[2] * .28f + uno * .22f + (if (stato == Stato.PARLO) voce * .14f else 0f)       // parlando accompagnano le sillabe
        val alto = (-1.09f - su).coerceIn(-1.35f - min(0f, capoY) * .15f, -.95f)
        val gobba = min(.21f, .13f + .07f * e[2].coerceIn(0f, 1.2f) + .08f * max(0f, uno)) - .09f * cruccio
        c.save(); c.translate(-lato * .1f * cruccio, 0f)
        pennello(tratto(.9f), .86f, { q -> val d = (q * lato + 1) / 2; (.015f + (.042f + .014f * cruccio) * (1 - d)) * (1 - abs(q).pow(8)) }) { q ->
            val d = q * lato; val naso = (1 - d) / 2
            alto - gobba * (1 - (q - .25f * lato).pow(2)) + (triste * .34f - cruccio * .5f) * d - triste * .2f * naso.pow(3) + cruccio * .1f * naso.pow(2)
        }
        c.restore()
    }

    // I segni dei manga: 0 = non c'è, 1 = tutto. Entrano ed escono piano, e rinforzano quello che gli occhi dicono già.
    private val segni = FloatArray(5)
    private var pensaDa = 0L
    private fun segna(ora: Long, u: Umore, k: Float) {
        if (stato != Stato.PENSO) pensaDa = ora
        val libero = scena == 0; val parla = stato == Stato.PARLO
        fun quando(si: Boolean, quanto: Float = 1f) = if (si) quanto else 0f
        for (i in segni.indices) {
            val m = when (i) {
                LACRIMA -> quando(sbadiglio > .35f || libero && parla && u == Umore.DISPIACIUTO)
                STELLE -> quando(libero && parla && u == Umore.CONTENTO)
                ROSSORE -> if (!libero) 0f else when (u) { Umore.RIDE -> 1f; Umore.CONTENTO -> .7f; Umore.FURBO -> .5f; else -> 0f }
                SORPRESA -> quando(libero && u == Umore.SORPRESO || (scena == 2 || scena == 3) && apre[0] > 1.06f)
                else -> quando(libero && stato == Stato.PENSO && ora - pensaDa > 600)
            }
            segni[i] += (m - segni[i]) * k * .7f
        }
    }

    /** Stella a quattro punte. */
    private fun stella(c: Canvas, cx: Float, cy: Float, r: Float) {
        curva.rewind()
        for (i in 0 until 4) {
            val a = i * PI.toFloat() / 2; val b = a + PI.toFloat() / 4
            if (i == 0) curva.moveTo(cx, cy - r)
            curva.quadTo(cx + sin(a + .12f) * r * .3f, cy - cos(a + .12f) * r * .3f, cx + sin(b) * r * .16f, cy - cos(b) * r * .16f)
            curva.quadTo(cx + sin(a + 1.45f) * r * .3f, cy - cos(a + 1.45f) * r * .3f, cx + sin(a + PI.toFloat() / 2) * r, cy - cos(a + PI.toFloat() / 2) * r)
        }
        curva.close(); c.drawPath(curva, p)
    }

    private fun effetti(c: Canvas, lato: Int) {
        val t = secondi()
        p.shader = null; p.style = Paint.Style.FILL
        fun bianco(f: Float) = Color.argb((235 * f.coerceIn(0f, 1f)).toInt(), 244, 240, 228)
        // stelline che si accendono una dopo l'altra
        if (segni[STELLE] > .03f) for ((i, s) in STELLINE.withIndex()) {
            val f = max(0f, sin(t * 2.6f + i * 2.1f + lato)) * segni[STELLE]
            p.color = bianco(f * 1.3f); stella(c, s[0] * lato, s[1], s[2] * (.45f + .55f * f))
        }
        // scintilla di chi la sa lunga, sull'occhiolino
        val furba = SystemClock.uptimeMillis() - occhiolino - 160
        if (lato == 1 && occhiolino > 0 && furba in 0..520) { val f = sin(furba / 520f * PI.toFloat()); p.color = bianco(f); stella(c, 1.32f, -.5f, .3f * f) }
        // rossore: tre trattini obliqui sulla guancia
        if (segni[ROSSORE] > .03f) for (i in 0..2) {
            p.style = Paint.Style.STROKE; p.strokeCap = Paint.Cap.ROUND; p.strokeWidth = .034f; p.color = Color.argb((190 * segni[ROSSORE]).toInt(), 226, 104, 104)
            val bx = lato * .62f + (i - 1) * .15f; c.drawLine(bx + .045f, .98f, bx - .045f, 1.13f, p); p.style = Paint.Style.FILL
        }
        // sorpresa: tre colpi di pennino in mezzo alla fronte
        if (lato == 1 && segni[SORPRESA] > .03f) {
            val f = segni[SORPRESA]; curva.rewind()
            for (i in -1..1) { val a = i * .55f; ciglio(-1.36f + sin(a) * .28f, -.62f - cos(a) * .28f, sin(a), -cos(a), (if (i == 0) .42f else .32f) * f, .035f) }
            p.color = bianco(f); c.drawPath(curva, p)
        }
        // puntini: sta pensando
        if (lato == 1 && segni[PUNTINI] > .03f) for (i in 0..2) {
            val f = dolce(t % 1.8f, i * .35f, i * .35f + .25f) * (1 - dolce(t % 1.8f, 1.5f, 1.8f)) * segni[PUNTINI]
            p.color = bianco(f); c.drawCircle(1.12f + i * .17f, -1.02f, .05f * f, p)
        }
    }

    /** Aggiunge a [curva] un pelo che si assottiglia, da (x0, y0) verso (dx, dy). */
    private fun ciglio(x0: Float, y0: Float, dx: Float, dy: Float, l: Float, spesso: Float) {
        val mx = x0 + dx * l * .3f; val my = y0 + dy * l * .68f; val fx = x0 + dx * l * 1.2f; val fy = y0 + dy * l
        // la base è di traverso rispetto alla direzione del pelo
        val n = max(.001f, kotlin.math.hypot(dx, dy)); val bx = -dy / n * spesso; val by = dx / n * spesso
        curva.moveTo(x0 - bx, y0 - by); curva.quadTo(mx - bx * .8f, my - by * .8f, fx, fy); curva.quadTo(mx + bx * .8f, my + by * .8f, x0 + bx, y0 + by); curva.close()
    }

    /** Riempie lo spazio fra due linee, da -[largo] a [largo]; q va da -1 a 1. */
    private fun fascia(c: Canvas, largo: Float, sopra: (Float) -> Float, sotto: (Float) -> Float) {
        curva.rewind()
        for (i in 0..PASSI) { val q = COS[i]; if (i == 0) curva.moveTo(q * largo, sopra(q)) else curva.lineTo(q * largo, sopra(q)) }
        for (i in PASSI downTo 0) { val q = COS[i]; curva.lineTo(q * largo, sotto(q)) }
        curva.close(); c.drawPath(curva, p)
    }

    // bocca: larghezza, apertura, quanto è tonda, tremolio, a gatto, storta. Una forma per emozione (BOCCHE) e una per suono (SUONI)
    private val b = BOCCHE.getValue(Umore.NORMALE).copyOf()
    private val suono = floatArrayOf(1f, 1f, 0f); private var suonoMeta = SUONI[0]; private var suonoDa = 0L
    private fun modella(um: Umore, l: Float, ora: Long, dt: Float) {
        val meta = BOCCHE.getValue(um); val kb = 1 - exp(-dt * 8)
        for (i in b.indices) b[i] += (meta[i] - b[i]) * kb
        // a ogni sillaba le labbra cambiano vocale
        if (l > .12f && ora - suonoDa > (if (l > voce + .12f) 90 else 190)) { suonoDa = ora; suonoMeta = SUONI.random() }
        val parla = stato == Stato.PARLO
        for (i in suono.indices) suono[i] += ((if (parla) suonoMeta[i] else SUONI[0][i]) - suono[i]) * (1 - exp(-dt * 20))
    }

    /** Bocca da manga: un segno sottile quando tace; aperta è una sagoma piena, piatta sopra se è allegra, tonda se è stupita. */
    private fun bocca(c: Canvas, ox: Float, oy: Float, scala: Float, u: Float) {
        c.save(); c.translate(ox, oy); c.scale(26 * u * scala, 26 * u * scala); c.translate(b[5] * .22f, 0f)
        val t = secondi(); val riso = e[5]
        val apre = min(.62f, b[1] + voce * .62f * suono[1] * (1 - b[1] * .6f) + sbadiglio * .8f)
        val aperta = (apre / .12f).coerceIn(0f, 1f)
        val tonda = (b[2] + (suono[2] - b[2]) * min(1f, voce * 1.6f) * (if (riso > .9f) .25f else 1f)).coerceIn(0f, 1f).let { max(it, min(1f, sbadiglio * 1.4f)) }
        val w = b[0] * (1 + (suono[0] - 1) * min(1f, voce * 1.6f)) + sbadiglio * .1f
        fun cerchio(q: Float) = kotlin.math.sqrt(max(0f, 1 - q * q))
        fun linea(q: Float) = riso * .3f * w * (.4f - q * q) * (1 - b[4]) * (1 - tonda * aperta * .8f) - b[5] * q * .1f + b[4] * .13f * (abs(sin(q * PI.toFloat())) - .5f) + b[3] * .032f * sin(q * 8.5f + t * 9)
        fun su(q: Float) = linea(q) - apre * .5f * tonda * cerchio(q)
        fun giu(q: Float) = linea(q) + apre * (1 - .5f * tonda) * cerchio(q) * (1 - .1f * (1 - tonda) * q * q)
        val buio = if (dorme) .4f else 1f
        p.shader = null; p.style = Paint.Style.FILL
        if (apre > .03f) {
            p.color = Color.rgb((96 * buio).toInt(), (24 * buio).toInt(), (36 * buio).toInt()); fascia(c, w, ::su, ::giu)
            // lingua: una gobba morbida che sale dal fondo
            val lingua = (apre - .2f).coerceIn(0f, .5f) * .85f
            if (lingua > 0f) { p.color = Color.rgb((210 * buio).toInt(), (104 * buio).toInt(), (108 * buio).toInt()); fascia(c, w * .7f, { q -> max(su(q * .7f), giu(q * .7f) - lingua * (1 - q * q) * (1 - .18f * exp(-q * q * 40))) }) { q -> giu(q * .7f) } }
            // denti di sopra, una striscia sola; quando ride spunta un canino
            val denti = (1 - tonda) * ((apre - .14f) / .2f).coerceIn(0f, 1f) * riso.coerceIn(0f, 1f) * ((w - .3f) / .15f).coerceIn(0f, 1f)
            if (denti > .05f) {
                p.color = avorio(1.2f); fascia(c, w * .93f, { q -> su(q * .93f) }) { q -> min(giu(q * .93f), su(q * .93f) + (.105f + .02f * (1 - q * q)) * denti * (1 - q.pow(8))) }
                val qd = .6f; val yd = su(qd) + .1f * denti; curva.rewind(); curva.moveTo(w * qd - .06f, yd); curva.quadTo(w * qd - .005f, yd + .05f, w * qd + .01f, yd + .12f * denti); curva.quadTo(w * qd + .035f, yd + .05f, w * qd + .06f, yd); curva.close(); c.drawPath(curva, p)
            }
        }
        // inchiostro: la riga di sopra prosegue oltre gli angoli e si assottiglia, quella di sotto è più leggera
        fun pennello(colore: Int, largo: Float, g: Float, y: (Float) -> Float) { p.color = colore; fascia(c, largo, { q -> y(q) - g * (1 - q.pow(4)) }) { q -> y(q) + g * (1 - q.pow(4)) } }
        val oltre = 1 + .14f * (1 - tonda * aperta)
        pennello(tratto(.95f), w * oltre, .03f + .008f * aperta) { q -> su(q * oltre) }
        if (apre > .03f) {
            curva.rewind()
            for (i in 0..PASSI) { val q = COS[i]; if (i == 0) curva.moveTo(q * w, su(q)) else curva.lineTo(q * w, su(q)) }
            for (i in PASSI downTo 0) { val q = COS[i]; curva.lineTo(q * w, giu(q)) }
            curva.close(); p.style = Paint.Style.STROKE; p.strokeJoin = Paint.Join.ROUND; p.strokeWidth = .038f; p.color = tratto(.95f); c.drawPath(curva, p); p.style = Paint.Style.FILL
        }
        // ombra del labbro di sotto: un trattino
        pennello(tratto(.36f), w * .22f, .014f) { q -> giu(q * .22f) + .15f }
        c.restore()
    }

    /** Tre colonne di lineette che si aprono con la voce; quando ascolta o pensa, la luce che va avanti e indietro. */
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
            p.color = tinta(if (muove) (255 * exp(-abs(i - pos) * .8f)).toInt().coerceAtLeast(28) else 28)
            val ox = (i - (n - 1) / 2f) * 5.2f * u
            c.drawRoundRect(ox - 2.1f * u, 38 * u, ox + 2.1f * u, 42 * u, u, u, p)
        }
    }

    companion object {
        private const val PASSI = 40
        private const val MAGLIE_X = 14; private const val MAGLIE_Y = 12
        // palpebra, guancia, sopracciglia su, inclinazione, un sopracciglio, bocca, pupilla
        private val MUSCOLI = floatArrayOf(1.1f, .9f, 1.4f, 1.4f, 1.3f, .8f, .4f)
        private val CHIAMATO = floatArrayOf(.08f, 0f, .9f, 0f, 0f, .15f, .05f)
        private val CAPITO = floatArrayOf(.1f, 0f, .7f, .1f, 0f, .1f, .06f)
        private val GUIZZO = floatArrayOf(.03f, 0f, .8f, 0f, 0f, 0f, 0f)
        private val SPIAZZATO = floatArrayOf(.25f, 0f, 1f, .3f, 0f, -.2f, -.1f)
        private const val LACRIMA = 0; private const val STELLE = 1; private const val ROSSORE = 2; private const val SORPRESA = 3; private const val PUNTINI = 4
        private val BOCCHE = mapOf(
            Umore.NORMALE to floatArrayOf(.4f, 0f, 0f, 0f, 0f, 0f), Umore.CONTENTO to floatArrayOf(.54f, 0f, 0f, 0f, 0f, 0f),
            Umore.RIDE to floatArrayOf(.72f, .52f, 0f, 0f, 0f, 0f), Umore.CURIOSO to floatArrayOf(.17f, .15f, 1f, 0f, 0f, .4f),
            Umore.SORPRESO to floatArrayOf(.32f, .56f, 1f, 0f, 0f, 0f), Umore.DISPIACIUTO to floatArrayOf(.4f, 0f, .3f, 1f, 0f, 0f),
            Umore.PENSOSO to floatArrayOf(.26f, 0f, 0f, 0f, 0f, 1f), Umore.ATTENTO to floatArrayOf(.38f, 0f, 0f, 0f, 0f, 0f),
            Umore.ARRABBIATO to floatArrayOf(.34f, 0f, 0f, .7f, 0f, -.6f), Umore.FURBO to floatArrayOf(.46f, 0f, 0f, 0f, 1f, .5f), Umore.ASSONNATO to floatArrayOf(.24f, .06f, .8f, 0f, 0f, 0f),
            Umore.DORME to floatArrayOf(.2f, .1f, 1f, 0f, 0f, 0f))
        // A, E, I, O, U: larghezza, apertura, quanto sono tonde
        private val SUONI = arrayOf(floatArrayOf(1f, 1f, .1f), floatArrayOf(1.12f, .62f, 0f), floatArrayOf(1.2f, .38f, 0f), floatArrayOf(.62f, .85f, 1f), floatArrayOf(.46f, .5f, 1f))
        /** Ciuffi di ciglia: posto sulla palpebra (-1 naso, 1 esterno) e lunghezza. */
        private val CIGLIA = arrayOf(1f to .3f, .93f to .36f, .82f to .32f, .66f to .22f, .46f to .15f, .2f to .1f, -.1f to .08f)
        private val CIGLIA_SOTTO = arrayOf(.86f to .13f, .7f to .1f, .5f to .07f)
        private val STELLINE = arrayOf(floatArrayOf(1.36f, -.62f, .2f), floatArrayOf(1.3f, .72f, .13f))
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
        /** Curva delle palpebre già calcolata: serve centinaia di volte a fotogramma. */
        private val ARCO = FloatArray(129) { max(0f, 1 - (it / 128f).pow(2.3f)).pow(.72f) }
        val COLORI = mapOf("Verde" to Color.rgb(124, 255, 107), "Azzurro" to Color.rgb(80, 200, 255), "Rosso" to Color.rgb(255, 45, 35),
            "Ambra" to Color.rgb(255, 176, 40), "Viola" to Color.rgb(180, 120, 255), "Bianco" to Color.rgb(235, 240, 245))
    }
}
