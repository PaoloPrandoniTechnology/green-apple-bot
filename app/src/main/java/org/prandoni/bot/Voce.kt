package org.prandoni.bot

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.Visualizer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale
import kotlin.math.pow
import kotlin.math.sqrt

/** Dice la risposta con le voci del telefono e ne misura il volume, per muovere bocca e lineette a tempo. */
class Voce(private val ctx: Context) {
    /** Una delle chiavi di [VOCI]. */
    var quale = "Donna 1"

    private val ui = Handler(Looper.getMainLooper())
    private val sessione = ctx.getSystemService(AudioManager::class.java).generateAudioSessionId()
    private var vis: Visualizer? = null
    private val onda = ByteArray(1024)          // 23 ms: segue le singole sillabe (il volume già pronto di Android è mediato e quasi piatto)
    private var forte = MINIMO
    private var numero = 0
    private var testo = ""; private var chiesta = 0L
    /** L'ultima cosa che ha detto, o che sta dicendo. */
    var detta = ""; private set
    private var finita: (() -> Unit)? = null
    private var inizia: (() -> Unit)? = null
    /** Ultimo momento in cui si è sentito qualcosa. */
    var suono = 0L; private set
    private var google: TextToSpeech = motore(ctx, "com.google.android.tts")      // voci belle, ma le fa il server di Google
    private val samsung: TextToSpeech = motore(ctx, "com.samsung.SMT")            // riserva: tutta nel telefono

    private fun motore(ctx: Context, nome: String): TextToSpeech = TextToSpeech(ctx, { if (it != TextToSpeech.SUCCESS) Diario.scrivi("voce $nome non disponibile") }, nome).apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) { if (!nome.startsWith("com.google")) ui.post { partita(id, nome) } }
            override fun onBeginSynthesis(id: String, hz: Int, formato: Int, canali: Int) { if (id == "$numero") frase = Frase(hz, sessione, forza()) { ui.post { fine(id) } } }
            override fun onAudioAvailable(id: String, b: ByteArray) {
                val f = frase; if (id != "$numero" || f == null) return
                f.aggiungi(b); if (attesa) { attesa = false; ui.post { if (id == "$numero") { f.suona(); partita(id, nome) } } }
            }
            override fun onDone(id: String) { ui.post { if (id == "$numero" && nome.startsWith("com.google")) { if (attesa) di(samsung) else frase?.tutta() } else fine(id) } }
            @Deprecated("Deprecated in Java") override fun onError(id: String) = onError(id, 0)
            override fun onError(id: String, codice: Int) { ui.post {
                Diario.scrivi("voce $nome: errore $codice")
                if (id == "$numero" && nome.startsWith("com.google")) { if (attesa) di(samsung) else frase?.tutta() } else fine(id)
            } }
        })
    }

    private fun partita(id: String, nome: String) {
        if (id != "$numero") return
        Diario.scrivi("voce ${nome.substringAfter('.')}: parte dopo ${SystemClock.elapsedRealtime() - chiesta} ms"); misura(); inizia?.invoke(); inizia = null
    }
    // la voce di Google la suona il bot, così può fermarsi a metà e sa che cosa sta uscendo; quella del telefono no
    @Volatile private var frase: Frase? = null; @Volatile private var attesa = false
    /** Fermato a metà frase da qualcuno che gli parla sopra. */
    @Volatile var inPausa = false; private set
    /** Prove in silenzio: fa finta che dall'altoparlante esca qualcosa. */
    @Volatile var finta = false
    private fun forza(): Float { if (finta) return .3f; val a = ctx.getSystemService(AudioManager::class.java); val v = a.getStreamVolume(AudioManager.STREAM_MUSIC)
        return if (v == 0) 0f else 10f.pow(a.getStreamVolumeDb(AudioManager.STREAM_MUSIC, v, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) / 20) }
    /** Falso se non si può fermare e riprendere. */
    fun pausa(): Boolean { val f = frase ?: return false; if (attesa || inPausa) return false; inPausa = true; f.ferma(); return true }
    fun riprendi() { if (!inPausa) return; inPausa = false; suono = SystemClock.elapsedRealtime(); frase?.suona() }
    fun usciva(nano: Long, n: Int) = frase?.usciva(nano, n)
    fun siSente() = frase?.muta == false

    /** La voce del server di casa: testo, chi, e il WAV quando arriva (null se non riesce), sempre sul thread principale. */
    var naturale: ((testo: String, chi: String, poi: (ByteArray?) -> Unit) -> Unit)? = null
    private var naturaleDa = 0L          // dopo un guasto per un minuto non si prova più: ogni frase aspetterebbe
    private var rifatta = 0L
    /** [inizia] arriva quando la voce si sente davvero; [finita] una volta sola, anche se l'audio non parte. */
    fun parla(cosa: String, inizia: () -> Unit, finita: () -> Unit) {
        zitta()
        testo = cosa; detta = cosa; this.inizia = inizia; this.finita = finita
        val n = NATURALI[quale]
        if (n != null && naturale != null && SystemClock.elapsedRealtime() >= naturaleDa) naturale(n.first) else di(google)
    }

    /** Una frase per volta, chieste tutte insieme: comincia appena arriva la prima. Se ne manca una, da lì in poi continua la voce del telefono. */
    private fun naturale(chi: String) {
        val id = "${++numero}"; chiesta = SystemClock.elapsedRealtime(); frase = null; attesa = true
        val pezzi = Logica.pezzi(testo); val arrivati = arrayOfNulls<ByteArray>(pezzi.size); var prossimo = 0; var fino = pezzi.size
        val f = Frase(24000, sessione, forza()) { ui.post { if (id == "$numero" && fino < pezzi.size) { testo = pezzi.drop(fino).joinToString(" "); di(google) } else fine(id) } }
        fun guasto(perche: String) { naturaleDa = SystemClock.elapsedRealtime() + 60_000; Diario.scrivi("voce naturale: $perche, uso quella del telefono") }
        fun suona() {
            while (prossimo < fino && arrivati[prossimo] != null) {
                f.aggiungi(arrivati[prossimo]!!)
                if (prossimo++ == 0) { frase = f; attesa = false; f.suona(); partita(id, "it.naturale") }
            }
            if (prossimo == fino) f.tutta()
        }
        pezzi.forEachIndexed { i, p -> naturale!!(p, chi) { wav -> if (id == "$numero") {
            arrivati[i] = wav?.let(Logica::pcm)
            if (arrivati[i] != null) suona()
            else if (attesa) { guasto("non arriva"); di(google) }
            else if (i < fino) { guasto("si è fermata a metà"); fino = maxOf(i, prossimo); suona() }
        } } }
        ui.postDelayed({ if (id == "$numero" && attesa) { guasto("troppo lenta"); di(google) } }, 2500)
    }

    private fun di(m: TextToSpeech) {
        val id = "${++numero}"; chiesta = SystemClock.elapsedRealtime()
        if (m === google) m.voices?.firstOrNull { it.name == VOCI[NATURALI[quale]?.second ?: quale] }?.let { m.voice = it } else m.language = Locale.ITALY
        frase = null; attesa = m === google
        val esito = if (m === google) { m.stop(); m.synthesizeToFile(testo, Bundle(), File(ctx.cacheDir, "voce.wav"), id) }
            else m.speak(testo, TextToSpeech.QUEUE_FLUSH, Bundle().apply { putInt(TextToSpeech.Engine.KEY_PARAM_SESSION_ID, sessione) }, id)
        if (esito != TextToSpeech.SUCCESS)
        {
            if (m !== google) return fine(id)
            // il Play Store ha aggiornato le voci e il collegamento è caduto: si rifà per la prossima frase
            if (SystemClock.elapsedRealtime() - rifatta > 60_000) { rifatta = SystemClock.elapsedRealtime(); Diario.scrivi("ricollego le voci di Google"); google.shutdown(); google = motore(ctx, "com.google.android.tts") }
            return di(samsung)
        }
        // Google può restare appeso senza dare errore: dopo 4 secondi parla la voce del telefono
        if (m === google) ui.postDelayed({ if (id == "$numero" && attesa) { Diario.scrivi("voce di Google muta, passo a quella del telefono"); google.stop(); di(samsung) } }, 4000)
    }

    private fun fine(id: String) {
        if (id != "$numero") return
        val f = finita
        zitta(); f?.invoke()
    }

    private fun misura() {
        vis?.release()
        vis = try { Visualizer(sessione).apply { captureSize = onda.size; scalingMode = Visualizer.SCALING_MODE_AS_PLAYED; enabled = true } }
            catch (e: RuntimeException) { Diario.scrivi("volume della voce non misurabile", e); null }
    }

    /** 0..1, rispetto al punto più forte della frase. */
    fun livello(): Float {
        val v = vis ?: return 0f
        if (v.getWaveForm(onda) != Visualizer.SUCCESS) return 0f
        val ora = sqrt(onda.sumOf { val c = (it.toInt() and 255) - 128; c * c } / onda.size.toFloat())
        forte = maxOf(ora, forte * .998f, MINIMO)          // resta da una frase all'altra, se no la prima sillaba spalanca sempre la bocca
        if (ora > MINIMO / 2) suono = SystemClock.elapsedRealtime()
        return (ora / forte).pow(.8f)
    }

    fun zitta() { numero++; frase?.ferma(); frase = null; attesa = false; inPausa = false; finita = null; inizia = null; google.stop(); samsung.stop(); vis?.release(); vis = null }
    fun chiudi() { zitta(); google.shutdown(); samsung.shutdown() }

    companion object {
        private const val MINIMO = 6f
        /** Nome in plancia → voce del server, e quella del telefono che la sostituisce se non risponde. */
        val NATURALI = mapOf("Naturale uomo" to ("uomo" to "Uomo 1"), "Naturale donna" to ("donna" to "Donna 1"))
        val VOCI = mapOf("Donna 1" to "it-it-x-itb-network", "Donna 2" to "it-it-x-kda-network", "Uomo 1" to "it-it-x-itc-network", "Uomo 2" to "it-it-x-itd-network")
    }
}
