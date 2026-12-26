package org.prandoni.bot

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class LogicaTest {
    private fun vosk(vararg p: Pair<String, Double>) =
        """{"result":[${p.joinToString { """{"word":"${it.first}","conf":${it.second}}""" }}],"text":"x"}"""

    @Test fun frasi() = assertEquals(listOf("green apple", "grin epol"), Logica.frasi(" Green  Apple!, grin epol,, "))

    @Test fun sicurezza() {
        val f = listOf("green apple")
        assertEquals(.925, Logica.sicurezza(vosk("[unk]" to 1.0, "green" to .9, "apple" to .95), f), .001)
        assertEquals("ordine", 0.0, Logica.sicurezza(vosk("apple" to 1.0, "green" to 1.0), f), 0.0)
        assertEquals("silenzio", 0.0, Logica.sicurezza("""{"text":""}""", f), 0.0)
    }

    @Test fun guadagno() {
        fun tono(v: Int) = ByteArray(3200) { i -> if (i % 2 == 0) (if (i % 4 == 0) v else -v).toByte() else ((if (i % 4 == 1) v else -v) shr 8).toByte() }
        assertEquals("piano: si alza", 2500.0, tono(700).let { Guadagno().alza(it, 3200); Guadagno().alza(it, 3200) }, 60.0)
        assertEquals("forte: resta", 9000.0, tono(9000).let { Guadagno().alza(it, 3200); Guadagno().alza(it, 3200) }, 1.0)
        assertEquals("silenzio: al massimo 4 volte", 68.0, tono(17).let { Guadagno().alza(it, 3200); Guadagno().alza(it, 3200) }, 2.0)
    }

    @Test fun vicino() {
        fun stanza(vararg v: Int) = Vicino().apply { repeat(200) { aspetta(v[it % v.size].toDouble()) } }
        val silenzio = stanza(17); assertTrue(silenzio.parla(listOf(300.0), false)); assertFalse("brusio", silenzio.parla(listOf(120.0), false))
        val tv = stanza(100, 300, 400, 250, 280)
        assertFalse("la TV da sola", tv.parla(listOf(400.0), false)); assertFalse(tv.parla(listOf(350.0), true))
        assertTrue("voce piano in silenzio", silenzio.parla(listOf(40.0, 163.0, 90.0, 60.0, 80.0), false))
        assertTrue("sopra la TV", tv.parla(listOf(900.0), false)); assertTrue("con un viso noto basta meno", tv.parla(listOf(390.0), true))
        fun fine(s: Vicino, vararg v: Int): Int { s.comincia(); return v.indexOfFirst { s.finita(it.toDouble()) } }
        val frase = IntArray(20) { if (it % 5 == 4) 200 else 900 }
        assertEquals("in silenzio", 19 + 14, fine(silenzio, *frase, *IntArray(20) { 20 }) + 1)
        assertEquals("la TV sotto continua", 19 + 14, fine(tv, *frase, *IntArray(20) { if (it % 2 == 0) 250 else 380 }) + 1)
        assertEquals("una pausa di un secondo non chiude", -1, fine(silenzio, *frase, *IntArray(10) { 20 }, *frase))
        assertEquals("dopo due parole aspetta di più", 7 + 18, fine(silenzio, *IntArray(8) { 900 }, *IntArray(20) { 20 }) + 1 - 1)
        val s = stanza(17); fine(s, *IntArray(80) { if (it % 3 == 0) 200 else 400 }); s.eraRumore(); assertFalse("era la TV: ora è fondo", s.parla(listOf(400.0), false))
        assertEquals("nessuno ha ancora parlato", -1, fine(silenzio, *IntArray(60) { 20 }))
    }

    @Test fun umore() {
        assertEquals(Umore.DISPIACIUTO, Logica.umore("Mi dispiace, non trovo quella luce."))
        assertEquals(Umore.CURIOSO, Logica.umore("Quale luce accendo? "))
        assertEquals(Umore.CONTENTO, Logica.umore("Sono le 10:12"))
        Umore.values().forEach { assertEquals(it.name, ZOO + 1, it.v.size) }
        assertEquals(Umore.IMBARAZZATO, Logica.umore("Scusa, non ho capito. Chiamami e ripeti."))
        assertEquals(Umore.TENEREZZA, Logica.umore("Non preoccuparti, domani andrà meglio."))
        assertEquals(Umore.AFFETTO, Logica.umore("Buonanotte Marco!"))
        assertEquals(Umore.PREOCCUPATO, Logica.umore("Attenzione, la finestra è rimasta aperta e piove."))
        assertEquals(Umore.CONFUSO, Logica.umore("In che senso?"))
        assertEquals(Umore.FIERO, Logica.umore("Fatto, ho acceso la luce."))
        assertEquals("non se ne vanta se non l'ha fatto", Umore.CONTENTO, Logica.umore("Non ho acceso niente."))
    }

    @Test fun batteria() {
        fun c(n: Int, si: Boolean = false) = Corpo(n, si, 30f, true, 100f)
        assertNull(Logica.batteria(c(21), 100)); assertNull(Logica.batteria(c(15, true), 100))
        assertEquals(20, Logica.batteria(c(20), 100)!!.first)
        assertNull("non insiste", Logica.batteria(c(14), 20))
        assertEquals(10, Logica.batteria(c(10), 20)!!.first); assertNull(Logica.batteria(c(4), 10))
        assertTrue("in carica ma scende", "caricatore" in Logica.batteria(c(9, true), 100)!!.second)
        listOf(c(20), c(9), c(9, true)).forEach { assertTrue(Logica.batteria(it, 100)!!.second.contains("${it.carica} per cento")) }
        assertEquals(Umore.PREOCCUPATO, Logica.umore(Logica.batteria(c(18), 100)!!.second))
    }

    @Test fun corpo() {
        val n = Corpo(18, false, 47f, false, 100f, 0, 90, 130).nota()
        listOf("18%", "stanco", "troppo caldo (47", "non vedi", "tornato adesso", "mosso un'ora fa", "sveglio da 2 ore").forEach { assertTrue("$it in $n", it in n) }
        val b = Corpo(100, true, 30f, true, 1f).nota()
        listOf("carica completa", "è buio", "collegamento buono", "sveglio da poco").forEach { assertTrue("$it in $b", it in b) }
        assertFalse("mosso" in b)
    }

    @Test fun facce() {
        assertTrue(Umore.CONTENTO in Logica.facce(.5f) && Umore.CONTENTO !in Logica.facce(-.1f))
        for (u in listOf(-1f, -.1f, .15f, 1f)) assertTrue(Umore.DISPIACIUTO !in Logica.facce(u) && Logica.facce(u).isNotEmpty())
    }

    @Test fun senzaNote() {
        assertEquals("Bella giornata.", Logica.senzaNote("Bella giornata.\n\n[corpo] Batteria 85%, tutto ok."))
        assertTrue(Logica.zitto(Logica.senzaNote("...\n[corpo] Batteria 85%\n[carattere] sei calmo\n[memoria] Marco, montagna")))
        assertEquals("Uno\nDue", Logica.senzaNote("Uno\nDue"))
        assertEquals("Sì.", Logica.senzaNote("Sì.\n[guardia] oggi alle 15 un gatto"))
    }

    @Test fun diLui() {
        listOf("Come stai?", "Quanta batteria hai?", "Mi vedi?", "Sei stanco?", "ti metto in carica").forEach { assertTrue(it, Logica.diLui(it)) }
        listOf("e adesso passiamo alle previsioni del tempo", "gli ho detto che ci vediamo martedì", "Oggi ho lavorato tanto").forEach { assertFalse(it, Logica.diLui(it)) }
    }

    @Test fun scusa() {
        assertTrue("rispondere" in Logica.scusa("intent-failed"))
        assertEquals(Umore.DISPIACIUTO, Logica.umore(Logica.scusa("intent-failed"))); assertEquals(Umore.IMBARAZZATO, Logica.umore(Logica.scusa("stt-stream-failed")))
    }

    @Test fun stati() = assertEquals(mapOf("a.b" to "on", "c.d" to "Bocca"), Logica.stati(JSONObject(
        """{"a":{"a.b":{"s":"on","a":{}}},"c":{"c.d":{"+":{"s":"Bocca"}},"e.f":{"+":{"a":{"x":1}}}}}""")))

    @Test fun riflesso() {
        fun griglia(fondo: Int, luce: Int, larga: Int) = IntArray(32 * 24) { if (it % 32 in 10 until 10 + larga) luce else fondo }
        fun stanza(fondo: Int, luce: Int, larga: Int) = griglia(fondo, luce, larga).let { Logica.riflesso(it, 32, Logica.esposizione(it, 2f)) }
        for ((f, l, c) in listOf(Triple(20, 60, 3), Triple(40, 250, 2), Triple(90, 240, 14), Triple(180, 255, 20)))
            assertTrue("mai invadente ($f, $l, $c)", stanza(f, l, c).let { it.average() <= 12.0 && it.max() <= 185 })
        assertTrue("una finestra piccola si vede più di una parete chiara", stanza(60, 240, 2).max() > stanza(60, 240, 16).max() * 1.5)
        val scala = Logica.riflesso(IntArray(32 * 24) { it % 32 * 8 }, 32, 150f).toList().subList(32 * 12, 32 * 12 + 26)
        assertTrue("toni continui, senza gradini", scala.zipWithNext().all { (a, b) -> b - a in 0..14 })
        val solo = griglia(60, 240, 2); val conPersona = solo.mapIndexed { i, v -> if (i % 32 > 20) 200 else v }.toIntArray()
        assertEquals("chi arriva non cambia la luce del resto", Logica.riflesso(solo, 32, 100f)[12 * 32 + 10], Logica.riflesso(conPersona, 32, 100f)[12 * 32 + 10])
        assertTrue("più luce vera, riflesso più vivo", Logica.esposizione(griglia(10, 60, 2), 3f) > Logica.esposizione(griglia(10, 60, 2), 0f))
        val buia = griglia(12, 60, 4); assertTrue("stanza buia: niente riflesso", Logica.riflesso(buia, 32, Logica.esposizione(buia, 0f)).max() <= 2)
        assertEquals("sul bordo sfuma", 0, Logica.riflesso(griglia(250, 250, 1), 32, 150f)[12 * 32])
    }

    @Test fun volti() {
        // tre persone finte: direzioni diverse, con un po' di rumore a ogni sguardo
        val caso = kotlin.random.Random(3)
        fun viso(p: Int, rumore: Float = .5f) = FloatArray(128) { (if (it / 40 == p) 1f else 0f) + (caso.nextFloat() - .5f) * rumore }
        val noti = mapOf("Anna" to List(4) { viso(0) }, "Bruno" to List(4) { viso(1) })
        assertEquals("Anna", Logica.chi(List(2) { viso(0) }, noti))
        assertEquals("una conferma sola non basta", null, Logica.chi(listOf(viso(1)), noti))
        assertEquals("sconosciuto", "", Logica.chi(List(5) { viso(2) }, noti))
        assertEquals("sconosciuto ma visto poco", null, Logica.chi(List(4) { viso(2) }, noti))
        assertEquals("due sconosciuti alternati: ancora non chiede", null, Logica.chi(List(5) { viso(if (it % 2 == 0) 2 else 3, .1f).also { v -> if (it % 2 == 1) v[127] = 9f } }, noti))
        assertEquals("primo di tutti, archivio vuoto", "", Logica.chi(List(5) { viso(0) }, emptyMap()))
    }

    @Test fun voci() {
        val caso = java.util.Random(4)
        fun frase(p: Int, rumore: Float = .5f) = Logica.timbro(listOf(FloatArray(128) { (if (it / 40 == p) 1f else 0f) + caso.nextGaussian().toFloat() * rumore } to 100), FloatArray(128))
        val io = List(5) { frase(0) }; val altro = List(5) { frase(1) }; val note = mapOf("Marco" to io, "Anna" to altro)
        assertEquals("Marco", Logica.voce(List(2) { frase(0) }, note))
        assertEquals("Anna", Logica.voce(List(3) { frase(1) }, note))
        assertEquals("una frase sola non basta", null, Logica.voce(listOf(frase(0)), note))
        assertEquals("ma chi parlava prima resta lui", "Marco", Logica.voce(listOf(frase(0)), note, "Marco"))
        assertEquals("e se cambia voce no", null, Logica.voce(listOf(frase(1)), note, "Marco"))
        assertEquals("estraneo", null, Logica.voce(List(3) { frase(2) }, note))
        assertEquals("imparata troppo poco", null, Logica.voce(List(2) { frase(0) }, mapOf("Marco" to io.take(3))))
        assertEquals(1, Logica.stessa(List(3) { frase(0) }, frase(1)).size)
        assertEquals("un'altra voce non entra", 5, Logica.impara(io, frase(1)).size)
        assertEquals("sbagliata la prima, si ricomincia", 1, Logica.impara(listOf(frase(0)), frase(1)).size)
        assertEquals(6, Logica.impara(io, frase(0)).size)
    }

    @Test fun nomi() {
        for ((detto, atteso) in listOf("Mi chiamo Marco." to "Marco", "Luca" to "Luca", "sono la Giulia" to "Giulia", "Anna Maria" to "Anna Maria", "il mio nome è luca" to "Luca",
            "No." to null, "non te lo dico" to null, "sono stanco" to null, "Boh" to null, "" to null, "che ore sono?" to null, "accendi la luce in sala" to null, "Buonasera" to null, "che ore sono adesso" to null,
            "Ciao, io sono Marco" to "Marco", "sono tornato" to null, "Guarda qua" to null, "Ecco fatto" to null, "Bella giornata" to null))
            assertEquals(detto, atteso, Logica.nome(detto))
        for ((detto, atteso) in listOf("Io sono Luca, mi riconosci?" to "Luca", "Mi chiamo Marco." to "Marco", "Ciao, sono Anna!" to "Anna", "Sono arrivato, accendi la luce" to null,
            "Sono Luca e vorrei la luce accesa" to null, "Che ore sono?" to null))
            assertEquals(detto, atteso, Logica.presenta(detto))
        for ((detto, atteso) in listOf("Dimenticami." to "", "dimentica il mio viso" to "", "Dimentica Marco" to "marco", "dimentica il volto di Marco" to "marco", "dimentica Anna Maria" to "anna maria",
            "non dimenticare il latte" to null, "accendi la luce" to null))
            assertEquals(detto, atteso, Logica.dimentica(detto))
    }

    @Test fun nomeStorpiato() {
        val nomi = listOf("green apple", "Rodolfo")
        for (x in listOf("Rodolfo, che ore sono?", "Rodolfa, che ore sono?", "Rodollfo che ore sono?", "Rodolino, che ore sono?")) {
            assertTrue(x, Logica.nominato(x, nomi)); assertEquals(x, "Che ore sono?", Logica.senzaNome(x, nomi))
        }
        assertTrue(Logica.nominato("che ore sono, Rodolf?", nomi))
        for (x in listOf("Il golfo di Napoli", "Adolfo è arrivato", "Che ridere", "Apple ha un telefono nuovo", "")) assertFalse(x, Logica.nominato(x, nomi))
        assertFalse("i nomi corti solo esatti", Logica.simile("luca", "Luna"))
    }

    @Test fun nomeDavanti() {
        for ((detto, atteso) in listOf("Green Apple, accendi la luce" to "Accendi la luce", "green apple dimenticami" to "Dimenticami", "Green Apple" to "", "Che ore sono?" to "Che ore sono?"))
            assertEquals(detto, atteso, Logica.senzaNome(detto, listOf("green apple")))
        for ((detto, atteso) in listOf("Sì, cancella tutto" to true, "Certo." to true, "No" to false, "Ok ma non i ricordi" to false, "Che ore sono?" to false, "Siediti" to false))
            assertEquals(detto, atteso, Logica.conferma(detto))
    }

    @Test fun muto() {
        fun t(o: String) = java.time.LocalTime.parse(o)
        fun n(o: String) = Logica.notte(t(o), t("22:30"), t("08:00"))
        assertEquals(listOf(false, true, true, true, false), listOf("22:29", "22:30", "00:00", "07:59", "08:00").map(::n))
        assertTrue(Logica.notte(t("03:00"), t("01:00"), t("06:00"))); assertFalse(Logica.notte(t("23:00"), t("01:00"), t("06:00"))); assertFalse("mai", Logica.notte(t("23:00"), t("08:00"), t("08:00")))
    }

    @Test fun suoni() {
        for (versi in Suoni.LISTA.values.flatMap { it.toList() }) {
            val s = Suoni.onda(versi)
            assertTrue("delicato", s.maxOf { kotlin.math.abs(it.toInt()) } in 3000..12000)
            assertTrue("parte e finisce da zero", kotlin.math.abs(s.first().toInt()) < 5 && kotlin.math.abs(s.last().toInt()) < 5)
            assertTrue("nessuno schiocco (le note più acute salgono in fretta)", s.toList().zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) < 2500 })
            assertTrue("corto, eco compresa", s.size < Suoni.FREQUENZA * 9 / 10)
        }
    }

    /** Un secondo di quiete, poi [colpo] (secondi dall'inizio → accelerazione in più), 50 volte al secondo. */
    private fun mosse(durata: Float, colpo: (Float) -> FloatArray): List<Mossa> {
        val s = Scossa(); val caso = java.util.Random(1)
        return (0 until ((durata + 2) * 50).toInt()).mapNotNull { i ->
            val t = i / 50f - 1; val c = if (t in 0f..durata) colpo(t) else floatArrayOf(0f, 0f, 0f); fun r() = caso.nextGaussian().toFloat() * .03f
            s.senti(-9.34f + c[0] + r(), -.13f + c[1] + r(), 2.97f + c[2] + r(), 1000L + i * 20)
        }
    }
    @Test fun scosse() {
        assertEquals("fermo", emptyList<Mossa>(), mosse(20f) { floatArrayOf(0f, 0f, 0f) })
        assertEquals("la sua voce fa vibrare la mensola", emptyList<Mossa>(), mosse(5f) { t -> floatArrayOf(.3f * kotlin.math.sin(t * 90), 0f, .2f) })
        assertEquals("urto", listOf(Mossa.URTO), mosse(.2f) { t -> floatArrayOf(0f, 4f * kotlin.math.exp(-t * 15) * kotlin.math.sin(t * 60), 2f * kotlin.math.exp(-t * 15)) })
        assertEquals("sollevato", listOf(Mossa.SOLLEVATO), mosse(1.8f) { t -> floatArrayOf(2f * kotlin.math.sin(t * 4), 2.5f * t, 1.5f * kotlin.math.sin(t * 6)) }.take(1))
        assertEquals("scosso", Mossa.SCOSSO, mosse(2f) { t -> floatArrayOf(0f, 14f * kotlin.math.sin(t * 22), 3f * kotlin.math.sin(t * 22)) }.last())
    }
    @Test fun ascoltoDaSveglio() {
        assertEquals(false, Logica.parole("{\"partial\" : \"\"}")); assertEquals(true, Logica.parole("{\"partial\" : \"[unk] casa\"}"))
        listOf("...", "…", " ").forEach { assertEquals(it, true, Logica.zitto(it)) }
        assertEquals(false, Logica.zitto("Sì."))
    }
    @Test fun comandi() {
        listOf("Accendi la luce in sala.", "spegni tutto", "Per favore apri la tenda", "Metti la luce al 50%").forEach { assertTrue(it, Logica.comando(it)) }
        listOf("Mi piace accendere il camino", "Metti che domani piova?", "Che tempo fa?", "Aprile è il mio mese preferito", "Fermata dell'autobus").forEach { assertFalse(it, Logica.comando(it)) }
        listOf("Spegni tutte le luci", "Le luci spegnile tutte").forEach { assertFalse(it, Logica.comando(it)) }; assertTrue(Logica.comando("Annulla tutti i timer"))
        listOf("Accendi la luce in cucina.", "Spegni le luci della sala", "Per favore accendi la luce del bagno").forEach { assertTrue(it, Logica.luce(it)) }
        listOf("Chiudi la porta!", "Accendi la luce", "Spegni tutte le luci", "Accendi la luce in fondo al tunnel della crisi").forEach { assertFalse(it, Logica.luce(it)) }
        listOf("Aprila", "apri le tende", "ferma la lavatrice").forEach { assertTrue(it, Logica.comando(it)) }
    }
    @Test fun luceCalda() {
        assertEquals(1f, Logica.calore(2587f), .01f); assertEquals(-1f, Logica.calore(6500f), .01f); assertEquals("non si sa", 0f, Logica.calore(0f), 0f)
    }

    @Test fun allarmeDelTimer() {
        for (f in listOf("Basta", "ok basta grazie", "Fermati!", "Ferma il timer", "Spegni la sveglia", "Va bene, ho capito", "Stop", "Grazie")) assertTrue(f, Logica.basta(f))
        for (f in listOf("Accendi la luce", "Spegni la luce", "Ferma la musica", "Che ore sono?", "Il governo ha detto basta alle nuove tasse sulla casa", "Abbastanza bene", "Non lo so"))
            assertFalse(f, Logica.basta(f))
        val s = Suoni.onda(Suoni.ALLARME); val forte = { x: ShortArray -> x.maxOf { kotlin.math.abs(it.toInt()) } }
        assertTrue("si sente bene, senza distorcere", forte(s) in 15_000..32_000)
        assertTrue("più forte del pensiero", forte(s) > 6 * forte(Suoni.onda(Suoni.PENSIERI.getValue("Cuore"))))
        assertTrue("due o tre secondi", s.size / Suoni.FREQUENZA.toFloat() in 1.8f..3f)
    }

    @Test fun pensiero() {
        for ((nome, versi) in Suoni.PENSIERI) {
            val s = Suoni.onda(versi)
            assertTrue("$nome: più piano degli altri suoni", s.maxOf { kotlin.math.abs(it.toInt()) } in 600..2500)
            assertTrue("$nome: si ripete senza schiocchi", kotlin.math.abs(s.last() - s.first()) < 10)
            assertTrue("$nome: nessuno schiocco dentro", s.toList().zipWithNext().all { (a, b) -> kotlin.math.abs(a - b) < 300 })
            assertTrue("$nome: basso", versi.all { it[0] <= 240 && it[1] <= 240 })
        }
        val yaml = java.io.File("../home-assistant/bot.yaml").readText()
        val scelte = Regex("bot_suono_pensiero:.*?options: \\[(.*?)]", RegexOption.DOT_MATCHES_ALL).find(yaml)!!.groupValues[1].split(", ")
        assertEquals("stessi nomi in Home Assistant", Suoni.PENSIERI.keys + "Nessuno", scelte.toSet())
    }

    @Test fun sottofondo() {
        assertEquals("una tinta per ogni emozione", Umore.values().toSet(), Atmosfera.TINTE.keys)
        assertEquals("mentre ascolta tace", 0f, Atmosfera.TINTE.getValue(Umore.ATTENTO).forza, 0f)
        val v = Atmosfera.Voci(); val b = ShortArray(Atmosfera.FREQUENZA / 20)
        var alto = 0; var salto = 0; var ultimo = 0
        fun suona(u: Umore, quanto: Float, blocchi: Int) = repeat(blocchi) { v.riempi(b, Atmosfera.TINTE.getValue(u), quanto); for (x in b) { alto = maxOf(alto, kotlin.math.abs(x.toInt())); salto = maxOf(salto, kotlin.math.abs(x - ultimo)); ultimo = x.toInt() } }
        for (u in Umore.values()) suona(u, 1f, 60)
        assertTrue("si sente ma è bassissimo: $alto", alto in 300..1400)
        assertTrue("nessuno schiocco nei passaggi: $salto", salto < 700)
        suona(Umore.CONTENTO, 0f, 14)
        assertEquals("zitto in meno di un secondo", 0f, v.volume, 0f)
    }

    @Test fun vista() {
        for (t in listOf("Guarda qui, che cos'è?", "Cosa c'è nel piatto?", "Che cosa vedi?", "cos'è questo?", "Cos’è questo?", "Che cosa ho in mano?", "Guarda cosa ho cucinato", "Che cosa c'è qui davanti?")) assertEquals(t, false, Logica.guarda(t))
        for (t in listOf("Guarda nel frigorifero", "Cosa c'è nel frigo?", "Cosa posso cucinare con quello che c'è in frigo?", "Guarda dietro")) assertEquals(t, true, Logica.guarda(t))
        for (t in listOf("Guarda che domani piove", "Cosa c'è stasera in TV?", "Che cos'è un buco nero?", "Accendi la luce", "Cosa vedi nel mio futuro")) assertNull(t, Logica.guarda(t))
        assertEquals("Romeo", Logica.presentaGatto("Questo è il gatto Romeo.", false)); assertEquals("Luna", Logica.presentaGatto("La gatta si chiama Luna", false)); assertEquals("Luna", Logica.presentaGatto("Lei è Luna!", true))
        for (t in listOf("Questo è Marco", "Il gatto è fuori", "Questo è bello")) assertNull(t, Logica.presentaGatto(t, false))
        for (t in listOf("Questo è bellissimo", "questa è casa mia", "Questa è buona!")) assertNull("$t, col gatto davanti", Logica.presentaGatto(t, true))
        for (t in listOf("Allora, questo è Romeo", "Questo qui in braccio si chiama Romeo", "Ecco, ti presento Romeo")) assertEquals(t, "Romeo", Logica.presentaGatto(t, true))
        val a = floatArrayOf(0f, 0f, 10f, 10f); assertEquals(1f, Logica.sovrapposti(a, a), .01f); assertEquals(0f, Logica.sovrapposti(a, floatArrayOf(20f, 0f, 30f, 10f)), 0f); assertEquals(1 / 3f, Logica.sovrapposti(a, floatArrayOf(5f, 0f, 15f, 10f)), .01f)
        assertNull("nessun esempio", Logica.gatto(FloatArray(28), mapOf("Luna" to emptyList())))
        fun tinta(vararg p: Triple<Int, Int, Int>) = Logica.mantello(ByteArray(300) { i -> p[i / 3 % p.size].toList()[i % 3].toByte() })
        val nero = tinta(Triple(0, 0, 20)); val rosso = tinta(Triple(10, 150, 180), Triple(10, 150, 120)); val noti = mapOf("Luna" to listOf(nero), "Romeo" to listOf(rosso))
        assertEquals("Romeo", Logica.gatto(tinta(Triple(12, 140, 170), Triple(10, 150, 120), Triple(0, 10, 200)), noti)); assertEquals("Luna", Logica.gatto(nero, noti)); assertNull(Logica.gatto(tinta(Triple(0, 10, 220)), noti))
        val cuscino = tinta(Triple(100, 200, 200)); assertTrue(Logica.falso(cuscino, noti, listOf(cuscino))); assertFalse("mai corretto", Logica.falso(cuscino, noti, emptyList()))
        assertFalse("un maglione nero non fa sparire il gatto nero", Logica.falso(nero, noti, listOf(nero))); assertFalse(Logica.falso(rosso, noti, listOf(cuscino)))
    }

    @Test fun assistente() {
        for (t in listOf("Metti un timer di dieci minuti", "Annulla tutti i timer.", "Quanto manca al timer?", "Ricordami tra un'ora di chiamare", "Ricordami di stendere alle sei")) assertTrue(t, Logica.comando(t))
        for (t in listOf("Ti ricordi di me?", "Ricordami come si chiama il film")) assertFalse(t, Logica.comando(t))
        for (t in listOf("Sì", "sì, fallo", "Certo.", "Ok vai", "Sì sì apri", "Sì, apri il cancello", "Va bene", "Confermo")) assertTrue(t, Logica.si(t))
        for (t in listOf("no", "sì ma aspetta", "Sì, dopo", "non farlo", "va in onda adesso", "sì è vero che ieri sera pioveva", "", "Si è spento", "apri il cancello")) assertFalse(t, Logica.si(t))
        for (t in listOf("No", "no grazie", "Lascia stare", "Annulla.")) assertTrue(t, Logica.no(t))
        for (t in listOf("Notte fonda", "che ore sono?", "sì")) assertFalse(t, Logica.no(t))
        for (t in listOf("Fatto.", "Ho annullato tutti i timer.", "Va bene, ti avviso tra dieci minuti.", "Ecco fatto!", "Ho già spento la luce")) assertTrue(t, Logica.promette(t))
        for (t in listOf("Non ho acceso niente.", "Mancano 11 minuti.", "Apro il cancello?", "Non ti avviso io.", "Oggi la casa ha consumato poco.")) assertFalse(t, Logica.promette(t))
        assertEquals("Mentre non c'eri: Lavatrice finita.", Logica.mentre(listOf("Lavatrice finita!")))
        assertTrue(Logica.mentre(List(5) { "Cosa $it" }).endsWith("Cosa 4. E altre 2 cose: chiedimi le novità."))
        // una richiesta tolta arriva come testo vuoto: non va persa, se no il sì resterebbe buono
        assertEquals("", Logica.stati(org.json.JSONObject("""{"c":{"input_text.bot_sospeso":{"+":{"s":""}}}}"""))["input_text.bot_sospeso"])
    }

    @Test fun pupille() {
        assertTrue("al buio il doppio che in piena luce", Logica.pupilla(0f) > Logica.pupilla(3.5f) * 2)
        val scala = (0..40).map { Logica.pupilla(it / 10f) }
        assertEquals("più luce, pupilla mai più larga", scala.sortedDescending(), scala)
        assertEquals("luce di casa: non strizza", 0f, Logica.abbaglio(2f, 2f), 0f)
        assertTrue("luce accesa di colpo", Logica.abbaglio(2.2f, .5f) > .9f)
        assertTrue("sole pieno anche da abituato", Logica.abbaglio(3.9f, 3.9f) > .9f)
    }

    @Test fun movimento() {
        val fermo = IntArray(32 * 24) { 100 }
        assertNull(Logica.movimento(fermo, fermo, 32))
        assertNull("luce accesa", Logica.movimento(fermo, IntArray(fermo.size) { 160 }, 32))
        val destra = fermo.copyOf().also { g -> for (r in 8..15) for (c in 26..31) g[r * 32 + c] = 200 }
        val (x, y) = Logica.movimento(fermo, destra, 32)!!
        assertTrue(x > .7f); assertEquals(0f, y, .1f)
    }

    @Test fun vedetta() {
        val e = ArrayList<Evento>(); val v = Vedetta { e.add(it) }; val f = ByteArray(1); fun sec(s: Int) = s * 1000L + 1
        v.guarda(sec(0), .9f, null, f); v.guarda(sec(2), .1f, null, f); v.guarda(sec(4), .9f, null, f); v.chiudi(sec(20), null)
        assertEquals("visto una volta sola non basta", 0, e.size)
        v.guarda(sec(22), .9f, null, f); v.chiudi(sec(24), null); assertEquals("prima di dire «qualcuno» aspetta", 0, e.size)
        v.chiudi(sec(25), "Anna"); assertEquals("ho visto Anna", e.single().testo); assertEquals(1, e[0].importanza)
        for (s in 26..900 step 2) v.guarda(sec(s), .9f, "Anna", f)
        assertEquals("finché resta è un evento solo", 1, e.size)
        v.guarda(sec(1000), .1f, null, f); v.guarda(sec(1002), .9f, null, f); v.guarda(sec(1004), .9f, null, f); v.chiudi(sec(1013), null)
        assertEquals("di spalle subito dopo: era ancora lei", 1, e.size)
        v.vuota = true; v.guarda(sec(1020), .9f, "", f); v.guarda(sec(1022), .9f, "", f)
        assertEquals("sconosciuto", e.last().tipo); assertEquals("sconosciuto a casa vuota: per sempre", 3, e.last().importanza)
        v.rumore(sec(1030), Rumore.VETRO, f, false, null); v.rumore(sec(1040), Rumore.VETRO, f, false, null); assertEquals(3, e.size); assertEquals(3, e.last().importanza)
        v.rumore(sec(1050), Rumore.PORTA, null, true, null); assertEquals(null, e.last().wav); assertEquals(true, "niente audio" in e.last().testo)
        v.voci(sec(1060), null); assertEquals("le voci sono di chi ha appena visto", 4, e.size); v.voci(sec(4000), null); assertEquals("voci", e.last().tipo)
        v.gatto(sec(4010), "Micio", f); v.gatto(sec(4020), "Micio", f); v.gatto(sec(4030), "", f); assertEquals(6, e.size)
        assertEquals(true, v.stanza(sec(5000), setOf(58), f)); assertEquals(false, v.stanza(sec(5005), setOf(58), f)); assertEquals("la prima volta impara com'è la stanza", 6, e.size)
        v.stanza(sec(6000), setOf(58, 28), f); v.stanza(sec(6005), setOf(58, 28), f); assertEquals("è comparso qualcosa: una valigia", e.last().testo)
        v.stanza(sec(6100), setOf(58), f); v.stanza(sec(6105), setOf(58), f); v.stanza(sec(6200), setOf(58, 28), f); v.stanza(sec(6205), setOf(58, 28), f); assertEquals("non si ripete", 7, e.size)
    }

    @Test fun chiEra() {
        val e = ArrayList<Evento>(); val v = Vedetta { e.add(it) }; val f = ByteArray(1); fun sec(s: Int) = s * 1000L + 1
        v.guarda(sec(100), .9f, null, f); v.guarda(sec(102), .9f, null, f); assertTrue("cerca il viso", v.chiSara); v.riconosciuto(sec(104), "Anna")
        assertEquals("anche da lontano, senza aspettare", "ho visto Anna", e.single().testo)
        v.guarda(sec(1000), .9f, null, f); v.guarda(sec(1002), .9f, null, f); v.guarda(sec(1011), .9f, null, f); assertEquals("ho visto passare qualcuno", e.last().testo)
        v.chiudi(sec(1018), "Bruno"); assertTrue("si corregge quello di prima", e.last().corregge && e.last().chi == "Bruno" && e.size == 3)
        v.chiudi(sec(1019), "Bruno"); assertEquals("una volta sola", 3, e.size)
        v.guarda(sec(2000), .9f, null, f, "Anna"); v.guarda(sec(2002), .9f, null, f); v.guarda(sec(2011), .9f, null, f); assertEquals("credo di aver visto Anna, dai vestiti", e.last().testo)
        v.chiudi(sec(2015), "Bruno"); assertTrue("il viso vince sui vestiti", e.last().corregge && e.last().chi == "Bruno")
        v.guarda(sec(3000), .9f, "", f, "Anna"); v.guarda(sec(3002), .9f, "", f, "Anna"); assertEquals("uno sconosciuto non diventa di casa per una maglietta", "sconosciuto", e.last().tipo)
        // vestiti: rosso, blu, nero
        fun hsv(h: Int, s: Int, l: Int) = Logica.mantello(ByteArray(3000) { i -> listOf(h, s, l)[i % 3].toByte() })
        val rosso = hsv(2, 200, 150); val blu = hsv(110, 200, 150); val nero = hsv(0, 10, 20)
        val a = Vestiti(); assertNull(a.chi(rosso, 0)); a.impara("Anna", rosso, 0); a.impara("Bruno", blu, 0)
        assertEquals("Anna", a.chi(rosso, 3600_000)); assertEquals("Bruno", a.chi(blu, 3600_000)); assertNull("si sarà cambiata", a.chi(rosso, 5 * 3600_000)); assertNull(a.chi(nero, 1000))
        a.impara("Bruno", rosso, 1000); assertNull("vestiti uguali", a.chi(rosso, 2000)); a.dimentica("Bruno"); a.impara("Anna", nero, 0)
        assertEquals("Anna", a.chi(nero, 60_000)); assertNull("il nero vale solo se l'ha appena visto", a.chi(nero, 3600_000))
    }

    @Test fun suoniAVoce() {
        for ((t, n) in listOf("Impara il suono del forno." to "Forno", "Impara questo suono: è la lavatrice" to "Lavatrice", "impara questo suono" to "", "Ti insegno un nuovo suono" to "", "Memorizza il suono dell'asciugatrice" to "Asciugatrice", "Impara un suono nuovo" to "")) assertEquals(t, n, Logica.insegna(t))
        for (t in listOf("Impara a suonare il piano", "Che suono fa il gatto?", "Impara questa canzone")) assertNull(t, Logica.insegna(t))
        for ((t, n) in listOf("È il forno" to "Forno", "la lavatrice." to "Lavatrice", "Quello è il citofono" to "Citofono", "è il suono della sveglia" to "Sveglia")) assertEquals(t, n, Logica.nomeSuono(t))
        for (t in listOf("Non lo so", "No", "Boh", "Che cosa?", "Accendi la luce", "Ieri sera siamo andati tutti a mangiare fuori", "Sì")) assertNull(t, Logica.nomeSuono(t))
        val r = Ripete(); assertFalse(r.ancora(.55, 0)); assertFalse("è la stessa parola", r.ancora(.55, 300)); assertTrue(r.ancora(.5, 4000)); assertFalse("si riparte da capo", r.ancora(.5, 5000)); assertFalse(r.ancora(.5, 60_000)); assertFalse(r.ancora(.31, 61_000))
    }

    @Test fun rumori() {
        fun v(vararg c: Pair<Int, Float>) = FloatArray(521).also { a -> c.forEach { (k, x) -> a[k] = x } }
        assertEquals(Rumore.VETRO, Logica.rumore(v(435 to .9f, 464 to .7f))!!.first); assertEquals("nel dubbio chiede", Rumore.FORSE_VETRO, Logica.rumore(v(435 to .5f, 464 to .25f))!!.first); assertEquals("vetro", Rumore.FORSE_VETRO.chiave); assertEquals("un bicchiere che tintinna non è rotto", null, Logica.rumore(v(435 to .9f, 436 to .8f)))
        assertEquals(true, Logica.voce(v(2 to .12f))); assertEquals(true, Logica.voce(v(76 to .9f, 0 to .2f))); assertEquals(false, Logica.voce(v(76 to .9f, 19 to .3f))); assertEquals(true, Logica.voce(v(19 to .3f)))
        // una sveglia non è un allarme (24/12/2026: notifica sul telefono per un cicalino)
        val sveglia = v(389 to .97f, 382 to .7f); val sirena = v(390 to .9f, 382 to .95f); val zitto = v()
        assertEquals(Rumore.SEGNALE, Logica.davvero(Rumore.SEGNALE, List(9) { sveglia })); assertEquals("382 vale per tutti e due: decide 390", Rumore.ALLARME, Logica.davvero(Rumore.SEGNALE, List(9) { sirena }))
        assertNull("una volta sola non basta", Logica.davvero(Rumore.ALLARME, listOf(sirena) + List(8) { zitto })); assertNull("suoneria con musica", Logica.davvero(Rumore.ALLARME, List(9) { v(390 to .5f, 132 to .9f) }))
        assertEquals(Rumore.VETRO, Logica.davvero(Rumore.VETRO, listOf(zitto)))
        fun suona(secondi: Int, pausa: Int) = Insiste().let { i -> (0..secondi step pausa).count { i.sente(sveglia, 5000L + it * 1000L) } }
        assertEquals("la lavatrice", 0, suona(50, 2)); assertEquals("non smette: lo dice una volta", 1, suona(300, 4)); assertEquals("un bip ogni tanto", 0, suona(300, 20))
        val w = Logica.wav(shortArrayOf(1, -2), 16000); assertEquals(48, w.size); assertEquals("RIFF", String(w, 0, 4)); assertEquals(-2, w[46].toInt())
    }

    @Test fun canzoni() {
        for (t in listOf("Che canzone è?", "che canzone è questa", "Che canzone sta suonando?", "Che canzone stai sentendo?", "che canzone è in riproduzione?", "Quale canzone è in riproduzione adesso?", "Che musica è?", "Mi sai dire che canzone è questa?",
            "Come si chiama questa canzone?", "Come si intitola la canzone che senti?", "Di chi è questo pezzo?", "Chi canta?", "Chi la canta?", "Chi canta questa canzone?", "Dimmi il titolo di questa canzone", "Senti, che brano è?", "Riconosci questa canzone?", "Che canzone c'è?", "Tu invece sai dirmi che canzone è questa?", "E adesso che canzone è?")) assertTrue(t, Logica.canzone(t))
        for (t in listOf("Che canzone era quella di prima?", "Che canzone hai sentito ieri?", "Mi piace questa canzone", "Metti una canzone", "Che canzone ti piace?", "Che canzone è stata la più bella dell'estate, amici?", "Chi canta stasera a Sanremo?", "Canta una canzone",
            "Che ore sono?", "Che cos'è questo?", "Di chi è la colpa?", "Come si chiama questo gatto?", "Impara questa canzone")) assertFalse(t, Logica.canzone(t))
        assertEquals("È «Azzurro», di Adriano Celentano.", Logica.dice("Azzurro (Remastered)", "Adriano Celentano", "Azzurro (2011 Remaster)"))
        assertEquals("È «Ti amo», di Umberto Tozzi. L'album è «The Best of Umberto Tozzi».", Logica.dice("Ti amo", "Umberto Tozzi", "The Best of Umberto Tozzi")); assertEquals("È «X».", Logica.dice("X", "", ""))
    }

    @Test fun musicaMentreSiParla() {
        fun v(musica: Float, parla: Float = 0f) = FloatArray(521).also { it[132] = musica; it[0] = parla }
        val s = Suona(); assertFalse("senza musica ascolta come sempre", s.soloMusica(0))
        for (i in 0..9) s.sente(v(if (i % 2 == 0) .3f else .05f), i * 500L)
        assertTrue("canta e basta", s.soloMusica(4600)); s.sente(v(.1f, .3f), 5000); assertFalse("qualcuno parla sopra la musica", s.soloMusica(5400)); assertTrue(s.soloMusica(6600))
        assertTrue("anche subito dopo aver parlato lui", s.soloMusica(20_000)); assertFalse("la musica è finita", s.soloMusica(30_000))
        val t = Suona(); for (i in 0..19) t.sente(v(if (i == 4) .5f else 0f, 0f), i * 500L); assertFalse("un jingle", t.soloMusica(10_000))
        val d = DaDire(); assertNull(d.adesso(0, 99_999, 99_999)); d.nuova("Volare (Remastered 2009)", "Modugno", 0)
        assertNull("stanno parlando", d.adesso(1000, 3000, 99_999)); assertNull("ha appena risposto", d.adesso(1000, 99_999, 5000))
        assertEquals("Questa è «Volare», di Modugno.", d.adesso(60_000, 9000, 30_000)); assertNull("una volta sola", d.adesso(61_000, 99_999, 99_999))
        d.nuova("A", "X", 0); assertEquals("Prima ho sentito «A», di X.", d.adesso(300_000, 9000, 30_000))
        d.nuova("A", "X", 0); d.nuova("B", "", 1000); assertEquals("Prima ho sentito «A», di X, e poi «B».", d.adesso(2000, 9000, 30_000)); d.nuova("A", "X", 0); assertNull("troppo tardi", d.adesso(31 * 60_000, 99_999, 99_999))
    }

    @Test fun suonaMusica() {
        fun v(musica: Float, parla: Float = 0f) = FloatArray(521).also { it[132] = musica; it[0] = parla }
        fun dopo(quanti: Int, voto: (Int) -> FloatArray) = Suona().let { s -> (0 until quanti).map { s.sente(voto(it), it * 500L) }.indexOf(true) }
        assertEquals("servono una decina di secondi", 19, dopo(40) { v(.3f) }); assertEquals("anche se va e viene", 19, dopo(40) { v(if (it % 3 == 0) .05f else .3f) })
        assertEquals("un jingle", -1, dopo(60) { v(if (it < 8) .8f else 0f) }); assertEquals("la TV che parla", -1, dopo(60) { v(.3f, .9f) }); assertEquals("ogni tanto", -1, dopo(60) { v(if (it % 3 == 0) .5f else 0f) })
        val p = Pazienza(); assertEquals(listOf(60, 120, 240, 480, 600, 600, 40, 60, 600), listOf("ignota", "ignota", "ignota", "ignota", "ignota", "ignota", "forse", "ignota", "guasto").map { p.dopo(it) })
        val m = Musica(); val b = ByteArray(32000) { if (it % 2 == 0) 7 else 0 }; assertNull(m.ultimi(4)); repeat(4) { m.sente(b, b.size) }; assertEquals(44 + 4 * 32000, m.ultimi(4)!!.size); assertNull(m.ultimi())
        repeat(8) { m.sente(b, b.size) }; m.sente(ByteArray(2) { 1 }, 2); val w = m.ultimi()!!; assertEquals(44 + 12 * 32000, w.size); assertEquals("in fondo il più nuovo", 1, w.last().toInt()); assertEquals(7, w[44].toInt()); m.ricomincia(); assertNull(m.ultimi(1))
    }

    @Test fun parlareSopra() {
        for (t in listOf("basta", "Ok, basta così.", "Zitto!", "stop grazie", "Grazie.")) assertTrue(t, Logica.taci(t))
        for (t in listOf("ferma la musica", "basta che ore sono", "ok", "va bene", "grazie e domani che tempo fa")) assertFalse(t, Logica.taci(t))
        for (t in listOf("Ah, ok.", "Sì sì", "continua", "Davvero?")) assertTrue(t, Logica.annuisce(t))
        for (t in listOf("sì ma domani", "ok accendi la luce", "")) assertFalse(t, Logica.annuisce(t))
        val hz = 48000; val p = ShortArray(hz * 4) { if (it in 96000..101000) 0 else 3000 }
        assertTrue("riprende dalla pausa fra le parole", Frase.riprendi(p, 130_000, hz) in 96000..101000); assertEquals("frase appena cominciata", 0, Frase.riprendi(p, 20_000, hz)); assertEquals("nessuna pausa", 90_000 - hz, Frase.riprendi(p, 90_000 + 6000, hz) - 6000)
    }

    /** Eco finta: la sua voce torna indietro da una stanza; poi qualcuno gli parla sopra. */
    @Test fun ecoTolta() {
        val r = java.util.Random(3); var v = 0f; var u = 0f
        fun sillabe(i: Int, ogni: Int) = if ((i / ogni) % 3 == 2) 0f else 1f
        val voce = FloatArray(16000 * 14) { v = .7f * v + r.nextGaussian().toFloat() * 1500; v * sillabe(it, 2500) }; val altro = FloatArray(voce.size) { u = .7f * u + r.nextGaussian().toFloat() * 400; u * sillabe(it, 3100) }
        val stanza = FloatArray(900) { r.nextGaussian().toFloat() * Math.exp(-it / 150.0).toFloat() * .05f }
        val mic = FloatArray(voce.size) { i -> var s = r.nextGaussian().toFloat() * 8; for (k in stanza.indices) if (i - 300 - k >= 0) s += voce[i - 300 - k] * stanza[k]; s + if (i > 16000 * 11) altro[i] else 0f }
        val quando = sente(mic, voce); assertTrue("senza nessuno non si ferma, con qualcuno sì: $quando", quando.isNotEmpty() && quando.first() in 11.0..11.8)
        // a volume pieno l'altoparlante fischia sopra i 5 kHz, dove il filtro non guarda: non deve sembrare che filtri male
        val fischi = FloatArray(mic.size) { mic[it] + 3000 * sillabe(it, 2500) * Math.sin(2 * Math.PI * 6500 * it / 16000).toFloat() }
        val e = Eco(); val coiFischi = sente(fischi, voce, e); assertTrue("resa ${e.resa}", e.resa > 5); assertTrue("coi fischi: $coiFischi", coiFischi.isNotEmpty() && coiFischi.first() in 11.0..12.0)
        assertTrue("a volume zero", sente(FloatArray(voce.size) { if (it > 16000) altro[it] else 5f }, FloatArray(voce.size)).isNotEmpty())
    }
    /** Finito il limite del primo modello, la stessa frase va alla scorta e non di nuovo a chi ha appena rifiutato. */
    @Test fun modelloDiScorta() {
        assertFalse(Logica.altroModello(0, false, null)); assertTrue(Logica.altroModello(0, true, null))
        assertTrue("lento: si prova l'altro", Logica.altroModello(1, false, null)); assertFalse(Logica.altroModello(1, true, null))
        assertTrue("rifiutato dal primo", Logica.altroModello(1, true, false)); assertTrue(Logica.altroModello(2, true, false))
        assertFalse("rifiutato dalla scorta", Logica.altroModello(1, false, true))
    }

    /** Gli orari dell'audio sbagliano: il ritardo si misura, in avanti e all'indietro, anche con l'eco della stanza e del rumore. */
    @Test fun ritardoDellEco() {
        val c = java.util.Random(7); var x = 0f; val tutta = FloatArray(60000) { i -> x = .6f * x + c.nextGaussian().toFloat() * 900 * (if (i / 2400 % 3 == 2) .05f else 1f); x }          // rumore a sillabe
        for (r in listOf(-2000, -700, 0, 320, 1500, 3200)) {
            val da = 10000; val mic = FloatArray(Ritardo.DURA) { i -> val k = da + i - r; .3f * tutta[k] + .15f * tutta[k - 130] - .1f * tutta[k - 900] + c.nextGaussian().toFloat() * 60 }
            val t = Ritardo.trova(mic, tutta.copyOfRange(da - Ritardo.INTORNO, da + Ritardo.DURA + Ritardo.INTORNO)); assertTrue("$r: $t", t != null && t in r - 3..r + 3)
        }
        assertNull(Ritardo.trova(FloatArray(Ritardo.DURA) { c.nextGaussian().toFloat() * 100 }, tutta.copyOfRange(0, Ritardo.DURA + 2 * Ritardo.INTORNO)))
    }
    /** I secondi in cui si accorge di qualcuno. */
    private fun sente(mic: FloatArray, voce: FloatArray, e: Eco = Eco()): List<Double> {
        e.inizia(); val l = ArrayList<Double>()
        for (i in 0..mic.size - 1600 step 1600) { val b = ByteArray(3200); for (k in 0 until 1600) { val x = mic[i + k].toInt().coerceIn(-32768, 32767); b[2 * k] = x.toByte(); b[2 * k + 1] = (x shr 8).toByte() }
            e.togli(b, 3200, voce.copyOfRange(i, i + 1600)); if (e.sopra) l.add((i + 1600) / 16000.0) }
        return l
    }

    /** La voce naturale è a 24 kHz: portata a 16 deve restare la stessa onda, se no la sua eco sembra una persona. */
    @Test fun voceA24() {
        for (hz in listOf(24000, 48000)) for (tono in listOf(300, 1500, 3000)) {
            val p = ShortArray(hz) { (8000 * Math.sin(2 * Math.PI * tono * it / hz)).toInt().toShort() }; val x = Frase.a16k(p, 1000, 8000, hz, 0, p.size); var e = 0.0; var s = 0.0
            // l'ampiezza può cambiare un po' vicino ai 4 kHz: conta che non ci sia sporco, cioè quello che il filtro non può imparare
            var a = 0.0; var b = 0.0; for (i in x.indices) { val w = 2 * Math.PI * tono * (1000.0 / hz + i / 16000.0); a += x[i] * Math.sin(w) / 4000; b += x[i] * Math.cos(w) / 4000 }
            for (i in x.indices) { val w = 2 * Math.PI * tono * (1000.0 / hz + i / 16000.0); val v = a * Math.sin(w) + b * Math.cos(w); e += (x[i] - v) * (x[i] - v); s += v * v }
            assertTrue("$hz Hz, tono $tono: sporco ${10 * Math.log10(e / s)} dB", 10 * Math.log10(e / s) < -40)
        }
    }

    @Test fun conferma() {
        fun esito(vararg v: Pair<Int, Boolean>): Boolean? { val c = Conferma(); v.forEach { (f, p) -> c.sente(f.toDouble(), 20.0, p)?.let { return it } }; return null }
        val coda = arrayOf(900 to true, 700 to true, 400 to true); val zitto = Array(20) { 30 to false }
        assertEquals("la coda della sua voce non è una persona", false, esito(*coda, *zitto))
        assertEquals("un colpo", false, esito(*coda, 900 to false, 800 to false, *zitto))
        assertEquals("una persona", true, esito(*coda, *Array(5) { 400 to (it > 1) }))
        assertEquals("due parole, una pausa, poi il resto", true, esito(*coda, 400 to false, *Array(12) { 30 to false }, *Array(5) { 400 to (it > 1) }))
        assertEquals("parole che Vosk non conosce", true, esito(*coda, *Array(8) { 400 to false }))
        assertTrue(Logica.suaVoce("stasera danno un film di avventura", "Su Rai Uno stasera danno un film di avventura alle nove."))
        assertFalse(Logica.suaVoce("e su Canale 5 che cosa danno", "Su Rai Uno stasera danno un film di avventura alle nove.")); assertFalse(Logica.suaVoce("alle nove", "Alle nove."))
        assertEquals(1, Logica.nonSue("alle nove basta", "Un film alle nove."))
    }

    /** Banco delle pause, solo sul computer di chi sviluppa: PAUSE = cartella con ambiente_pausa_frase.wav, durate.json e solotv.wav. */
    @Test fun bancoPause() {
        val d = java.io.File(System.getenv("PAUSE") ?: return); val righe = StringBuilder()
        fun volumi(f: java.io.File) = f.readBytes().let { w -> val g = Guadagno(); (44 until w.size - 3199 step 3200).map { i -> g.alza(w.copyOfRange(i, i + 3200), 3200) } }
        val tv = volumi(java.io.File(d, "solotv.wav")); val dur = org.json.JSONArray(java.io.File(d, "durate.json").readText())
        val file = d.listFiles()!!.filter { it.name.count { c -> c == '_' } == 2 }.map { it to volumi(it) }
            for (a in listOf("quieto", "lontano", "tv")) { righe.append("  $a:")
                for (q in listOf(0, 6, 10, 13, 16)) { var tagliate = 0; var mai = 0; val attese = ArrayList<Double>(); var n = 0
                    file.filter { it.first.name.startsWith("${a}_%02d".format(q)) }.forEach { (f, v) -> n++
                        val i = f.nameWithoutExtension.takeLast(2).toInt(); val fine = 5 + (dur.getJSONArray(i).getDouble(0) + dur.getJSONArray(i).getDouble(1)) * 10 + if (q == 0) 1 else q
                        val s = Vicino(); repeat(200) { s.aspetta(if (a == "tv") tv[it] * 130 / 300 else 15.0) }; s.comincia()
                        val k = v.indexOfFirst { s.finita(it) }; if (k < 0) mai++ else if (k < fine - 3) tagliate++ else attese.add(k - fine) }
                    righe.append("  %.1fs tagliate %d/%d mai %d attesa %.1f |".format(if (q == 0) .1 else q / 10.0, tagliate, n, mai, attese.average() / 10)) }
                righe.append("\n") }
        java.io.File(d, "esito.txt").writeText(righe.toString())
    }

    /** Banco con registrazioni vere, solo sul computer di chi sviluppa: ECO = cartella con mic.f32, voce.f32 e persone_*.f32 a 16 kHz. */
    @Test fun bancoEco() {
        fun leggi(f: java.io.File) = java.nio.ByteBuffer.wrap(f.readBytes()).order(java.nio.ByteOrder.LITTLE_ENDIAN).asFloatBuffer().let { b -> FloatArray(b.remaining()).also(b::get) }
        for (d in (System.getenv("ECO") ?: return).split(';').map { java.io.File(it) }) {
            val mic = leggi(java.io.File(d, "mic.f32")); val voce = leggi(java.io.File(d, "voce.f32")); val righe = StringBuilder()
            val e = Eco(); for (k in 1..3) righe.append("da solo, volta $k: ${sente(mic, voce, e)} resa ${e.resa} picco ${e.massimo}\n")
            for (f in d.listFiles()!!.filter { it.name.startsWith("persone") }.sorted()) { val a = Eco(); sente(mic, voce, a); righe.append("${f.name} ${sente(leggi(f), voce, a).firstOrNull()}\n") }
            val t = System.nanoTime(); sente(mic, voce); righe.append("ms per secondo ${(System.nanoTime() - t) / 1e6 / (mic.size / 16000)}\n")
            java.io.File(d, "esito.txt").writeText(righe.toString())
        }
    }
}
