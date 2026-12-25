package org.prandoni.bot

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTimestamp
import android.media.MediaRecorder
import com.sun.jna.Native
import com.sun.jna.Pointer
import org.json.JSONArray
import org.vosk.Model
import org.vosk.Recognizer
import kotlin.math.max

/**
 * Microfono sempre aperto. In VEGLIA l'audio resta nel telefono: lo guarda solo Vosk, che cerca la parola di attivazione
 * e, se il bot è [sveglio], si accorge quando qualcuno parla. Va a Home Assistant soltanto in INVIO.
 */
class Orecchio(private val chiamato: () -> Unit, private val parlano: () -> Unit, private val finito: () -> Unit, private val audio: (ByteArray) -> Unit, private val sopra: (Sopra) -> Unit) : Thread("orecchio") {
    enum class Modo { FERMO, VEGLIA, INVIO }
    /** Mentre parla lui: forse gli parlano sopra (deve fermarsi), era davvero qualcuno, non era niente (può riprendere). */
    enum class Sopra { FORSE, SI, NO }
    /** La voce che sta parlando, se può essere interrotta. */
    @Volatile var parlante: Voce? = null

    @Volatile var modo = Modo.FERMO
    @Volatile var spento = false
    /** Suona una canzone e nessuno sta parlando: le parole che si sentono sono del cantante. */
    @Volatile var soloMusica: () -> Boolean = { false }
    /** Sveglio: chi parla non deve chiamarlo per nome. */
    @Volatile var sveglio = false
    /** Sta decidendo se una frase era per lui: lo interrompe solo una voce ben più forte di quella, non chi sta solo continuando il discorso. */
    @Volatile var incerto = false
    /** Sta ancora trascrivendo: chi parla adesso di solito sta finendo la frase di prima. */
    @Volatile var trascrive: () -> Boolean = { false }
    /** Mentre si fermava ha sentito «basta» o simili. */
    @Volatile var fermato = false
    /** La frase appena sentita non era per lui. */
    @Volatile var eraRumore = false
    /** Ha davanti un viso che conosce: basta una voce meno forte. */
    @Volatile var davanti = false
    /** Proprio adesso una voce vicina, anche se non si sa ancora se sono parole per lui. */
    @Volatile var parlaQualcuno = false; private set
    /** Mentre ascoltava qualcuno ha parlato davvero, da vicino. */
    @Volatile var voce = false; private set
    /** Sta ascoltando una frase già cominciata. */
    @Volatile var iniziata = false; private set
    @Volatile var livello = 0f; private set
    @Volatile var modello: Model? = null
    @Volatile var frasi: List<String> = emptyList()
    /** Banco di prova: registrazione da sentire al posto del microfono (16 kHz mono, senza intestazione). */
    @Volatile var finto: java.io.InputStream? = null
    /** Prova in silenzio: la sua voce torna nel microfono dopo tanti millisecondi (anche negativi). */
    @Volatile var ecoFinta: Int? = null
    /** Ogni blocco com'è uscito dal microfono, anche mentre non cerca parole. Sul thread dell'orecchio. */
    @Volatile var grezzo: ((ByteArray, Int) -> Unit)? = null
    @Volatile private var vivo = true

    fun chiudi() { vivo = false; interrupt() }

    override fun run() {
        while (vivo) try {
            try { ascolta() } catch (e: RuntimeException) { Diario.scrivi("microfono", e); sleep(3000) }     // si riapre: all'avvio o dopo un inciampo di Android può non essere pronto
        } catch (_: InterruptedException) { return }
    }

    @SuppressLint("MissingPermission")
    private fun ascolta() {
        val hz = 16000
        val min = AudioRecord.getMinBufferSize(hz, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        fun apri(fonte: Int) = AudioRecord(fonte, hz, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, max(min, hz * 2)).also { if (it.state != AudioRecord.STATE_INITIALIZED) { it.release(); error("non disponibile") } }
        // mentre parla lui serve il microfono delle telefonate: l'altro con la sua voce va in saturazione e non si può più ripulire
        var fonte = MediaRecorder.AudioSource.VOICE_RECOGNITION; var mic = apri(fonte)
        val eco = Eco(); var letti = 0L; var orologio = 0L; var dubbio = 0; var conferma = Conferma(); var parlava = false; val ts = AudioTimestamp()
        var scarto = 0L; val mio = FloatArray(Ritardo.DURA); var presi = 0; var dal = 0L          // di quanto correggere gli orari dell'audio, misurato a ogni frase
        var parola: Parola? = null; var ferma: Parola? = null          // «basta» è già finito quando lui tace: si cerca nell'audio di prima, ma solo quelle parole
        val blocco = ByteArray(hz / 10 * 2)          // 100 ms
        val ultimi = ArrayDeque<Pair<ByteArray, Double>>()         // ultimi 300 ms, per non perdere l'inizio di un comando detto di seguito; 2,5 secondi da sveglio, perché che qualcuno parla si capisce dopo
        var pausa = true                             // non stava ascoltando: Vosk riparte da zero
        val vicino = Vicino(); val volumi = ArrayDeque<Double>()          // ultimo mezzo secondo
        var invio = false; var scartata = false; var prima = 0.0; var vicina = 0; var rimasta = false          // qualcuno ha parlato mentre era incerto: lo si ascolta appena ha finito
        var forte = 0.0          // la voce vicina più forte dell'ultimo secondo e mezzo: Vosk si accorge delle parole dopo
        val guadagno = Guadagno(); val ripete = Ripete()
        try {
            while (vivo) {
                if (spento) {
                    if (mic.recordingState == AudioRecord.RECORDSTATE_RECORDING) mic.stop()
                    livello = 0f; sleep(300); continue
                }
                val lui = parlante.takeIf { modo == Modo.FERMO }
                val giusta = if (lui != null) MediaRecorder.AudioSource.VOICE_COMMUNICATION else if (modo == Modo.INVIO) fonte else MediaRecorder.AudioSource.VOICE_RECOGNITION
                if (giusta != fonte) { mic.release(); fonte = giusta; mic = apri(fonte); letti = 0; orologio = 0 }
                if (mic.recordingState != AudioRecord.RECORDSTATE_RECORDING) { mic.startRecording(); letti = 0; orologio = 0 }
                val n = mic.read(blocco, 0, blocco.size)
                check(n >= 0) { "lettura fallita: $n" }
                if (n == 0) { sleep(200); continue }
                val f = finto
                if (f != null) { blocco.fill(0); if (f.read(blocco, 0, n) <= 0) { f.close(); finto = null } }
                else if (ecoFinta != null) for (i in 0 until n) blocco[i] = if (i % 2 == 0) (i * 7 % 13).toByte() else 0          // simulazione: la stanza vera non c'entra
                grezzo?.invoke(blocco, n)
                if (orologio == 0L && lui != null && mic.getTimestamp(ts, AudioTimestamp.TIMEBASE_MONOTONIC) == AudioRecord.SUCCESS && ts.framePosition > 0) orologio = ts.nanoTime - ts.framePosition * 1_000_000_000 / hz
                val quando = orologio + letti * 1_000_000_000 / hz; letti += n / 2
                if (lui == null && parlava) { parlava = false; Diario.scrivi("eco: %.0f dB in meno, dopo %d ms, picco %.1f".format(eco.resa, eco.ritardo(), eco.massimo)) }
                if (lui != null) {
                    if (!parlava) { parlava = true; dubbio = 0; ultimi.clear(); eco.inizia(); presi = 0; eco.pronto = !lui.siSente() }
                    ecoFinta?.let { ms -> if (orologio != 0L) lui.usciva(quando - ms * 1_000_000L, n / 2)?.let { v ->
                        for (i in 0 until n / 2) { val x = (((blocco[2 * i + 1].toInt() shl 8) or (blocco[2 * i].toInt() and 255)) + v[i] * .6f + (if (i > 90) v[i - 90] * .25f else 0f)).toInt().coerceIn(-32768, 32767); blocco[2 * i] = x.toByte(); blocco[2 * i + 1] = (x shr 8).toByte() } } }
                    val uscita = if (orologio == 0L) null else lui.usciva(quando + scarto, n / 2)
                    // il ritardo lo misura ascoltandosi: gli orari di Android possono sbagliare di decimi di secondo
                    if (dubbio != 0 || uscita == null || n != blocco.size) { if (presi < mio.size) presi = 0 }
                    else if (presi == 0 && uscita.fold(0f) { s, v -> s + v * v } < n / 2 * 1000f) {}          // la voce naturale comincia con un silenzio, anche di 0,7 s: misurando lì si allineava a caso e poi si scambiava per una persona
                    else if (presi < mio.size) { if (presi == 0) dal = quando; for (i in 0 until n / 2) mio[presi + i] = ((blocco[2 * i + 1].toInt() shl 8) or (blocco[2 * i].toInt() and 255)).toFloat(); presi += n / 2 }
                    else if (presi == mio.size && quando - dal > Ritardo.DURA * 1_000_000_000L / hz && !(eco.pronto && lui.siSente())) { presi++
                        val r = lui.usciva(dal + scarto - Ritardo.INTORNO * 1_000_000_000L / hz, Ritardo.DURA + 2 * Ritardo.INTORNO)?.takeIf { v -> v.any { it != 0f } }?.let { Ritardo.trova(mio, it) }
                        if (r != null) { val sposta = r - 320          // l'eco deve arrivare 20 ms dopo la voce: il filtro guarda solo indietro
                            // cambia di uno o due millisecondi a ogni frase, e basta a sottrarre la voce fuori posto: si rimette pari sempre
                            val nuovo = sposta !in -80..80; if (nuovo) { Diario.scrivi("eco: fuori tempo di ${sposta / 16} ms"); eco.dimentica() }
                            scarto -= sposta * 1_000_000_000L / hz; eco.pronto = true
                            // impara subito da quello che ha appena sentito, così serve già in questa frase
                            lui.usciva(dal + scarto, mio.size)?.let { v -> repeat(if (nuovo) 5 else 1) { eco.studia(mio, v) } }; continue }
                        else { presi = 0; if (lui.siSente()) Diario.scrivi("eco: ritardo non trovato, riprovo") }
                    }
                    if (uscita != null) eco.togli(blocco, n, uscita) else if (dubbio == 0) continue
                    ultimi.add(blocco.copyOf(n) to guadagno.alza(blocco, n)); while (ultimi.size > (if (dubbio == 0) 6 else 40)) ultimi.removeFirst()
                    val m = modello ?: continue
                    if (parola == null || parola.frasi != frasi) { parola?.close(); parola = Parola(m, frasi) }
                    val basta = ferma ?: Parola(m, FERMA).also { ferma = it }
                    if (dubbio == 0) { if (!eco.sopra) continue; dubbio = 1; conferma = Conferma(); fermato = false; basta.ricomincia(); ultimi.forEach { basta.sente(it.first, it.first.size) }; sopra(Sopra.FORSE) }
                    else if (dubbio > 0) {
                        // si è fermato: adesso si sente bene se è una persona
                        if (dubbio++ == Conferma.CODA) parola.ricomincia()          // da qui in poi le parole non possono essere le sue
                        if (dubbio > Conferma.CODA) parola.sente(blocco, n)
                        val e = conferma.sente(ultimi.last().second, vicino.fondo, parola.parla >= 2)          // Vosk conosce poche parole: vale anche una voce forte che dura, un colpo no
                        val zitto = basta.sente(blocco, n) && FERMA.none { it in lui.detta.lowercase() }
                        if (zitto) fermato = true
                        if (zitto || e == true && !soloMusica()) { dubbio = -1; sopra(Sopra.SI) }
                        else if (e != null) { dubbio = 0; eco.inizia(); presi = 0; eco.pronto = !lui.siSente(); sopra(Sopra.NO) }
                    }
                    continue
                }
                // mentre parla il bot non si regola: la sua voce lo lascerebbe mezzo sordo per una decina di secondi
                val medio = if (modo == Modo.FERMO) 0.0 else guadagno.alza(blocco, n)
                livello = (medio / 1200).toFloat().coerceIn(0f, 1f)
                val m0 = modo; if (m0 != Modo.VEGLIA) parlaQualcuno = false
                if (eraRumore) { eraRumore = false; vicino.eraRumore() }
                if (m0 == Modo.INVIO && !invio) { vicino.comincia(); ultimi.forEach { vicino.finita(it.second) }; voce = false; iniziata = false; rimasta = false }
                invio = m0 == Modo.INVIO
                when (m0) {
                    Modo.FERMO -> { ultimi.clear(); pausa = true; rimasta = false }
                    Modo.INVIO -> { pausa = true; ultimi.forEach { audio(it.first) }; ultimi.clear(); audio(blocco.copyOf(n))
                        if (vicino.finita(medio) && !voce) { voce = true; finito() }; iniziata = vicino.sentita }
                    Modo.VEGLIA -> {
                        ultimi.add(blocco.copyOf(n) to medio); while (ultimi.size > (if (rimasta) 70 else if (sveglio) 25 else 3)) ultimi.removeFirst()
                        val m = modello ?: continue
                        if (parola == null || parola.frasi != frasi) { parola?.close(); parola = Parola(m, frasi) }
                        if (pausa) { parola.ricomincia(); pausa = false }
                        val sentita = parola.sente(blocco, n)
                        if (parola.sicurezza > .3) Diario.scrivi("${if (sentita) "chiamato" else "quasi chiamato"}: %.2f".format(parola.sicurezza))     // per tarare SOGLIA con le voci di casa
                        vicino.aspetta(medio); volumi.add(medio); if (volumi.size > 5) volumi.removeFirst()
                        if (vicino.parla(volumi, davanti)) { forte = if (vicina > 0) maxOf(forte, volumi.average()) else volumi.average(); vicina = 15 } else if (vicina > 0) vicina--
                        parlaQualcuno = vicina > 0
                        if (parola.parla == 0) scartata = false
                        val ancora = rimasta && !incerto; if (ancora) rimasta = false
                        if (sentita || ripete.ancora(parola.sicurezza, android.os.SystemClock.elapsedRealtime())) chiamato()
                        else if (sveglio && ancora) { Diario.scrivi("ascolto quello che mi hanno detto mentre pensavo"); parlano() }
                        else if (sveglio && parola.parla >= 3 && soloMusica()) { if (!scartata) { scartata = true; Diario.scrivi("solo musica: non ascolto") } }
                        else if (sveglio && parola.parla >= 3) {
                            if (vicina > 0 && (!incerto || forte > prima * (if (trascrive()) .5 else 1.5))) { prima = forte; vicina = 0; Diario.scrivi("qualcuno parla: volume ${forte.toInt()}, fondo ${vicino.fondo.toInt()}"); parlano() }
                            else if (incerto && vicina > 0 && forte > prima * .9) rimasta = true
                            else if (!scartata) { scartata = true; Diario.scrivi("voce lontana: volume ${volumi.average().toInt()}, fondo ${vicino.fondo.toInt()}") }          // per tarare Vicino
                        }
                    }
                }
            }
        } finally { parola?.close(); ferma?.close(); mic.release() }
    }
    private companion object { val FERMA = listOf("basta", "stop", "fermati", "zitto", "silenzio", "aspetta") }
}

/** Chi non è stato sentito richiama subito: due «quasi» di fila valgono una chiamata. La TV ci arriva ogni tanto, ma non due volte in pochi secondi. */
class Ripete {
    private var prima = -1L
    fun ancora(sicurezza: Double, ora: Long): Boolean {
        if (sicurezza < .45) return false
        return (prima >= 0 && ora - prima in 800..8000).also { prima = if (it) -1L else ora }
    }
}

/** Le parole che il modello sa riconoscere: la funzione c'è nella libreria nativa ma non nella parte Java. */
object Dizionario {
    init { Native.register(Dizionario::class.java, "vosk") }
    @JvmStatic private external fun vosk_model_find_word(modello: Pointer, parola: String): Int
    fun conosce(m: Model, parola: String) = vosk_model_find_word(m.pointer, parola) >= 0
}

/** Cerca la parola di attivazione in blocchi audio a 16 kHz. */
class Parola(modello: Model, val frasi: List<String>, altre: List<String> = COMUNI, private val soglia: Double = SOGLIA) : AutoCloseable {
    private val vosk = Recognizer(modello, 16000f, JSONArray(frasi + altre + "[unk]").toString()).apply { setWords(true) }
    private var attesa = 0
    var sicurezza = 0.0; private set
    /** Da quanti blocchi di fila Vosk sente delle parole, qualsiasi parola. */
    var parla = 0; private set
    fun ricomincia() { vosk.reset(); attesa = 0; parla = 0 }

    fun sente(blocco: ByteArray, n: Int): Boolean {
        sicurezza = 0.0
        val fine = vosk.acceptWaveForm(blocco, n)
        if (!fine) {
            // la frase spunta già a metà dell'ultima parola: si conferma dopo mezzo secondo, se no la sicurezza è bassa e si perde
            val p = vosk.partialResult
            parla = if (Logica.parole(p)) parla + 1 else 0
            attesa = if (frasi.any { it in p }) attesa + 1 else 0
            if (attesa < 5) return false
        }
        attesa = 0; parla = 0
        val sentito = if (fine) vosk.result else vosk.finalResult
        sicurezza = Logica.sicurezza(sentito, frasi)
        return (sicurezza >= soglia).also { if (it) vosk.reset() }
    }

    override fun close() = vosk.close()

    companion object {
        private const val SOGLIA = 0.68          // attraverso l'aria la chiamata vera vale da 0,75 in su, il parlato dei TG al massimo 0,63
        // Alternative per il parlato normale: senza, Vosk infila la parola di attivazione dove non c'è.
        // Lista corta apposta: con 170 parole non riconosceva più nemmeno la chiamata vera (prove nel README).
        val COMUNI = ("il lo la i un una di da in con su per tra non si ci mi che chi cosa come quando dove è sono hai ha tutto molto casa " +
            "oggi domani stasera poi più bene grazie pane acqua luce tempo").split(' ')
    }
}
