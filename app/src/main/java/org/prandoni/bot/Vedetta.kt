package org.prandoni.bot

/** Una cosa successa mentre faceva la guardia. [importanza]: 1 resta un mese, 2 un anno, 3 per sempre. */
class Evento(val tipo: String, val testo: String, val importanza: Int, val chi: String = "", val foto: ByteArray? = null, val wav: ByteArray? = null,
             /** Per i suoni: numero nell'elenco, se ne è certo, e l'impronta da cui può imparare. */
             val suono: Int = 0, val sicuro: Boolean = true, val impronta: ByteArray? = null,
             /** Non è un fatto nuovo: è il nome di chi, un attimo fa, era solo «qualcuno». */
             val corregge: Boolean = false)

/**
 * Come sono vestite oggi le persone di casa: si impara quando il viso dice chi è, e serve quando il viso non si vede. Solo colori, solo in memoria, per poche ore.
 * Vale per gli eventi e basta: per i ricordi e per le operazioni delicate serve il viso o la voce.
 */
class Vestiti {
    private val visti = HashMap<String, ArrayDeque<Pair<Long, FloatArray>>>()
    fun impara(nome: String, colori: FloatArray, ora: Long) { visti.getOrPut(nome) { ArrayDeque() }.let { it.add(ora to colori); if (it.size > 6) it.removeFirst() } }
    fun dimentica(nome: String) { visti.remove(nome) }
    /** Chi è vestito così, null se non si capisce. Il nero e il grigio li portano tutti: valgono solo se l'ha appena visto. */
    fun chi(colori: FloatArray, ora: Long): String? {
        val neutro = (0..3).sumOf { (colori[it] * colori[it]).toDouble() } > .7
        val l = visti.mapNotNull { (n, v) -> v.filter { ora - it.first < (if (neutro) 20 else 240) * 60_000L }.maxOfOrNull { Logica.simili(colori, it.second) }?.let { n to it } }.sortedByDescending { it.second }
        return l.firstOrNull()?.takeIf { it.second >= (if (neutro) .95f else .88f) && it.second - (l.getOrNull(1)?.second ?: 0f) >= .06f }?.first
    }
}

/**
 * Decide che cosa, di quello che vede e sente, vale un ricordo. Chi resta davanti è un evento solo, non uno ogni due secondi.
 * Niente Android qui dentro: i tempi arrivano da fuori, così si prova con LogicaTest.
 */
class Vedetta(private val segnala: (Evento) -> Unit) {
    /** In casa non c'è nessuno: le stesse cose pesano di più. */
    var vuota = false
    private val visti = HashMap<String, Long>()          // nome, "" = sconosciuto, "?" = non si sa chi → ultima volta
    private val sentiti = HashMap<String, Long>()
    private val soliti = HashMap<Int, Long>()             // cose che ci sono sempre; vuoto = non ha ancora guardato la stanza
    private var forse = emptySet<Int>()
    private var diFila = 0
    private var aperta = 0L; private var meglio = 0f; private var foto: ByteArray? = null

    private var viso: String? = null; private var visoQuando = 0L          // un viso solo, ma molto somigliante: basta per un evento
    private var addosso: String? = null                                     // chi sembra dai vestiti
    private var dubbio = -60_000L                                             // quando ha segnato «qualcuno»

    /** C'è qualcuno da segnare e non sa chi è: vale la pena di guardare subito il viso. */
    val chiSara get() = aperta != 0L
    fun riconosciuto(ora: Long, nome: String) { viso = nome; visoQuando = ora; chiudi(ora, nome) }

    /** C'è qualcuno ma non l'ha ancora segnato. */
    val guardaMeglio get() = aperta != 0L || diFila < 2

    private fun peso(base: Int) = if (vuota) minOf(3, base + 1) else base
    private fun fresco(m: Map<String, Long>, k: String, ora: Long, minuti: Int) = m[k]?.let { ora - it < minuti * 60_000L } == true

    /** Un'occhiata dopo un movimento. [persona] = quanto è sicuro che ce ne sia una, [chi] come in MainActivity: null non lo so, "" sconosciuto. */
    fun guarda(ora: Long, persona: Float, chi: String?, scatto: ByteArray?, vestito: String? = null) {
        if (persona < .5f) { diFila = 0; return }
        if (++diFila < 2) { meglio = 0f; if (aperta == 0L) { foto = null; addosso = null } }
        if (vestito != null) addosso = vestito
        if (persona > meglio) { meglio = persona; foto = scatto }
        if (diFila >= 2 && aperta == 0L) aperta = ora
        chiudi(ora, chi)
    }

    /** Aspetta qualche secondo prima di dire «qualcuno»: magari intanto lo riconosce. */
    fun chiudi(ora: Long, davanti: String?) {
        val chi = davanti ?: viso?.takeIf { ora - visoQuando < 15_000 }
        // riconosciuto un attimo dopo: il «qualcuno» di prima era lui
        if (!chi.isNullOrEmpty() && ora - dubbio < 20_000) { dubbio = -60_000L; aperta = 0L; visti[chi] = ora; return segnala(Evento("persona", "ho visto $chi", 1, chi, corregge = true)) }
        if (aperta == 0L || chi == null && ora - aperta < 8000) return
        val forse = addosso.takeIf { chi == null }
        val k = chi ?: forse ?: "?"
        val gia = if (k == "?") visti.keys.any { fresco(visti, it, ora, 10) } else fresco(visti, k, ora, 10)
        visti[k] = ora; aperta = 0L
        if (gia) return
        if (chi == null) dubbio = ora
        // dai vestiti è solo un'impressione: pesa come uno che non si sa chi sia
        if (forse != null) return segnala(Evento("persona", "credo di aver visto $forse, dai vestiti", peso(1), forse, foto))
        segnala(when (k) {
            "?" -> Evento("persona", "ho visto passare qualcuno", peso(1), foto = foto)
            "" -> Evento("sconosciuto", "ho visto una persona che non conosco", peso(2), foto = foto)
            else -> Evento("persona", "ho visto $k", 1, k, foto)
        })
    }

    fun gatto(ora: Long, nome: String, scatto: ByteArray?, colori: ByteArray? = null) {
        val k = "gatto $nome"; val gia = fresco(visti, k, ora, 10) || nome.isEmpty() && visti.any { it.key.startsWith("gatto ") && ora - it.value < 600_000 }
        visti[k] = ora
        if (!gia) segnala(Evento("gatto", if (nome.isEmpty()) "è passato un gatto" else "è passat${if (nome.endsWith("a")) "a" else "o"} $nome", 1, nome, scatto, impronta = colori))
    }

    fun rumore(ora: Long, r: Rumore, wav: ByteArray?, voci: Boolean, scatto: ByteArray?, suono: Int = 0, impronta: ByteArray? = null) {
        val gia = fresco(sentiti, r.name, ora, 5); sentiti[r.name] = ora
        if (!gia) segnala(Evento(if (r == Rumore.FORSE_VETRO) r.chiave else r.name.lowercase(), "ho sentito ${r.detto}" + if (voci) " (c'erano anche voci, quindi niente audio)" else "", if (r.forte) 3 else peso(r.importanza), foto = scatto, wav = wav, suono = suono, sicuro = r != Rumore.FORSE_VETRO, impronta = impronta))
    }

    /** Voci senza aver visto nessuno: solo il fatto, mai l'audio. */
    fun voci(ora: Long, scatto: ByteArray?) {
        val gia = fresco(sentiti, "VOCI", ora, 30); sentiti["VOCI"] = ora
        if (!gia && visti.none { !it.key.startsWith("gatto ") && ora - it.value < 600_000 }) segnala(Evento("voci", "ho sentito delle voci, o la televisione", peso(1), foto = scatto))
    }

    /** La stanza ferma, dopo che si è mosso qualcosa: è comparso un oggetto che non c'era? Deve vederlo due volte di fila. Vero se bisogna riguardare. */
    fun stanza(ora: Long, cose: Set<Int>, scatto: ByteArray?): Boolean {
        if (cose != forse) { forse = cose; return true }
        val prima = soliti.isEmpty()
        val nuovi = cose.filter { soliti[it].let { q -> q == null || ora - q > 24 * 3600_000L } }
        cose.forEach { soliti[it] = ora }; soliti[-1] = ora
        if (!prima && nuovi.isNotEmpty()) segnala(Evento("oggetto", "è comparso qualcosa: " + nuovi.joinToString(", ") { OGGETTI[it]!! }, peso(1), foto = scatto))
        return false
    }

    companion object {
        /** Numeri di COCO: solo cose che, se compaiono, dicono qualcosa. */
        val OGGETTI = mapOf(1 to "una bicicletta", 24 to "uno zaino", 25 to "un ombrello", 26 to "una borsa", 28 to "una valigia", 39 to "una bottiglia", 53 to "una pizza", 55 to "una torta",
            58 to "una pianta", 63 to "un computer portatile", 73 to "un libro", 75 to "un vaso", 77 to "un peluche")
    }
}
