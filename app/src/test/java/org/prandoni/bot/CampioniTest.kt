package org.prandoni.bot

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.PI
import kotlin.math.sin

class CampioniTest {
    private val caso = java.util.Random(1)
    /** Un motivetto: note in hertz, un quarto di secondo l'una. */
    private fun suona(vararg note: Int, forte: Double = 3000.0, fruscio: Double = 20.0, silenzio: Double = 1.0, dura: Double = 4.0) = ShortArray((dura * 16000).toInt()) {
        val t = it / 16000.0 - silenzio; val n = (t / .25).toInt()
        ((if (t >= 0 && n < note.size && note[n] > 0) forte * (sin(2 * PI * note[n] * t) + .4 * sin(4 * PI * note[n] * t)) else 0.0) + caso.nextGaussian() * fruscio).toInt().coerceIn(-32767, 32767).toShort()
    }
    private fun suono(id: Int, si: List<ShortArray>, no: List<ShortArray> = emptyList()) = Suono(id, "", "s$id", "{}", si.map { Note.Esempio(Note.impronta(Note.righe(it))!!) }, no.map { Note.Esempio(Note.impronta(Note.righe(it))!!) })
    /** Come dal microfono: mezzo secondo alla volta. Ritorna "id" o "id?" per ogni volta che l'ha sentito. */
    private fun ascolta(suoni: List<Suono>, vararg pezzi: ShortArray): List<String> {
        val u = ArrayList<String>(); val o = Udito({ s, sicuro -> u.add("${s.id}" + if (sicuro) "" else "?") }, {}); o.suoni = suoni; var ora = 100_000L
        val tutto = pezzi.fold(ShortArray(0)) { a, b -> a + b } + ShortArray(48000); var i = 0; val r = Note.righe(tutto)
        while (i < r.size) { o.guarda(r.subList(i, minOf(r.size, i + 16)), ora); i += 16; ora += 512 }
        return u
    }

    private val citofono = intArrayOf(880, 1100, 880, 1100, 880, 1100)
    @Test fun riconosceSoloQuelloInsegnato() {
        val c = suono(1, listOf(suona(*citofono)))
        assertEquals("piano e con più fruscio", listOf("1"), ascolta(listOf(c), suona(*citofono, forte = 400.0, fruscio = 60.0)))
        assertEquals("altre note", emptyList<String>(), ascolta(listOf(c), suona(700, 930, 700, 930, 700, 930)))
        assertEquals("solo fruscio", emptyList<String>(), ascolta(listOf(c), suona(fruscio = 2000.0)))
        assertEquals("tre volte di fila è una notizia sola", listOf("1"), ascolta(listOf(c), suona(*citofono), suona(*citofono), suona(*citofono)))
        assertEquals("senza esempi non si inventa niente", emptyList<String>(), ascolta(listOf(suono(2, emptyList())), suona(*citofono)))
        assertEquals("suoni.py controlla la misura", 62 * 117, Note.TEMPI * Note.NOTE)
        assertNull(Note.impronta(Note.righe(suona(fruscio = 300.0)))); assertNull(Note.impronta(emptyList()))
    }
    @Test fun leCorrezioniLoRendonoPreciso() {
        val simile = suona(880, 1100, 880, 1100, 0, 0)
        val prima = ascolta(listOf(suono(1, listOf(suona(*citofono)))), simile)
        assertTrue("prima si sbaglia: $prima", prima.isNotEmpty())
        assertEquals("dopo «non era lui» sta zitto", emptyList<String>(), ascolta(listOf(suono(1, listOf(suona(*citofono)), listOf(simile))), simile))
        assertTrue("e quello vero lo sente ancora", ascolta(listOf(suono(1, listOf(suona(*citofono)), listOf(simile))), suona(*citofono)).single().startsWith("1"))
        assertEquals(listOf(2, 1, 1, 0, 0), listOf(Note.decide(.8f, .2f), Note.decide(.8f, .78f), Note.decide(.6f, 0f), Note.decide(.6f, .7f), Note.decide(.4f, 0f)))
    }
    @Test fun unForseNonZittisceUnaCertezza() {
        val meta = suona(880, 1100, 880, 1100, 0, 0, fruscio = 20.0); val u = ascolta(listOf(suono(1, listOf(suona(*citofono)), listOf(suona(880, 1100, 880, 0, 0, 0)))), meta, suona(*citofono))
        assertTrue("$u", u.last() == "1")
    }
    @Test fun chiedeCheSuonoE() {
        fun conta(suoni: List<Suono>): Int { var n = 0
            val o = Udito({ _, _ -> }, {}, { n++ }); o.suoni = suoni; val r = Note.righe(suona(*citofono, silenzio = 2.0, dura = 7.0)); for (i in r.indices step 16) o.guarda(r.subList(i, minOf(r.size, i + 16)), 100_000 + i * 32L); return n }
        assertEquals("uno che non conosce", 1, conta(emptyList())); assertEquals("uno che conosce già", 0, conta(listOf(suono(1, listOf(suona(*citofono))))))
        fun x(vararg n: Int) = Note.impronta(Note.righe(suona(*n)))!!
        val ora = 3600_000L; val g = Ignoti()
        assertNull(g.sente(x(*citofono), 0)); assertNull("tre squilli di fila", g.sente(x(*citofono), 5000)); assertNull(g.sente(x(700, 930, 700, 930, 700, 930), 6000)); assertNull(g.sente(x(*citofono), ora))
        val c = g.sente(x(*citofono), 2 * ora); assertEquals("alla terza volta", 3, c!!.impronte.size); c.chiesto = true; assertNull("non insiste", g.sente(x(*citofono), 3 * ora)); assertEquals(2, g.gruppi.size)
    }
    @Test fun imparaDopoUnSilenzio() {
        var n = 0; val o = Udito({ _, _ -> fail() }, { n++ }); o.suoni = listOf(suono(1, listOf(suona(*citofono)))); o.insegna = true
        val r = Note.righe(suona(*citofono, dura = 5.0) + suona(*citofono, dura = 5.0)); for (i in r.indices step 16) o.guarda(r.subList(i, minOf(r.size, i + 16)), i * 32L)
        assertEquals(2, n)
    }

    /** Banco: BANCO=cartella con wav/, varianti/ e nuovi/. Insegna 60 suonerie da due registrazioni difficili e fa sentire tutto il resto. */
    @Test fun banco() {
        val b = System.getenv("BANCO")?.let(::File) ?: return
        fun leggi(f: File): ShortArray { val x = f.readBytes(); val da = String(x, 0, 200, Charsets.ISO_8859_1).indexOf("data") + 8; return ShortArray(minOf((x.size - da) / 2, 7 * 16000)) { ((x[da + 2 * it].toInt() and 255) or (x[da + 2 * it + 1].toInt() shl 8)).toShort() } }
        val w = listOf("wav", "varianti", "nuovi").flatMap { File(b, it).listFiles()!!.toList() }.associate { it.name.removeSuffix(".wav") to leggi(it) }
        val nomi = w.keys.filter { it.startsWith("zz") && "@" !in it }.sorted()
        val suoni = nomi.mapIndexedNotNull { i, n -> val e = listOf("@lontano", "@eco").mapNotNull { v -> Note.impronta(Note.righe(w[n + v]!!)) }; println("$n esempi ${e.size}"); if (e.isEmpty()) null else Suono(i, "", n, "{}", e.map { Note.Esempio(it) }, emptyList()) }
        val da = System.nanoTime(); var mezzi = 0; var giusti = 0; var forse = 0; var scambi = 0; var muti = 0; var falsi = 0; var falsiForse = 0; val n = w.filter { "@lontano" !in it.key && "@eco" !in it.key }
        for ((f, s) in n) {
            mezzi += s.size / 8000 + 6; val r = ascolta(suoni, ShortArray(8000), s); val io = nomi.indexOf(f.substringBefore("@"))
            if (io >= 0) { if ("$io" in r) giusti++ else if ("$io?" in r) forse++ else { muti++; println("muto $f") }; r.filter { it.trimEnd('?') != "$io" }.forEach { if ('?' !in it) { scambi++; println("scambio $f -> ${nomi[it.toInt()]}") } } }
            else r.forEach { if ('?' in it) falsiForse++ else { falsi++; println("falso $f -> ${nomi[it.toInt()]}") } }
        }
        println("ESITO giusti $giusti, forse $forse, muti $muti, scambi sicuri $scambi; rumori di casa ${n.keys.count { !it.startsWith("zz") }}: falsi $falsi, forse $falsiForse; ${(System.nanoTime() - da) / 1000 / mezzi} µs ogni mezzo secondo con ${suoni.size} suoni")
    }
}
