package org.prandoni.bot

import org.junit.Assert.*
import org.junit.Test
import kotlin.random.Random

class DoveTest {
    private var ora = 1_000_000L
    /** Una lampada cambia e il sensore passa da [a] a [b] dopo un terzo di secondo. */
    private fun Dove.scena(id: String, stanza: String, accesa: Boolean, a: Float, b: Float): Boolean {
        lux(a, ora); ora += 5000; lampada(id, stanza, accesa, ora); lux(b, ora + 350); ora += 5000; return conta(ora)
    }

    @Test fun lampade() {
        val d = Dove(); assertFalse(d.scena("l1", "Cucina", true, 4f, 4f)); assertEquals("", d.stanza)
        assertTrue(d.scena("s1", "Sala", true, 4f, 28f)); assertEquals("Sala", d.stanza); assertFalse("una prova sola non basta", d.sicuro)
        assertTrue(d.scena("s1", "Sala", false, 28f, 4f)); assertTrue(d.sicuro); assertEquals("s1", d.migliore())
        assertFalse(d.scena("c1", "Camera", true, 4f, 9f)); assertEquals("un po' di luce dalla porta non lo sposta", "Sala", d.stanza)
        d.scena("s1", "Sala", true, 4f, 28f); d.scena("s1", "Sala", false, 4f, 4f); assertFalse("la sua lampada non arriva più", d.sicuro)
        d.mosso(); assertEquals("", d.stanza); assertEquals("", d.migliore()); assertTrue("ricorda dov'era", "Sala" in d.nota(""))
        assertTrue("una seconda lampada fa poca differenza", d.scena("s2", "Sala", true, 20f, 24f))
    }

    /** A schermo spento il sensore tace: la lampada della sua stanza non deve fargli credere di essere altrove. */
    @Test fun schermoSpento() {
        val d = Dove(); d.scena("s1", "Sala", true, 4f, 28f); d.scena("s1", "Sala", false, 28f, 4f); assertTrue(d.sicuro)
        d.lampada("s1", "Sala", true, ora); d.buio(); ora += 6000; assertFalse(d.conta(ora)); assertTrue(d.sicuro)
        d.lampada("s1", "Sala", false, ora); ora += 6000; assertFalse("senza misure non decide", d.conta(ora)); assertTrue(d.sicuro)
    }

    @Test fun insieme() {
        val d = Dove(); d.lux(4f, ora); ora += 5000; d.lampada("s1", "Sala", true, ora); d.lampada("c1", "Cucina", true, ora + 300); d.lux(30f, ora + 400); ora += 6000
        assertFalse("due stanze nello stesso momento", d.conta(ora)); assertEquals("", d.stanza)
        assertFalse("di giorno non si vede la differenza", d.scena("s1", "Sala", true, 400f, 410f)); assertEquals("", d.stanza)
    }

    @Test fun detto() {
        val stanze = mapOf("Sala" to listOf("soggiorno"), "Cucina" to listOf("cucina"), "Camera" to listOf("camera"))
        fun d(t: String, ora: String = "") = Dove.detta(t, stanze, ora)
        assertEquals("Cucina" to "", d("Sei in cucina.")); assertEquals("Sala" to "", d("adesso ti ho spostato in soggiorno")); assertEquals("Sala" to "sulla mensola", d("Guarda che ti trovi in sala, sulla mensola"))
        assertEquals("Cucina" to "sulla mensola", d("ti ho messo sulla mensola in cucina")); assertEquals("Camera" to "vicino alla finestra", d("ti ho messo vicino alla finestra", "Camera"))
        for (t in listOf("Sei in cucina?", "sei sulla strada giusta", "sei in ritardo", "Accendi la luce in cucina", "sono in cucina", "sei nel cuore di tutti noi")) assertNull(t, d(t, "Sala"))
    }

    @Test fun posti() {
        fun stanza(seme: Int) = Random(seme).let { r -> val q = List(12) { listOf(r.nextInt(70), r.nextInt(50), 6 + r.nextInt(25), 6 + r.nextInt(20), 40 + r.nextInt(180)) }
            IntArray(80 * 60) { i -> val x = i % 80; val y = i / 80; q.lastOrNull { x in it[0] until it[0] + it[2] && y in it[1] until it[1] + it[3] }?.get(4) ?: 90 } }
        fun luce(g: IntArray, k: Float, seme: Int) = Random(seme).let { r -> IntArray(g.size) { (g[it] * k + r.nextInt(5)).toInt().coerceIn(0, 255) } }
        val a = stanza(1); val b = stanza(2); val d = Dove()
        d.detto("Sala", "sulla mensola"); d.guarda(Dove.impronta(luce(a, 1f, 3), 80)); d.detto("Cucina", ""); d.guarda(Dove.impronta(luce(b, 1f, 4), 80)); assertEquals(2, d.postiNoti)
        d.mosso(); assertTrue("con metà luce", d.guarda(Dove.impronta(luce(a, .5f, 5), 80))); assertEquals("Sala", d.stanza); assertEquals("sulla mensola", d.punto); assertFalse("dalla vista è solo un «credo»", d.sicuro)
        d.mosso(); assertFalse("un posto mai visto", d.guarda(Dove.impronta(stanza(9), 80)))
        // resta dopo un riavvio; se è stato spento a lungo non ne è più certo
        d.detto("Cucina", "sul tavolo"); val j = d.json(1000)
        Dove().apply { leggi(j, 60_000); assertTrue(sicuro); assertEquals("sul tavolo", punto); assertEquals(2, postiNoti) }
        Dove().apply { leggi(j, 9_000_000); assertEquals("Cucina", stanza); assertFalse(sicuro); assertEquals("ricordo", come)
            assertTrue("portato altrove da spento: se ne accorge guardando", guarda(Dove.impronta(luce(a, .7f, 6), 80))); assertEquals("Sala", stanza); assertEquals("vista", come) }
    }

    @Test fun voceNaturale() {
        assertEquals(listOf("Va bene, accendo la luce."), Logica.pezzi("Va bene, accendo la luce."))
        val l = "Certo, eccoti il tempo di oggi. " + "Domani mattina ci sarà un po' di nebbia in pianura. ".repeat(6)
        Logica.pezzi(l).let { assertEquals(l.trim(), it.joinToString(" ")); assertEquals("la prima è corta", "Certo, eccoti il tempo di oggi.", it[0]); assertTrue(it.size in 3..4) }
        assertEquals(listOf("Vedo una mela rossa col picciolo marrone,", "appoggiata su un ripiano."), Logica.pezzi("Vedo una mela rossa col picciolo marrone, appoggiata su un ripiano."))
        val wav = "RIFF".toByteArray() + ByteArray(4) + "WAVEfmt ".toByteArray() + byteArrayOf(16, 0, 0, 0) + ByteArray(16) + "data".toByteArray() + byteArrayOf(4, 0, 0, 0, 1, 2, 3, 4)
        assertArrayEquals(byteArrayOf(1, 2, 3, 4), Logica.pcm(wav)); assertNull(Logica.pcm(ByteArray(100)))
        assertEquals(setOf("Uomo 1", "Donna 1"), Voce.NATURALI.values.map { it.second }.toSet()); val y = java.io.File("../home-assistant/bot.yaml").readText()
        assertTrue("in plancia ci sono tutte", "options: [${(Voce.NATURALI.keys + Voce.VOCI.keys).joinToString(", ")}]" in y)
        assertTrue(Casa.NON_SO in java.io.File("../home-assistant/coscienza.yaml").readText())
    }
}
