package org.prandoni.bot

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.Visualizer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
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
    private var finita: (() -> Unit)? = null
    private var inizia: (() -> Unit)? = null
    /** Ultimo momento in cui si è sentito qualcosa. */
    var suono = 0L; private set
    private var google: TextToSpeech = motore(ctx, "com.google.android.tts")      // voci belle, ma le fa il server di Google
    private val samsung: TextToSpeech = motore(ctx, "com.samsung.SMT")            // riserva: tutta nel telefono

    private fun motore(ctx: Context, nome: String): TextToSpeech = TextToSpeech(ctx, { if (it != TextToSpeech.SUCCESS) Diario.scrivi("voce $nome non disponibile") }, nome).apply {
        setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) { ui.post { if (id == "$numero") { Diario.scrivi("voce ${nome.substringAfter('.')}: parte dopo ${SystemClock.elapsedRealtime() - chiesta} ms"); misura(); inizia?.invoke(); inizia = null } } }
            override fun onDone(id: String) { ui.post { fine(id) } }
            @Deprecated("Deprecated in Java") override fun onError(id: String) = onError(id, 0)
            override fun onError(id: String, codice: Int) { ui.post {
                Diario.scrivi("voce $nome: errore $codice")
                if (id == "$numero" && nome.startsWith("com.google")) di(samsung) else fine(id)
            } }
        })
    }

    private var rifatta = 0L
    /** [inizia] arriva quando la voce si sente davvero; [finita] una volta sola, anche se l'audio non parte. */
    fun parla(cosa: String, inizia: () -> Unit, finita: () -> Unit) {
        zitta()
        testo = cosa; this.inizia = inizia; this.finita = finita
        di(google)
    }

    private fun di(m: TextToSpeech) {
        val id = "${++numero}"; chiesta = SystemClock.elapsedRealtime()
        if (m === google) m.voices?.firstOrNull { it.name == VOCI[quale] }?.let { m.voice = it } else m.language = Locale.ITALY
        if (m.speak(testo, TextToSpeech.QUEUE_FLUSH, Bundle().apply { putInt(TextToSpeech.Engine.KEY_PARAM_SESSION_ID, sessione) }, id) != TextToSpeech.SUCCESS)
        {
            if (m !== google) return fine(id)
            // il Play Store ha aggiornato le voci e il collegamento è caduto: si rifà per la prossima frase
            if (SystemClock.elapsedRealtime() - rifatta > 60_000) { rifatta = SystemClock.elapsedRealtime(); Diario.scrivi("ricollego le voci di Google"); google.shutdown(); google = motore(ctx, "com.google.android.tts") }
            return di(samsung)
        }
        // Google può restare appeso senza dare errore: dopo 4 secondi parla la voce del telefono
        if (m === google) ui.postDelayed({ if (id == "$numero" && inizia != null) { Diario.scrivi("voce di Google muta, passo a quella del telefono"); google.stop(); di(samsung) } }, 4000)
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

    fun zitta() { numero++; finita = null; inizia = null; google.stop(); samsung.stop(); vis?.release(); vis = null }
    fun chiudi() { zitta(); google.shutdown(); samsung.shutdown() }

    companion object {
        private const val MINIMO = 6f
        val VOCI = mapOf("Donna 1" to "it-it-x-itb-network", "Donna 2" to "it-it-x-kda-network", "Uomo 1" to "it-it-x-itc-network", "Uomo 2" to "it-it-x-itd-network")
    }
}
