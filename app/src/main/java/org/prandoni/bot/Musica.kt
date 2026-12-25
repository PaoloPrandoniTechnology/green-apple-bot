package org.prandoni.bot

/** Gli ultimi secondi del microfono, solo in memoria: servono a riconoscere una canzone. Ascolta un thread solo, li può chiedere chiunque. */
class Musica {
    private val giro = ShortArray(Rumori.HZ * SECONDI); private var scritti = 0L
    @Synchronized fun ricomincia() { scritti = 0 }
    @Synchronized fun sente(b: ByteArray, n: Int) {
        for (i in 0 until n / 2) giro[((scritti + i) % giro.size).toInt()] = ((b[2 * i].toInt() and 255) or (b[2 * i + 1].toInt() shl 8)).toShort()
        scritti += n / 2
    }
    /** Al massimo dodici secondi, quanti ne guarda Shazam; null se ce ne sono meno di [minimo]. */
    @Synchronized fun ultimi(minimo: Int = SECONDI): ByteArray? {
        val n = minOf(scritti, giro.size.toLong()).toInt(); if (n < minimo * Rumori.HZ) return null
        return Logica.wav(ShortArray(n) { giro[((scritti - n + it) % giro.size).toInt()] }, Rumori.HZ)
    }
    companion object { const val SECONDI = 12 }
}

/** Decide dai voti di YAMNet se nella stanza suona della musica. Da lontano ogni voto è incerto (0,2-0,5): conta la maggior parte di dodici secondi. */
class Suona {
    private val voti = ArrayDeque<Triple<Long, Boolean, Boolean>>()          // quando, musica, parlato
    /** [ora] in millisecondi. */
    fun sente(v: FloatArray, ora: Long): Boolean {
        voti.add(Triple(ora, v[132] >= .15f, v[0] >= .5f)); while (ora - voti.first().first > Musica.SECONDI * 1000L) voti.removeFirst()
        return voti.size >= 10 && ora - voti.first().first > 9000 && voti.count { it.second } >= voti.size * .6 && voti.count { it.third } <= voti.size * .3          // se qualcuno parla non si manda niente
    }
}

/** Ogni quanto chiedere da solo che canzone è: Shazam rifiuta chi domanda troppo in fretta, e chi non sa non lo saprà fra un minuto. */
class Pazienza {
    private var aVuoto = 0
    /** Secondi da aspettare dopo questa risposta. */
    fun dopo(stato: String): Int = when (stato) {
        "forse" -> { aVuoto = 0; 40 }          // la stessa due volte, a 35 secondi: vedi RIPROVA in musica.py
        "salvata" -> { aVuoto = 0; 150 }
        "ignota" -> minOf(60 shl minOf(aVuoto++, 4), 600)
        else -> 600          // guasto, o Shazam non vuole più rispondere
    }
}
