package org.prandoni.bot

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

enum class Stato { SONNO, RIPOSO, ASCOLTO, PENSO, PARLO, ERRORE, SCOLLEGATO }

/** Posto di ogni muscolo in [Umore.v]: i primi sette li muovono anche le scenette di Volto.kt. */
const val AP = 0; const val GIU = 1; const val SOP = 2; const val DEN = 3; const val ASI = 4; const val SOR = 5; const val PUP = 6
const val TILT = 7; const val BOC = 8; const val LAR = 9; const val SMO = 10; const val GUA = 11; const val ROS = 12; const val LUC = 13; const val TESTA = 14; const val TY = 15
const val GX = 16; const val GY = 17; const val LAC = 18; const val SUD = 19; const val CUO = 20; const val STE = 21; const val OND = 22; const val GRI = 23; const val ZOO = 24

/**
 * Espressioni del volto: [ap] apertura, [giu] palpebra di sotto su, [sop] sopracciglia su, [den] punta interna su (+) o aggrottata (-), [asi] un sopracciglio solo
 * (+ a sinistra), [sor] sorriso, [pup] pupilla, [tilt] taglio triste (+) o furbo (-), [boc] bocca aperta, [lar] larga, [smo] storta, [gua] guance su, [ros] rossore,
 * [luc] occhi lucidi, [testa] gradi, [ty] testa giù, [gx] e [gy] sguardo, [lac] lacrima, [sud] sudore, [cuo] cuori, [ste] stelle, [ond] bocca tremante, [gri] denti stretti, [zoo] si avvicina.
 */
enum class Umore(
    ap: Float = .9f, giu: Float = .12f, sop: Float = .1f, den: Float = .05f, asi: Float = 0f, sor: Float = .35f, pup: Float = .5f, tilt: Float = .05f, boc: Float = 0f, lar: Float = 0f,
    smo: Float = 0f, gua: Float = .1f, ros: Float = .1f, luc: Float = .25f, testa: Float = 0f, ty: Float = 0f, gx: Float = 0f, gy: Float = 0f, lac: Float = 0f, sud: Float = 0f,
    cuo: Float = 0f, ste: Float = 0f, ond: Float = 0f, gri: Float = 0f, zoo: Float = 0f
) {
    NORMALE,
    CONTENTO(ap = .98f, giu = .42f, sop = .9f, den = .1f, pup = .58f, sor = 1.35f, boc = .3f, lar = .2f, gua = .8f, ros = .6f, luc = .5f, testa = 3f),
    RIDE(ap = 0f, giu = 1f, sop = 1.1f, den = .1f, sor = 1.5f, boc = .85f, lar = .22f, gua = 1.1f, ros = .9f, luc = .5f, testa = -7f, ty = -.5f, zoo = -1.3f),
    CURIOSO(ap = 1.08f, giu = 0f, sop = .4f, den = .1f, asi = -1.2f, pup = .72f, sor = .45f, lar = -.3f, smo = .4f, testa = 13f, luc = .5f, gx = .35f, gy = -.15f, zoo = -.8f),
    SORPRESO(ap = 1.3f, giu = -.2f, sop = 1.45f, den = .1f, pup = .3f, sor = 0f, boc = .8f, lar = -.7f, luc = .4f, ty = .5f, ros = 0f, zoo = -1.3f),
    DISPIACIUTO(ap = .66f, giu = .12f, tilt = .95f, sop = -.1f, den = 1.5f, pup = .6f, sor = -1.35f, lar = -.1f, ros = .25f, luc = 1f, testa = -6f, ty = 3f, gy = .5f, lac = 1f),
    PENSOSO(ap = .84f, giu = .2f, sop = -.1f, asi = -1f, den = -.5f, pup = .4f, sor = -.15f, lar = -.55f, smo = 1.5f, testa = 6f, gx = .85f, gy = -.9f, ty = 1f, zoo = -.4f),
    ATTENTO(ap = 1.14f, giu = -.05f, sop = 1f, den = .35f, pup = .72f, sor = .5f, lar = -.05f, luc = .5f, gua = .2f, ty = 1.5f, zoo = .4f),
    FURBO(ap = .62f, giu = .5f, tilt = -.45f, sop = -.45f, den = -1.1f, asi = -.9f, sor = 1f, lar = .1f, smo = 2.6f, gua = .5f, ros = .3f, testa = -9f, gx = .4f, zoo = -.6f),
    ARRABBIATO(ap = .7f, giu = .4f, tilt = -.75f, sop = -.7f, den = -1.6f, pup = .34f, sor = -1f, lar = .05f, ond = .2f, ros = .3f, zoo = .5f),
    ASSONNATO(ap = .3f, giu = .05f, tilt = .45f, sop = -.5f, den = .35f, asi = .35f, pup = .46f, sor = -.1f, boc = .16f, lar = -.3f, ty = 4f, testa = 9f, gy = .35f),
    DORME(ap = 0f, giu = .02f, sop = -.4f, den = .3f, sor = .5f, gua = .2f, ros = .35f, ty = 3.5f, testa = 6f),
    TENEREZZA(ap = 1.04f, giu = .2f, tilt = .3f, sop = .5f, den = 1.25f, pup = .84f, sor = .75f, lar = -.3f, gua = .4f, ros = .9f, luc = 1f, testa = 12f, zoo = -.3f),
    PREOCCUPATO(ap = 1.16f, giu = -.05f, tilt = .35f, sop = .7f, den = 1.7f, pup = .32f, sor = -.55f, boc = .34f, lar = .12f, gri = 1f, ond = .35f, luc = .5f, ros = 0f, sud = 1f, zoo = -.9f),
    FIERO(ap = .84f, giu = .34f, tilt = -.15f, sop = .45f, den = -.75f, pup = .56f, sor = 1.7f, lar = .3f, gua = .9f, ros = .55f, luc = .5f, ty = -3f, ste = 1f),
    IMBARAZZATO(ap = .56f, giu = .3f, tilt = .4f, sop = .5f, den = 1.2f, pup = .6f, sor = .3f, lar = -.2f, ond = .55f, gua = .5f, ros = 1.6f, luc = .6f, testa = -11f, ty = 3f, gx = -.95f, gy = .75f),
    CONFUSO(ap = .9f, giu = .28f, sop = -.1f, den = -.7f, asi = 1.25f, pup = .38f, sor = -.6f, lar = -.1f, smo = -1.6f, ond = .6f, testa = -12f, zoo = -.6f),
    AFFETTO(ap = .92f, giu = .4f, tilt = .2f, sop = .7f, den = .6f, pup = .72f, sor = 1.15f, gua = .9f, ros = 1.25f, luc = .8f, testa = 7f, cuo = 1f);

    val v = floatArrayOf(ap, giu, sop, den, asi, sor, pup, tilt, boc, lar, smo, gua, ros, luc, testa, ty, gx, gy, lac, sud, cuo, ste, ond, gri, zoo)
}

/** Alza le voci lontane: porta il parlato verso un volume medio di 2500 (su 32767), al massimo 4 volte; scende subito, risale piano. */
class Guadagno(private val massimo: Double = 4.0) {
    private var forte = 200.0

    /** Cambia [b] (16 bit, i primi [n] byte) e restituisce il volume medio di partenza. */
    fun alza(b: ByteArray, n: Int): Double {
        fun leggi(i: Int) = (b[i + 1].toInt() shl 8) or (b[i].toInt() and 255)
        var s = 0.0
        for (i in 0 until n - 1 step 2) s += leggi(i).toDouble() * leggi(i)
        val medio = sqrt(s / (n / 2))
        forte = maxOf(medio, forte * .98, 200.0)
        val g = (2500 / forte).coerceIn(1.0, massimo)
        for (i in 0 until n - 1 step 2) {
            val v = (leggi(i) * g).toInt().coerceIn(-32768, 32767)
            b[i] = v.toByte(); b[i + 1] = (v shr 8).toByte()
        }
        return medio
    }
}

/**
 * Distingue chi parla vicino dal rumore della stanza, guardando solo il volume di ogni blocco da 100 ms.
 * Niente filtri antirumore: a Gemini fanno sbagliare molto di più (docs/ricerche/ascolto-nel-rumore.md).
 */
class Vicino {
    private val stanza = ArrayDeque<Double>()          // ultimi 20 secondi passati ad aspettare
    private val frase = ArrayList<Double>()
    private var picco = 0.0; private var voce = 0; private var zitto = 0
    /** Volume che di solito il rumore di fondo non supera (tre blocchi su quattro stanno sotto). */
    var fondo = 0.0; private set

    fun aspetta(volume: Double) {
        stanza.add(volume); if (stanza.size > 200) stanza.removeFirst()
        fondo = stanza.sorted()[stanza.size * 3 / 4]
    }
    /** Vale la pena ascoltare? [volumi] = l'ultimo mezzo secondo. In silenzio basta un picco sopra il minimo (metà delle domande vere sta sotto 340); con la TV accesa la voce deve uscire dal fondo; con un viso noto [davanti] basta meno. */
    fun parla(volumi: Collection<Double>, davanti: Boolean) = volumi.max() > MINIMO && volumi.average() > fondo * if (davanti) 1.2 else 1.4

    fun comincia() { frase.clear(); picco = 0.0; voce = 0; zitto = 0 }
    /** Durante la frase: vero quando chi parlava vicino ha smesso, anche se sotto la TV continua. */
    fun finita(volume: Double): Boolean {
        frase.add(volume); picco = maxOf(picco, volume)
        // chi riprende a parlare azzera l'attesa in tre blocchi; uno scatto della TV no
        if (volume > maxOf(picco * .3, minOf(fondo * 1.3, picco * .6))) { voce++; zitto = maxOf(0, zitto - RIPRESA) } else zitto++
        return voce >= 5 && picco > MINIMO && zitto >= if (voce < CORTA) PAUSA_CORTA else PAUSA
    }
    /** Qualcuno sta dicendo qualcosa: si può aspettare che finisca con calma. */
    val sentita get() = voce >= 5

    /** L'ultima frase era la TV: il suo volume è fondo, così la prossima volta non si riparte da capo. */
    fun eraRumore() { frase.forEach(::aspetta); frase.clear() }

    companion object {
        private const val MINIMO = 150.0          // sotto è un brusio lontano
        // blocchi da 100 ms: dopo poche parole («senti un po'…») si aspetta di più. Misure in docs/ricerche/ascolto-nel-rumore.md
        const val PAUSA = 14; const val PAUSA_CORTA = 18; const val CORTA = 15; const val RIPRESA = 5
    }
}

/**
 * Il bot si è appena fermato perché forse gli parlano sopra: era una persona? Conta solo quello che si sente dopo che la sua voce è finita,
 * se no scambia per una persona il residuo della propria (docs/ricerche/parlare-sopra.md).
 */
class Conferma {
    private var blocchi = 0; private var alti = 0
    /** Un blocco da 100 ms: vero = una persona, falso = nessuno, null = non lo sa ancora. [parole]: Vosk ne sente adesso. */
    fun sente(volume: Double, fondo: Double, parole: Boolean): Boolean? {
        if (++blocchi <= CODA) return null
        if (volume > maxOf(150.0, fondo * 1.4)) alti++
        return if (alti >= 3 && parole || alti >= 7) true else if (blocchi >= CODA + 18) false else null          // chi parla sopra dice due parole, si accorge che tace e riprende: gli si lascia il tempo
    }
    companion object { const val CODA = 3 }          // la coda della sua voce nella stanza e nell'altoparlante
}

/** Come sta il bot, dai sensori veri del telefono. I minuti sono null se non è successo. */
data class Corpo(val carica: Int, val inCarica: Boolean, val gradi: Float, val vede: Boolean, val lux: Float, val collegato: Int? = null, val mosso: Int? = null, val sveglio: Int = 0, val dove: String = "", val parla: String = "") {
    val scarico get() = carica <= 20 && !inCarica
    val caldo get() = gradi >= 45

    /** Una riga per Gemini: solo cose misurate, così quando gli chiedono come sta non inventa. */
    fun nota() = listOfNotNull(
        "batteria al $carica%, " + when { inCarica && carica >= 100 -> "carica completa"; inCarica -> "sei in carica"; carica <= 10 -> "quasi spento, vuoi essere messo in carica"; carica <= 20 -> "sei stanco, vuoi essere messo in carica"; else -> "non sei in carica" },
        if (caldo) "sei troppo caldo (${gradi.toInt()} gradi)" else "temperatura normale (${gradi.toInt()} gradi)",
        if (!vede) "la telecamera è spenta, non vedi" else if (lux < 3) "la telecamera funziona ma è buio, vedi male" else if (lux < 40) "ci vedi, c'è poca luce" else "ci vedi bene",
        dove.ifEmpty { null }, parla.ifEmpty { null },
        "ci senti bene", collegato?.let { "il collegamento con la casa è tornato ${fa(it)}" } ?: "collegamento buono",
        mosso?.let { "ti hanno mosso ${fa(it)}" }, "sei sveglio da ${if (sveglio < 1) "poco" else tempo(sveglio)}").joinToString("; ")

    private fun fa(m: Int) = if (m < 1) "adesso" else tempo(m) + " fa"
    private fun tempo(m: Int) = if (m == 1) "un minuto" else if (m < 60) "$m minuti" else if (m < 120) "un'ora" else "${m / 60} ore"
}

/** Conti senza Android dentro, così si provano sul PC. */
object Logica {
    /** A chi chiedere la trascrizione, vero = alla scorta. La prima volta al modello del momento, le riserve all'altro; mai a chi ha appena rifiutato questa frase. */
    fun altroModello(tentativi: Int, inScorta: Boolean, guasto: Boolean?) = if (tentativi > 0 && guasto != null) !guasto else (tentativi > 0) != inScorta

    /** Il silenzio va da un'ora all'altra, anche passando per mezzanotte. Due ore uguali = mai. */
    fun notte(ora: java.time.LocalTime, da: java.time.LocalTime, a: java.time.LocalTime) = if (da <= a) ora >= da && ora < a else ora >= da || ora < a

    /** "Green Apple, grin epol" → frasi alternative, come le vuole Vosk (minuscole, senza punteggiatura). */
    fun frasi(testo: String): List<String> = testo.lowercase().split(',')
        .map { f -> f.replace(Regex("[^\\p{L}' ]"), " ").trim().replace(Regex(" +"), " ") }
        .filter { it.isNotEmpty() }.distinct()

    fun parole(parziale: String): Boolean = JSONObject(parziale).optString("partial").isNotBlank()

    /** Un ordine alla casa non ha bisogno di ricordi, e senza note accanto Home Assistant lo capisce da solo, più in fretta. */
    fun comando(testo: String): Boolean = !Regex("\\btutte le luci\\b|\\bluci\\b.*\\btutte\\b", RegexOption.IGNORE_CASE).containsMatchIn(testo) &&          // Home Assistant chiama «luci» solo le lampadine, non gli interruttori: ci pensa Gemini
        Regex("(?:per favore |mi )?(?!aprile\\b|fermat|impostazion)(?:accend|spegn|apri|chiud|alza|abbass|imposta|metti (?:la|il|le|i) |ferma|avvia)\\p{L}*.*|.*\\b(?:timer|promemoria)\\b.*|(?:ricordami|svegliami|avvisami) (?:tra|fra|alle|all'|domani|stasera|di ).*", RegexOption.DOT_MATCHES_ALL).matches(testo.trim().lowercase())

    /** «Accendi la luce in cucina»: detto da chi è lì davanti vale anche senza chiamarlo. Solo le luci: frasi più generiche («chiudi la porta!») le dice anche la TV. */
    fun luce(testo: String): Boolean = Regex("(?:per favore )?(?:accendi|spegni) (?:la luce|le luci) (?:de[li]|dell[ae]|in) \\p{L}+( per favore)?[.!]?", RegexOption.IGNORE_CASE).matches(testo.trim())

    // ---- suoni detti a voce
    private const val ART = "(?:(?:il|lo|la|i|gli|le|un|uno|una) |l'|un')?"
    private fun suono(t: String): String? = t.trim(' ', '.', '!', ',', ':', '"', '«', '»').replace(Regex("^$ART", RegexOption.IGNORE_CASE), "").trim().take(40)
        .takeIf { it.length > 1 && it.split(' ').size <= 4 }?.replaceFirstChar(Char::uppercase)
    /** «Impara il suono del forno», «impara questo suono: è la lavatrice» → il nome; "" se non l'ha detto; null se non chiede questo. */
    fun insegna(testo: String): String? {
        val t = testo.trim().replace('’', '\'').trimEnd('.', '!', '?', ' ')
        Regex("(?:impara|memorizza|ti insegno|ti faccio sentire) (?:(?:il|un) )?suono (?:del |dello |della |dei |delle |degli |dell'|di )(.+)", RegexOption.IGNORE_CASE).matchEntire(t)?.let { return suono(it.groupValues[1]).orEmpty() }
        return Regex("(?:impara|memorizza|ti insegno|ti faccio sentire) (?:quest[oa]|un|un nuovo) (?:nuovo )?(?:suono|rumore)(?: nuovo)?(?:[,:. ]+(?:(?:è|si chiama|cioè) )?(.+))?", RegexOption.IGNORE_CASE).matchEntire(t)?.let { suono(it.groupValues[1]).orEmpty() }
    }
    /** La risposta a «che suono è?»: «è il forno», «la lavatrice» → il nome, null se non è una risposta. */
    fun nomeSuono(testo: String): String? {
        val t = testo.trim().replace('’', '\'').trimEnd('.', '!', ' ')
        if ('?' in t || comando(t) || Regex("(?:no|non|boh|niente|nulla|nessuno|lascia|aspetta|sì|si|ok|cosa|che|chi|come|forse|dopo|ciao|grazie)(?!\\p{L}).*", RegexOption.IGNORE_CASE).matches(t)) return null
        val detto = Regex("(?:(?:quello |questo |quel suono |questo suono )?(?:è|era|si chiama|sarà) (?:il suono (?:del |dello |della |dell'|di ))?)(.+)", RegexOption.IGNORE_CASE).matchEntire(t)?.groupValues?.get(1)
        return suono(detto ?: t.takeIf { Regex("$ART\\p{L}+(?: \\p{L}+){0,2}", RegexOption.IGNORE_CASE).matches(it) } ?: return null)
    }

    /** In fondo a quello che sente senza essere chiamato. */
    const val PER_ME = "\n[ascolto] Prima decidi se quella frase era detta a te. Se chi parla ti chiede qualcosa o racconta di sé, rispondi. " +
        "Se sembra televisione, una telefonata o un discorso con altri, rispondi solo con tre puntini."

    /** Come [PER_ME], ma con un viso noto davanti: la domanda non va persa, però la voce può essere lo stesso della TV. Provata su 68 frasi (docs/ricerche/ascolto-nel-rumore.md): se la cambi, rifalle. */
    const val DAVANTI = "\n[ascolto] Davanti a te c'è una persona che conosci, ma nella stanza può esserci anche la televisione. Rispondi normalmente se la frase è una domanda, una richiesta («mi racconti…»), un saluto, " +
        "o se chi parla dice qualcosa di sé, di come sta, della sua giornata, della sua casa o dei suoi parenti («io», «mio», «ho», «stasera viene…»); qualche parola può essere trascritta male: capisci il senso. " +
        "Rispondi solo con tre puntini, senza usare nessuno strumento, se è una notizia, una cronaca, una pubblicità, un annuncio, una frase da film o d'amore, una ricetta, se parla a un pubblico («voi», «lasciate», «vi aspettiamo»), " +
        "se parla di «lui», «lei», «loro» senza dire chi sono, o chiama per nome qualcun altro: quella è la televisione, e non si commenta."

    /** «Che canzone è?», «chi la canta?»: vuole sapere quella che suona adesso. Quelle di prima sono ricordi, e li racconta Gemini. */
    fun canzone(testo: String): Boolean {
        val t = testo.lowercase().trim().replace('’', '\'').trimEnd('?', '.', '!', ' ')
        val c = "(?:canzone|musica|brano|pezzo)"; val q = "(?:quest[oa]|quell[oa])"
        return Regex("(?:.*[,.!?] ?)?(?:(?:tu|e|ma|allora|invece|senti|scusa|adesso|ora) )*(?:(?:mi )?(?:sai|puoi|riesci a) (?:dirmi |dire )?|dimmi )?(?:" +
            "che $c (?:è|e'|sarebbe)(?: $q(?: qui| qua)?(?: $c)?| in riproduzione| che (?:sta suonando|suona|senti|si sente))?|(?:che|quale) $c (?:sta suonando|sta andando|c'è|stai (?:sentendo|ascoltando)|senti|stiamo (?:sentendo|ascoltando)|si sente|è in riproduzione)(?: adesso| ora)?|" +
            "(?:cosa|che cosa) (?:sta suonando|c'è in riproduzione|stai ascoltando)(?: adesso| ora)?|(?:come si (?:chiama|intitola)|di chi (?:è|e')|qual è il titolo di|il titolo di) (?:$q $c|la $c|il $c)(?: qui| qua| che (?:sta suonando|senti|si sente))?|" +
            "chi (?:è che )?(?:la )?canta(?: $q(?: $c)?)?|riconosc(?:i|ere) (?:$q|la|il) $c)(?: qui| qua)?(?: adesso| ora)?").matches(t)
    }

    private fun pulito(titolo: String) = titolo.replace(Regex(" *[(\\[](?:[^)\\]]*)(?:remaster|version|edit|mix|feat|ft\\.|live)[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE), "").ifBlank { titolo }.trim()
    /** Le canzoni nuove, dette di sua iniziativa: in breve, senza chiedere niente. */
    fun nuove(l: List<Pair<String, String>>, suona: Boolean): String {
        val d = l.map { (t, a) -> "«${pulito(t)}»" + if (a.isEmpty()) "" else ", di $a" }
        return if (l.size == 1 && suona) "Questa è ${d[0]}." else "Prima ho sentito ${d.joinToString(", e poi ")}."
    }
    /** Come la dice: l'album solo se aggiunge qualcosa. */
    fun dice(titolo: String, artista: String, album: String): String {
        val t = pulito(titolo); val a = album.substringBefore(" (").trim()
        return "È «$t»" + (if (artista.isEmpty()) "" else ", di $artista") + (if (a.isEmpty() || a.contains(t, true) || t.contains(a, true)) "." else ". L'album è «$a».")
    }

    /** Gli chiede di guardare qualcosa: vero = con la telecamera dietro (il telefono in mano davanti al frigo), falso = davanti, null = non è questo. */
    fun guarda(testo: String): Boolean? {
        val t = testo.lowercase().trim().replace('’', '\'')
        val si = Regex("(?:.*[,.!] ?)?(?:(?:mi )?(?:guarda|guardi) (?:un po' |bene )?(?:qui|qua|quest|questo|questa|cosa|che cosa|il piatto|nel|dentro|in|con|dietro|davanti|che c'è)(?!\\p{L}).*|(?:che |cosa |che cosa |che cos'|cos')(?:è|e'|sono) (?:quest[oaie]|quello che (?:ho|tengo))\\b.*|" +
            "(?:che |che cosa |cosa )(?:c'è|vedi|riconosci|ho|sto (?:mangiando|tenendo)|abbiamo)(?!\\p{L}).*\\b(?:piatto|frigo|frigorifero|dispensa|in mano|qui|qua|davanti|pentola|forno|tavolo|foto).*|(?:che )?(?:che cosa |cosa )?vedi\\??|riconosci quest.*|cosa (?:posso|possiamo) cucinare con (?:quello che|questo|questi|queste).*)").matches(t)
        return if (si) Regex("\\b(frigo|frigorifero|dispensa|dietro|credenza)\\b").containsMatchIn(t) else null
    }

    /** I colori del mantello in 28 numeri, da punti HSV (un byte l'uno): nero, tre grigi, dodici tinte scure e dodici chiare. Radice quadrata, così il confronto [simili] pesa anche le macchie piccole. */
    fun mantello(hsv: ByteArray): FloatArray {
        val v = FloatArray(28)
        for (i in hsv.indices step 3) {
            val h = hsv[i].toInt() and 255; val s = hsv[i + 1].toInt() and 255; val l = hsv[i + 2].toInt() and 255
            v[if (l < 45) 0 else if (s < 45) 1 + minOf(2, (l - 45) / 70) else 4 + h / 15 + if (l > 140) 12 else 0]++
        }
        return FloatArray(28) { sqrt(v[it] * 3 / hsv.size) }
    }

    /** Quale gatto è: il più simile, se lo è abbastanza e si stacca dall'altro; null se non è sicuro. */
    fun gatto(colori: FloatArray, noti: Map<String, List<FloatArray>>): String? {
        val l = noti.filterValues { it.isNotEmpty() }.map { (n, c) -> n to c.maxOf { simili(colori, it) } }.sortedByDescending { it.second }
        return l.firstOrNull()?.takeIf { it.second >= .65f && it.second - (l.getOrNull(1)?.second ?: 0f) >= .1f }?.first
    }
    /** Somiglia a uno sbaglio corretto in plancia, e nettamente più che a un gatto di casa: un maglione nero non deve far sparire il gatto nero. */
    fun falso(colori: FloatArray, noti: Map<String, List<FloatArray>>, falsi: List<FloatArray>): Boolean {
        val f = falsi.maxOfOrNull { simili(colori, it) } ?: return false
        return f >= .65f && f - (noti.values.flatten().maxOfOrNull { simili(colori, it) } ?: 0f) >= .1f
    }
    /** Quanto due riquadri (sinistra, sopra, destra, sotto) sono lo stesso: 0 lontani, 1 uguali. */
    fun sovrapposti(a: FloatArray, b: FloatArray): Float {
        val c = maxOf(0f, minOf(a[2], b[2]) - maxOf(a[0], b[0])) * maxOf(0f, minOf(a[3], b[3]) - maxOf(a[1], b[1]))
        return c / maxOf(1f, (a[2] - a[0]) * (a[3] - a[1]) + (b[2] - b[0]) * (b[3] - b[1]) - c)
    }

    /** «Questo è il gatto Romeo», «la gatta si chiama Luna» → il nome. Se nella frase non c'è «gatto», [visto] dice se ne ha uno davanti. */
    fun presentaGatto(testo: String, visto: Boolean): String? {
        val t = testo.trim().trimEnd('.', '!')
        val gatto = "(?:il |la )?(?:mio |mia |nostro |nostra )?(?:gatt[oa]|gattin[oa]|mici[oa])"
        val m = Regex("(?:(?:guarda|ecco|allora|senti|vedi),? )*(?:ti presento|(?:quest[oa](?: qui| qua)?(?: in braccio| davanti)?|lui|lei) (?:è|si chiama)) ($gatto )?(?:che si chiama |di nome )?((?-i:\\p{Lu})\\p{L}+)", RegexOption.IGNORE_CASE).matchEntire(t)
        val n = if (m != null) m.groupValues[2].takeIf { visto || m.groupValues[1].isNotEmpty() } else Regex("(?:$gatto|quest[oa] (?:gatt|mic)\\p{L}+) (?:si chiama|è) (\\p{L}+)", RegexOption.IGNORE_CASE).matchEntire(t)?.groupValues?.get(1)
        return n?.lowercase()?.takeIf { it !in NON_NOMI && it !in setOf("bello", "bella", "gatto", "gatta", "micio", "micia", "fuori", "nero", "nera", "bianco", "bianca", "grigio", "grigia", "rosso", "rossa", "malato", "malata") }?.replaceFirstChar(Char::uppercase)
    }

    /** Dice di aver fatto qualcosa in casa, o promette di avvisare: vero solo se ha usato uno strumento. */
    fun promette(risposta: String): Boolean = Regex("^(ecco,? )?fatto\\b|(?<!non )(?<!non ti )(?<!non l')\\bho (appena |già )?(acceso|spento|aperto|chiuso|alzato|abbassato|impostato|messo|avviato|fermato|annullato|cancellato|tolto|eliminato|attivato|disattivato|allungato|regolato|aggiunto)\\b|(?<!non )\\bti (avviso|avverto|sveglio|avviserò|avvertirò|sveglierò)\\b", RegexOption.IGNORE_CASE).containsMatchIn(risposta.trim())
    const val CONTROLLO = "[controllo] Non hai usato nessuno strumento: in casa non è successo niente e nessuna conferma è stata preparata. Se la frase chiede di fare qualcosa, usa adesso lo strumento giusto " +
        "(bot_delicato per le operazioni delicate, poi chiedi conferma). Se manca un'informazione chiedila. Se non era una richiesta, rispondi di nuovo senza dire di aver fatto qualcosa. Non nominare questo controllo. La frase era: "
    /** Chiede di far muovere qualcosa in casa. */
    fun ordine(testo: String): Boolean = Regex("\\b(accend|spegn|apr[ia]|chiud|avvi[ao]|riavvi|ferma|irrig|innaffi|annaffi|fai partire)", RegexOption.IGNORE_CASE).containsMatchIn(testo)

    /** Un sì a un'operazione delicata: solo parole che vogliono dire sì. «Sì ma aspetta» e «si è spento» non valgono. */
    fun si(testo: String): Boolean {
        val si = "sì|si|certo|certamente|ok|okay|va bene|confermo|procedi|esatto|fallo|falla|fai pure|vai"
        return Regex("($si)( ($si|pure|grazie|dai|subito|adesso|per favore|apri\\p{L}*|accendi\\p{L}*|spegni\\p{L}*|avvia\\p{L}*|riavvia\\p{L}*))*( (il|la|lo|i|le|l) \\p{L}+)?")
            .matches(testo.lowercase().replace(Regex("[^\\p{L}]+"), " ").trim())
    }
    fun no(testo: String): Boolean = testo.split(' ').size <= 5 && Regex("(no|lascia (stare|perdere)|annulla|niente|non farlo|aspetta)(?!\\p{L}).*", RegexOption.IGNORE_CASE).matches(testo.trim())

    /** Ferma l'allarme di un timer: poche parole, e una che vuol dire basta. */
    fun basta(testo: String): Boolean = testo.trim().split(Regex("\\s+")).size <= 6 &&
        Regex("(?<!\\p{L})(basta|stop|ferm\\p{L}*|zitto|silenzio|spegni\\p{L}*|annulla\\p{L}*|ok|okay|grazie|va bene|ho (capito|sentito)|arrivo)(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(testo) &&
        !Regex("(?<!\\p{L})(luc[ei]|tv|televisione|radio|musica|termosifon\\p{L}*|condizionatore)(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(testo)

    private fun soloParole(testo: String, quali: String) = Regex("(($quali)( |$))+").matches(testo.lowercase().replace(Regex("[^\\p{L}]+"), " ").trim())
    /** Mentre parla gli dicono di smettere, e nient'altro. */
    fun taci(testo: String): Boolean = soloParole(testo, "basta( così)?|stop|fermati|ferma|zitto|zitta|silenzio|taci|smettila|lascia (stare|perdere)|sta(i)? zitto|fai silenzio|ok|va bene|grazie|per favore|dai") &&
        Regex("(?<!\\p{L})(basta|stop|ferm\\p{L}*|zitt\\p{L}|silenzio|taci|smettila|lascia|grazie)(?!\\p{L})", RegexOption.IGNORE_CASE).containsMatchIn(testo)
    /** Quello che ha sentito sono le parole che stava dicendo lui: [testo] viene dal microfono, [detta] è la sua risposta. */
    fun suaVoce(testo: String, detta: String): Boolean {
        val a = lettere(testo)
        return a.size >= 3 && nonSue(testo, detta) <= a.size * .2
    }
    /** Quante parole di [testo] non sono fra quelle che stava dicendo lui. */
    fun nonSue(testo: String, detta: String): Int { val b = lettere(detta).toSet(); return lettere(testo).count { it !in b } }
    private fun lettere(s: String) = Regex("\\p{L}+").findAll(s.lowercase()).map { it.value }.toList()
    /** Mentre parla gli fanno capire che lo seguono: può andare avanti. */
    fun annuisce(testo: String): Boolean = soloParole(testo, "ah|oh|eh|ehm|mh+|mhm|ok|okay|sì|si|certo|capito|ho capito|bello|bella|davvero|wow|continua|vai avanti|vai|prosegui|dimmi|va bene|interessante|giusto|esatto|infatti|scusa|pure")

    /** Quello che è successo mentre non c'era nessuno, in una frase sola. */
    fun mentre(avvisi: List<String>): String = "Mentre non c'eri: " + avvisi.takeLast(3).joinToString(" ") { it.trim().trimEnd('.', '!') + "." } +
        (avvisi.size - 3).let { if (it > 0) " E ${if (it == 1) "un'altra cosa" else "altre $it cose"}: chiedimi le novità." else "" }

    /** Ogni tanto Gemini imita le note che riceve e ne scrive una sua: non va letta ad alta voce. */
    fun senzaNote(risposta: String): String = risposta.lines().filterNot { Regex("\\s*\\[(corpo|carattere|memoria|guardia|ascolto|iniziativa|controllo)].*", RegexOption.IGNORE_CASE).matches(it) }.joinToString("\n").trim()

    /** Facce tra cui passa a riposo, secondo l'[umore] di oggi (-1..1). Da triste non piange: starebbe chiedendo attenzione. */
    fun facce(umore: Float): List<Umore> = when {
        umore > .3f -> listOf(Umore.CONTENTO, Umore.CONTENTO, Umore.FURBO, Umore.CURIOSO, Umore.TENEREZZA)
        umore > .03f -> listOf(Umore.CONTENTO, Umore.CURIOSO, Umore.FURBO, Umore.PENSOSO, Umore.TENEREZZA)
        umore > -.2f -> listOf(Umore.PENSOSO, Umore.CURIOSO, Umore.TENEREZZA)
        else -> listOf(Umore.PENSOSO, Umore.ASSONNATO)
    }

    /** Gli chiedono di lui: come sta, la batteria, se vede o sente. */
    fun diLui(testo: String): Boolean = Regex("\\b(come (stai|ti senti|va)|batteria|scaric\\p{L}*|in carica|caricat\\p{L}*|(mi|ci|che|cosa|chi) (vedi|senti)|dove (sei|ti trovi|stai)|in che stanza|chi sono io|mi riconosci|con chi (stai parlando|parli)|coscien\\p{L}*|consapevol\\p{L}*|sei (stanc|svegli|cald|accalorat)\\p{L}*|hai (sonno|caldo|freddo|fame|dormito)|telecamera|microfono|temperatura hai)\\b", RegexOption.IGNORE_CASE).containsMatchIn(testo)

    /** Come sa chi ha davanti: [viso] e [voce] null = non lo sa, "" = visto ma sconosciuto. Il nome qui non c'è: lo mette la memoria. */
    fun riconosce(viso: String?, voce: String?, discordi: Boolean) = when {
        discordi || !viso.isNullOrEmpty() && voce != null && voce != viso -> "il viso e la voce non vanno d'accordo: non sei sicuro di chi ti parla"
        !viso.isNullOrEmpty() -> if (voce != null) "riconosci chi ti parla dal viso e dalla voce" else "riconosci dal viso chi hai davanti"
        voce != null -> "riconosci chi ti parla solo dalla voce, non lo vedi: potresti sbagliarti"
        viso != null -> "vedi qualcuno che non conosci ancora"
        else -> "non vedi chi ti parla e non sai chi sia"
    }

    /** Frasi da far dire alla voce naturale: la prima corta, così parte subito; le altre più lunghe, così l'intonazione resta. */
    fun pezzi(testo: String): List<String> {
        val r = ArrayList<String>()
        for (f in testo.trim().split(Regex("(?<=[.!?…])\\s+")).flatMap { it.chunked(900) }) {
            val u = r.lastOrNull()
            if (u != null && u.length < (if (r.size == 1) 25 else 120) && u.length + f.length < 900) r[r.size - 1] = "$u $f" else r.add(f)
        }
        // Google ci mette circa un secondo ogni cento lettere: se la prima frase è lunga si comincia dalla virgola
        r.firstOrNull()?.takeIf { it.length > 50 }?.let { f -> Regex("[,;:] ").find(f, 15)?.let { r[0] = f.substring(0, it.range.first + 1); r.add(1, f.substring(it.range.last + 1)) } }
        return r
    }

    /** I campioni di un WAV, senza l'intestazione. Null se non è un WAV. */
    fun pcm(wav: ByteArray): ByteArray? {
        var i = 12
        fun n(da: Int) = (0..3).fold(0) { s, k -> s or ((wav[da + k].toInt() and 255) shl 8 * k) }
        if (wav.size < 44 || String(wav, 0, 4, Charsets.US_ASCII) != "RIFF") return null
        while (i + 8 <= wav.size) {
            val lungo = n(i + 4)
            if (String(wav, i, 4, Charsets.US_ASCII) == "data") return wav.copyOfRange(i + 8, if (lungo in 1..wav.size - i - 8) i + 8 + lungo else wav.size)
            if (lungo < 0) return null
            i += 8 + lungo + (lungo and 1)
        }
        return null
    }

    /** Gemini risponde solo con dei puntini quando la frase sentita non era per il bot. */
    fun zitto(risposta: String): Boolean = risposta.none { it.isLetterOrDigit() }

    /** Quanto è sicuro Vosk (0..1) di aver sentito una delle frasi nel risultato finale; 0 se non c'è. */
    fun sicurezza(json: String, frasi: List<String>): Double {
        val parole = JSONObject(json).optJSONArray("result") ?: return 0.0
        val dette = List(parole.length()) { parole.getJSONObject(it) }
        return frasi.maxOfOrNull { f ->
            val cerca = f.split(' ')
            dette.windowed(cerca.size).filter { w -> w.map { it.getString("word") } == cerca }
                .maxOfOrNull { w -> w.sumOf { it.getDouble("conf") } / w.size } ?: 0.0
        } ?: 0.0
    }

    /** Che faccia fare mentre dice [testo]: bastano pochi indizi, nel dubbio sorride. */
    fun umore(testo: String): Umore {
        val t = testo.lowercase()
        fun c(vararg p: String) = p.any { it in t }
        return when {
            c("non ho capito", "ho sbagliato", "mi sono sbagliato", "mi confondo", "mi sono confuso", "che figura") -> Umore.IMBARAZZATO
            c("non preoccuparti", "stai tranquill", "riposati", "coraggio", "andrà bene", "giornata pesante", "giornata difficile", "ti capisco", "sei stanc") -> Umore.TENEREZZA
            c("ti voglio bene", "buonanotte", "buona notte", "un abbraccio", "mi sei mancat", "grazie a te", "sei gentile") -> Umore.AFFETTO
            c("attenzione", "allarme", "pericolo", "mi preoccup", "è rimasta aperta", "è rimasto aperto", "perdita d'acqua") -> Umore.PREOCCUPATO
            c("mi metti in carica", "quasi scarico", "sto scaldando") -> Umore.PREOCCUPATO
            c("mi dispiace", "purtroppo", "non posso", "non riesco", "non ho trovato", "non trovo", "scusa") -> Umore.DISPIACIUTO
            c("ah ah", "ahah", "barzelletta", "eheh", "😂", "😄") -> Umore.RIDE
            c("accidenti", "caspita", "wow") -> Umore.SORPRESO
            c("non sono sicuro", "in che senso", "cosa intendi", "non mi è chiaro", "quale dei", "quale delle") -> Umore.CONFUSO
            t.trimEnd().endsWith("?") -> Umore.CURIOSO
            Regex("^(ecco )?fatto\\b|(?<!non )\\b(ti )?ho (acceso|spento|aperto|chiuso|alzato|abbassato|impostato|messo|avviato|fermato)\\b").containsMatchIn(t) -> Umore.FIERO
            else -> Umore.CONTENTO
        }
    }

    /** Che cosa dire della batteria, e a che soglia: una volta al 20% e una al 10%, senza insistere. [detta] = ultima soglia di cui ha parlato (100 = nessuna). */
    fun batteria(c: Corpo, detta: Int): Pair<Int, String>? = when {
        c.carica <= 10 && detta > 10 -> 10 to if (c.inCarica) "Sono attaccato alla corrente, ma la batteria è scesa al ${c.carica} per cento. Mi controlli il caricatore?"
            else "Sono quasi scarico, mi resta il ${c.carica} per cento. Se non mi metti in carica, tra poco mi spengo."
        c.scarico && detta > 20 -> 20 to "Comincio a essere stanco, ho la batteria al ${c.carica} per cento. Mi metti in carica, per favore?"
        else -> null
    }

    /** Che cosa dire quando qualcosa va storto: la faccia triste da sola non fa capire se riprovare. */
    fun scusa(errore: String): String = when {
        errore == "scollegato" -> "Non riesco a collegarmi alla casa. Ci riprovo da solo, intanto non posso rispondere."
        errore == "sovraccarico" -> "Scusa, Google adesso è sovraccarico. Riprova tra un minuto."
        errore == "senza conferma" -> "Ho mandato il comando, ma non ho avuto conferma. Controlla se è andato."
        errore == "lento" -> "Scusa, Google ci sta mettendo troppo. Riprova tra poco."
        errore.startsWith("intent") -> "Scusa, a questa non riesco a rispondere. Prova a chiedermelo in un altro modo."
        else -> "Scusa, non ho capito. Chiamami e ripeti."
    }

    /** Evento di subscribe_entities: "a" = stati iniziali, "c" = cambi. */
    fun stati(evento: JSONObject): Map<String, String> {
        val r = HashMap<String, String>()
        evento.optJSONObject("a")?.let { a -> a.keys().forEach { id -> r[id] = a.getJSONObject(id).getString("s") } }
        evento.optJSONObject("c")?.let { c ->
            c.keys().forEach { id -> c.getJSONObject(id).optJSONObject("+")?.takeIf { it.has("s") }?.let { r[id] = it.getString("s") } }
        }
        return r
    }

    /** Quanto si allarga la pupilla (1 = luce di casa la sera) con [log] = logaritmo dei lux: 0 è quasi buio, 2 una stanza, 4 pieno giorno. */
    fun pupilla(log: Float): Float {
        val punti = floatArrayOf(1.55f, 1.32f, 1f, .62f, .42f)
        val l = log.coerceIn(0f, 4f); val i = minOf(3, l.toInt())
        return punti[i] + (punti[i + 1] - punti[i]) * (l - i)
    }

    /** Colore della luce della stanza da [kelvin]: 1 calda come una lampada la sera, -1 fredda come il cielo, 0 se non si sa. */
    fun calore(kelvin: Float): Float = if (kelvin < 1000) 0f else ((4300 - kelvin) / 1700).coerceIn(-1f, 1f)

    /** Dito nell'occhio: protesta, senza farla lunga. */
    val PROTESTE = listOf("Ahi! L'occhio no.", "Ehi, piano! Quello è il mio occhio.", "Ahia. Così fa male.", "No, dai, il dito nell'occhio no.")

    /** Quanto strizza gli occhi, 0..1: per la troppa luce, o perché è arrivata di colpo rispetto a quella a cui era abituato. */
    fun abbaglio(log: Float, abituato: Float): Float = maxOf((log - 2.8f) / .9f, (log - abituato - .5f) / .8f).coerceIn(0f, 1f)

    /**
     * Forza giusta del riflesso (0..255 per un punto bianco): più luce c'è davvero nella stanza, più è vivo, e al buio sparisce; una parete chiara che
     * riempie tutto lo abbassa. Chi la usa ci arriva piano: se cambiasse a ogni fotogramma il riflesso pulserebbe.
     */
    fun esposizione(g: IntArray, log: Float): Float =
        minOf((30 + 58 * log).coerceIn(30f, 185f), 12f / maxOf(.001f, (g.sumOf { LINEARE[it.coerceIn(0, 255)].toDouble() } / g.size).toFloat()))

    /**
     * Trasparenza (0..255) del riflesso, punto per punto. La cornea riflette sempre la stessa parte della luce: nessuna soglia, solo luce
     * vera sommata a quella dell'iride. Si spegne sul bordo, per lasciare pulita la forma dell'iride.
     */
    fun riflesso(g: IntArray, colonne: Int, forza: Float): IntArray {
        val righe = g.size / colonne
        fun bordo(n: Int) = FloatArray(n) { val x = it * 2f / (n - 1) - 1; 1 - x * x * x * x * x * x }
        val bx = bordo(colonne); val by = bordo(righe)
        return IntArray(g.size) { (LINEARE[g[it].coerceIn(0, 255)] * forza * bx[it % colonne] * by[it / colonne]).toInt().coerceAtMost(200) }
    }
    /** Dal valore della telecamera alla luce vera: il doppio del numero è quasi cinque volte la luce. */
    private val LINEARE = FloatArray(256) { (it / 255f).pow(2.2f) }

    /** Quanto si somigliano due impronte: 1 identiche, 0 niente in comune. Stessa persona sopra 0,36 secondo chi ha fatto il modello. */
    fun simili(a: FloatArray, b: FloatArray): Float {
        var s = 0f; var x = 0f; var y = 0f
        for (i in a.indices) { s += a[i] * b[i]; x += a[i] * a[i]; y += b[i] * b[i] }
        return if (x == 0f || y == 0f) 0f else s / sqrt(x * y)
    }

    /**
     * Chi è, dopo aver visto [viste] impronte di fila: un nome, "" se è di sicuro uno sconosciuto, null se bisogna guardare ancora.
     * Un nome sbagliato è peggio di un attimo in più: servono due conferme, o cinque smentite sulla stessa faccia.
     */
    fun chi(viste: List<FloatArray>, noti: Map<String, List<FloatArray>>): String? {
        val migliori = viste.map { v -> noti.mapValues { (_, l) -> l.maxOfOrNull { simili(v, it) } ?: 0f }.maxByOrNull { it.value } }
        migliori.filter { it != null && it.value >= .42f }.groupingBy { it!!.key }.eachCount().maxByOrNull { it.value }?.let { if (it.value >= 2) return it.key }
        val ultime = viste.takeLast(5)
        return if (ultime.size == 5 && migliori.takeLast(5).all { it == null || it.value < .33f } && ultime.all { simili(it, ultime[0]) > .42f }) "" else null
    }

    private fun unita(v: FloatArray): FloatArray { val q = sqrt(v.sumOf { (it * it).toDouble() }).toFloat(); return if (q == 0f) v else FloatArray(v.size) { v[it] / q } }
    private fun media(l: List<FloatArray>) = unita(FloatArray(l[0].size) { k -> l.sumOf { it[k].toDouble() }.toFloat() })

    /** L'impronta di una frase dai suoi [pezzi] (numeri, quanta voce c'era), tolto quello che hanno in comune tutte le voci. */
    fun timbro(pezzi: List<Pair<FloatArray, Int>>, comune: FloatArray): FloatArray {
        val t = pezzi.sumOf { it.second }.toFloat()
        val v = unita(FloatArray(comune.size) { k -> pezzi.sumOf { (p, n) -> (p[k] * n / t).toDouble() }.toFloat() })
        return unita(FloatArray(v.size) { v[it] - comune[it] })
    }

    /** Le ultime tre frasi della stessa persona: se la nuova è di un'altra voce si ricomincia da lei. */
    fun stessa(prima: List<FloatArray>, nuova: FloatArray) = if (prima.isNotEmpty() && simili(media(prima), nuova) < .25f) listOf(nuova) else (prima + nuova).takeLast(3)

    /**
     * Di chi è la voce delle [frasi], null se non è sicuro. Una frase sola inganna troppo spesso (misure nel README): ne servono due,
     * una voce imparata da almeno quattro, e un distacco netto dalla seconda persona più simile. Chi parlava [prima] resta lui finché gli somiglia.
     * Sotto la [soglia] di 0,6 cominciano a passare gli estranei (misure nel README).
     */
    fun voce(frasi: List<FloatArray>, note: Map<String, List<FloatArray>>, prima: String? = null, soglia: Float = .6f): String? {
        if (note[prima]?.let { simili(media(it), frasi.last()) >= .5f } == true) return prima
        if (frasi.size < 2) return null
        val l = classifica(frasi, note)
        val (nome, quanto) = l.firstOrNull() ?: return null
        return nome.takeIf { quanto >= soglia && quanto - (l.getOrNull(1)?.second ?: 0f) >= .15f }
    }

    /** Le voci di casa dalla più simile. */
    fun classifica(frasi: List<FloatArray>, note: Map<String, List<FloatArray>>): List<Pair<String, Float>> {
        val f = media(frasi)
        return note.filter { it.value.size >= 4 }.map { it.key to simili(f, media(it.value)) }.sortedByDescending { it.second }
    }

    /** Le frasi note di una persona con la [nuova]. Poteva parlare qualcun altro mentre c'era il suo viso: se non somiglia non entra, e all'inizio si ricomincia. */
    fun impara(prima: List<FloatArray>, nuova: FloatArray): List<FloatArray> = when {
        prima.isEmpty() || simili(media(prima), nuova) >= .25f -> (prima + nuova).takeLast(20)
        prima.size < 4 -> listOf(nuova)
        else -> prima
    }

    /** Per il banco di prova: impara dalle prime frasi di ognuno e prova con le ultime due, sia con chi conosce sia con gli estranei. */
    fun pagella(voci: Map<String, List<FloatArray>>): String {
        var si = 0; var no = 0; var scambi = 0; var estranei = 0; var ingannato = 0
        val buone = voci.filter { it.value.size >= 6 }
        for ((a, fa) in buone) for (b in buone.keys) if (a < b) {
            val fb = buone.getValue(b); val note = mapOf(a to fa.dropLast(2), b to fb.dropLast(2))
            for ((n, f) in buone) when (voce(f.takeLast(2), note)) {
                null -> if (n == a || n == b) no++ else estranei++
                n -> si++
                else -> if (n == a || n == b) scambi++ else { estranei++; ingannato++ }
            }
        }
        return "${buone.size} voci; di casa: giuste $si, incerte $no, scambiate $scambi; estranei: $ingannato presi per uno di casa su $estranei"
    }

    /** Il nome dentro la risposta a «come ti chiami?», null se non l'ha detto. */
    fun nome(testo: String): String? {
        val t = testo.trim().trim('.', '!', '?', ',', ' ')
        val dopo = Regex("(?:mi chiamo|mio nome è|chiamami|^(?:ciao,? |piacere,? |io )*sono)\\s+(?:il |la |lo |l'|di nome )?(\\p{L}+)", RegexOption.IGNORE_CASE).find(t)?.groupValues?.get(1)
        val n = dopo ?: Regex("[\\s,]+").split(t).let { p -> if (p.size == 1 || p.size == 2 && p.all { it.lowercase() !in NON_NOMI && it.first().isUpperCase() }) p.joinToString(" ") else return null }
        if (n.length < 2 || n.lowercase() in NON_NOMI || !n.all { it.isLetter() || it == ' ' }) return null
        return n.split(' ').joinToString(" ") { it.lowercase().replaceFirstChar(Char::uppercase) }
    }
    /** «Io sono Anna, mi riconosci?» detto di sua iniziativa. La maiuscola la mette chi trascrive, e solo ai nomi: «sono arrivato» non è un nome. */
    fun presenta(testo: String): String? = Regex("(?:ciao,? )?(?:io )?(?:mi chiamo|sono|il mio nome è) (\\p{Lu}\\p{Ll}+)(?:[.,!?].*)?", RegexOption.DOT_MATCHES_ALL)
        .matchEntire(testo.trim().replaceFirstChar(Char::lowercase))?.groupValues?.get(1)?.takeIf { it.lowercase() !in NON_NOMI }

    private val NON_NOMI = setOf("buongiorno", "buonasera", "buonanotte", "salve", "ehi", "adesso", "ancora", "tutto", "tutti", "spegni", "accendi", "apri", "chiudi", "alza", "abbassa", "metti",
        "dimmi", "aspetta", "fermo", "sono", "arrivato", "arrivata", "tornato", "tornata", "le", "gli", "due", "tre", "forse", "dopo", "ora", "certo", "va", "piacere",
        "no", "non", "sì", "si", "niente", "nessuno", "boh", "ciao", "scusa", "ok", "eh", "cosa", "chi", "come", "che", "perché", "grazie", "basta", "io",
        "qui", "solo", "stanco", "stanca", "in", "un", "una", "a", "già", "sempre", "lascia", "stare", "zitto", "ho", "tu", "bene", "tranquillo", "tranquilla", "segreto",
        "guarda", "senti", "ascolta", "vieni", "dai", "ecco", "allora", "pronto", "vabbè", "magari", "domani", "oggi", "davvero", "esatto", "indovina")

    /** Di cosa parlare quando comincia lui. */
    val SPUNTI = listOf("com'è andata la giornata", "cosa c'è di buono da mangiare", "la musica", "i manga e gli anime", "un film o una serie da vedere", "una curiosità sugli animali",
        "una curiosità sullo spazio", "un progetto a cui sta lavorando", "i viaggi", "un ricordo di quando era piccolo", "un indovinello facile",
        "le invenzioni strane", "i programmi per i prossimi giorni", "cosa lo ha fatto ridere oggi")

    /** Un sì chiaro: serve per le cose che non si possono annullare. */
    fun conferma(testo: String) = Regex("(sì|si|certo|esatto|ok|va bene|cancella|procedi)(?!\\p{L}).*", RegexOption.IGNORE_CASE).matches(testo.trim()) && !Regex("\\bnon?\\b", RegexOption.IGNORE_CASE).containsMatchIn(testo)

    /**
     * Un nome trascritto male: «Rodolfa» per «Rodolfo». Una lettera di differenza, o due se le prime quattro sono uguali, da cinque lettere in su.
     * La stessa regola è in `simile()` di memoria/animali.py. Su 1.653 parole dette davvero ha preso solo nomi storpiati.
     */
    fun simile(parola: String, nome: String): Boolean {
        val a = parola.lowercase(); val b = nome.lowercase()
        if (a == b) return true
        if (b.length < 5 || a.length < 4 || abs(a.length - b.length) > 2) return false
        var riga = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val nuova = IntArray(b.length + 1); nuova[0] = i + 1
            for (j in b.indices) nuova[j + 1] = minOf(riga[j + 1] + 1, nuova[j] + 1, riga[j] + if (a[i] == b[j]) 0 else 1)
            riga = nuova
        }
        return riga.last() <= if (a.take(4) == b.take(4)) 2 else 1
    }

    /** Nella frase c'è il suo nome, anche scritto male. */
    fun nominato(testo: String, nomi: List<String>) = nomi.any { testo.contains(it, true) } || testo.split(Regex("\\P{L}+")).any { p -> nomi.any { simile(p, it) } }

    /** La frase senza la parola di attivazione all'inizio: Vosk se ne accorge dopo, e resta attaccata a quello che segue. */
    fun senzaNome(testo: String, nomi: List<String>): String {
        val t = testo.trimStart(); val prima = t.takeWhile { it.isLetter() }
        val n = nomi.firstOrNull { t.startsWith(it, true) } ?: prima.takeIf { nomi.any { n -> simile(it, n) } } ?: return testo.trim()
        return t.drop(n.length).trimStart(' ', ',', '.', '!', '?', ':', ';').replaceFirstChar(Char::uppercase)
    }

    /** «Dimenticami» → "", «dimentica Marco» → "Marco", altrimenti null: la frase va a Gemini come sempre. */
    fun dimentica(testo: String): String? {
        val t = testo.trim().trim('.', '!', ' ').lowercase()
        if (Regex("(dimenticami|scordami|dimentica(ti)? (il mio (viso|volto|nome)|la mia faccia|di me|chi sono))").matches(t)) return ""
        return Regex("dimentica(?:ti)? (?:il (?:viso|volto) di |la faccia di |di )?(\\p{L}+(?: \\p{L}+)?)").matchEntire(t)?.groupValues?.get(1)
    }

    /**
     * Movimento tra due griglie di luminosità: centro (-1..1) o null se la scena è ferma.
     * Toglie la variazione media, così una luce che si accende non passa per una persona.
     */
    fun movimento(prima: IntArray, dopo: IntArray, colonne: Int): Pair<Float, Float>? {
        val media = dopo.indices.sumOf { dopo[it] - prima[it] } / dopo.size
        val mosse = dopo.indices.filter { abs(dopo[it] - prima[it] - media) > 18 }
        if (mosse.size < dopo.size * 0.03) return null
        val righe = dopo.size / colonne
        return (mosse.map { it % colonne }.average() / (colonne - 1) * 2 - 1).toFloat() to
            (mosse.map { it / colonne }.average() / (righe - 1) * 2 - 1).toFloat()
    }

    // ---- rumori

    /** Il rumore più probabile fra quelli che contano, con quanto è sicuro. */
    fun rumore(voti: FloatArray): Pair<Rumore, Float>? = Rumore.entries.filter { it.classi.isNotEmpty() }.map { r -> r to r.classi.maxOf { voti[it] } }.filter { it.second >= it.first.soglia }.maxByOrNull { it.second / it.first.soglia }
        ?: maxOf(voti[437], voti[464]).takeIf { it >= .2f && voti[435] >= .3f }?.let { Rumore.FORSE_VETRO to it }

    /** Riascoltando tutto il pezzo, è davvero [r]? Un allarme si ripete e non è musica: se no è una sveglia, un cicalino, o niente. */
    fun davvero(r: Rumore, voti: List<FloatArray>): Rumore? {
        if (r != Rumore.ALLARME && r != Rumore.SEGNALE) return r
        fun volte(x: Rumore) = voti.count { v -> x.classi.any { v[it] >= x.soglia } }
        val musica = voti.count { it[132] >= .3f } * 2 > voti.size
        return if (musica) null else if (volte(Rumore.ALLARME) >= 2) Rumore.ALLARME else if (volte(Rumore.SEGNALE) >= 2) Rumore.SEGNALE else null
    }

    /** Parole, urla, risate, canto, brusio. Soglia bassa apposta: nel dubbio è una voce. */
    fun voce(voti: FloatArray): Boolean {
        val gatto = voti[76] >= .5f          // un miagolio «somiglia» a un pianto o a un lamento, mai a delle parole
        return (0..34).any { voti[it] >= .1f && !(gatto && it in 19..23) } || (63..66).any { voti[it] >= .1f }
    }

    fun volume(s: ShortArray): Double { var t = 0.0; for (x in s) t += x.toDouble() * x; return kotlin.math.sqrt(t / maxOf(1, s.size)) }

    fun wav(s: ShortArray, hz: Int): ByteArray = java.nio.ByteBuffer.allocate(44 + s.size * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray()); putInt(36 + s.size * 2); put("WAVEfmt ".toByteArray()); putInt(16); putShort(1); putShort(1); putInt(hz); putInt(hz * 2); putShort(2); putShort(16)
        put("data".toByteArray()); putInt(s.size * 2); s.forEach { putShort(it) }
    }.array()
}
