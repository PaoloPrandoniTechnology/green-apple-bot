package org.prandoni.bot

import android.content.SharedPreferences
import android.net.Uri
import android.os.Handler
import android.os.Looper
import okhttp3.Call
import okhttp3.Callback
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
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
        /** Vero se a chiedere è qualcuno di cui si può fidare: l'ha chiamato, o è di casa ed è lì davanti. */
        fun fidato(): Boolean
        /** Nome di chi ha davanti, "" se non lo sa. */
        fun chi(): String
        /** Come sta il bot: batteria, telecamera, collegamento. */
        fun corpo(): String
        /** Di che umore è, da -1 a 1. */
        fun umore(quanto: Float)
        fun risposta(testo: String, continua: Boolean)
        /** Un'operazione delicata aspetta un sì; [quale] va ridato a [esegui]. Arriva prima della risposta che fa la domanda. Falso = non si fida di chi l'ha chiesta. */
        fun sospeso(quale: String): Boolean
        /** Un avviso della casa o un timer scaduto. Vero se c'è qualcuno davanti. */
        fun avviso(testo: String, urgente: Boolean, conserva: Boolean, allarme: Boolean): Boolean
        fun finita(errore: String?)
        /** Dalla plancia: impara questo suono, o 0 = smetti. */
        fun impara(id: Int)
        /** Le stanze di casa coi loro altri nomi, e le lampade che può usare: identificativo → nome e stanza. */
        fun lampade(stanze: Map<String, List<String>>, lampade: Map<String, Pair<String, String>>)
        /** Una lampada si è accesa o spenta adesso. */
        fun lampada(id: String, accesa: Boolean)
        /** L'elenco dei suoni è cambiato. */
        fun suoni()
        /** Qualcuno di casa ha aperto la diretta dalla plancia, o l'ha chiusa. Si ripete ogni dieci secondi finché è aperta. */
        fun diretta(video: Boolean, audio: Boolean, chi: String)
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
    @Volatile private var pronta = false            // accesso riconosciuto: prima, qualunque altro messaggio farebbe chiudere il collegamento a Home Assistant
    private val rimasti = ArrayDeque<Pair<String, JSONObject>>()  // eventi importanti successi mentre era scollegato
    private var numero = 0
    private var idStati = -1
    private var idPipeline = -1
    private var idAvvisi = -1
    private var idDiretta = -1; private var idImpara = -1; private var idSuoni = -1; private var idLuci = -1; private val accese = HashMap<String, Boolean>()
    private var idFatto = -1; private var fatto: ((String) -> Unit)? = null      // operazione delicata mandata, si aspetta l'esito
    private var chiesto: String? = null             // operazione delicata nata in questo giro
    private var controllato = false                 // gli è già stato detto che non ha fatto niente
    private var pipeline: String? = null
    private var scorta: String? = null              // stessa cosa con un altro modello, che ha limiti suoi: entra quando il primo non risponde
    private var scortaFino = 0L                     // fino a quando conviene partire da lei per le risposte
    private var sttScortaFino = 0L                  // e per la trascrizione: servizi diversi, limiti diversi
    private var daScorta = false                    // l'ultima domanda è andata a lei
    private var domanda = ""                        // testo del giro
    private var ripetuta = false                    // la domanda è già passata alla scorta
    private var agito = false                       // Gemini ha già toccato la casa: da qui non si ripete

    // conversazione in corso: prima si trascrive (anche con più richieste in gara), poi si manda il testo a Gemini una volta sola
    private var aperto = false
    private val gara = LinkedHashSet<Int>()         // trascrizioni in corso
    private var guasto: Boolean? = null             // quale modello ha rifiutato questa frase: vero = la scorta
    private val diScorta = HashMap<Int, Boolean>()  // trascrizione → chiesta alla scorta
    private var idVivo = -1                         // quella che riceve il microfono in diretta
    private var idGiro = -1                         // richiesta col testo
    private var canale = -1
    private var conversazione: String? = null
    private var ultima = 0L
    private val frase = ArrayList<ByteArray>()      // audio di questo giro
    private var mandati = 0                         // blocchi di [frase] già mandati in diretta
    private var tentativi = 0; private var fallite = 0
    private var giri = 0; private var giroCasa = 0; private var casaFino = 0L; private var inCasa = false          // la frase la sta trascrivendo il computer di casa, senza Google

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
                    val j = try { JSONObject(testo) } catch (_: org.json.JSONException) { return@post caduta() }
                    if (j.has("refresh_token")) pref.edit().putString("rinnovo", j.getString("refresh_token")).apply()
                    apri(j.getString("access_token"))
                }
            }
        })
    }

    private fun apri(accesso: String) {
        if (chiusa) return
        pronta = false; ws?.cancel()
        ws = http.newWebSocket(Request.Builder().url(URL.replaceFirst("http", "ws") + "/api/websocket").build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) { ui.post { if (webSocket === ws) try { messaggio(JSONObject(text), accesso) } catch (e: org.json.JSONException) { Diario.scrivi("messaggio non capito: ${e.message?.take(60)}") } } }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { ui.post { if (webSocket === ws) caduta() } }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null) }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { ui.post { if (webSocket === ws) caduta() } }
        })
    }

    private fun caduta() {
        ws = null; pronta = false
        eventi.collegata(false)
        esito(Logica.scusa("senza conferma"))
        attese.values.toList().also { attese.clear() }.forEach { it(null) }
        if (chiudiGiro()) eventi.finita("collegamento perso")
        ui.removeCallbacks(riprova); if (!chiusa) ui.postDelayed(riprova, 5000)
    }
    private val riprova = Runnable { collega() }

    @Synchronized private fun invia(tipo: String, vararg campi: Pair<String, Any?>): Int {
        val j = JSONObject().put("id", ++numero).put("type", tipo)
        campi.forEach { (k, v) -> if (v != null) j.put(k, v) }
        if (pronta) ws?.send(j.toString())
        return numero
    }

    private fun messaggio(m: JSONObject, accesso: String) {
        when (m.getString("type")) {
            "auth_required" -> ws?.send(JSONObject().put("type", "auth").put("access_token", accesso).toString())
            "auth_invalid" -> caduta()
            "auth_ok" -> {
                Diario.scrivi("collegato a casa")          // lo cerca l'officina, per sapere se una versione nuova funziona
                numero = 0; pronta = true; idCapisce = -1; compito = null
                idStati = invia("subscribe_entities", "entity_ids" to JSONArray(ENTITA))
                idPipeline = invia("assist_pipeline/pipeline/list")
                idAvvisi = invia("subscribe_events", "event_type" to "bot_avviso")
                idDiretta = invia("subscribe_events", "event_type" to "bot_diretta")
                idImpara = invia("subscribe_events", "event_type" to "bot_impara"); idSuoni = invia("subscribe_events", "event_type" to "bot_suoni")
                accese.clear(); idLuci = -1
                chiediLuci(6)
                // se si è spento a metà, una foto può essere rimasta in Home Assistant
                aspetta("image/list") { r -> r?.optJSONArray("result")?.let { l -> for (i in 0 until l.length()) l.getJSONObject(i).let { if (it.optString("name") == FOTO) invia("image/delete", "image_id" to it.getString("id")) } } }
                while (rimasti.isNotEmpty()) rimasti.removeFirst().let { evento(it.first, it.second) }
                eventi.collegata(true)
            }
            "result" -> when {
                m.getInt("id") in attese -> attese.remove(m.getInt("id"))!!(m)
                m.getInt("id") == idFatto -> esito(m.optJSONObject("result")?.optJSONObject("response")?.optString("risultato").orEmpty().ifEmpty { "Non ci sono riuscito: controlla di persona." })
                m.optBoolean("success") && m.getInt("id") == idPipeline -> {
                    // la pipeline del bot se esiste, altrimenti quella predefinita
                    val l = m.getJSONObject("result").getJSONArray("pipelines")
                    fun id(nome: String) = (0 until l.length()).map { l.getJSONObject(it) }.firstOrNull { it.getString("name") == nome }?.getString("id")
                    pipeline = id(PIPELINE); scorta = id("$PIPELINE riserva"); capisce = id("$PIPELINE memoria")
                }
                !m.optBoolean("success") -> {
                    Diario.scrivi("richiesta rifiutata: ${m.optJSONObject("error")?.optString("code")}")
                    // Home Assistant si sta ancora avviando: senza elenco userebbe la pipeline sbagliata, senza riserva né memoria
                    if (m.getInt("id") == idPipeline) ui.postDelayed({ if (pronta) idPipeline = invia("assist_pipeline/pipeline/list") }, 5000)
                    if (m.getInt("id") == idGiro || m.getInt("id") in gara) { chiudiGiro(); eventi.finita("rifiutata") }
                }
            }
            "event" -> when (m.getInt("id")) {
                idStati -> Logica.stati(m.getJSONObject("event")).let { s ->
                    // conta solo se l'ha preparata Gemini in questo giro: una richiesta fatta da un'altra parte non si conferma qui
                    s[SOSPESO]?.let { chiesto = it.takeIf { aperto && idGiro >= 0 && it.endsWith("|persona") } }
                    eventi.impostazioni(s)
                }
                idLuci -> Logica.stati(m.getJSONObject("event")).forEach { (id, v) -> if (v == "on" || v == "off") { val prima = accese.put(id, v == "on"); if (prima != null && prima != (v == "on")) eventi.lampada(id, v == "on") } else accese.remove(id) }
                idAvvisi -> m.getJSONObject("event").getJSONObject("data").let { d ->
                    val visto = eventi.avviso(d.optString("messaggio"), d.optBoolean("urgente"), d.optBoolean("conserva"), d.optBoolean("allarme"))
                    evento("bot_ricevuto", JSONObject().put("id", d.optString("id")).put("visto", visto))
                }
                idDiretta -> m.getJSONObject("event").getJSONObject("data").let { d -> eventi.diretta(d.optBoolean("video"), d.optBoolean("audio"), d.optString("chi")) }
                idImpara -> eventi.impara(m.getJSONObject("event").getJSONObject("data").optInt("id"))
                idSuoni -> eventi.suoni()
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
            "stt-vad-end" -> if (id == idVivo && canale >= 0) { basta(); eventi.capito("") }          // se il telefono ha già chiuso la frase non si ricomincia ad aspettare
            "stt-end" -> { casaFino = 0L; sentito(d.getJSONObject("stt_output").optString("text")) }
            "error" -> {
                Diario.scrivi("trascrizione: ${d.optString("code")}")
                gara.remove(id); fallite++; if (d.optString("code") == "stt-stream-failed") guasto = diScorta[id]
                // limite del giorno finito: le prossime frasi partono subito dall'altro modello, senza un tentativo a vuoto ogni volta
                if (d.optString("code") == "stt-stream-failed" && scorta != null && diScorta.remove(id) == (ora() < sttScortaFino)) sttScortaFino = if (ora() < sttScortaFino) 0L else ora() + 10 * 60_000
                val silenzio = d.optString("code") == "stt-no-text-recognized"
                if (silenzio || !inCasa && gara.isEmpty() && (tentativi >= RISERVE || fallite >= 2)) { chiudiGiro(); eventi.finita(d.optString("code")) }
                else if (!inCasa && gara.isEmpty()) { basta(); ui.removeCallbacks(riserva); riserva.run() }
            }
        }
    }

    private fun sentito(intero: String) {
        if (BuildConfig.DEBUG) android.util.Log.i("BotProva", "sente: $intero")          // mai nella versione vera
        val diretto = eventi.diretto(intero)
        val testo = Logica.senzaNome(intero, eventi.nomi())          // «Green Apple, accendi la luce» è un comando come gli altri
        if (testo.isNotEmpty() && eventi.mio(testo)) { chiudiGiro(); return }
        parlante()
        fineGara()
        detto = testo; ricomincia()
        // un comando di chi è lì davanti va senza etichetta: così Home Assistant lo esegue da solo, senza aspettare Gemini
        val prima = if (diretto || Logica.luce(testo) && eventi.fidato()) testo.ifEmpty { intero } else "[ascolto] $testo"
        eventi.capito(testo)
        if (Logica.comando(testo)) { domanda = prima; parti() } else accanto(testo, false) {
            // con una nota accanto Gemini prende per sé anche le frasi della TV (24/12/2026: 4 su 6, senza note nessuna su 3): l'ultima riga lo rimette in riga
            domanda = prima + (if (diretto || Logica.diLui(testo)) "\n[corpo] ${eventi.corpo()}" else "") + it + (if (diretto) "" else if (eventi.fidato()) Logica.DAVANTI else Logica.PER_ME); parti()
        }
    }
    private fun ricomincia() { ripetuta = false; agito = false; controllato = false; chiesto = null }
    var finta = false          // in prova non si scrive niente nei ricordi veri
    /** Solo per le prove: come se avesse trascritto [testo]. Dopo, l'app va riavviata. */
    fun prova(testo: String) { finta = true; chiudiGiro(); aperto = true; sentito(testo) }

    private fun evento(tipo: String, dati: JSONObject) { invia("fire_event", "event_type" to tipo, "event_data" to dati) }
    /** «Sono acceso»: se smette di dirlo Home Assistant avvisa sul telefono. */
    fun vivo(carica: Int, inCarica: Boolean) { if (pronta) evento("bot_vivo", JSONObject().put("carica", carica).put("in_carica", inCarica)) }

    /** Dopo un sì. Parte una volta sola: Home Assistant toglie la richiesta prima di eseguirla, e qui non si ripete mai. */
    fun esegui(quale: String, poi: (String) -> Unit) {
        fatto = poi
        idFatto = invia("call_service", "domain" to "script", "service" to "bot_esegui", "service_data" to JSONObject().put("quale", quale), "return_response" to true)
        ui.postDelayed(senzaEsito, 15_000)
    }
    private val senzaEsito = Runnable { esito(Logica.scusa("senza conferma")) }
    private fun esito(testo: String) { ui.removeCallbacks(senzaEsito); idFatto = -1; fatto?.let { fatto = null; it(testo) } }
    /** Qualcuno ha fermato l'allarme di un timer: niente telefono né altoparlanti. */
    fun fermato() { invia("call_service", "domain" to "input_boolean", "service" to "turn_off", "service_data" to JSONObject().put("entity_id", ALLARME)) }
    fun rinuncia() { invia("call_service", "domain" to "input_text", "service" to "set_value", "service_data" to JSONObject().put("entity_id", SOSPESO).put("value", "")) }

    private val attese = HashMap<Int, (JSONObject?) -> Unit>()          // richiesta → chi aspetta la risposta; null se cade il collegamento
    private fun aspetta(tipo: String, vararg campi: Pair<String, Any?>, poi: (JSONObject?) -> Unit) {
        if (!pronta) return poi(null)
        val n = invia(tipo, *campi); attese[n] = poi
        ui.postDelayed({ if (attese[n] === poi) { attese.remove(n); poi(null) } }, 60_000)          // se no la foto resterebbe là e nessuno saprebbe niente
    }

    /** Un accesso fresco per una richiesta sola: quello del collegamento dura mezz'ora. null se non si riesce. */
    private fun pass(poi: (String?) -> Unit) {
        val corpo = FormBody.Builder().add("grant_type", "refresh_token").add("refresh_token", pref.getString("rinnovo", null) ?: return poi(null)).add("client_id", "$URL/").build()
        http.newCall(Request.Builder().url("$URL/auth/token").post(corpo).build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { ui.post { poi(null) } }
            override fun onResponse(call: Call, response: Response) {
                val a = try { response.use { if (it.code == 200) JSONObject(it.body!!.string()).getString("access_token") else null } } catch (_: IOException) { null } catch (_: org.json.JSONException) { null }
                ui.post { poi(a) }
            }
        })
    }

    /** Fa vedere [foto] a Gemini passando da Home Assistant, che la tiene solo il tempo di rispondere. [poi] riceve la risposta, "" se non è andata. */
    fun guarda(foto: ByteArray, domanda: String, poi: (String) -> Unit) = pass { accesso ->
        if (accesso == null) return@pass poi("")
        val corpo = MultipartBody.Builder().setType(MultipartBody.FORM).addFormDataPart("file", FOTO, foto.toRequestBody("image/jpeg".toMediaType())).build()
        http.newCall(Request.Builder().url("$URL/api/image/upload").header("Authorization", "Bearer $accesso").post(corpo).build()).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { Diario.scrivi("foto non consegnata", e); ui.post { poi("") } }
            override fun onResponse(call: Call, response: Response) {
                val id = try { response.use { if (it.code == 200) JSONObject(it.body!!.string()).getString("id") else { Diario.scrivi("foto rifiutata: ${it.code}"); null } } }
                    catch (e: IOException) { return onFailure(call, e) } catch (_: org.json.JSONException) { null }
                ui.post {
                    if (id == null) return@post poi("")
                    aspetta("call_service", "domain" to "script", "service" to "bot_guarda", "return_response" to true,
                        "service_data" to JSONObject().put("media", "media-source://image_upload/$id").put("domanda", domanda)) { r ->
                        invia("image/delete", "image_id" to id)
                        poi(r?.optJSONObject("result")?.optJSONObject("response")?.optString("risultato").orEmpty())
                    }
                }
            }
        })
    }

    /** Un evento della guardia: il ricordo va nel Proxmox, a Home Assistant solo la notizia, per gli avvisi. */
    fun guardia(e: Evento, vuota: Boolean, poi: (Int) -> Unit) {
        val notizia = JSONObject().put("tipo", e.tipo).put("testo", e.testo).put("importanza", e.importanza).put("vuota", vuota)
        if (pronta) evento("bot_evento", notizia) else if (e.importanza >= 3) piuTardi("bot_evento", notizia)
        memoria.guardia(e, poi)
    }
    /** Un vetro rotto o il citofono si dicono anche in ritardo, appena torna il collegamento. */
    private fun piuTardi(tipo: String, d: JSONObject) { rimasti.add(tipo to d.put("quando", System.currentTimeMillis() / 1000)); if (rimasti.size > 5) rimasti.removeFirst() }

    // ---- suoni insegnati: gli esempi stanno nel Proxmox, la reazione la esegue Home Assistant (bot_occhi)
    fun suono(s: Suono) { val d = JSONObject().put("id", s.id).put("nome", s.nome).put("reazione", JSONObject(s.reazione)); if (pronta) evento("bot_suono", d) else piuTardi("bot_suono", d) }
    /** A che punto è mentre impara: «ascolto», «preso», «voce», «vuoto», «finito». */
    fun imparo(id: Int, come: String, quanti: Int) { if (pronta) evento("bot_imparo", JSONObject().put("id", id).put("come", come).put("quanti", quanti)) }
    fun suoni(poi: (JSONObject?) -> Unit) = memoria.suoni(poi)
    fun esempio(suono: Int, impronta: ByteArray, wav: ByteArray?, simile: Float, poi: (Boolean) -> Unit) = memoria.esempio(suono, impronta, wav, simile, poi)
    fun identifica(id: Int, chi: String) = memoria.identifica(id, chi)
    fun visto(nome: String) { if (!finta) memoria.visto(nome) }
    fun animale(nome: String, colori: List<FloatArray>, poi: (Boolean) -> Unit) = if (finta) poi(true) else memoria.animale(nome, colori, poi)
    fun nuovoSuono(nome: String, poi: (Int) -> Unit) = memoria.nuovoSuono(nome, poi)
    fun frase(suono: Int, frase: String, poi: (Boolean) -> Unit) = memoria.frase(suono, frase, poi)
    fun voce(testo: String, chi: String, poi: (ByteArray?) -> Unit) = memoria.voce(testo, chi, poi)
    fun vive(d: JSONObject) = memoria.vive(d)
    /** Mostra in plancia la stanza che crede di sapere. */
    fun stanza(nome: String) { invia("call_service", "domain" to "input_select", "service" to "select_option", "service_data" to JSONObject().put("entity_id", "input_select.bot_stanza").put("option", nome.ifEmpty { NON_SO })) }
    /** Stanze e lampade. Appena Home Assistant riparte gli script possono non essere pronti: si riprova; senza il pacchetto della consapevolezza il resto funziona. */
    private fun chiediLuci(prove: Int) {
        aspetta("call_service", "domain" to "script", "service" to "bot_luci", "service_data" to JSONObject(), "return_response" to true) { r ->
            val e = r?.optJSONObject("result")?.optJSONObject("response") ?: return@aspetta Unit.also { if (prove > 1) ui.postDelayed({ if (pronta && idLuci == -1) chiediLuci(prove - 1) }, 5000) }
            val l = e.optJSONArray("luci") ?: JSONArray(); val s = e.optJSONArray("stanze") ?: JSONArray()
            val luci = (0 until l.length()).map { l.getJSONObject(it) }.associate { it.getString("id") to (it.getString("nome") to it.getString("stanza")) }
            if (luci.isNotEmpty()) idLuci = invia("subscribe_entities", "entity_ids" to JSONArray(luci.keys.toList()))
            eventi.lampade((0 until s.length()).map { s.getJSONObject(it) }.associate { it.getString("nome") to it.getJSONArray("altri").let { a -> (0 until a.length()).map(a::getString) } }, luci)
        }
    }

    /** Accende una lampada per guardare; la rispegne Home Assistant, anche se intanto il bot si blocca. */
    fun luce(stanza: String, lampada: String) { invia("call_service", "domain" to "script", "service" to "turn_on", "service_data" to JSONObject().put("entity_id", "script.bot_luce").put("variables", JSONObject().put("stanza", stanza).put("lampada", lampada))) }
    fun spenta(lampada: String) = accese[lampada] == false
    fun guardato() = evento("bot_guardato", JSONObject())
    fun canzone(wav: ByteArray, chiesta: Boolean, poi: (JSONObject?) -> Unit) = memoria.canzone(wav, chiesta, poi)
    fun mattino(persona: String, poi: (String) -> Unit) = memoria.mattino(persona, poi)
    fun descrivi(id: Int, testo: String) = memoria.descrivi(id, testo)

    // ---- diretta: passa da Home Assistant, che la dà solo agli adulti di casa. Non viene registrata.
    @Volatile private var onda: WebSocket? = null
    private var apro = false; private var serve = false
    fun trasmetti(si: Boolean) {
        serve = si
        if (!si) { onda?.close(1000, null); onda = null; return }
        if (onda != null || apro) return
        apro = true
        pass { accesso ->
            apro = false
            if (accesso == null || onda != null || !serve) return@pass          // intanto hanno chiuso
            onda = http.newWebSocket(Request.Builder().url(URL.replaceFirst("http", "ws") + "/api/bot_occhi/manda").header("Authorization", "Bearer $accesso").build(), object : WebSocketListener() {
                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { webSocket.close(1000, null); if (onda === webSocket) onda = null }
                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { Diario.scrivi("diretta caduta: ${response?.code ?: t.javaClass.simpleName}"); if (onda === webSocket) onda = null }
            })
        }
    }
    /** Solo per le prove: guarda la propria diretta per qualche secondo e scrive quanti pezzi arrivano, poi legge l'elenco degli eventi. */
    fun provaDiretta(cosa: String, scrivi: (String) -> Unit) = pass { a ->
        fun r(dove: String) = Request.Builder().url(URL + dove).header("Authorization", "Bearer $a").build()
        val n = IntArray(4); var peso = 0L; val da = System.currentTimeMillis(); var primo = 0L
        val w = http.newWebSocket(r("/api/bot_occhi/diretta/$cosa"), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, bytes: okio.ByteString) { if (primo == 0L) primo = System.currentTimeMillis() - da; n[bytes[0].toInt()]++; peso += bytes.size }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = scrivi("diretta: ${response?.code} $t")
        })
        ui.postDelayed({ w.close(1000, null); scrivi("diretta $cosa: primo pezzo dopo $primo ms, immagini ${n[1]}+${n[2]}, suoni ${n[3]}, ${peso / 1024} kB")
            Thread { try { val e = http.newCall(r("/api/bot_occhi/eventi/0")).execute().use { JSONObject(it.body!!.string()) }; val l = e.getJSONArray("eventi")
                scrivi("eventi ${e.getInt("tutti")}: " + (0 until minOf(8, l.length())).joinToString { i -> l.getJSONObject(i).let { "${it.getInt("id")} ${it.getString("tipo")} ${it.getInt("importanza")} f${it.getInt("foto")} a${it.getInt("audio")} d${it.getString("testo").length}" } })
                (0 until l.length()).map { l.getJSONObject(it) }.forEach { x -> for (c in listOf("foto", "audio")) if (x.getInt(c) == 1) http.newCall(r("/api/bot_occhi/evento/${x.getInt("id")}/$c")).execute().use { scrivi("${x.getInt("id")} $c ${it.code} ${it.header("Content-Type")} ${it.body!!.bytes().size}") } }
            } catch (x: Exception) { scrivi("eventi: $x") } }.start() }, 9000)
    }

    /** [tipo] 1 immagine, 2 immagine capovolta, 3 suono. Se la rete è lenta le immagini si saltano. */
    fun onda(tipo: Int, b: ByteArray, n: Int) { onda?.let { if (tipo == 3 || it.queueSize() < 200_000) it.send(ByteArray(n + 1).also { p -> p[0] = tipo.toByte(); b.copyInto(p, 1, 0, n) }.toByteString()) } }

    private fun parti() = chiedi(scorta != null && System.currentTimeMillis() < scortaFino)

    /** Cerca i ricordi per questa frase; se intanto il giro è finito o ne è cominciato un altro non fa niente. */
    private fun accanto(testo: String, iniziativa: Boolean, poi: (String) -> Unit) {
        val giro = ++turno
        memoria.ricorda(di, testo, filo, iniziativa) { n ->
            if (n == null) filo = nuovoFilo()          // non ha risposto in tempo ma crede di averci già detto tutto: si ricomincia
            umore(n)
            // ha appena parlato lui, o le ultime volte non gli hanno risposto
            if (n?.optBoolean("taci") == true) { if (giro == turno && chiudiGiro()) eventi.finita(null); return@ricorda }
            if (aperto && giro == turno) poi(listOf("carattere" to "carattere", "memoria" to "nota", "guardia" to "eventi", "coscienza" to "coscienza").joinToString("") { (nome, campo) -> n?.optString(campo).orEmpty().let { if (it.isEmpty()) "" else "\n[$nome] $it" } })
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
        if (!pronta || capisce == null || compito != null && System.currentTimeMillis() - imparaDa < 120_000) return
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
        // la scorta fa riscrivere le istruzioni a HA, e Claude rifiuta i suoi ragionamenti nati con quelle di prima (25/12/2026: errore 400)
        if (daScorta && !allaScorta) conversazione = null
        daScorta = allaScorta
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
                // ha detto «fatto», o ha chiesto conferma, senza usare nessuno strumento (successo il 24/12/2026): non è partito niente, quindi si può richiedere
                if (!agito && detto.isNotEmpty() && !d.optBoolean("processed_locally")) {
                    val finto = Logica.promette(parole)
                    if (!controllato && (finto || '?' in parole && Logica.ordine(detto))) {
                        Diario.scrivi("risponde senza aver usato strumenti, glielo richiedo")
                        controllato = true; domanda = Logica.CONTROLLO + detto; return parti()
                    }
                    if (finto) { eventi.risposta("Scusa, non ci sono riuscito. Me lo ripeti?", true); return }
                }
                val c = chiesto; chiesto = null
                if (c != null && !eventi.sospeso(c)) { rinuncia(); eventi.risposta("Per questa cosa chiamami per nome, così sono sicuro che lo chiedi a me.", false) }
                else if (c != null) { eventi.risposta(if ('?' in parole) parole else "Prima di farlo mi serve un sì. Confermi?", true) }
                else if (parole.isNotBlank()) eventi.risposta(parole, it.optBoolean("continue_conversation"))
                // quello che non era per lui non si ricorda, e neanche gli ordini alla casa; di chi non è riconosciuto il server tiene solo i nomi degli animali di casa; [detto] vuoto = ha cominciato lui
                if (!Logica.zitto(parole) && !Logica.comando(detto) && !d.optBoolean("processed_locally")) if (!finta) memoria.scambio(di, filo, detto, parole)
            }
            "error" -> if (!altroModello()) { Diario.scrivi("pipeline: ${d.optString("code")}"); chiudiGiro(); eventi.finita(d.optString("code")) }
            "run-end" -> if (chiudiGiro()) eventi.finita(null)
        }
    }

    /** Fa partire un giro ascolto → Gemini. L'audio che arriva prima della conferma di HA viene tenuto da parte. */
    /** [continua]: chi parlava non aveva finito, quello che ha detto finora resta. */
    @Synchronized fun ascolta(continua: Boolean = false) {
        chiudiGiro()
        if (!continua) frase.clear(); diScorta.clear(); mandati = 0; tentativi = 0; fallite = 0; guasto = null; aperto = true; giri++; inCasa = false
        val ora = System.currentTimeMillis()
        if (ora - ultima > 5 * 60_000) conversazione = null       // dopo 5 minuti si ricomincia da capo
        ultima = ora
        detto = ""; idVivo = trascrivi()
    }

    /** È il bot ad attaccare discorso: niente microfono, si chiede a Gemini di cominciare lui da uno spunto. */
    @Synchronized fun inizia(spunto: String) {
        chiudiGiro()
        aperto = true; conversazione = null; ultima = System.currentTimeMillis()
        detto = ""; ricomincia(); parlante()
        accanto(spunto, true) { domanda = (if ("in sospeso:" in it || "vuoi sapere:" in it) "[iniziativa]" else "[iniziativa] Spunto: $spunto") + "\n[corpo] ${eventi.corpo()}$it"; parti() }
    }

    /** La prima volta col modello che sta rispondendo, le riserve con l'altro. */
    private fun trascrivi(altra: Boolean = scorta != null && Logica.altroModello(tentativi, ora() < sttScortaFino, guasto)) = invia("assist_pipeline/run", "start_stage" to "stt", "end_stage" to "stt",
        "input" to JSONObject().put("sample_rate", 16000).put("no_vad", true), "pipeline" to (if (altra) scorta else pipeline), "timeout" to 60).also { gara.add(it); if (scorta != null) diScorta[it] = altra }
    private fun ora() = System.currentTimeMillis()

    @Synchronized fun audio(b: ByteArray) {
        if (gara.isEmpty() || frase.size >= 350) return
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

    /** Sta ancora trascrivendo: a nessuno è stato chiesto niente, si può ricominciare senza che un comando parta due volte. */
    val trascrive get() = aperto && idGiro < 0 && detto.isEmpty()

    /** Fine della frase: da qui si aspetta il testo. */
    @Synchronized fun basta() {
        if (canale >= 0) manda(canale, ByteArray(0))
        canale = -1
        ui.removeCallbacks(riserva); ui.postDelayed(riserva, 1400); if (aperto && idGiro < 0 && ora() < casaFino) daCasa()          // di solito arriva in 1,2 secondi; quando si blocca, una seconda richiesta ne impiega altrettanti (diario del 23 e 24/12/2026)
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
        daCasa()
        scadenza()
    } }

    /** Appena Google tentenna la stessa frase va anche al computer di casa: ci mette due secondi, ma non finisce mai le richieste. */
    private fun daCasa() {
        if (giroCasa == giri) return          // già chiesta
        val giro = giri; giroCasa = giro; inCasa = true
        memoria.ascolta(frase.fold(java.io.ByteArrayOutputStream()) { o, b -> o.apply { write(b) } }.toByteArray()) { testo -> synchronized(this) {
            if (giro != giri || !aperto || idGiro >= 0) return@synchronized
            inCasa = false; Diario.scrivi("trascrizione di casa: ${if (testo.isEmpty()) "vuota" else "arrivata"}")
            if (testo.isNotEmpty()) { casaFino = ora() + 30 * 60_000; sentito(testo) }          // Google è fermo: per mezz'ora si parte subito da qui
            else if (gara.isEmpty() && fallite >= 2) { chiudiGiro(); eventi.finita("stt-stream-failed") }
        } }
    }

    private fun scadenza() { ui.postDelayed(riserva, if (tentativi < RISERVE) 1500 else 8000) }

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
        const val NON_SO = "Non lo so"
        const val URL = BuildConfig.CASA
        const val RITORNO = "$URL/?auth_callback=1"
        const val PIPELINE = "Green Apple"
        private const val FOTO = "bot-foto.jpg"
        private const val SOSPESO = "input_text.bot_sospeso"
        private const val ALLARME = "input_boolean.bot_allarme"
        val ENTITA = listOf(SOSPESO, ALLARME, "input_select.bot_volto", "input_select.bot_colore", "input_select.bot_voce", "input_select.bot_suono_risveglio", "input_select.bot_suono_nanna", "input_select.bot_suono_pensiero", "input_text.bot_parola", "input_number.bot_volume",
            "input_number.bot_luminosita", "input_number.bot_riposo", "input_boolean.bot_microfono", "input_boolean.bot_telecamera", "input_boolean.bot_sottofondo", "input_boolean.bot_foto", "input_boolean.bot_sorveglia", "input_boolean.bot_musica", "input_boolean.bot_luce", "input_select.bot_stanza", "input_datetime.postazione_schermo_spegnimento", "input_datetime.postazione_schermo_accensione", "zone.home")          // di zone.home solo quanti sono in casa, mai dove
    }
}
