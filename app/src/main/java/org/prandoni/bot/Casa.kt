package org.prandoni.bot

import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.toByteString
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Collegamento a Home Assistant: accesso, impostazioni dal vivo e conversazione con la pipeline di Assist. */
class Casa(private val pref: SharedPreferences, private val eventi: Eventi) {
    /** Sempre chiamati sul thread principale. */
    interface Eventi {
        fun collegata(si: Boolean)
        fun serveAccesso()
        fun impostazioni(valori: Map<String, String>)
        fun capito(testo: String)
        /** Vero se la frase è per il bot (un nome, «dimenticami»): non va a Gemini. */
        fun mio(testo: String): Boolean
        /** I nomi a cui risponde. */
        fun nomi(): List<String>
        /** Vero se di sicuro parlavano con lui. */
        fun diretto(testo: String): Boolean
        /** Nome di chi ha davanti, "" se non lo sa. */
        fun chi(): String
        /** Come sta il bot: batteria, telecamera, collegamento. */
        fun corpo(): String
        /** Di che umore è, da -1 a 1. */
        fun umore(quanto: Float)
        fun risposta(testo: String, continua: Boolean)
        fun finita(errore: String?)
    }

    private val http = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).build()
    private val ui = Handler(Looper.getMainLooper())
    private val memoria = Memoria(pref, http)
    private var filo = ""                           // conversazione, per la memoria
    private var detto = ""                          // frase pulita del giro, senza note
    private var capisce: String? = null             // pipeline che legge le conversazioni finite
    private var idCapisce = -1; private var compito: JSONObject? = null
    @Volatile private var ws: WebSocket? = null
    private var chiusa = false
    private var numero = 0
    private var idStati = -1
    private var idPipeline = -1
    private var pipeline: String? = null
    private var scorta: String? = null              // stessa cosa con un altro modello, che ha limiti suoi: entra quando il primo non risponde
    private var scortaFino = 0L                     // fino a quando conviene partire da lei
    private var domanda = ""                        // testo del giro
    private var ripetuta = false                    // la domanda è già passata alla scorta
    private var agito = false                       // Gemini ha già toccato la casa: da qui non si ripete

    // conversazione in corso: prima si trascrive (anche con più richieste in gara), poi si manda il testo a Gemini una volta sola
    private var aperto = false
    private val gara = LinkedHashSet<Int>()         // trascrizioni in corso
    private var idVivo = -1                         // quella che riceve il microfono in diretta
    private var idGiro = -1                         // richiesta col testo
    private var canale = -1
    private var conversazione: String? = null
    private var ultima = 0L
    private val frase = ArrayList<ByteArray>()      // audio di questo giro
    private var mandati = 0                         // blocchi di [frase] già mandati in diretta
    private var tentativi = 0

    val paginaAccesso = "$URL/auth/authorize?response_type=code&client_id=${Uri.encode("$URL/")}&redirect_uri=${Uri.encode(RITORNO)}"

    /** Codice restituito dalla pagina di accesso → token di lunga durata, tenuto solo nelle preferenze private dell'app. */
    fun accedi(codice: String) = token("authorization_code", "code", codice)

    fun collega() {
        if (chiusa) return
        val r = pref.getString("rinnovo", null) ?: return eventi.serveAccesso()
        token("refresh_token", "refresh_token", r)
    }

    fun chiudi() { chiusa = true; ui.removeCallbacksAndMessages(null); ws?.cancel() }

    private fun token(tipo: String, campo: String, valore: String) {
        val corpo = FormBody.Builder().add("grant_type", tipo).add(campo, valore).add("client_id", "$URL/").build()
        http.newCall(Request.Builder().url("$URL/auth/token").post(corpo).build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { ui.post { caduta() } }
            override fun onResponse(call: Call, response: Response) {
                val (codice, testo) = try { response.use { it.code to it.body!!.string() } } catch (e: IOException) { return onFailure(call, e) }
                ui.post {
                    // solo 400 vuol dire accesso revocato: con 403 (indirizzo bloccato) o errori di passaggio l'accesso si tiene e si riprova
                    if (codice == 400) { pref.edit().remove("rinnovo").apply(); eventi.serveAccesso(); return@post }
                    if (codice != 200) return@post caduta()
                    val j = JSONObject(testo)
                    if (j.has("refresh_token")) pref.edit().putString("rinnovo", j.getString("refresh_token")).apply()
                    apri(j.getString("access_token"))
                }
            }
        })
    }

    private fun apri(accesso: String) {
        if (chiusa) return
        ws?.cancel()
        ws = http.newWebSocket(Request.Builder().url(URL.replaceFirst("http", "ws") + "/api/websocket").build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) { ui.post { if (webSocket === ws) messaggio(JSONObject(text), accesso) } }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { ui.post { if (webSocket === ws) caduta() } }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null) }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { ui.post { if (webSocket === ws) caduta() } }
        })
    }

    private fun caduta() {
        ws = null
        eventi.collegata(false)
        if (chiudiGiro()) eventi.finita("collegamento perso")
        ui.removeCallbacks(riprova); if (!chiusa) ui.postDelayed(riprova, 5000)
    }
    private val riprova = Runnable { collega() }

    @Synchronized private fun invia(tipo: String, vararg campi: Pair<String, Any?>): Int {
        val j = JSONObject().put("id", ++numero).put("type", tipo)
        campi.forEach { (k, v) -> if (v != null) j.put(k, v) }
        ws?.send(j.toString())
        return numero
    }

    private fun messaggio(m: JSONObject, accesso: String) {
        when (m.getString("type")) {
            "auth_required" -> ws?.send(JSONObject().put("type", "auth").put("access_token", accesso).toString())
            "auth_invalid" -> caduta()
            "auth_ok" -> {
                numero = 0; idCapisce = -1; compito = null
                idStati = invia("subscribe_entities", "entity_ids" to JSONArray(ENTITA))
                idPipeline = invia("assist_pipeline/pipeline/list")
                eventi.collegata(true)
            }
            "result" -> when {
                m.optBoolean("success") && m.getInt("id") == idPipeline -> {
                    // la pipeline del bot se esiste, altrimenti quella predefinita
                    val l = m.getJSONObject("result").getJSONArray("pipelines")
                    fun id(nome: String) = (0 until l.length()).map { l.getJSONObject(it) }.firstOrNull { it.getString("name") == nome }?.getString("id")
                    pipeline = id(PIPELINE); scorta = id("$PIPELINE riserva"); capisce = id("$PIPELINE memoria")
                }
                !m.optBoolean("success") -> {
                    Diario.scrivi("richiesta rifiutata: ${m.optJSONObject("error")?.optString("code")}")
                    // Home Assistant si sta ancora avviando: senza elenco userebbe la pipeline sbagliata, senza riserva né memoria
                    if (m.getInt("id") == idPipeline) ui.postDelayed({ if (ws != null) idPipeline = invia("assist_pipeline/pipeline/list") }, 5000)
                    if (m.getInt("id") == idGiro || m.getInt("id") in gara) { chiudiGiro(); eventi.finita("rifiutata") }
                }
            }
            "event" -> when (m.getInt("id")) {
                idStati -> eventi.impostazioni(Logica.stati(m.getJSONObject("event")))
                idGiro -> giro(m.getJSONObject("event"))
                idCapisce -> imparato(m.getJSONObject("event"))
                in gara -> trascrizione(m.getInt("id"), m.getJSONObject("event"))
            }
        }
    }

    private fun trascrizione(id: Int, e: JSONObject) {
        val d = e.optJSONObject("data") ?: JSONObject()
        Diario.scrivi("HA ${e.getString("type")} ($id)")      // solo il tipo: quello che si dice in casa non va nel diario
        when (e.getString("type")) {
            "run-start" -> apriCanale(id, d.getJSONObject("runner_data").getInt("stt_binary_handler_id"))
            "stt-vad-end" -> if (id == idVivo) { basta(); eventi.capito("") }
            "stt-end" -> {
                val intero = d.getJSONObject("stt_output").optString("text")
                val diretto = eventi.diretto(intero)
                val testo = Logica.senzaNome(intero, eventi.nomi())          // «Green Apple, accendi la luce» è un comando come gli altri
                if (testo.isNotEmpty() && eventi.mio(testo)) { chiudiGiro(); return }
                parlante()
                fineGara()
                detto = testo; ripetuta = false; agito = false
                val prima = if (diretto) testo.ifEmpty { intero } else "[ascolto] $testo"
                eventi.capito(testo)
                if (Logica.comando(testo)) { domanda = prima; parti() } else accanto(testo, false) {
                    // con una nota accanto Gemini prende per sé anche le frasi della TV (24/12/2026: 4 su 6, senza note nessuna su 3): l'ultima riga lo rimette in riga
                    domanda = prima + (if (diretto || Logica.diLui(testo)) "\n[corpo] ${eventi.corpo()}" else "") + it + (if (diretto) "" else Logica.PER_ME); parti()
                }
            }
            "error" -> {
                Diario.scrivi("trascrizione: ${d.optString("code")}")
                gara.remove(id)
                val silenzio = d.optString("code") == "stt-no-text-recognized"
                if (silenzio || gara.isEmpty() && tentativi >= RISERVE) { chiudiGiro(); eventi.finita(d.optString("code")) }
                else if (gara.isEmpty()) { basta(); ui.removeCallbacks(riserva); riserva.run() }
            }
        }
    }

    private fun parti() = chiedi(scorta != null && System.currentTimeMillis() < scortaFino)

    /** Cerca i ricordi per questa frase; se intanto il giro è finito o ne è cominciato un altro non fa niente. */
    private fun accanto(testo: String, iniziativa: Boolean, poi: (String) -> Unit) {
        val giro = ++turno
        memoria.ricorda(di, testo, filo, iniziativa) { n ->
            if (n == null) filo = nuovoFilo()          // non ha risposto in tempo ma crede di averci già detto tutto: si ricomincia
            umore(n)
            if (aperto && giro == turno) poi(listOf("carattere" to "carattere", "memoria" to "nota").joinToString("") { (nome, campo) -> n?.optString(campo).orEmpty().let { if (it.isEmpty()) "" else "\n[$nome] $it" } })
        }
    }
    private fun umore(r: JSONObject?) { r?.optDouble("umore")?.takeIf { !it.isNaN() }?.let { eventi.umore(it.toFloat()) } }
    /** Gli è successo qualcosa: vedi [Memoria.evento]. */
    fun evento(tipo: String = "") = memoria.evento(tipo, eventi.chi(), ::umore)
    private var turno = 0; private var di = ""
    private fun nuovoFilo() = java.util.UUID.randomUUID().toString()
    /** Chi sta parlando in questo giro. Se è cambiato si volta pagina: né la memoria né Gemini devono mescolare due persone. */
    private fun parlante() {
        val chi = eventi.chi()
        if (chi != di && di.isNotEmpty()) conversazione = null
        if (chi != di || conversazione == null || filo.isEmpty()) filo = nuovoFilo()
        di = chi
    }

    /** Ogni tanto, a riposo: fa leggere a Gemini una conversazione finita e tiene quello che vale la pena ricordare. */
    fun impara() {
        if (ws == null || capisce == null || compito != null && System.currentTimeMillis() - imparaDa < 120_000) return
        imparaDa = System.currentTimeMillis()
        memoria.compito { c ->
            compito = c ?: return@compito
            idCapisce = invia("assist_pipeline/run", "start_stage" to "intent", "end_stage" to "intent",
                "input" to JSONObject().put("text", c.getString("domanda")), "pipeline" to capisce, "timeout" to 90)
        }
    }
    private var imparaDa = 0L
    fun dimentica(persona: String, poi: (Boolean) -> Unit) = memoria.dimentica(persona, poi)

    private fun imparato(e: JSONObject) {
        val c = compito ?: return
        when (e.getString("type")) {
            "intent-end" -> {
                compito = null
                val r = e.optJSONObject("data")?.optJSONObject("intent_output")?.optJSONObject("response") ?: return
                // Google sovraccarico: la conversazione resta da capire e si riprova più tardi
                if (r.optString("response_type") == "error") Diario.scrivi("memoria: Gemini non risponde")
                else memoria.esito(c, r.optJSONObject("speech")?.optJSONObject("plain")?.optString("speech").orEmpty())
            }
            "error" -> { compito = null; Diario.scrivi("memoria: ${e.optJSONObject("data")?.optString("code")}") }
        }
    }

    private fun chiedi(allaScorta: Boolean) {
        idGiro = invia("assist_pipeline/run", "start_stage" to "intent", "end_stage" to "intent",
            "input" to JSONObject().put("text", domanda), "pipeline" to (if (allaScorta) scorta else pipeline), "conversation_id" to conversazione, "timeout" to 60)
        ui.removeCallbacks(appesa); ui.postDelayed(appesa, 6000)
    }

    /** Nessun segno di vita: si annulla la richiesta (così non può più agire) e si prova con l'altro modello. */
    private val appesa: Runnable = Runnable {
        val vecchia = idGiro
        if (vecchia >= 0 && !ripetuta && !agito && scorta != null) { invia("unsubscribe_events", "subscription" to vecchia); altroModello() }
    }

    /** Google sovraccarico o limite finito: la stessa domanda va all'altro modello, ma solo se il primo non ha ancora toccato la casa. */
    private fun altroModello(): Boolean {
        if (ripetuta || agito || scorta == null) return false
        ripetuta = true
        val ora = System.currentTimeMillis(); val eraScorta = ora < scortaFino
        scortaFino = if (eraScorta) 0L else ora + 10 * 60_000
        Diario.scrivi(if (eraScorta) "la scorta non risponde, torno al primo modello" else "il primo modello non risponde, passo alla scorta")
        chiedi(!eraScorta)
        return true
    }

    private fun giro(e: JSONObject) {
        val d = e.optJSONObject("data") ?: JSONObject()
        if (e.getString("type") in setOf("intent-progress", "intent-end", "error")) ui.removeCallbacks(appesa)
        if (e.getString("type") != "intent-progress") Diario.scrivi("HA ${e.getString("type")}")
        else if (d.optJSONObject("chat_log_delta")?.has("tool_calls") == true) agito = true
        when (e.getString("type")) {
            "intent-end" -> d.optJSONObject("intent_output")?.let {
                // l'errore del modello arriva come una risposta qualsiasi, in inglese: non va letto
                if (!d.optBoolean("processed_locally") && it.optJSONObject("response")?.optString("response_type") == "error") {
                    if (!altroModello()) { chiudiGiro(); eventi.finita("sovraccarico") }
                    return
                }
                conversazione = it.optString("conversation_id").ifEmpty { null }
                val parole = it.optJSONObject("response")?.optJSONObject("speech")?.optJSONObject("plain")?.optString("speech").orEmpty().let(Logica::senzaNote)
                if (parole.isNotBlank()) eventi.risposta(parole, it.optBoolean("continue_conversation"))
                // quello che non era per lui non si ricorda, e neanche gli ordini alla casa e chi non è riconosciuto; [detto] vuoto = ha cominciato lui
                if (di.isNotEmpty() && !Logica.zitto(parole) && !Logica.comando(detto) && !d.optBoolean("processed_locally")) memoria.scambio(di, filo, detto, parole)
            }
            "error" -> if (!altroModello()) { Diario.scrivi("pipeline: ${d.optString("code")}"); chiudiGiro(); eventi.finita(d.optString("code")) }
            "run-end" -> if (chiudiGiro()) eventi.finita(null)
        }
    }

    /** Fa partire un giro ascolto → Gemini. L'audio che arriva prima della conferma di HA viene tenuto da parte. */
    @Synchronized fun ascolta() {
        chiudiGiro()
        frase.clear(); mandati = 0; tentativi = 0; aperto = true
        val ora = System.currentTimeMillis()
        if (ora - ultima > 5 * 60_000) conversazione = null       // dopo 5 minuti si ricomincia da capo
        ultima = ora
        idVivo = trascrivi()
    }

    /** È il bot ad attaccare discorso: niente microfono, si chiede a Gemini di cominciare lui da uno spunto. */
    @Synchronized fun inizia(spunto: String) {
        chiudiGiro()
        aperto = true; conversazione = null; ultima = System.currentTimeMillis()
        detto = ""; ripetuta = false; agito = false; parlante()
        accanto(spunto, true) { domanda = (if ("in sospeso:" in it || "vuoi sapere:" in it) "[iniziativa]" else "[iniziativa] Spunto: $spunto") + "\n[corpo] ${eventi.corpo()}$it"; parti() }
    }

    /** La prima volta col modello solito, le riserve con l'altro. */
    private fun trascrivi() = invia("assist_pipeline/run", "start_stage" to "stt", "end_stage" to "stt",
        "input" to JSONObject().put("sample_rate", 16000), "pipeline" to (if (tentativi > 0) scorta ?: pipeline else pipeline), "timeout" to 60).also { gara.add(it) }

    @Synchronized fun audio(b: ByteArray) {
        if (gara.isEmpty() || frase.size >= 150) return
        frase.add(b)
        if (canale >= 0) { manda(canale, b); mandati++ }
    }

    /** Smette di aspettare la risposta. Vero se Gemini aveva già toccato la casa. */
    fun lascia(): Boolean {
        // va annullata anche in Home Assistant, se no il comando arriva lo stesso dopo che l'hanno ripetuto
        if (idGiro >= 0) invia("unsubscribe_events", "subscription" to idGiro)
        chiudiGiro()
        return agito
    }

    /** Fine della frase: da qui si aspetta il testo. */
    @Synchronized fun basta() {
        if (canale >= 0) manda(canale, ByteArray(0))
        canale = -1
        ui.removeCallbacks(riserva); ui.postDelayed(riserva, 2000)
    }

    /**
     * La trascrizione di Google di solito arriva in un secondo, ma ogni tanto resta appesa senza dare errore:
     * si manda la stessa frase con un'altra richiesta e vince la prima che risponde. Il comando parte una volta sola, dopo.
     */
    private val riserva: Runnable = Runnable { synchronized(this) {
        if (!aperto || idGiro >= 0) return@synchronized
        if (++tentativi > RISERVE) { chiudiGiro(); eventi.finita("trascrizione bloccata"); return@synchronized }
        Diario.scrivi("trascrizione lenta, riserva $tentativi")
        trascrivi()
        scadenza()
    } }

    private fun scadenza() { ui.postDelayed(riserva, if (tentativi < RISERVE) 2000 else 8000) }

    @Synchronized private fun apriCanale(id: Int, c: Int) {
        if (id != idVivo) { frase.forEach { manda(c, it) }; manda(c, ByteArray(0)); return }      // riserva: la frase è già tutta qui
        while (mandati < frase.size) manda(c, frase[mandati++])
        canale = c
    }
    private fun manda(c: Int, b: ByteArray) { ws?.send((byteArrayOf(c.toByte()) + b).toByteString()) }

    @Synchronized private fun fineGara() {
        ui.removeCallbacks(riserva); canale = -1
        gara.forEach { invia("unsubscribe_events", "subscription" to it) }
        gara.clear(); idVivo = -1
    }
    @Synchronized private fun chiudiGiro(): Boolean { val c = aperto; fineGara(); ui.removeCallbacks(appesa); idGiro = -1; aperto = false; return c }

    companion object {
        private const val RISERVE = 2
        const val URL = BuildConfig.CASA
        const val RITORNO = "$URL/?auth_callback=1"
        const val PIPELINE = "Green Apple"
        val ENTITA = listOf("input_select.bot_volto", "input_select.bot_colore", "input_select.bot_voce", "input_text.bot_parola", "input_number.bot_volume",
            "input_number.bot_luminosita", "input_number.bot_riposo", "input_boolean.bot_microfono", "input_boolean.bot_telecamera", "input_boolean.bot_sottofondo")
    }
}
