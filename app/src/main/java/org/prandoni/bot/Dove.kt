package org.prandoni.bot

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * In che stanza è. Tre indizi: gliel'hanno detto, la lampada che si accende lo illumina, riconosce quello che vede.
 * Niente Android dentro, così si prova sul PC. Gli orari sono in millisecondi, sempre crescenti. Studio: docs/ricerche/stanza.md
 */
class Dove {
    var stanza = ""; private set
    /** Dove nella stanza, con le parole di chi gliel'ha detto: «sulla mensola». */
    var punto = ""; private set
    /** «detto», «luce», «vista», «ricordo» (era lì prima di spegnersi) o "" se non lo sa. */
    var come = ""; private set
    /** Dov'era prima che lo spostassero: non si dimentica, si riparte da lì. */
    private var prima = ""
    /** La vista da sola non basta: due stanze possono somigliarsi. */
    val sicuro get() = stanza.isNotEmpty() && (come == "detto" || come == "luce" && (voti[stanza] ?: 0) >= 2)

    private class Posto(val stanza: String, val punto: String, val impronta: FloatArray)
    private class Cambio(val lampada: String, val stanza: String, val accesa: Boolean, val quando: Long)
    private val voti = HashMap<String, Int>()
    private val resa = HashMap<String, Float>()          // lampada → quanti lux gli porta qui
    private val posti = ArrayList<Posto>()
    private val lux = ArrayDeque<Pair<Long, Float>>(); private val cambi = ArrayList<Cambio>()
    val postiNoti get() = posti.size
    /** L'ultimo confronto, per il diario. */
    var misura = ""

    fun lux(v: Float, ora: Long) { lux.addLast(ora to v); while (lux.size > 2 && lux[1].first < ora - 10_000) lux.removeFirst() }
    /** Il sensore parla solo quando la luce cambia: vale l'ultimo valore di allora. */
    private fun luce(t: Long) = (lux.lastOrNull { it.first <= t } ?: lux.firstOrNull())?.second

    /** Schermo spento: il sensore di luce tace, e un valore vecchio farebbe credere che le lampade non arrivino più. */
    fun buio() { lux.clear(); cambi.clear() }

    fun lampada(id: String, dove: String, accesa: Boolean, ora: Long) { cambi.add(Cambio(id, dove, accesa, ora)) }

    /** Ogni secondo: confronta le lampade cambiate con quello che ha sentito il sensore. Vero se ha cambiato idea. */
    fun conta(ora: Long): Boolean {
        val primo = cambi.firstOrNull() ?: return false
        if (ora - primo.quando < 4000) return false
        val gruppo = cambi.filter { it.quando - primo.quando < 2500 }; cambi.removeAll(gruppo)
        val s = primo.stanza
        if (gruppo.any { it.stanza != s || it.accesa != primo.accesa }) return false          // due stanze insieme: non si può sapere quale
        val a = luce(primo.quando - 1200) ?: return false; val b = luce(gruppo.last().quando + 1500) ?: return false
        val salto = if (primo.accesa) b - a else a - b
        misura = "da ${a.toInt()} a ${b.toInt()} lux"
        val stava = stanza; val era = sicuro
        if (salto >= 3 && max(a, b) / max(1f, min(a, b)) >= 1.15f) {          // misurato il 25/12/2026: una seconda lampada porta da 20 a 24 lux
            if (s != stanza && stanza.isNotEmpty() && salto < (resa.values.maxOrNull() ?: 0f) / 2) return false          // un po' di luce che passa dalla porta
            if (gruppo.size == 1) resa[primo.lampada] = resa[primo.lampada]?.let { (it + salto) / 2 } ?: salto
            voti[s] = min(5, (voti[s] ?: 0) + 1); voti.keys.toList().forEach { if (it != s) voti[it] = voti[it]!! - 1 }
            // quello che gli hanno detto vale più di due lampade: la luce passa anche dalle porte
            if (s != stanza && (stanza.isEmpty() || come == "vista" || come == "ricordo" || voti[s]!! >= (if (come == "detto") 3 else 2))) { stanza = s; punto = ""; come = "luce" }
            else if (s == stanza && (come == "vista" || come == "ricordo")) come = "luce"
        } else if (salto < 1 && min(a, b) < 30 && s == stanza && gruppo.any { (resa[it.lampada] ?: 0f) >= 5 }) {
            // una lampada che qui lo illuminava non arriva più: l'hanno spostato piano, senza che se ne accorgesse
            mosso()
        }
        return stanza != stava || sicuro != era
    }

    /** La lampada di questa stanza che lo illumina di più, "" se non ne ha ancora misurata una. */
    fun migliore() = resa.maxByOrNull { it.value }?.key.orEmpty()

    /** L'hanno preso in mano: può essere ovunque. */
    fun mosso() { if (stanza.isNotEmpty()) prima = stanza; stanza = ""; punto = ""; come = ""; voti.clear(); resa.clear(); cambi.clear() }

    fun detto(s: String, p: String) {
        if (s != stanza) { voti.clear(); resa.clear() }
        stanza = s; punto = p; come = "detto"; voti[s] = 3
    }

    /** Quello che vede quando intorno è tutto fermo: se sa dov'è lo impara, se non lo sa lo cerca. Vero se ha cambiato idea. */
    fun guarda(impronta: FloatArray): Boolean {
        if (sicuro) {
            if (posti.none { it.stanza == stanza && it.punto == punto && Logica.simili(it.impronta, impronta) > .9f }) {
                posti.add(Posto(stanza, punto, impronta))
                posti.filter { it.stanza == stanza }.let { if (it.size > 12) posti.remove(it.first()) }
            }
            return false
        }
        val per = posti.groupBy { it.stanza }.mapValues { (_, l) -> l.maxOf { Logica.simili(it.impronta, impronta) } }.entries.sortedByDescending { it.value }
        val primo = per.firstOrNull() ?: return false
        misura = "somiglianza " + per.joinToString { "%.2f".format(java.util.Locale.US, it.value) }
        if (primo.value < SOMIGLIA || per.size > 1 && primo.value - per[1].value < .1f) return false
        if (primo.key == stanza && come != "ricordo") return false
        if (primo.key != stanza) { voti.clear(); resa.clear() }          // credeva di essere altrove
        stanza = primo.key; punto = posti.filter { it.stanza == stanza }.maxByOrNull { Logica.simili(it.impronta, impronta) }!!.punto; come = "vista"
        return true
    }

    fun nota(nomeLampada: String) = when {
        stanza.isEmpty() -> if (prima.isEmpty()) "non sai in che stanza sei" else "ti hanno spostato e non hai ancora capito in che stanza sei; prima eri in questa: $prima"
        !sicuro -> "credi di essere in questa stanza, ma non ne sei certo: $stanza" + when (come) { "vista" -> " (ti sembra di riconoscere quello che vedi)"; "luce" -> " (una sua lampada ti ha illuminato)"; else -> " (eri lì prima di spegnerti)" }
        else -> "la stanza in cui ti trovi: $stanza" + (if (punto.isEmpty()) "" else ", $punto") + (if (come == "detto") " (te l'hanno detto)" else " (l'hai capito dalle lampade che ti illuminano)") +
            if (nomeLampada.isEmpty()) "" else "; la luce che ti arriva più forte: $nomeLampada"
    }

    fun json(orologio: Long): String = JSONObject().put("quando", orologio).put("prima", prima).put("stanza", stanza).put("punto", punto).put("come", come).put("voti", JSONObject(voti as Map<*, *>)).put("resa", JSONObject(resa.mapValues { it.value.toDouble() }))
        .put("posti", JSONArray(posti.map { p -> JSONObject().put("s", p.stanza).put("p", p.punto).put("i", JSONArray(p.impronta.map { (it * 1000).toInt() })) })).toString()

    /** Spento per più di dieci minuti può essere stato spostato: tiene l'idea, ma la ricontrolla. */
    fun leggi(testo: String, orologio: Long) {
        val j = JSONObject(testo)
        j.getJSONArray("posti").let { l -> for (i in 0 until l.length()) l.getJSONObject(i).let { p -> val a = p.getJSONArray("i"); posti.add(Posto(p.getString("s"), p.getString("p"), FloatArray(a.length()) { a.getInt(it) / 1000f })) } }
        stanza = j.getString("stanza"); punto = j.getString("punto"); come = j.getString("come"); prima = j.optString("prima")
        if (orologio - j.getLong("quando") !in 0..600_000) { if (stanza.isNotEmpty()) come = "ricordo"; return }
        j.getJSONObject("voti").let { v -> v.keys().forEach { voti[it] = v.getInt(it) } }
        j.getJSONObject("resa").let { v -> v.keys().forEach { resa[it] = v.getDouble(it).toFloat() } }
    }

    companion object {
        const val SOMIGLIA = .6f          // misure in docs/ricerche/stanza.md

        /** Da che parte vanno i bordi in ogni zona dell'immagine: non dipende da quanta luce c'è, e da questi numeri la stanza non si può ridisegnare. */
        fun impronta(g: IntArray, colonne: Int): FloatArray {
            val righe = g.size / colonne; val r = FloatArray(8 * 6 * 8)
            for (y in 1 until righe - 1) for (x in 1 until colonne - 1) {
                val i = y * colonne + x; val dx = (g[i + 1] - g[i - 1]).toFloat(); val dy = (g[i + colonne] - g[i - colonne]).toFloat(); val f = hypot(dx, dy)
                if (f < 6) continue          // rumore
                val verso = (((atan2(dy, dx) + PI) / PI * 8).toInt()) % 8
                r[(y * 6 / righe * 8 + x * 8 / colonne) * 8 + verso] += sqrt(f)
            }
            for (c in 0 until 48) {          // ogni zona conta uguale, e conta com'è diversa dalla media: se no si somiglia tutto
                val da = c * 8; var m = 0f; for (k in 0 until 8) m += r[da + k] / 8
                var n = 0f; for (k in 0 until 8) { r[da + k] -= m; n += r[da + k] * r[da + k] }
                val q = sqrt(n) + 10; for (k in 0 until 8) r[da + k] /= q
            }
            return r
        }

        /** «Adesso sei in cucina, sulla mensola» → stanza e punto. [stanze]: nome e altri modi di dirla. Null se non parla di questo. */
        fun detta(testo: String, stanze: Map<String, List<String>>, ora: String): Pair<String, String>? {
            val t = testo.trim().trimEnd('.', '!').lowercase()
            if ('?' in t || t.split(' ').size > 14) return null
            val m = Regex("^(?:(?:guarda|che|allora|ok|no|sì|adesso|ora|bene|ti dico|sappi|ricordati|ricorda)[, ]+)*(?:tu )?(sei|ti trovi|ti ho (?:messo|spostato|portato|appoggiato)|ti abbiamo (?:messo|spostato|portato)) (?:adesso |ora |qui |qua )?(.+)$").find(t) ?: return null
            val resto = m.groupValues[2]
            val s = stanze.entries.flatMap { (n, altri) -> (altri + n).map { n to it.lowercase() } }.sortedByDescending { it.second.length }
                .firstOrNull { Regex("\\b(?:in|nel|nella|nello|dentro|nell')\\s?(?:la |il |lo |l')?${Regex.escape(it.second)}(?!\\p{L})").containsMatchIn(resto) }?.first
            val p = Regex("\\b(?:sul|sulla|sullo|sull'|sopra|vicino|accanto|davanti|dietro|sotto|di fianco)(?:\\s|(?<='))(?:(?! in | nel| dentro |,).)+").find(resto)?.value?.trim()?.takeIf { it.split(' ').size <= 6 }.orEmpty()
            if (s != null) return s to p
            return if (p.isNotEmpty() && ora.isNotEmpty() && m.groupValues[1] != "sei") ora to p else null
        }
    }
}
