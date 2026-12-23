package org.prandoni.bot

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** La vocina del robot, fatta dal codice: energia che sale quando si accende, che si scarica quando si addormenta. */
class Suoni {
    private val sveglia by lazy { traccia(SVEGLIA) }
    private val nanna by lazy { traccia(NANNA) }
    private val pensiero by lazy { traccia(PENSIERO).apply { setLoopPoints(0, bufferSizeInFrames, -1) } }

    fun sveglia() = suona(sveglia)
    fun nanna() = suona(nanna)
    /** Continua finché non arriva la risposta. */
    fun pensa(si: Boolean) { if (si) suona(pensiero) else if (pensiero.playState == AudioTrack.PLAYSTATE_PLAYING) pensiero.pause() }
    fun zitto() { for (t in listOf(sveglia, nanna)) if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.pause() }
    private fun suona(t: AudioTrack) { t.pause(); t.playbackHeadPosition = 0; t.play() }
    fun chiudi() { sveglia.release(); nanna.release(); pensiero.release() }

    private fun traccia(versi: Array<FloatArray>): AudioTrack {
        val s = onda(versi)
        return AudioTrack.Builder().setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(s.size * 2)
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setSampleRate(FREQUENZA).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .build().apply { write(s, 0, s.size) }
    }

    companion object {
        const val FREQUENZA = 44100
        // per ogni verso: altezza all'inizio e alla fine (Hz), quando parte e quanto dura (s), forza, tremolio all'inizio e alla fine (al secondo)
        // corti e d'impatto: un colpo, l'energia che schizza in su (due voci appena scordate, più larghe di una sola), un «dìp» secco: acceso
        val SVEGLIA = arrayOf(floatArrayOf(330f, 150f, 0f, .1f, .7f, 0f, 0f), floatArrayOf(110f, 660f, .03f, .26f, .7f, 6f, 16f), floatArrayOf(111f, 665f, .03f, .26f, .55f, 5f, 13f),
            floatArrayOf(1318f, 1330f, .26f, .13f, .45f, 0f, 0f))
        // il contrario: l'energia cade di colpo e si chiude con un tonfo morbido: spento
        val NANNA = arrayOf(floatArrayOf(880f, 860f, 0f, .07f, .35f, 0f, 0f), floatArrayOf(620f, 90f, .04f, .38f, .7f, 16f, 4f), floatArrayOf(625f, 91f, .04f, .38f, .55f, 13f, 3f),
            floatArrayOf(240f, 90f, .36f, .16f, .7f, 0f, 0f))
        // sta pensando: un solo suono basso che sale appena e si ripete ogni 2 secondi. Niente bip acuti: provati e tolti
        val PENSIERO = arrayOf(floatArrayOf(196f, 233f, 0f, 1.6f, .13f, 5f, 5f))
        private val ECO = arrayOf(.105f to .34f, .21f to .15f, .33f to .06f)
        private const val VOLUME = .16f

        fun onda(versi: Array<FloatArray>): ShortArray {
            val s = FloatArray((versi.maxOf { it[2] + it[3] } * FREQUENZA).toInt() + 1)
            for (v in versi) {
                val da = (v[2] * FREQUENZA).toInt(); val n = (v[3] * FREQUENZA).toInt(); var fase = 0.0; var trema = 0.0
                for (i in 0 until n) {
                    val q = i / n.toFloat(); val scivola = q * q * (3 - 2 * q)
                    trema += 2 * PI * (v[5] + (v[6] - v[5]) * q) / FREQUENZA
                    // si scivola per intervalli, come una voce, non per Hz
                    fase += 2 * PI * v[0] * (v[1] / v[0]).toDouble().pow(scivola.toDouble()) * (1 + .018 * sin(trema)) / FREQUENZA
                    val sale = (i / (minOf(.04f, v[3] * .1f) * FREQUENZA)).coerceAtMost(1f); val scende = ((n - i) / (.45f * n)).coerceAtMost(1f)
                    val forma = (.5f - .5f * cos(PI.toFloat() * sale)) * (.5f - .5f * cos(PI.toFloat() * scende)) * (1 + .12f * sin(trema).toFloat())
                    // un'onda che ne piega un'altra: il timbro elettronico, che si addolcisce alla fine
                    s[da + i] += v[4] * forma * sin(fase + (1.1 - .7 * q) * sin(fase * 2)).toFloat()
                }
            }
            val e = s.copyOf(s.size + (ECO.last().first * FREQUENZA).toInt())
            for ((ritardo, forza) in ECO) { val d = (ritardo * FREQUENZA).toInt(); for (i in s.indices) e[i + d] += s[i] * forza }
            return ShortArray(e.size) { (e[it] * VOLUME * 32767).toInt().toShort() }
        }
    }
}
