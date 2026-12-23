package org.prandoni.bot

import kotlin.math.sqrt

enum class Mossa { URTO, SOLLEVATO, SCOSSO }

/** Capisce dall'accelerometro cosa gli stanno facendo: un colpo secco, qualcuno che lo prende in mano, qualcuno che lo scuote. */
class Scossa {
    private val g = FloatArray(3); private var prima = 0L        // gravità: la parte lenta del segnale
    private var inizio = 0L; private var ultimo = 0L; private var picco = 0f
    private val verso = FloatArray(3); private var inversioni = 0
    private var detta: Mossa? = null

    /** Accelerazione in m/s² e ora in millisecondi; torna la mossa appena la riconosce, una volta sola per movimento. */
    fun senti(x: Float, y: Float, z: Float, ora: Long): Mossa? {
        val a = floatArrayOf(x, y, z)
        if (prima == 0L || ora - prima > 1000) { a.copyInto(g); prima = ora; inizio = 0L; return null }
        val k = ((ora - prima) / 400f).coerceAtMost(1f); prima = ora
        for (i in 0..2) { g[i] += (a[i] - g[i]) * k; a[i] -= g[i] }
        val forza = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])
        if (forza > MOSSO) {
            if (inizio == 0L) { inizio = ora; picco = 0f; inversioni = 0; detta = null; verso.fill(0f) }
            ultimo = ora; picco = maxOf(picco, forza)
            // avanti e indietro con forza: lo stanno scuotendo
            if (forza > SCOSSO) { if (a[0] * verso[0] + a[1] * verso[1] + a[2] * verso[2] < 0) inversioni++; a.copyInto(verso) }
        }
        if (inizio == 0L) return null
        val m = when {
            inversioni >= 4 && ora - inizio > 500 -> Mossa.SCOSSO
            ultimo - inizio > 900 -> Mossa.SOLLEVATO
            ora - ultimo > 250 && picco > COLPO -> Mossa.URTO
            else -> null
        }
        if (ora - ultimo > 250) inizio = 0L
        if (m == null || detta != null && m <= detta!!) return null
        detta = m
        return m
    }

    private companion object { const val MOSSO = .5f; const val COLPO = 1.5f; const val SCOSSO = 5f }
}
