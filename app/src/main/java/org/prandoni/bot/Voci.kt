package org.prandoni.bot

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.SpeakerModel
import org.vosk.android.StorageService
import java.io.File
import java.util.concurrent.Executors

/**
 * Riconosce chi parla dal timbro, tutto nel telefono: di ogni frase si tengono 128 numeri, mai l'audio.
 * Lavora mentre la persona parla, così alla fine della frase la risposta è già pronta.
 */
class Voci(private val ctx: Context) {
    private val lavoro = Executors.newSingleThreadExecutor { Thread(it, "voci") }
    private val ui = Handler(Looper.getMainLooper())
    private val archivio = Impronte(File(ctx.filesDir, "voci.json"))
    val note get() = archivio.note
    private var timbro: SpeakerModel? = null
    private var vosk: Recognizer? = null
    @Volatile private var rotto = false
    private val pezzi = ArrayList<Pair<FloatArray, Int>>()
    /** La voce di tutti e di nessuno: togliendola restano le differenze (misure nel README). */
    private val media by lazy { ctx.assets.open("voce-media.txt").bufferedReader().readText().trim().split(' ').map { it.toFloat() }.toFloatArray() }

    private var sentite = emptyList<FloatArray>()
    private var quando = 0L
    private var nome: String? = null

    fun inizia(m: Model?) = fai {
        if (m == null) return@fai
        if (vosk == null) {
            timbro = SpeakerModel(StorageService.sync(ctx, "modello-voci", "voci"))
            // con tutto il vocabolario: con poche parole il resto passa per rumore e della voce non rimane quasi niente
            vosk = Recognizer(m, 16000f, timbro)
        }
        vosk!!.reset(); pezzi.clear()
    }

    fun sente(b: ByteArray) = fai { vosk?.let { if (it.acceptWaveForm(b, b.size)) pezzo(it.result) } }

    /** Fine della frase: [fatto] arriva sul thread principale con l'impronta, null se ha parlato troppo poco. */
    fun fine(fatto: (FloatArray?) -> Unit) = if (rotto) fatto(null) else fai {
        vosk?.let { pezzo(it.finalResult) }
        val i = if (pezzi.sumOf { it.second } < MINIMO) null else Logica.timbro(pezzi, media)
        pezzi.clear(); ui.post { fatto(i) }
    }

    private fun pezzo(r: String) {
        val j = JSONObject(r); val a = j.optJSONArray("spk") ?: return
        pezzi.add(FloatArray(a.length()) { a.getDouble(it).toFloat() } to j.getInt("spk_frames"))
    }

    private fun fai(cosa: () -> Unit) {
        if (!rotto) lavoro.execute { try { if (!rotto) cosa() } catch (e: Throwable) { rotto = true; Diario.scrivi("voci: ${e.javaClass.simpleName} ${e.message}") } }
    }

    /** Vero se la persona ha una voce già nota e questa non le somiglia per niente. */
    fun altra(persona: String, i: FloatArray) = note[persona]?.takeIf { it.size >= 4 }?.let { Logica.classifica(listOf(i), mapOf(persona to it))[0].second < .15f } == true

    /** Aggiunge la frase alle ultime (con un viso [estraneo] ci vuole più somiglianza) e dice di chi sono: un nome, oppure null se non è sicuro. */
    fun chi(i: FloatArray?, estraneo: Boolean): String? {
        val ora = SystemClock.elapsedRealtime()
        if (ora - quando > 60_000) ricomincia()
        if (i == null) return nome                   // «sì», «no»: troppo corto per dirlo, resta chi parlava un attimo fa
        sentite = Logica.stessa(sentite, i); quando = ora
        // per tarare la soglia con le voci di casa: solo numeri, mai i nomi
        Logica.classifica(sentite, note).let { l -> if (l.isNotEmpty()) Diario.scrivi("timbro: frasi ${sentite.size}, somiglia ${l.take(2).joinToString(" e ") { "%.2f".format(it.second) }}") }
        nome = Logica.voce(sentite, note, nome, if (estraneo) .65f else .6f)
        return nome
    }

    /** [nome] è riconosciuto dal viso: questa è (quasi di sicuro) la sua voce. */
    fun impara(nome: String, i: FloatArray) {
        val prima = note[nome].orEmpty()
        val dopo = Logica.impara(prima, i)
        if (dopo !== prima) archivio.sostituisci(nome, dopo)
    }

    fun dimentica(nome: String) { archivio.dimentica(nome); ricomincia() }
    fun ricomincia() { sentite = emptyList(); nome = null }
    fun chiudi() { lavoro.execute { vosk?.close(); timbro?.close(); vosk = null; rotto = true }; lavoro.shutdown() }

    private companion object { const val MINIMO = 90 }          // centesimi di secondo di voce vera: sotto l'impronta non vale niente
}
