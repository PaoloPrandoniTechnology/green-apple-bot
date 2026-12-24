package org.prandoni.bot

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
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
class Orecchio(private val chiamato: () -> Unit, private val parlano: () -> Unit, private val audio: (ByteArray) -> Unit) : Thread("orecchio") {
    enum class Modo { FERMO, VEGLIA, INVIO }

    @Volatile var modo = Modo.FERMO
    @Volatile var spento = false
    /** Sveglio: chi parla non deve chiamarlo per nome. */
    @Volatile var sveglio = false
    @Volatile var livello = 0f; private set
    @Volatile var modello: Model? = null
    @Volatile var frasi: List<String> = emptyList()
    /** Banco di prova: registrazione da sentire al posto del microfono (16 kHz mono, senza intestazione). */
    @Volatile var finto: java.io.InputStream? = null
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
        val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, hz, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, max(min, hz * 2))
        if (mic.state != AudioRecord.STATE_INITIALIZED) { mic.release(); error("non disponibile") }
        var parola: Parola? = null
        val blocco = ByteArray(hz / 10 * 2)          // 100 ms
        val ultimi = ArrayDeque<ByteArray>()         // ultimi 300 ms, per non perdere l'inizio di un comando detto di seguito; 1,2 secondi da sveglio, perché che qualcuno parla si capisce dopo
        var pausa = true                             // non stava ascoltando: Vosk riparte da zero
        var forte = 0.0
        val guadagno = Guadagno(); val ripete = Ripete()
        try {
            while (vivo) {
                if (spento) {
                    if (mic.recordingState == AudioRecord.RECORDSTATE_RECORDING) mic.stop()
                    livello = 0f; sleep(300); continue
                }
                if (mic.recordingState != AudioRecord.RECORDSTATE_RECORDING) mic.startRecording()
                val n = mic.read(blocco, 0, blocco.size)
                check(n >= 0) { "lettura fallita: $n" }
                if (n == 0) { sleep(200); continue }
                finto?.let { f -> blocco.fill(0); if (f.read(blocco, 0, n) <= 0) { f.close(); finto = null } }
                grezzo?.invoke(blocco, n)
                // mentre parla il bot non si regola: la sua voce lo lascerebbe mezzo sordo per una decina di secondi
                val medio = if (modo == Modo.FERMO) 0.0 else guadagno.alza(blocco, n)
                livello = (medio / 1200).toFloat().coerceIn(0f, 1f)
                when (modo) {
                    Modo.FERMO -> { ultimi.clear(); pausa = true }
                    Modo.INVIO -> { pausa = true; ultimi.forEach(audio); ultimi.clear(); audio(blocco.copyOf(n)) }
                    Modo.VEGLIA -> {
                        ultimi.add(blocco.copyOf(n)); while (ultimi.size > (if (sveglio) 12 else 3)) ultimi.removeFirst()
                        val m = modello ?: continue
                        if (parola == null || parola.frasi != frasi) { parola?.close(); parola = Parola(m, frasi) }
                        if (pausa) { parola.ricomincia(); pausa = false }
                        val sentita = parola.sente(blocco, n)
                        if (parola.sicurezza > .3) Diario.scrivi("${if (sentita) "chiamato" else "quasi chiamato"}: %.2f".format(parola.sicurezza))     // per tarare SOGLIA con le voci di casa
                        forte = if (parola.parla == 0) 0.0 else maxOf(forte, medio)
                        if (sentita || ripete.ancora(parola.sicurezza, android.os.SystemClock.elapsedRealtime())) chiamato()
                        else if (sveglio && parola.parla >= 3 && forte > VICINO) { Diario.scrivi("qualcuno parla: volume ${forte.toInt()}"); parlano() }
                    }
                }
            }
        } finally { parola?.close(); mic.release() }
    }

    private companion object { const val VICINO = 150.0 }          // sotto è un brusio lontano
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
