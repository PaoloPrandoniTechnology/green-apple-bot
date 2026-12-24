package org.prandoni.bot

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Il sottofondo del bot: un accordo tenuto, bassissimo, che cambia colore con l'emozione. Tace mentre ascolta e mentre dorme. */
class Atmosfera {
    /** Un accordo: 4 altezze rispetto alla nota di base, quanto è brillante (0..1), forza, respiri al secondo. */
    class Tinta(val note: FloatArray, val luce: Float, val forza: Float, val respiro: Float)

    /** Le voci dell'accordo: si calcola a blocchi, e tutto scivola piano da una tinta all'altra. */
    class Voci {
        private val fase = FloatArray(8); private val nota = TINTE.getValue(Umore.NORMALE).note.copyOf()
        private var luce = .2f; private var respiro = .2f; private var onda = 0f
        var volume = 0f; private set

        fun riempi(b: ShortArray, t: Tinta, quanto: Float) {
            val k = b.size / (FREQUENZA * 1.2f)                       // circa un secondo per cambiare
            for (i in nota.indices) nota[i] += (t.note[i] - nota[i]) * k
            luce += (t.luce - luce) * k; respiro += (t.respiro - respiro) * k
            val prima = volume; val meta = t.forza * quanto
            volume += (meta - volume) * (if (meta < volume) .35f else k)     // a tacere fa in fretta: il microfono sta per ascoltare
            if (meta == 0f && volume < .01f) volume = 0f
            for (i in b.indices) {
                onda = (onda + respiro / FREQUENZA) % 1f
                var s = 0f
                for (v in fase.indices) {
                    // ogni nota è fatta di due voci appena scordate: il suono si muove da solo
                    fase[v] = (fase[v] + BASE * nota[v / 2] * (if (v % 2 == 0) 1f else 1.004f) / FREQUENZA) % 1f
                    s += seno(fase[v]) + luce * (.5f * seno(fase[v] * 2) + .3f * seno(fase[v] * 3))
                }
                val forza = prima + (volume - prima) * i / b.size
                b[i] = (s / 8 * forza * (.8f + .2f * seno(onda)) * MASSIMO * 32767).toInt().toShort()
            }
        }
    }

    @Volatile private var tinta = TINTE.getValue(Umore.NORMALE)
    @Volatile private var quanto = 0f
    @Volatile private var viva = true
    private val attesa = Object()

    /** [quanto] 0 = zitto, 1 = tutto il suo volume, che resta comunque basso. */
    fun prova(u: Umore, quanto: Float) {
        tinta = TINTE.getValue(u)
        if (this.quanto != quanto) synchronized(attesa) { this.quanto = quanto; attesa.notify() }
    }

    private val filo = Thread({ while (viva) { suona(); if (viva) Thread.sleep(5000) } }, "atmosfera").apply { start() }

    private fun suona() {
        val b = ShortArray(FREQUENZA / 20); val voci = Voci()
        val t = AudioTrack.Builder().setBufferSizeInBytes(maxOf(b.size * 4, AudioTrack.getMinBufferSize(FREQUENZA, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)))
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(FREQUENZA).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).build()
        while (viva) {
            synchronized(attesa) { if (viva && quanto == 0f && voci.volume == 0f) { t.pause(); t.flush(); while (viva && quanto == 0f) attesa.wait() } }
            if (!viva) break
            if (t.playState != AudioTrack.PLAYSTATE_PLAYING) t.play()
            voci.riempi(b, tinta, quanto)
            if (t.write(b, 0, b.size) < 0) { Diario.scrivi("sottofondo: audio non disponibile"); break }
        }
        t.release()
    }

    fun chiudi() { synchronized(attesa) { viva = false; attesa.notify() }; filo.join(300) }

    companion object {
        const val FREQUENZA = 22050
        private const val BASE = 196f             // sol: più giù la cassa del telefono non arriva
        const val MASSIMO = .035f
        private val SENO = FloatArray(1024) { sin(it * 2 * PI / 1024).toFloat() }
        private fun seno(f: Float) = SENO[(abs(f) * 1024).toInt() and 1023]
        val TINTE = mapOf(
            Umore.NORMALE to Tinta(floatArrayOf(1f, 1.5f, 2f, 2.25f), .15f, .6f, .18f),              // aperto, sereno
            Umore.CONTENTO to Tinta(floatArrayOf(1f, 1.26f, 1.5f, 2.25f), .3f, .75f, .3f),           // maggiore
            Umore.RIDE to Tinta(floatArrayOf(1.26f, 1.5f, 2f, 2.52f), .5f, .9f, 2.2f),               // maggiore, più in alto, saltella
            Umore.CURIOSO to Tinta(floatArrayOf(1f, 1.41f, 1.89f, 2.25f), .35f, .7f, .5f),           // sospeso: «chissà»
            Umore.SORPRESO to Tinta(floatArrayOf(1.33f, 2f, 2.67f, 3f), .6f, 1f, 3f),                // in alto, teso
            Umore.DISPIACIUTO to Tinta(floatArrayOf(1f, 1.19f, 1.5f, 1.78f), .05f, .55f, .12f),      // minore, scuro, lento
            Umore.PENSOSO to Tinta(floatArrayOf(1f, 1.5f, 1.78f, 2.38f), .2f, .8f, .8f),             // pulsa come se calcolasse
            Umore.ATTENTO to Tinta(floatArrayOf(1f, 1.5f, 2f, 2.25f), .1f, 0f, .2f),                 // ascolta: silenzio
            Umore.FURBO to Tinta(floatArrayOf(1f, 1.19f, 1.41f, 2f), .4f, .6f, .6f),                 // combina qualcosa
            Umore.ARRABBIATO to Tinta(floatArrayOf(1f, 1.06f, 1.41f, 1.5f), .5f, .8f, 1.6f),          // stretto, ruvido
            Umore.TENEREZZA to Tinta(floatArrayOf(1f, 1.26f, 1.5f, 1.89f), .08f, .6f, .14f),         // maggiore, morbido
            Umore.PREOCCUPATO to Tinta(floatArrayOf(1f, 1.19f, 1.41f, 1.68f), .25f, .7f, 1.2f),      // sospeso e inquieto
            Umore.FIERO to Tinta(floatArrayOf(1f, 1.5f, 2f, 2.52f), .4f, .85f, .4f),                 // aperto, in alto
            Umore.IMBARAZZATO to Tinta(floatArrayOf(1f, 1.19f, 1.5f, 2.25f), .1f, .5f, .5f),
            Umore.CONFUSO to Tinta(floatArrayOf(1f, 1.41f, 1.68f, 2.38f), .3f, .65f, .7f),
            Umore.AFFETTO to Tinta(floatArrayOf(1f, 1.26f, 1.5f, 1.89f), .15f, .75f, 1f),            // maggiore, batte come un cuore
            Umore.ASSONNATO to Tinta(floatArrayOf(1f, 1.12f, 1.5f, 1.5f), .03f, .4f, .1f),
            Umore.DORME to Tinta(floatArrayOf(1f, 1.12f, 1.5f, 1.5f), .03f, 0f, .1f))
    }
}
