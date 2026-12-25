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
    private var sveglia: AudioTrack? = traccia(SVEGLIA); private var nanna: AudioTrack? = traccia(NANNA)          // finché Home Assistant non dice quali
    /** Quali si usano: un nome di [LISTA]. Un altro nome, come «Nessuno», vuol dire silenzio. */
    var quale = "" to ""
        set(v) {
            if (v.first != field.first) { sveglia?.release(); sveglia = LISTA[v.first]?.let { traccia(it.first) } }
            if (v.second != field.second) { nanna?.release(); nanna = LISTA[v.second]?.let { traccia(it.second) } }
            field = v
        }
    /** Quello di quando pensa: un nome di [PENSIERI]. */
    var pensoso = ""
        set(v) { if (v != field) { pensiero?.release(); pensiero = PENSIERI[v]?.let(::giro) }; field = v }
    private var pensiero: AudioTrack? = giro(PENSIERI.getValue("Pulsazione"))
    private fun giro(versi: Array<FloatArray>) = traccia(versi).apply { setLoopPoints(0, bufferSizeInFrames, -1) }

    /** Falso se non c'è niente da suonare. */
    fun sveglia() = sveglia?.let(::suona) != null
    fun nanna() = nanna?.let(::suona) != null
    private val allarme = traccia(ALLARME)
    /** Timer scaduto. Restituisce quanto dura, in millisecondi. */
    fun allarme(): Long { suona(allarme); return allarme.bufferSizeInFrames * 1000L / FREQUENZA }
    /** Continua finché non arriva la risposta. */
    fun pensa(si: Boolean): Boolean { val t = pensiero ?: return false; if (si) suona(t) else if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.pause(); return true }
    fun zitto() { for (t in listOfNotNull(sveglia, nanna, allarme)) if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.pause() }
    private fun suona(t: AudioTrack) { t.pause(); t.playbackHeadPosition = 0; t.play() }
    fun chiudi() { sveglia?.release(); nanna?.release(); pensiero?.release(); allarme.release() }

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
        /** Il suono del risveglio e quello della nanna di ogni nome che si sceglie in plancia (`input_select.bot_suono_…` in bot.yaml: stessi nomi). */
        val LISTA = mapOf(
            "Energia" to (SVEGLIA to NANNA),
            // due bolle che salgono; all'incontrario affondano
            "Goccia" to (arrayOf(floatArrayOf(300f, 900f, 0f, .1f, .6f, 0f, 0f), floatArrayOf(480f, 1400f, .14f, .12f, .5f, 0f, 0f), floatArrayOf(170f, 200f, 0f, .32f, .4f, 0f, 0f)) to
                arrayOf(floatArrayOf(1200f, 420f, 0f, .13f, .5f, 0f, 0f), floatArrayOf(700f, 210f, .16f, .2f, .6f, 0f, 0f), floatArrayOf(150f, 85f, .16f, .32f, .5f, 0f, 0f))),
            // un soffio solo, largo, che passa
            "Scia" to (arrayOf(floatArrayOf(140f, 520f, 0f, .44f, .6f, 0f, 8f), floatArrayOf(211f, 784f, .02f, .42f, .35f, 0f, 7f)) to
                arrayOf(floatArrayOf(520f, 130f, 0f, .48f, .6f, 8f, 0f), floatArrayOf(784f, 196f, 0f, .42f, .3f, 7f, 0f))),
            // il cuore che riparte, o che rallenta
            "Battito" to (arrayOf(floatArrayOf(130f, 80f, 0f, .11f, .9f, 0f, 0f), floatArrayOf(160f, 95f, .16f, .13f, .9f, 0f, 0f), floatArrayOf(330f, 590f, .24f, .24f, .4f, 8f, 4f)) to
                arrayOf(floatArrayOf(440f, 290f, 0f, .2f, .35f, 4f, 8f), floatArrayOf(145f, 90f, .14f, .13f, .85f, 0f, 0f), floatArrayOf(115f, 62f, .33f, .19f, .9f, 0f, 0f))),
            // un impulso profondo che si allarga nell'eco
            "Sonar" to (arrayOf(floatArrayOf(560f, 640f, 0f, .4f, .55f, 3f, 1f), floatArrayOf(280f, 322f, 0f, .34f, .5f, 3f, 1f), floatArrayOf(90f, 70f, 0f, .08f, .6f, 0f, 0f)) to
                arrayOf(floatArrayOf(430f, 370f, 0f, .46f, .5f, 1f, 3f), floatArrayOf(216f, 180f, 0f, .5f, .55f, 1f, 3f))),
            // chiacchiera da robottino: tre versi veloci, contenti o assonnati
            "Cinguettio" to (arrayOf(floatArrayOf(620f, 1150f, 0f, .08f, .5f, 20f, 30f), floatArrayOf(1000f, 720f, .1f, .07f, .45f, 0f, 0f), floatArrayOf(780f, 1500f, .19f, .16f, .5f, 25f, 40f)) to
                arrayOf(floatArrayOf(1150f, 720f, 0f, .09f, .45f, 0f, 0f), floatArrayOf(820f, 560f, .12f, .11f, .45f, 0f, 0f), floatArrayOf(600f, 230f, .26f, .26f, .55f, 30f, 8f))))
        /** Mentre pensa si ripetono ogni 2-3 secondi (`input_select.bot_suono_pensiero` in bot.yaml: stessi nomi). Tutti bassi: i bip acuti sono stati provati e tolti. */
        val PENSIERI = mapOf(
            // un solo suono che sale appena
            "Pulsazione" to arrayOf(floatArrayOf(196f, 233f, 0f, 1.6f, .13f, 5f, 5f)),
            // inspira ed espira
            "Respiro" to arrayOf(floatArrayOf(131f, 175f, 0f, 1.3f, .13f, 0f, 2f), floatArrayOf(175f, 131f, 1.2f, 1.4f, .11f, 2f, 0f)),
            // due colpi morbidi, poi una pausa (l'ultima riga è muta: allunga il giro)
            "Cuore" to arrayOf(floatArrayOf(150f, 110f, 0f, .22f, .16f, 0f, 0f), floatArrayOf(135f, 98f, .3f, .26f, .13f, 0f, 0f), floatArrayOf(100f, 100f, 0f, 1.6f, 0f, 0f, 0f)),
            // tre passi in salita, come i tre puntini negli occhi
            "Passi" to arrayOf(floatArrayOf(147f, 150f, 0f, .34f, .13f, 0f, 0f), floatArrayOf(175f, 178f, .4f, .34f, .13f, 0f, 0f), floatArrayOf(208f, 212f, .8f, .42f, .13f, 0f, 0f), floatArrayOf(100f, 100f, 0f, 1.7f, 0f, 0f, 0f)))
        /** Timer scaduto: due chiamate di tre versi che salgono, due voci appena scordate. Più forte degli altri: deve arrivare in un'altra stanza. */
        val ALLARME = (0..1).flatMap { g -> listOf(Triple(523f, 784f, 0f), Triple(587f, 880f, .22f), Triple(784f, 1397f, .44f)).flatMap { (da, a, q) ->
            val dura = if (q == .44f) .38f else .16f
            listOf(floatArrayOf(da, a, g * 1.15f + q, dura, 2.2f, 0f, 9f), floatArrayOf(da * 1.006f, a * 1.006f, g * 1.15f + q, dura, 1.5f, 0f, 7f)) } }.toTypedArray()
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
            return ShortArray(e.size) { (e[it] * VOLUME * 32767).toInt().coerceIn(-32767, 32767).toShort() }
        }
    }
}
