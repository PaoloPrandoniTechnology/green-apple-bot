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
    @Volatile private var ultimaMusica = NIENTE; @Volatile private var ultimaVoce = NIENTE
    /** C'è musica, e nell'ultimo secondo e mezzo nessuno ha parlato: quello che si sente è la canzone. Vale ancora un po' anche se non può ascoltare, per esempio subito dopo aver parlato lui. */
    fun soloMusica(ora: Long) = ora - ultimaMusica < 20_000 && ora - ultimaVoce > 1500
    /** Da quanti millisecondi nessuno parla. */
    fun silenzio(ora: Long) = ora - ultimaVoce
    /** [ora] in millisecondi. */
    fun sente(v: FloatArray, ora: Long): Boolean {
        if (v[0] >= PARLATO) ultimaVoce = ora
        voti.add(Triple(ora, v[132] >= .15f, v[0] >= .5f)); while (ora - voti.first().first > Musica.SECONDI * 1000L) voti.removeFirst()
        if (voti.count { it.second } >= maxOf(3.0, voti.size * .25)) ultimaMusica = ora          // qui basta il sospetto: conferma la voce
        return voti.size >= 10 && ora - voti.first().first > 9000 && voti.count { it.second } >= voti.size * .6 && voti.count { it.third } <= voti.size * .3          // se qualcuno parla non si manda niente
    }
    /** [PARLATO] misurato su dodici brani e dieci frasi (docs/ricerche/musica.md): cantanti e rapper ci arrivano nel 2% dei casi, una frase appena più forte della musica nel 98%. */
    private companion object { const val PARLATO = .2f; const val NIENTE = -1_000_000L }
}

/** Le canzoni nuove che ha segnato da solo e non ha ancora detto a nessuno. */
class DaDire {
    private val brani = ArrayDeque<Triple<Long, String, String>>()          // quando, titolo, artista
    fun nuova(titolo: String, artista: String, ora: Long) { brani.add(Triple(ora, titolo, artista)); if (brani.size > 2) brani.removeFirst() }
    /** Che cosa dire adesso, o null. Aspetta che nessuno parli da un po', né le persone ([silenzio]) né lui ([zitto]), in millisecondi. Dopo mezz'ora non interessa più: resta nella scheda. */
    fun adesso(ora: Long, silenzio: Long, zitto: Long): String? {
        brani.removeAll { ora - it.first > 30 * 60_000 }
        if (brani.isEmpty() || silenzio < 8000 || zitto < 20_000) return null
        return Logica.nuove(brani.map { it.second to it.third }, ora - brani.last().first < 120_000).also { brani.clear() }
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
