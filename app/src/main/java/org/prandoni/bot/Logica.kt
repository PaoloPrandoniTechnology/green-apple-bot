package org.prandoni.bot

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

enum class Stato { SONNO, RIPOSO, ASCOLTO, PENSO, PARLO, ERRORE, SCOLLEGATO }

/** Espressioni del volto. [v]: apertura, guance su, sopracciglia su, tristezza (+) o grinta (-), un sopracciglio solo, sorriso, pupilla. */
enum class Umore(vararg val v: Float) {
    NORMALE(.92f, .03f, 0f, 0f, 0f, .4f, .46f), CONTENTO(.88f, .3f, .5f, .1f, 0f, 1f, .5f), RIDE(0f, 1f, .8f, .1f, 0f, 1.2f, .48f),
    CURIOSO(1f, 0f, .4f, .1f, .8f, .35f, .54f), SORPRESO(1.14f, 0f, 1.2f, .1f, 0f, -.1f, .38f), DISPIACIUTO(.76f, 0f, .1f, .9f, 0f, -.8f, .52f),
    PENSOSO(.82f, 0f, .2f, -.3f, .9f, -.15f, .38f), ATTENTO(1.02f, .12f, .7f, .12f, .35f, .55f, .56f), FURBO(.7f, .1f, -.2f, -.4f, .8f, .8f, .44f),
    ARRABBIATO(.7f, .2f, -.7f, -1f, 0f, -.6f, .34f), ASSONNATO(.48f, 0f, -.3f, .4f, 0f, 0f, .48f), DORME(0f, 0f, -.4f, .2f, 0f, .4f, .46f)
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

/** Conti senza Android dentro, così si provano sul PC. */
object Logica {
    /** "Green Apple, grin epol" → frasi alternative, come le vuole Vosk (minuscole, senza punteggiatura). */
    fun frasi(testo: String): List<String> = testo.lowercase().split(',')
        .map { f -> f.replace(Regex("[^\\p{L}' ]"), " ").trim().replace(Regex(" +"), " ") }
        .filter { it.isNotEmpty() }.distinct()

    fun parole(parziale: String): Boolean = JSONObject(parziale).optString("partial").isNotBlank()

    /** Un ordine alla casa non ha bisogno di ricordi, e senza note accanto Home Assistant lo capisce da solo, più in fretta. */
    fun comando(testo: String): Boolean = Regex("(?:per favore |mi )?(?:accend|spegn|apri|chiud|alza|abbass|imposta|metti (?:la|il|le|i) |ferma|avvia)\\p{L}*.*", RegexOption.DOT_MATCHES_ALL).matches(testo.trim().lowercase())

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
            c("mi dispiace", "purtroppo", "non posso", "non riesco", "non ho trovato", "non trovo", "scusa") -> Umore.DISPIACIUTO
            c("ah ah", "ahah", "barzelletta", "eheh", "😂", "😄") -> Umore.RIDE
            c("attenzione", "accidenti", "caspita", "wow") -> Umore.SORPRESO
            t.trimEnd().endsWith("?") -> Umore.CURIOSO
            else -> Umore.CONTENTO
        }
    }

    /** Che cosa dire quando qualcosa va storto: la faccia triste da sola non fa capire se riprovare. */
    fun scusa(errore: String): String = when {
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
            c.keys().forEach { id -> c.getJSONObject(id).optJSONObject("+")?.optString("s")?.takeIf { it.isNotEmpty() }?.let { r[id] = it } }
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
        val n = dopo ?: Regex("[\\s,]+").split(t).let { p -> if (p.size == 1 || p.size == 2 && p.none { it.lowercase() in NON_NOMI }) p.joinToString(" ") else return null }
        if (n.length < 2 || n.lowercase() in NON_NOMI || !n.all { it.isLetter() || it == ' ' }) return null
        return n.split(' ').joinToString(" ") { it.lowercase().replaceFirstChar(Char::uppercase) }
    }
    /** «Io sono Paolo, mi riconosci?» detto di sua iniziativa. La maiuscola la mette chi trascrive, e solo ai nomi: «sono arrivato» non è un nome. */
    fun presenta(testo: String): String? = Regex("(?:ciao,? )?(?:io )?(?:mi chiamo|sono|il mio nome è) (\\p{Lu}\\p{Ll}+)(?:[.,!?].*)?", RegexOption.DOT_MATCHES_ALL)
        .matchEntire(testo.trim().replaceFirstChar(Char::lowercase))?.groupValues?.get(1)?.takeIf { it.lowercase() !in NON_NOMI }

    private val NON_NOMI = setOf("buongiorno", "buonasera", "buonanotte", "salve", "ehi", "adesso", "ancora", "tutto", "tutti", "spegni", "accendi", "apri", "chiudi", "alza", "abbassa", "metti",
        "dimmi", "aspetta", "fermo", "sono", "arrivato", "arrivata", "tornato", "tornata", "le", "gli", "due", "tre", "forse", "dopo", "ora", "certo", "va", "piacere",
        "no", "non", "sì", "si", "niente", "nessuno", "boh", "ciao", "scusa", "ok", "eh", "cosa", "chi", "come", "che", "perché", "grazie", "basta", "io",
        "qui", "solo", "stanco", "stanca", "in", "un", "una", "a", "già", "sempre", "lascia", "stare", "zitto", "ho", "tu", "bene", "tranquillo", "tranquilla", "segreto")

    /** Di cosa parlare quando comincia lui. */
    val SPUNTI = listOf("com'è andata la giornata", "cosa c'è di buono da mangiare", "la musica", "i manga e gli anime", "un film o una serie da vedere", "una curiosità sugli animali",
        "una curiosità sullo spazio", "un progetto a cui sta lavorando", "i viaggi", "un ricordo di quando era piccolo", "un indovinello facile",
        "le invenzioni strane", "i programmi per i prossimi giorni", "cosa lo ha fatto ridere oggi")

    /** Un sì chiaro: serve per le cose che non si possono annullare. */
    fun conferma(testo: String) = Regex("(sì|si|certo|esatto|ok|va bene|cancella|procedi)(?!\\p{L}).*", RegexOption.IGNORE_CASE).matches(testo.trim()) && !Regex("\\bnon?\\b", RegexOption.IGNORE_CASE).containsMatchIn(testo)

    /** La frase senza la parola di attivazione all'inizio: Vosk se ne accorge dopo, e resta attaccata a quello che segue. */
    fun senzaNome(testo: String, nomi: List<String>): String {
        val n = nomi.firstOrNull { testo.trimStart().startsWith(it, true) } ?: return testo.trim()
        return testo.trimStart().drop(n.length).trimStart(' ', ',', '.', '!', '?', ':', ';').replaceFirstChar(Char::uppercase)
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
}
