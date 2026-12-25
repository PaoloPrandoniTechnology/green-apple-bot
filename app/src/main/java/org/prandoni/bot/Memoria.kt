package org.prandoni.bot

import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** I ricordi stanno nel server della cartella memoria/. Se non risponde il bot parla lo stesso, solo senza ricordare. */
class Memoria(private val pref: SharedPreferences, http: OkHttpClient) {
    private val ui = Handler(Looper.getMainLooper())
    private val svelto = http.newBuilder().callTimeout(300, TimeUnit.MILLISECONDS).build()
    private val calmo = http.newBuilder().callTimeout(15, TimeUnit.SECONDS).build()
    private val parla = http.newBuilder().callTimeout(8, TimeUnit.SECONDS).build()
    private var abbinando = false; private var rifiutato = 0L

    /** I ricordi e il carattere di adesso da mettere accanto alla domanda, null se non ha risposto. Sempre sul thread principale, al più dopo 300 ms. */
    fun ricorda(persona: String, domanda: String, conv: String, iniziativa: Boolean, poi: (JSONObject?) -> Unit) =
        chiama(svelto, "ricorda", JSONObject().put("persona", persona).put("domanda", domanda).put("conv", conv).put("iniziativa", iniziativa), poi)

    /** Una cosa successa al bot (una carezza, una botta, la batteria): gli sposta l'umore. "" = vuole solo sapere di che umore è. */
    fun evento(tipo: String, persona: String, poi: (JSONObject?) -> Unit) = chiama(calmo, "evento", JSONObject().put("tipo", tipo).put("persona", persona), poi)

    fun scambio(persona: String, conv: String, detto: String, risposta: String) =
        chiama(calmo, "scambio", JSONObject().put("persona", persona).put("conv", conv).put("detto", detto).put("risposta", risposta)) {}

    /** Una conversazione finita da far leggere a Gemini, o null. */
    fun compito(poi: (JSONObject?) -> Unit) = chiama(calmo, "compito", JSONObject()) { poi(it?.takeIf { c -> c.has("domanda") }) }

    fun esito(compito: JSONObject, testo: String) =
        chiama(calmo, "esito", JSONObject().put("conv", compito.getString("conv")).put("persona", compito.getString("persona")).put("fino", compito.getInt("fino")).put("testo", testo)) {
            Diario.scrivi(if (it == null) "memoria: risposta di Gemini non valida" else "memoria: ${it.optInt("nuovi")} ricordi nuovi")
        }

    private fun b(x: ByteArray?) = x?.let { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) }
    /** L'elenco dei suoni con gli esempi. */
    fun suoni(poi: (JSONObject?) -> Unit) = chiama(calmo, "suoni", JSONObject(), poi)
    fun esempio(suono: Int, impronta: ByteArray, wav: ByteArray?, simile: Float, poi: (Boolean) -> Unit) =
        chiama(calmo, "suoni/esempio", JSONObject().put("suono", suono).put("impronta", b(impronta)).put("audio", b(wav)).put("simile", simile.toDouble())) { poi(it != null) }

    /** Il numero del suono nuovo, 0 se non è andata. */
    fun nuovoSuono(nome: String, poi: (Int) -> Unit) = chiama(calmo, "suoni/nuovo", JSONObject().put("nome", nome)) { poi(it?.optInt("id") ?: 0) }
    fun frase(suono: Int, frase: String, poi: (Boolean) -> Unit) = chiama(calmo, "suoni/cambia", JSONObject().put("id", suono).put("frase", frase)) { poi(it != null) }
    /** Che cosa è successo stanotte, "" se niente o se non risponde subito: chi arriva non deve aspettare. */
    fun mattino(persona: String, poi: (String) -> Unit) = chiama(svelto, "mattino", JSONObject().put("persona", persona)) { poi(it?.optString("testo").orEmpty()) }

    /** Un evento della guardia; [poi] riceve il suo numero, 0 se non è andata. */
    fun guardia(e: Evento, poi: (Int) -> Unit) {
        chiama(calmo, "guardia", JSONObject().put("tipo", e.tipo).put("testo", e.testo).put("chi", e.chi).put("importanza", e.importanza).put("foto", b(e.foto)).put("audio", b(e.wav)).put("suono", e.suono).put("sicuro", e.sicuro).put("impronta", b(e.impronta))) { poi(it?.optInt("id") ?: 0) }
    }
    /** Un animale di casa davanti alla telecamera, riconosciuto. */
    fun visto(nome: String) = chiama(calmo, "animali/visto", JSONObject().put("nome", nome)) {}
    /** Uno presentato a voce, coi colori del mantello se lo si vede. */
    fun animale(nome: String, colori: List<FloatArray>, poi: (Boolean) -> Unit) =
        chiama(calmo, "animali/esempio", JSONObject().put("nome", nome).put("colori", org.json.JSONArray(colori.map { c -> org.json.JSONArray(c.map { it.toDouble() }) }))) { poi(it != null) }
    /** Che canzone è: l'audio va solo al server di casa, che manda a Shazam l'impronta. Null se il server non risponde. */
    fun canzone(wav: ByteArray, chiesta: Boolean, poi: (JSONObject?) -> Unit) = chiama(calmo, "musica", JSONObject().put("audio", b(wav)).put("chiesta", chiesta), poi)
    /** Il WAV della voce naturale, null se il server non riesce. */
    fun voce(testo: String, chi: String, poi: (ByteArray?) -> Unit) = chiama(parla, "voce", JSONObject().put("testo", testo).put("chi", chi)) { r ->
        poi(try { r?.optString("audio")?.takeIf { it.isNotEmpty() }?.let { android.util.Base64.decode(it, android.util.Base64.DEFAULT) } } catch (_: IllegalArgumentException) { null })
    }
    /** Che cosa dice l'audio (16 kHz mono), capito da un computer di casa; "" se non riesce. */
    fun ascolta(pcm: ByteArray, poi: (String) -> Unit) = chiama(parla, "ascolta", JSONObject().put("audio", b(pcm))) { poi(it?.optString("testo").orEmpty().trim()) }
    /** Un fatto della sua storia: si è acceso, l'hanno mosso, sa dov'è. */
    fun vive(d: JSONObject) = chiama(calmo, "coscienza", d) {}
    fun identifica(id: Int, chi: String) = chiama(calmo, "guardia", JSONObject().put("id", id).put("chi", chi)) {}
    fun descrivi(id: Int, testo: String) = chiama(calmo, "guardia", JSONObject().put("id", id).put("testo", testo)) {}

    /** Cancella tutto quello che sa di una persona. */
    fun dimentica(persona: String, poi: (Boolean) -> Unit) = chiama(calmo, "dimentica", JSONObject().put("persona", persona)) { poi(it != null) }

    private fun chiama(c: OkHttpClient, cosa: String, d: JSONObject, poi: (JSONObject?) -> Unit) {
        if (URL.isEmpty()) return poi(null)          // installato senza memoria
        val chiave = pref.getString("memoria", null)
        if (chiave == null) { abbina(); return poi(null) }
        manda(c, cosa, d, chiave) { codice, r ->
            if (codice == 401) pref.edit().remove("memoria").apply()          // chiave rifatta sul server: la prossima volta si riabbina
            if (codice != 200) Diario.scrivi("memoria $cosa: ${if (codice == 0) "non risponde" else codice}")
            poi(r)
        }
    }

    /** La chiave viene data una volta sola: dopo il primo telefono non entra più nessuno. */
    private fun abbina() {
        if (abbinando || System.currentTimeMillis() - rifiutato < 3600_000) return
        abbinando = true
        manda(calmo, "abbina", JSONObject(), "") { codice, r ->
            abbinando = false
            if (codice == 403) rifiutato = System.currentTimeMillis()
            r?.optString("chiave")?.takeIf { it.isNotEmpty() }?.let { pref.edit().putString("memoria", it).apply() }
            Diario.scrivi("memoria: abbinamento $codice")
        }
    }

    private fun manda(c: OkHttpClient, cosa: String, d: JSONObject, chiave: String, poi: (Int, JSONObject?) -> Unit) {
        val r = Request.Builder().url("$URL/$cosa").header("Authorization", "Bearer $chiave").post(d.toString().toRequestBody("application/json".toMediaType())).build()
        c.newCall(r).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { ui.post { poi(0, null) } }
            override fun onResponse(call: Call, response: Response) {
                val (codice, j) = try { response.use { it.code to if (it.code == 200) JSONObject(it.body!!.string()) else null } }
                    catch (e: IOException) { return onFailure(call, e) } catch (_: org.json.JSONException) { 0 to null }
                ui.post { poi(codice, j) }
            }
        })
    }

    private companion object { const val URL = BuildConfig.MEMORIA }
}
