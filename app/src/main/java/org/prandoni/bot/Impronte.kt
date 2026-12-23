package org.prandoni.bot

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Nome → impronte (di un viso o di una voce), in un file della cartella privata dell'app: mai in rete, in Home Assistant o su GitHub. */
class Impronte(private val archivio: File) {
    val note: MutableMap<String, List<FloatArray>> = leggi()

    fun impara(nome: String, nuove: List<FloatArray>) { note[nome] = (note[nome].orEmpty() + nuove).takeLast(20); salva() }
    fun sostituisci(nome: String, nuove: List<FloatArray>) { note[nome] = nuove; salva() }
    fun dimentica(nome: String): Boolean { val c = note.keys.firstOrNull { it.equals(nome, true) } ?: return false; note.remove(c); salva(); return true }

    private fun leggi(): MutableMap<String, List<FloatArray>> = try {
        val j = JSONObject(String(android.util.AtomicFile(archivio).readFully()))
        j.keys().asSequence().associateWithTo(LinkedHashMap()) { n -> j.getJSONArray(n).let { l -> (0 until l.length()).map { i -> l.getJSONArray(i).let { a -> FloatArray(a.length()) { k -> a.getDouble(k).toFloat() } } } } }
    } catch (e: java.io.FileNotFoundException) { LinkedHashMap() }
    catch (e: org.json.JSONException) { Diario.scrivi("${archivio.name} illeggibile, messo da parte"); archivio.renameTo(File(archivio.path + ".rotto")); LinkedHashMap() }

    private fun salva() {
        val j = JSONObject(); note.forEach { (n, l) -> j.put(n, JSONArray(l.map { i -> JSONArray(i.map { it.toDouble() }) })) }
        val a = android.util.AtomicFile(archivio)          // togliendo la corrente a metà resta il file di prima
        try { val s = a.startWrite(); try { s.write(j.toString().toByteArray()); a.finishWrite(s) } catch (e: java.io.IOException) { a.failWrite(s); throw e } }
        catch (e: java.io.IOException) { Diario.scrivi("${archivio.name} non salvato", e) }
    }
}
