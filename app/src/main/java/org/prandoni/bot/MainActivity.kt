package org.prandoni.bot

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.content.IntentFilter
import android.hardware.Sensor
import android.os.BatteryManager
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.vosk.android.StorageService
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Il bot: mette insieme volto, orecchio, vista, voce e Home Assistant. */
class MainActivity : Activity(), Casa.Eventi {
    private val ui = Handler(Looper.getMainLooper())
    private lateinit var volto: Volto
    private lateinit var casa: Casa
    private lateinit var voce: Voce
    private val vista = Vista({ g, n -> volto.rifletti(g, n, verso()); osservaPosto(g, n) }, ::visto)
    private var orecchio: Orecchio? = null
    private lateinit var volti: Volti
    private lateinit var voci: Voci
    private lateinit var cose: Cose
    private val suoni = Suoni()
    private val atmosfera = Atmosfera()
    private val spunti = ArrayDeque<String>()          // di cosa parlare, in ordine sparso e senza ripetersi
    private var attacca = false                        // finito il saluto comincia lui
    private var iniziativa = false                     // sta aspettando una battuta che nessuno ha chiesto
    private var prossimo = 0L                          // prima di quest'ora non attacca discorso
    private var sottofondo = false                     // interruttore in Home Assistant
    private var sentita = Umore.NORMALE               // emozione di adesso
    private var assopito = false                       // il suono della nanna si è già sentito
    private val viste = ArrayList<FloatArray>()       // impronte di chi ha davanti adesso
    private var guardato = 0L
    private var davanti: String? = null               // chi è: null = non lo so ancora, "" = sconosciuto
    private var domanda = false                        // ha chiesto il nome e aspetta la risposta
    private val salutati = HashMap<String, Long>()
    private var accesso: WebView? = null

    private var stato = Stato.SCOLLEGATO
    private var dalle = 0L                 // da quando siamo in questo stato
    private var presenza = 0L              // ultima volta che ha visto o sentito qualcuno
    private var arrivata = false           // la risposta di questo giro è arrivata
    private var frasi = Logica.frasi("Green Apple")
    private var chiesta = ""               // parola di attivazione come è scritta in Home Assistant
    private var microfono = false          // spenti finché Home Assistant non dice che si può
    private var telecamera = false
    private var connessa = false
    private var provata = 0L               // ultimo tentativo di riaccendere la telecamera
    private var luminosita = 80
    private var riposo = 10                // secondi senza nessuno prima di dormire
    private var mosso = 0L                 // ultimo movimento visto mentre dorme
    private var avanti = false             // l'app è sullo schermo
    private var imparato = 0L              // ultima volta che ha riletto le conversazioni finite
    private var sentito = 0L               // ultima volta che ha chiesto di che umore è
    private var spento = false             // lo schermo l'ha spento il bot dormendo: la telecamera resta accesa e chi passa lo sveglia
    private var coperta = 0L               // da quando c'è un'altra finestra davanti, a schermo acceso

    // ---- come sta

    private var carica = 100; private var inCarica = true; private var gradi = 25f
    private var batteriaFinta: Int? = null           // solo per le prove
    private var detta = 100                          // ultima soglia della batteria di cui ha parlato
    private var grazie = false                       // l'hanno messo in carica dopo che l'aveva chiesto
    private var caldoDetto = false
    private var caduto = 0L; private var tornato = 0L; private var spostato = 0L; private var svegliato = 0L
    private fun minuti(da: Long, massimo: Int = 60) = if (da == 0L) null else ((SystemClock.elapsedRealtime() - da) / 60_000).toInt().takeIf { it <= massimo }
    private fun stato() = Corpo(carica, inCarica, gradi, vista.accesa, volto.lux, minuti(tornato, 15), minuti(spostato), minuti(svegliato, Int.MAX_VALUE) ?: 0,
        if (stanze.isEmpty()) "" else dove.nota(luci[dove.migliore()]?.first.orEmpty()), Logica.riconosce(davanti, parla, timbro?.let { t -> davanti?.takeIf { it.isNotEmpty() }?.let { voci.altra(it, t) } } == true))
    override fun corpo() = stato().nota()
    override fun umore(quanto: Float) { volto.fondo = quanto }

    private val batteria = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, i: Intent) {
            carica = batteriaFinta ?: (i.getIntExtra(BatteryManager.EXTRA_LEVEL, 100) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1))
            val attaccato = batteriaFinta == null && i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
            gradi = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 250) / 10f
            if (attaccato && !inCarica && detta < 100) { grazie = true; casa.evento("caricato") }
            if (attaccato != inCarica) Diario.scrivi("batteria $carica%, ${if (attaccato) "in carica" else "staccato"}")
            inCarica = attaccato
            if (carica > 25) detta = 100          // un po' di margine: sul filo del 20% lo ripeterebbe
            if (gradi < 42) caldoDetto = false
            volto.stanco = stato().scarico; luce(); colora()
        }
    }

    /** Lo dice solo se c'è qualcuno davanti, di giorno, e mentre non sta facendo altro. */
    private fun comeSto(): Boolean {
        if (stato != Stato.RIPOSO || davanti == null || !diGiorno() || SystemClock.elapsedRealtime() - presenza > 4000) return false
        val s = stato()
        if (grazie) { grazie = false; risposta("Grazie, ci voleva proprio.", false); volto.risposta = Umore.TENEREZZA; return true }
        if (s.caldo && !caldoDetto) { caldoDetto = true; risposta("Mi sto scaldando troppo. Mi sposti in un posto più fresco?", false); return true }
        val (soglia, frase) = Logica.batteria(s, detta) ?: return false
        detta = soglia; Diario.scrivi("chiede la carica al $carica%"); casa.evento("scarico")
        risposta(frase, false)
        return true
    }

    // ---- avvisi della casa

    private val daDire = ArrayDeque<String>()                          // appena possibile
    /** Per la prossima persona di casa che torna: ora e testo. Restano anche se il telefono si riavvia. */
    private val tenuti by lazy { ArrayList(org.json.JSONArray(getSharedPreferences("casa", MODE_PRIVATE).getString("tenuti", "[]")).let { l -> (0 until l.length()).map { l.getJSONArray(it).let { a -> a.getLong(0) to a.getString(1) } } }) }
    private fun tieni() = getSharedPreferences("casa", MODE_PRIVATE).edit().putString("tenuti", org.json.JSONArray(tenuti.map { org.json.JSONArray(listOf(it.first, it.second)) }).toString()).apply()
    private var vivo = 0L
    override fun avviso(testo: String, urgente: Boolean, conserva: Boolean, allarme: Boolean): Boolean {
        val ora = SystemClock.elapsedRealtime()
        val visto = stato != Stato.SONNO && ora - presenza < 30_000
        Diario.scrivi("avviso${if (urgente) " urgente" else ""}, ${if (visto) "c'è qualcuno" else "nessuno davanti"}")
        if (allarme) { if (testo !in allarmi) allarmi.add(testo); allarmeFino = 0L; return visto && diGiorno() }
        val lodice = diGiorno() && (urgente || visto)
        if (lodice) daDire.add(testo) else if (conserva) { tenuti.add(System.currentTimeMillis() to testo); if (tenuti.size > 20) tenuti.removeAt(0); tieni() }
        return visto && lodice          // di notte tace: chi ha mandato l'avviso deve saperlo
    }

    // ---- timer scaduto: suona, lo dice, tace cinque secondi per sentire «basta» e ricomincia. Dopo un minuto ci pensano telefono e altoparlanti
    private val allarmi = ArrayList<String>(); private var allarmeFino = 0L; private var allarmeGiro = 0L
    private fun allarme(ora: Long): Boolean {
        if (allarmi.isEmpty() || accesso != null || stato != Stato.RIPOSO && stato != Stato.SONNO && stato != Stato.SCOLLEGATO) return false
        if (allarmeFino == 0L) { allarmeFino = ora + 60_000; allarmeGiro = 0L; Diario.scrivi("allarme: suona") }
        if (ora > allarmeFino) { Diario.scrivi("allarme: non l'ha fermato nessuno"); allarmi.clear(); return false }
        // chi comincia a dire «basta» a fine pausa non deve avere l'allarme addosso
        if (ora < allarmeGiro || orecchio?.parlaQualcuno == true && ora < allarmeGiro + 4000) return true
        if (!avanti) davanti()
        assopito = false; timbro = null; volto.risposta = Umore.SORPRESO; passa(Stato.PARLO)
        // di notte muto: solo la faccia, e chi ha mandato l'allarme avvisa il telefono
        ui.postDelayed(dillo, if (diGiorno()) suoni.allarme() else 3000L)
        return true
    }
    private val dillo = Runnable {
        if (allarmi.isEmpty() || stato != Stato.PARLO) return@Runnable
        val poi = { allarmeGiro = SystemClock.elapsedRealtime() + 5000; fermo() }
        aSproposito = 0; domandava = false; veglia()
        if (diGiorno()) voce.parla(allarmi.joinToString(" "), {}, poi) else poi()
    }
    private fun fermaAllarme(come: String) {
        if (allarmi.isEmpty()) return
        Diario.scrivi("allarme: fermato $come")
        allarmi.clear(); ui.removeCallbacks(dillo); suoni.zitto(); casa.fermato()
        if (stato == Stato.PARLO) zittisci()
    }

    /** Solo quando non sta facendo altro. Un timer lo dice anche se dorme; quello che ha tenuto da parte solo a chi conosce. */
    private fun avvisa(): Boolean {
        if (stato != Stato.RIPOSO && stato != Stato.SONNO && stato != Stato.SCOLLEGATO || accesso != null) return false
        val ora = SystemClock.elapsedRealtime()
        if (tenuti.removeAll { System.currentTimeMillis() - it.first > 12 * 3600_000L }) tieni()
        val testo = daDire.removeFirstOrNull()
            ?: if (stato == Stato.RIPOSO && tenuti.isNotEmpty() && !davanti.isNullOrEmpty() && diGiorno() && ora - presenza < 4000) Logica.mentre(tenuti.map { it.second }).also { tenuti.clear(); tieni() } else return false
        if (!avanti) davanti()
        timbro = null          // non risponde a nessuno: l'ultima voce sentita poteva essere la TV
        risposta(testo, false)
        return true
    }

    /** Da scarico tiene lo schermo più basso, per durare di più. */
    private fun luce() { if (stato != Stato.SONNO) window.attributes = window.attributes.apply { screenBrightness = luminosita / 100f * if (stato().scarico) .6f else 1f } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        voce = Voce(this).apply { if (BuildConfig.MEMORIA.isNotEmpty()) naturale = { t, chi, poi -> casa.voce(t, chi, poi) } }; volti = Volti(this); voci = Voci(this); cose = Cose(this); rumori = Rumori(this, ::suonano, ::sentito); campioni = Campioni({ rumori.voce(it) }, ::insegnato, ::esempio, rumori::ignoto, ::ignoto)
        volto = Volto(this).apply {
            emozione = { sentita = it; colora() }
            livello = { if (stato == Stato.PARLO) voce.livello() else orecchio?.livello ?: 0f }
            setOnTouchListener(::tocca)
        }
        setContentView(FrameLayout(this).apply { addView(volto) })
        casa = Casa(getSharedPreferences("casa", MODE_PRIVATE), this)
        passa(Stato.SCOLLEGATO)
        // banco di prova (solo versione debug): adb shell am start -n org.prandoni.bot/.MainActivity --es prova PARLO --es volto Supercar
        val prova = intent.getStringExtra("prova").takeIf { applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }
        if (prova != null) {
            volto.tema = intent.getStringExtra("volto") ?: "Occhi"
            Volto.COLORI[intent.getStringExtra("colore")]?.let { volto.colore = it }
            intent.getStringExtra("umore")?.let { volto.risposta = Umore.valueOf(it) }
            if (prova == "RISVEGLIO") { passa(Stato.RIPOSO); volto.avvia(2) } else passa(Stato.valueOf(prova))
            val forza = intent.getStringExtra("voce")?.toFloatOrNull() ?: .7f          // «viva» = sale e scende come una frase, con una pausa ogni tanto
            volto.livello = if (intent.getStringExtra("voce") == "viva") {{ val t = SystemClock.uptimeMillis() / 1000.0; if (t % 5 > 3.6) 0f else (.32 * Math.abs(Math.sin(t * 9) * Math.sin(t * 2.3))).toFloat() }} else {{ forza }}
            if (intent.hasExtra("gatti")) return cose.prova(java.io.File(getExternalFilesDir(null), "foto")) { Log.i("BotProva", it) }
            if (intent.hasExtra("rumori")) return Rumori(this, fatto = { _, _, _, _ -> }).prova(java.io.File(getExternalFilesDir(null), "suoni")) { Log.i("BotProva", it) }.let { }
            intent.getStringExtra("lux")?.toFloat()?.let { luxFinti = it; volto.lux = it }
            volto.stanco = intent.getStringExtra("carica")?.toInt()?.let { it <= 20 } ?: false
            intent.getStringExtra("kelvin")?.toFloat()?.let { caloreFinto = it; volto.calore = Logica.calore(it) }
            // registrazioni in files/voci-prova (persona_numero.wav): impara ogni persona da cinque frasi e scrive chi riconosce nelle altre
            if (intent.hasExtra("voci")) return StorageService.unpack(this, "modello-it", "modello", { m -> bancoVoci(m) }, { Log.e("BotProva", "modello", it) })
            // registrazioni in files/frasi: scrive nel log in quali si sente la parola di attivazione
            java.io.File(filesDir, "frasi").listFiles()?.let { f -> StorageService.unpack(this, "modello-it", "modello", { m -> Thread {
                val banco = java.util.concurrent.Executors.newFixedThreadPool(4)
                f.sorted().forEach { w -> banco.execute {
                    val pcm = w.readBytes().let { it.copyOf(it.size + 32000).copyOfRange(44, it.size + 32000) }
                    val g = Guadagno()
                    val conf = Parola(m, frasi, soglia = .01).use { p -> (pcm.indices step 3200).mapNotNull { i -> val b = pcm.copyOfRange(i, minOf(i + 3200, pcm.size)); g.alza(b, b.size); if (p.sente(b, b.size)) "%.2f".format(java.util.Locale.US, p.sicurezza) else null } }
                    Log.i("BotProva", "${w.name} ${conf.size} ${conf.joinToString(" ")}")
                } }
                banco.shutdown(); banco.awaitTermination(10, java.util.concurrent.TimeUnit.MINUTES)
                Log.i("BotProva", "fine")
            }.start() }, { Log.e("BotProva", "modello", it) }) }
            return
        }
        Diario.apri(this)
        Diario.scrivi("avvio ${packageManager.getPackageInfo(packageName, 0).versionName}")
        startForegroundService(Intent(this, Guardia::class.java))
        casa.collega()
        val mancano = arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA).filter { !ho(it) }
        if (mancano.isNotEmpty()) requestPermissions(mancano.toTypedArray(), 1)
        registerReceiver(batteria, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ui.post(battito)
        getSystemService(SensorManager::class.java).run { getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { registerListener(movimento, it, SensorManager.SENSOR_DELAY_GAME) } }
    }

    private fun bancoVoci(m: org.vosk.Model) {
        val file = java.io.File(getExternalFilesDir(null), "voci-prova").listFiles()!!.sorted()
        val resta = ArrayDeque(file); val impronte = LinkedHashMap<String, MutableList<FloatArray>>(); val da = SystemClock.elapsedRealtime(); val attese = ArrayList<Long>()
        fun prossimo() {
            val f = resta.removeFirstOrNull() ?: return Log.i("BotProva", "fine voci in ${SystemClock.elapsedRealtime() - da} ms, calcolo di una frase ${attese.sorted().getOrNull(attese.size / 2)} ms: " + Logica.pagella(impronte)).let { }
            val pcm = f.readBytes().let { it.copyOfRange(44, it.size) }; val g = Guadagno()
            voci.inizia(m)
            for (i in pcm.indices step 3200) { val b = pcm.copyOfRange(i, minOf(i + 3200, pcm.size)); g.alza(b, b.size); voci.sente(b) }
            val t = SystemClock.elapsedRealtime()
            voci.fine { i -> attese.add(SystemClock.elapsedRealtime() - t); if (i != null) java.io.File(getExternalFilesDir(null), "impronte.txt").appendText("${f.name} ${i.joinToString(",")}\n"); i?.let { impronte.getOrPut(f.name.substringBeforeLast('_')) { ArrayList() }.add(it) }; prossimo() }
        }
        prossimo()
    }

    /** Banco di prova (solo debug): `am start -n org.prandoni.bot/.MainActivity --es senti nome.wav`, file in files/frasi. */
    override fun onNewIntent(i: Intent) {
        super.onNewIntent(i)
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        i.getStringExtra("mossa")?.let { mossa(Mossa.valueOf(it)) }
        i.getStringExtra("carica")?.let { batteriaFinta = it.toIntOrNull(); registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { b -> batteria.onReceive(this, b) } }          // «vera» = torna quella del telefono
        i.getStringExtra("davanti")?.let { davanti = it; presenza = SystemClock.elapsedRealtime(); confermato = presenza }
        i.getStringExtra("ora")?.let { o -> orologio = { java.time.LocalTime.parse(o) } }
        i.getStringExtra("eco")?.let { orecchio?.ecoFinta = it.toIntOrNull(); voce.finta = it.toIntOrNull() != null }
        i.getStringExtra("dici")?.let { risposta(it, false) }
        i.getStringExtra("foto")?.let { vista.finta = java.io.File(getExternalFilesDir(null), "foto/" + java.io.File(it).name).readBytes() }
        // scatto vero, senza mandarlo né salvarlo: nel log solo le misure
        if (i.hasExtra("scatta")) vista.scatta(i.getStringExtra("scatta") == "dietro", 0, true) { f, g -> sensi(); Log.i("BotProva", "scatto ${f?.size} byte, $g gradi"); if (f != null) cose.copri(f, g) { Log.i("BotProva", "coperta ${it?.size} byte") } }
        i.getStringExtra("impara")?.let { impara(it.toInt()) }
        if (i.hasExtra("posto")) { moto = 0; postoGuardato = -60_000 }          // guarda subito dov'è
        i.getStringExtra("diretta")?.let { casa.provaDiretta(it) { r -> Log.i("BotProva", r) } }
        i.getStringExtra("scrivi")?.let { arrivata = false; spontaneo = i.getBooleanExtra("tv", false); passa(Stato.ASCOLTO); orecchio?.modo = Orecchio.Modo.FERMO; casa.prova(it) }
        i.getStringExtra("trascrivi")?.let { f ->          // un file al posto del microfono, che può restare spento
            casa.finta = true; arrivata = false; spontaneo = false; passa(Stato.ASCOLTO); orecchio?.modo = Orecchio.Modo.FERMO
            casa.ascolta(); java.io.File(filesDir, "frasi/" + java.io.File(f).name).readBytes().drop(44).chunked(3200).forEach { casa.audio(it.toByteArray()) }; casa.basta(); passa(Stato.PENSO)
        }
        val f = i.getStringExtra("senti") ?: return
        casa.finta = true
        orecchio?.finto = java.io.File(filesDir, "frasi/" + java.io.File(f).name).inputStream().apply { skip(44) }
    }

    private var giuX = 0f; private var giuY = 0f; private var striscia = false; private var toccato = 0L
    /** Mentre parla un tocco lo zittisce. Se no: strisciare è una carezza, premere un occhio lo fa arrabbiare, toccare altrove è chiamarlo. */
    @SuppressLint("ClickableViewAccessibility")
    private fun tocca(v: View, e: MotionEvent): Boolean {
        toccato = SystemClock.elapsedRealtime()
        if (allarmi.isNotEmpty()) { if (e.actionMasked == MotionEvent.ACTION_UP) { presenza = toccato; fermaAllarme("col dito") }; return true }
        val gioca = stato == Stato.RIPOSO
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                giuX = e.x; giuY = e.y; striscia = false; presenza = toccato
                if (gioca) volto.dito(volto.occhio(e.x, e.y))
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot(e.x - giuX, e.y - giuY) > v.height * .12f) striscia = true
                if (striscia && gioca) { volto.dito(0); volto.carezza(e.x); presenza = toccato }
            }
            MotionEvent.ACTION_UP -> {
                volto.dito(0)
                if (stato == Stato.PARLO) zittisci()
                else if (striscia) { if (gioca) casa.evento("carezza") }
                else { if (gioca && volto.occhio(giuX, giuY) != 0) protesta() else chiamato() }
            }
            MotionEvent.ACTION_CANCEL -> volto.dito(0)
        }
        return true
    }

    private var protestato = 0L
    /** La faccia sempre, la voce solo di giorno e non a ogni ditata. */
    private fun protesta() {
        volto.protesta(); casa.evento("occhio")
        val ora = SystemClock.elapsedRealtime()
        if (!diGiorno() || ora - protestato < 5000) return
        protestato = ora; volto.risposta = Umore.ARRABBIATO
        // senza passare da PENSO: a una ditata si reagisce subito
        voce.parla(Logica.PROTESTE.random(), { if (stato == Stato.RIPOSO) passa(Stato.PARLO) else voce.zitta() }) { fermo() }
    }

    private fun zittisci() { attacca = false; dopo = null; battezza = null; proponi = null; domanda = false; daCancellare = null; lasciaPerdere(); voce.zitta(); fermo() }

    private val scossa = Scossa()
    private val movimento = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) {
            val m = scossa.senti(e.values[0], e.values[1], e.values[2], e.timestamp / 1_000_000) ?: return
            if (m == Mossa.URTO && SystemClock.elapsedRealtime() - toccato < 1200) return          // è il dito che batte sullo schermo
            mossa(m)
        }
        override fun onAccuracyChanged(s: Sensor, a: Int) {}
    }
    private fun mossa(m: Mossa) {
        // la stanza può essere un'altra anche se lo spostano mentre parla
        if (m != Mossa.URTO && stanze.isNotEmpty() && SystemClock.elapsedRealtime() - toccato > 1200) {          // una carezza non lo sposta
            dove.mosso(); casa.vive(org.json.JSONObject().put("mosso", true)); doveSono() }
        if (stato != Stato.SONNO && stato != Stato.RIPOSO) return
        Diario.scrivi("mosso: $m")
        presenza = SystemClock.elapsedRealtime(); spostato = presenza
        if (stato == Stato.SONNO) { if (!avanti) davanti(); fermo() }
        volto.reagisci(m)
        if (m == Mossa.URTO) casa.evento("urto") else if (m == Mossa.SCOSSO) casa.evento("scosso")
    }

    /** Mano davanti: zitto. Il sensore è acceso solo mentre parla: sempre acceso, su un altro Samsung impediva allo schermo di riaccendersi. */
    private val mano = object : SensorEventListener {
        var prima = true
        override fun onSensorChanged(e: SensorEvent) {
            val vicina = e.values[0] < e.sensor.maximumRange
            if (vicina && !prima && stato == Stato.PARLO) { Diario.scrivi("zittito con la mano"); fermaAllarme("con la mano"); zittisci() }
            prima = false         // il primo valore dice solo com'è adesso: se è già coperto non vuol dire «zitto»
        }
        override fun onAccuracyChanged(s: Sensor, a: Int) {}
    }
    private var ascoltaMano = false
    private fun guardaMano(si: Boolean) {
        if (si == ascoltaMano) return
        ascoltaMano = si; mano.prima = true
        getSystemService(SensorManager::class.java).run { if (si) getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let { registerListener(mano, it, SensorManager.SENSOR_DELAY_NORMAL) } else unregisterListener(mano) }
    }

    override fun onResume() { super.onResume(); avanti = true; Diario.scrivi("sullo schermo"); if (spento && stato == Stato.SONNO) fermo(); spento = false; sensi()
        getSystemService(SensorManager::class.java).run { getDefaultSensor(Sensor.TYPE_LIGHT)?.let { registerListener(luxometro, it, SensorManager.SENSOR_DELAY_NORMAL) } } }
    private val luxometro = object : SensorEventListener {
        override fun onSensorChanged(e: SensorEvent) { if (luxFinti == null) { volto.lux = e.values[0]; dove.lux(e.values[0], SystemClock.elapsedRealtime()) }
            // su questo telefono il secondo valore è la temperatura di colore; con poca luce non è affidabile
            if (caloreFinto == null && e.values[0] >= 3) e.values.getOrNull(1)?.let { volto.calore = Logica.calore(it) } }
        override fun onAccuracyChanged(s: Sensor, a: Int) {}
    }
    private var caloreFinto: Float? = null
    private var luxFinti: Float? = null      // solo per le prove
    override fun onPause() {
        getSystemService(SensorManager::class.java).unregisterListener(luxometro)
        avanti = false; dove.buio()
        // spento col tasto invece resta spento anche se passa qualcuno: si riaccende solo chiamandolo o col tasto
        spento = stato == Stato.SONNO && !schermo()
        Diario.scrivi(if (spento) "schermo spento, guarda ancora" else if (schermo()) "coperta" else "spento col tasto")
        sensi(); super.onPause()
    }
    private fun schermo() = getSystemService(PowerManager::class.java).isInteractive
    /** Il tasto Indietro chiuderebbe il bot. */
    @Deprecated("Deprecated in Java") @SuppressLint("MissingSuperCall") override fun onBackPressed() {}
    override fun onDestroy() {
        ui.removeCallbacksAndMessages(null); guardaMano(false); try { unregisterReceiver(batteria) } catch (_: IllegalArgumentException) {}          // in prova non c'è
        getSystemService(SensorManager::class.java).unregisterListener(movimento)
        orecchio?.chiudi(); vista.spegni(); voce.chiudi(); casa.chiudi(); volti.chiudi(); voci.chiudi(); cose.chiudi(); rumori.chiudi(); campioni.chiudi(); posta.shutdown(); suoni.chiudi(); atmosfera.chiudi()
        stopService(Intent(this, Guardia::class.java))
        super.onDestroy()
    }
    override fun onRequestPermissionsResult(n: Int, p: Array<out String>, r: IntArray) = sensi()
    override fun onWindowFocusChanged(ha: Boolean) {
        if (ha) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }

    private fun ho(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    /** Accende o spegne microfono e telecamera secondo i permessi e gli interruttori in Home Assistant. */
    private fun sensi() {
        if (orecchio == null && ho(Manifest.permission.RECORD_AUDIO)) {
            orecchio = Orecchio({ runOnUiThread { chiamato() } }, { runOnUiThread { chiamato(true) } }, { runOnUiThread { if (stato == Stato.ASCOLTO) smetti() } }, { casa.audio(it); voci.sente(it) }, { runOnUiThread { sopra(it) } }).also { o ->
                o.frasi = frasi; o.trascrive = { casa.trascrive }; o.grezzo = { b, n -> if (ascoltano) casa.onda(3, b, n); if (orecchie || canzoni && (orecchio?.sveglio == true || orecchio?.modo == Orecchio.Modo.INVIO)) rumori.sente(b, n, orecchie) else rumori.ricomincia(); if (udito) campioni.sente(b, n) else campioni.ricomincia(); if (canzoni && !parlando) musica.sente(b, n) else musica.ricomincia() }; o.soloMusica = { canzoni && rumori.suona.soloMusica(SystemClock.elapsedRealtime()) }; o.start()
                StorageService.unpack(this, "modello-it", "modello", { o.modello = it; parola() },
                    { Diario.scrivi("modello vocale", it); volto.scritta = "Manca il modello vocale: tocca lo schermo per parlare" })
            }
        }
        orecchio?.spento = !microfono
        parola()
        veglia()
        if ((avanti || spento) && telecamera && ho(Manifest.permission.CAMERA)) { vista.foto = ::osserva; vista.accendi() } else { vista.spegni(); volto.senzaSpecchio() }
    }

    /** Vosk ignora in silenzio le parole che non conosce: con una sola di quelle il bot non si sveglierebbe mai più a voce. */
    private fun parola() {
        val o = orecchio ?: return
        val m = o.modello
        val buone = Logica.frasi(chiesta).filter { f -> m == null || f.split(' ').all { Dizionario.conosce(m, it) } }
        if (buone.isNotEmpty()) frasi = buone
        o.frasi = frasi
        volto.scritta = when {
            connessa && !microfono -> "Microfono spento"
            chiesta.isNotEmpty() && buone.isEmpty() -> "Non conosco «$chiesta»: chiamami ancora «${frasi.first()}»"
            else -> ""
        }
    }

    private fun veglia() {
        if (stato != Stato.RIPOSO && stato != Stato.SONNO) orecchie = false
        if (stato == Stato.PARLO) udito = false
        val incerto = stato == Stato.PENSO && spontaneo && !arrivata
        orecchio?.incerto = incerto
        orecchio?.sveglio = (stato == Stato.RIPOSO || incerto) && connessa && SystemClock.elapsedRealtime() >= sordoFino
        // mentre decide se era la TV, chi parla con lui deve poterlo interrompere: se no la domanda va persa
        if (stato == Stato.RIPOSO || stato == Stato.SONNO || incerto) orecchio?.modo = Orecchio.Modo.VEGLIA
        else if (stato != Stato.ASCOLTO) orecchio?.modo = Orecchio.Modo.FERMO
        // una domanda delicata la deve finire: un sì detto prima di averla sentita non vale
        orecchio?.parlante = voce.takeIf { stato == Stato.PARLO && microfono && connessa && imparando == 0 && aSproposito < 2 && daConfermare == null && daCancellare == null && diGiorno() }
    }

    private fun passa(s: Stato) {
        Diario.scrivi("stato $s")
        if (s == Stato.SONNO) { volti.conto.let { Diario.scrivi("visi: ${it[1]} in ${it[0]} sguardi, largo ${it[2]}, buoni ${viste.size}, luce ${volto.lux.toInt()} lux") }; volti.ricomincia(); davanti = null; viste.clear(); domanda = false; daCancellare = null; lasciaPerdere(); parla = null; timbro = null; voci.ricomincia() }      // la prossima volta riguarda chi è
        // chiamato per nome si sveglia zitto: il microfono sta già ascoltando. Di notte sempre zitto
        ui.removeCallbacks(nanna)
        if (s == Stato.SONNO) ui.postDelayed(nanna, Volto.ADDORMENTA - 900) else if (assopito) { assopito = false; suoni.zitto(); if (s != Stato.ASCOLTO && diGiorno() && suoni.sveglia()) { sordoFino = maxOf(sordoFino, SystemClock.elapsedRealtime() + 900); ui.postDelayed(::veglia, 950) } }     // non deve sentire sé stesso
        if (stato == Stato.PENSO != (s == Stato.PENSO)) suoni.pensa(s == Stato.PENSO && !spontaneo && diGiorno())      // forse non parlavano con lui: pensa in silenzio
        guardaMano(s == Stato.PARLO)
        if (stato == Stato.SONNO && s != Stato.SONNO || svegliato == 0L) svegliato = SystemClock.elapsedRealtime()
        stato = s; dalle = SystemClock.elapsedRealtime(); volto.stato = s; parlando = s == Stato.PARLO; if (s != Stato.PENSO) tendeLOrecchio = false
        ui.removeCallbacks(buio)
        if (s == Stato.SONNO) ui.postDelayed(buio, Volto.ADDORMENTA) else {
            luce()
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        veglia(); colora()
    }

    /** Il sottofondo segue l'emozione; mentre parla si abbassa, mentre ascolta e dorme tace. */
    private fun colora() = atmosfera.prova(sentita, when {
        tendeLOrecchio || !sottofondo || !connessa || !diGiorno() || volto.stanco -> 0f
        stato == Stato.RIPOSO -> .7f; stato == Stato.PENSO -> 1f; stato == Stato.PARLO -> .3f; else -> 0f
    })

    /** Di notte fa tutto come di giorno, ma muto: gli orari sono quelli del monitor in Home Assistant, e restano se si scollega. */
    private var notte = java.time.LocalTime.of(23, 0); private var mattina = java.time.LocalTime.of(7, 0)
    private var orologio: () -> java.time.LocalTime = { java.time.LocalTime.now() }          // solo le prove lo cambiano
    private fun diGiorno() = !Logica.notte(orologio(), notte, mattina)
    private var volume = -1f; private var muto = false
    private fun volume() {
        muto = !diGiorno(); if (volume < 0 && !muto) return
        val a = getSystemService(AudioManager::class.java)
        // la versione di prova è sempre muta (richiesta del proprietario, 25/12/2026)
        a.setStreamVolume(AudioManager.STREAM_MUSIC, if (muto || BuildConfig.DEBUG) 0 else (volume / 100 * a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).roundToInt(), 0)
    }
    /** Gli occhi si stanno chiudendo per l'ultima volta. */
    private val nanna = Runnable { assopito = true; if (diGiorno()) suoni.nanna() }
    /** Finito di addormentarsi: luce bassa, poi lo schermo si spegne da solo col tempo impostato nel telefono. */
    private val buio = Runnable {
        window.attributes = window.attributes.apply { screenBrightness = luminosita / 400f }
        if (volto.segno == 0) window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)          // di guardia il segno deve restare visibile
    }

    /** Torna tranquillo: a riposo se Home Assistant c'è, altrimenti scollegato. */
    private fun fermo() { if (voce.inPausa) return riprende(); presenza = SystemClock.elapsedRealtime(); passa(if (connessa) Stato.RIPOSO else Stato.SCOLLEGATO) }

    // ---- gli parlano sopra: si ferma, ascolta, e poi risponde alla cosa nuova oppure riprende da dov'era
    private var aSproposito = 0          // quante volte in questa risposta si è fermato per niente: con la TV accesa dopo due smette di farci caso
    private var domandava = false          // la risposta in corso finisce con una domanda
    private fun sopra(s: Orecchio.Sopra) { if (stato == Stato.PARLO) when (s) {
        Orecchio.Sopra.FORSE -> if (voce.pausa()) Diario.scrivi("mi parlano sopra?")
        Orecchio.Sopra.NO -> riprende()
        Orecchio.Sopra.SI -> if (voce.inPausa) interrotto()
    } }
    private fun interrotto() {
        if (!microfono || !connessa || imparando > 0) return riprende()
        Diario.scrivi("interrotto mentre parlava")
        if (allarmi.isNotEmpty()) { voce.zitta(); allarmeGiro = SystemClock.elapsedRealtime() + 5000 }          // l'allarme riparte da solo, se non lo fermano
        vistoPrima = maxOf(presenza, dalle); ascoltaOra(!domandava, domandava)
    }
    private fun riprende() {
        if (!voce.inPausa) return
        Diario.scrivi("riprendo da dov'ero"); aSproposito++; arrivata = true; presenza = SystemClock.elapsedRealtime(); timbro = null
        passa(Stato.PARLO); voce.riprendi()
    }

    private val battito = object : Runnable {
        override fun run() {
            if (muto == diGiorno()) { volume(); if (muto) voce.zitta(); Diario.scrivi(if (muto) "notte: da ora muto" else "giorno: la voce torna"); if (muto && stato == Stato.PARLO) fermo(); colora() }
            val ora = SystemClock.elapsedRealtime()
            orecchie = vigila() && ora - dalle > 2000 && !(stato == Stato.SONNO && ora - dalle in Volto.ADDORMENTA - 1500..Volto.ADDORMENTA + 1500)          // non deve sentire i suoi suoni
            // i suoni insegnati li sente anche mentre lo si ascolta, non quando parla lui
            if (stato == Stato.PARLO) parlato = ora
            orecchio?.davanti = volto()
            udito = avanti && microfono && (sorveglia || imparando > 0) && stato != Stato.PARLO && ora - parlato > 1000 && (orecchie || stato != Stato.RIPOSO && stato != Stato.SONNO)
            if (imparando > 0 && ora > imparaFino) impara(0)
            contaLampade(ora)
            if (vigila()) vedetta.chiudi(ora, davanti)
            if ((guardano || ascoltano) && ora > direttaFino) diretta(false, false, "")          // Home Assistant non lo ripete più
            if (connessa && ora - vivo > 5 * 60_000) { vivo = ora; casa.vivo(carica, inCarica); if (stanze.isNotEmpty()) casa.vive(org.json.JSONObject()) }
            if (stanze.isNotEmpty() && ora - segnato > 5 * 60_000) segnaDove()          // così al riavvio sa per quanto è stato spento
            if (!allarme(ora) && !avvisa() && !comeSto() && !diceBrano(ora)) when (stato) {
                Stato.RIPOSO, Stato.SCOLLEGATO -> if (accesso == null && ora - maxOf(presenza, dalle) > riposo * 1000L) passa(Stato.SONNO)
                Stato.ERRORE -> if (ora - dalle > 2000) fermo()
                // chi parla con lui ha mezzo minuto; se non si sa chi è, forse è la TV: dopo 10 secondi si risponde a quello che si è sentito
                Stato.ASCOLTO -> if (ora - dalle > (if (orecchio?.iniziata == true && (!spontaneo || volto())) 30_000 else 10_000)) smetti()
                    // ha fatto una domanda, nessuno risponde e suona una canzone: non è a lui che stanno cantando
                    else if (seguito && canzoni && ora - dalle > 5000 && rumori.suona.soloMusica(ora)) { Diario.scrivi("solo musica: smetto di aspettare"); casa.lascia(); fermo() }
                Stato.PENSO -> if (!arrivata && ora - dalle > 25_000) finita(if (casa.lascia()) "senza conferma" else "lento")     // di solito bastano 2-5 secondi
                    else if (arrivata && ora - dalle > 45_000) zittisci()     // la voce non è mai partita e non ha dato errore
                Stato.PARLO -> if (ora - maxOf(dalle, voce.suono) > 120_000) zittisci()     // la voce non ha mai detto di aver finito
                else -> {}
            }
            if ((stato == Stato.RIPOSO || stato == Stato.SONNO) && ora - imparato > 60_000) { imparato = ora; casa.impara() }
            if (stato == Stato.RIPOSO && connessa && ora - sentito > 10 * 60_000) { sentito = ora; casa.evento() }          // l'umore cambia anche se non succede niente
            // la telecamera può cadere da sola o essere occupata: si riprova ogni mezzo minuto, se no non vedrebbe più nessuno
            if ((avanti || spento) && telecamera && !vista.accesa && ora - provata > 30_000) { provata = ora; sensi() }
            // una finestra di Android (aggiornamenti, Bixby) può coprirlo: dopo 2 minuti torna davanti da solo
            if (avanti || coperta == 0L && !schermo()) coperta = 0L          // spento col tasto resta spento
            else if (coperta == 0L) coperta = ora
            else if (ora - coperta > 120_000) { coperta = ora; davanti() }
            ui.postDelayed(this, 1000)
        }
    }

    /** Riaccende lo schermo se era spento e torna sopra le altre finestre. */
    @Suppress("DEPRECATION")
    private fun davanti() {
        Diario.scrivi("torno davanti")
        getSystemService(PowerManager::class.java).newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "bot:davanti").acquire(5000)
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private var seguito = false            // ascolta perché ha appena fatto una domanda
    private var spontaneo = false          // ha cominciato ad ascoltare da solo, senza essere chiamato
    private var vistoPrima = 0L            // presenza prima di mettersi ad ascoltare
    private var aVuoto = 0; private var sordoFino = 0L

    /** Era la TV, o parlavano fra loro: torna com'era, senza restare sveglio per questo. */
    private fun ignora() {
        Diario.scrivi("non era per me"); rifiutata = SystemClock.elapsedRealtime(); timbro = null; if (voce.inPausa) return riprende(); orecchio?.eraRumore = true
        fermo(); presenza = vistoPrima; dalle = vistoPrima
        // con la TV accesa davanti finirebbe in un'ora le richieste gratuite del giorno: dopo cinque a vuoto per un minuto serve il nome
        if (++aVuoto >= 5) { aVuoto = 0; val pausa = if (volto()) 15_000L else 60_000L; sordoFino = SystemClock.elapsedRealtime() + pausa; veglia(); ui.postDelayed(::veglia, pausa + 100) }
    }

    private var parla: String? = null               // chi è secondo la voce, null se non è sicuro
    private var timbro: FloatArray? = null          // impronta dell'ultima frase
    /** Se il viso dice uno e la voce un altro non è nessuno dei due: meglio senza ricordi che con quelli di un altro. */
    override fun chi() = davanti.orEmpty().let { v -> if (v.isEmpty()) parla.orEmpty() else if ((parla == null || parla == v) && timbro?.let { voci.altra(v, it) } != true) v else "" }

    /** La frase è finita, o dura da troppo: si manda quello che si è sentito. */
    private fun smetti() { orecchio?.modo = Orecchio.Modo.FERMO; casa.basta(); fineFrase(); passa(Stato.PENSO) }
    /** Un viso che conosce, visto nell'ultimo minuto. */
    private fun volto() = !davanti.isNullOrEmpty() && SystemClock.elapsedRealtime() - confermato < 60_000

    private fun fineFrase() { val da = SystemClock.elapsedRealtime(); voci.fine { i ->
        Diario.scrivi("timbro ${if (i == null) "troppo corto" else "pronto"} dopo ${SystemClock.elapsedRealtime() - da} ms")
        timbro = i; parla = voci.chi(i, davanti == "")
        if (parla != null) Diario.scrivi("voce riconosciuta")              // mai chi
        // il viso lo conferma o lo smentisce: così sa quanto si può fidare dell'orecchio
        if (parla != null && !davanti.isNullOrEmpty() && SystemClock.elapsedRealtime() - confermato < 10_000) casa.vive(org.json.JSONObject().put("senso", "voce").put("giusto", parla == davanti))
    } }
    override fun nomi() = frasi
    override fun diretto(testo: String): Boolean {
        if (frasi.any { testo.contains(it, true) }) spontaneo = false
        return !spontaneo
    }

    /** Parola di attivazione sentita, tocco sullo schermo, oppure ([solo]) qualcuno parla mentre è sveglio. */
    private fun chiamato(solo: Boolean = false, dopo: Boolean = false) {
        seguito = dopo
        if (stato == Stato.SONNO && !solo && !microfono) { if (!avanti) davanti(); return fermo() }          // toccato: almeno si sveglia
        val interrompe = stato == Stato.PENSO && spontaneo && !arrivata
        if (stato != Stato.RIPOSO && !interrompe && (stato != Stato.SONNO || solo) || !microfono || imparando > 0) return          // mentre impara un suono non fa conversazione
        // non aveva finito: le due metà sono una frase sola. Una volta sola di fila, se no con la TV accesa la frase non finirebbe mai
        val continua = !unita && (interrompe && casa.trascrive || solo && SystemClock.elapsedRealtime() - rifiutata < 500)
        unita = continua
        if (interrompe) { Diario.scrivi("interrotto mentre pensava"); casa.lascia() } else vistoPrima = maxOf(presenza, dalle)
        spontaneo = solo
        if (!avanti) davanti()
        if (!connessa) return if (solo) fermo() else risposta(Logica.scusa("scollegato"), false)
        ascoltaOra(solo, dopo, continua)
    }
    private var rifiutata = -10_000L; private var unita = false
    private fun ascoltaOra(solo: Boolean, dopo: Boolean, continua: Boolean = false) {
        spontaneo = solo; seguito = dopo
        presenza = SystemClock.elapsedRealtime()
        arrivata = false; sguardo++          // una foto ancora in viaggio era per la domanda di prima
        if (continua) Diario.scrivi("unisco le due metà")
        casa.ascolta(continua)
        timbro = null; voci.inizia(orecchio?.modello)
        orecchio?.modo = Orecchio.Modo.INVIO
        passa(Stato.ASCOLTO)
    }

    @Suppress("DEPRECATION")
    private fun verso() = if (windowManager.defaultDisplay.rotation == Surface.ROTATION_270) -1 else 1

    /** [x], [y] nell'immagine della telecamera; chi guarda lo schermo la vede allo specchio. */
    private fun visto(x: Float, y: Float, viso: Boolean) {
        val ora = SystemClock.elapsedRealtime()
        if (!viso || sorveglia) mossoSveglio = ora
        ferma = ora
        if (ora - moto > 10_000) daMoto = ora
        moto = ora
        // per svegliarlo servono un viso o due movimenti di fila: un cambio di luce o la TV non bastano
        if (stato == Stato.SONNO && !viso && ora - mosso > 1000) { mosso = ora; return }
        presenza = ora; vistoPrima = ora
        val segno = verso()
        volto.guarda(-x * segno, y * segno)
        if (stato == Stato.SONNO) { if (!avanti) davanti(); fermo() }
    }

    // ---- da Home Assistant

    override fun collegata(si: Boolean) {
        if (si != connessa) { val ora = SystemClock.elapsedRealtime(); if (!si) caduto = ora else if (caduto > 0) tornato = ora }
        connessa = si; vivo = 0L; mostrata = null; if (si) suoni()
        // se dorme o parla continua: un riavvio di Home Assistant di notte non deve accendere lo schermo
        if (stato == (if (si) Stato.SCOLLEGATO else Stato.RIPOSO)) fermo()
    }

    override fun impostazioni(valori: Map<String, String>) {
        valori.forEach { (id, v) ->
            if (v == "unavailable" || v == "unknown") return@forEach
            when (id.substringAfter('.')) {
                "bot_volto" -> volto.tema = v
                "bot_voce" -> voce.quale = v
                "bot_colore" -> Volto.COLORI[v]?.let { volto.colore = it }
                "bot_suono_risveglio" -> { val c = suoni.quale.first; suoni.quale = suoni.quale.copy(first = v); if (c != "" && c != v) assaggio(suona = suoni::sveglia) }
                "bot_suono_nanna" -> { val c = suoni.quale.second; suoni.quale = suoni.quale.copy(second = v); if (c != "" && c != v) assaggio(suona = suoni::nanna) }
                "bot_suono_pensiero" -> { val c = suoni.pensoso; suoni.pensoso = v; if (stato == Stato.PENSO && !spontaneo && diGiorno()) suoni.pensa(true) else if (c != "" && c != v) assaggio(2600) { suoni.pensa(true) } }
                "bot_allarme" -> if (v == "off") fermaAllarme("dalla plancia")
                "bot_parola" -> chiesta = v
                "bot_volume" -> v.toFloatOrNull()?.let { volume = it; volume() }
                "postazione_schermo_spegnimento" -> try { notte = java.time.LocalTime.parse(v); volume() } catch (_: java.time.format.DateTimeParseException) {}
                "postazione_schermo_accensione" -> try { mattina = java.time.LocalTime.parse(v); volume() } catch (_: java.time.format.DateTimeParseException) {}
                "bot_luminosita" -> v.toFloatOrNull()?.let { luminosita = it.roundToInt().coerceIn(5, 100) }
                "bot_riposo" -> v.toFloatOrNull()?.let { riposo = it.roundToInt() }
                "bot_sottofondo" -> { sottofondo = v == "on"; colora() }
                "bot_microfono" -> microfono = v == "on"
                "bot_telecamera" -> telecamera = v == "on"
                "bot_foto" -> foto = v == "on"
                "bot_musica" -> canzoni = v == "on"
                "bot_luce" -> accende = v == "on"
                "bot_stanza" -> scelta(v)
                "bot_sorveglia" -> sorveglia = v == "on"
                "home" -> vedetta.vuota = v == "0"
            }
        }
        luce()
        sensi()
        if (guardano && !telecamera || ascoltano && !microfono) { guardano = guardano && telecamera; ascoltano = ascoltano && microfono }
        segna(guardano || ascoltano)
    }

    /** Cambiato dalla plancia: lo fa sentire subito. Di notte no, e nemmeno mentre parla o ascolta. */
    private fun assaggio(ms: Long = 900, suona: () -> Boolean) {
        if (stato != Stato.RIPOSO && stato != Stato.SONNO || !diGiorno()) return
        suoni.zitto(); suoni.pensa(false)
        if (suona()) { sordoFino = maxOf(sordoFino, SystemClock.elapsedRealtime() + ms); veglia(); ui.postDelayed({ if (stato != Stato.PENSO) suoni.pensa(false); veglia() }, ms + 50) }
    }

    /** Appena sveglio guarda chi ha davanti, due volte al secondo, finché non lo sa. */
    private fun osserva(b: ByteArray, w: Int, h: Int) {
        val ora = SystemClock.elapsedRealtime()
        mostra(b, w, h)
        // si guarda che cosa c'è solo se qualcosa si è mosso, e di rado: il conto è pesante
        val guardia = vigila(); val quieta = guardia && ferma > 0 && ora - ferma > 15_000 && ora - gattoCercato > 5000
        if ((stato == Stato.RIPOSO || guardia) && ora - mossoSveglio < 3000 && ora - gattoCercato > pausa || quieta || perRumore != null)
            if (cose.guarda(b, w, h, verso() < 0, guardia) { s ->
                perRumore?.let { p -> perRumore = null; p(s.foto) }
                val certo = !davanti.isNullOrEmpty() && ora - confermato < 5000
                if (certo && s.vestiti != null) vestiti.impara(davanti!!, s.vestiti, ora)
                if (vigila()) { vedetta.guarda(SystemClock.elapsedRealtime(), if (davanti != null && ora - confermato < 5000) 1f else s.persona, davanti, s.foto, s.vestiti?.takeIf { davanti == null }?.let { vestiti.chi(it, ora) }); if (quieta && s.persona < .3f && s.gatti.isEmpty() && volto.lux >= 3 && !vedetta.stanza(ora, s.oggetti, s.foto)) ferma = 0L }
                if (s.gatti.isNotEmpty()) gatti(s.gatti, s.foto)
                pausa = if (vigila() && s.persona >= .5f && vedetta.guardaMeglio) 2000 else if (vigila() && s.persona >= .5f) 10_000 else if (calma(ora)) 6000 else 2000
            }) gattoCercato = ora
        val evento = vigila() && vedetta.chiSara && davanti == null
        if (stato != Stato.RIPOSO && !evento && !domanda && !(stato == Stato.ASCOLTO && davanti != null) || ora - guardato < (if (domanda || evento) 450 else if (davanti != null) (if (calma(ora)) 8000 else 4000) else if (calma(ora)) 3000 else 450)) return
        guardato = ora
        volti.guarda(b, w, h, verso() < 0, if (vigila()) Volti.LONTANO else 60) { impronta, vicino ->
            // per un evento basta un viso che somiglia molto, anche lontano; per salutare e per i ricordi no
            if (vigila() && davanti == null) volti.noti.map { (n, l) -> n to (l.maxOfOrNull { Logica.simili(it, impronta) } ?: 0f) }.maxByOrNull { it.second }?.takeIf { it.second >= .5f }?.let { vedetta.riconosciuto(SystemClock.elapsedRealtime(), it.first) }
            if (!vicino) return@guarda
            if (domanda) { if (viste.size < 14 && viste.any { Logica.simili(it, impronta) > .42f }) viste.add(impronta); return@guarda }       // intanto la impara meglio
            davanti?.let { d -> return@guarda ricontrolla(d, impronta) }
            if (stato != Stato.RIPOSO) return@guarda
            viste.add(impronta); if (viste.size > 12) viste.removeAt(0)
            val chi = Logica.chi(viste, volti.noti) ?: return@guarda
            davanti = chi; confermato = ora
            if (chi.isEmpty()) viste.last().let { u -> viste.removeAll { Logica.simili(it, u) <= .42f } }       // solo i suoi: prima poteva essere passato qualcun altro
            Diario.scrivi(if (chi.isEmpty()) "volto sconosciuto" else "volto riconosciuto")       // mai chi: il diario non dice chi c'è in casa
            saluta(chi)
        }
    }

    // ---- guardia: quello che vede e sente mentre è a riposo

    private var sorveglia = false           // interruttore in Home Assistant
    private val vedetta by lazy { Vedetta(::ricorda) }
    private val vestiti = Vestiti(); private var ultimoIgnoto = 0
    private lateinit var rumori: Rumori
    @Volatile private var orecchie = false          // i rumori contano solo quando il bot sta zitto
    private var ferma = 0L                  // ultima volta che qualcosa si è mosso, da quando deve ancora riguardare la stanza
    private var descritti = ArrayDeque<Long>()
    private var perRumore: ((ByteArray?) -> Unit)? = null
    /** Solo col segno sullo schermo: a schermo spento o coperto non guarda e non ascolta. */
    private fun vigila() = sorveglia && avanti && (stato == Stato.RIPOSO || stato == Stato.SONNO)

    private fun sentito(r: Rumore?, wav: ByteArray?, voci: Boolean, impronta: ByteArray?) {
        if (!vigila() || imparando > 0) return
        val s = r?.let { campioni.suoni.find { s -> s.tipo == it.chiave } }; val ora = SystemClock.elapsedRealtime()
        // lo stesso suono l'ha appena riconosciuto dagli esempi, oppure in plancia hanno già detto che questo non è quello che sembra
        if (r != null && r != Rumore.VETRO && r != Rumore.URLO && ora - spiegato < 8000) return
        if (s != null && impronta != null && Note.somiglia(impronta, s.no) >= Note.SICURO && Note.somiglia(impronta, s.si) < Note.SICURO) return Diario.scrivi("guardia: ${r.chiave} scartato, l'hanno corretto")
        if (s != null && r != Rumore.FORSE_VETRO) reagisci(s, ora)
        // la foto del momento, se la telecamera è accesa; se no l'evento parte lo stesso
        val poi = { f: ByteArray? -> val ora = SystemClock.elapsedRealtime(); if (r == null) vedetta.voci(ora, f) else vedetta.rumore(ora, r, wav, voci, f, s?.id ?: 0, impronta) }
        colFoto(poi)
    }
    /** [poi] riceve quello che si vede adesso, null se la telecamera è spenta o non risponde. */
    private fun colFoto(poi: (ByteArray?) -> Unit) {
        if (!vista.accesa) return poi(null)
        perRumore?.invoke(null); perRumore = poi
        ui.postDelayed({ if (perRumore === poi) { perRumore = null; poi(null) } }, 3000)
    }

    // ---- canzoni

    private val musica = Musica(); private val pazienza = Pazienza()
    @Volatile private var canzoni = false; @Volatile private var parlando = false          // interruttore in Home Assistant; la sua voce coprirebbe la musica
    private var tendeLOrecchio = false          // sta zitto del tutto per sentire la canzone
    private var prossimaMusica = 0L

    /** Da qualche secondo suona della musica: cerca da solo che canzone è, ma la segna solo se la ritrova dopo un po'. */
    private fun suonano() {
        val ora = SystemClock.elapsedRealtime()
        if (!canzoni || !vigila() || imparando > 0 || ora < prossimaMusica) return
        val wav = musica.ultimi() ?: return
        prossimaMusica = ora + 60_000          // finché non risponde
        casa.canzone(wav, false) { r -> val s = r?.optString("stato") ?: "guasto"; prossimaMusica = SystemClock.elapsedRealtime() + pazienza.dopo(s) * 1000L; Diario.scrivi("musica: $s")
            if (r?.optBoolean("nuova") == true) brani.nuova(r.getString("titolo"), r.getString("artista"), SystemClock.elapsedRealtime()) }          // mai quale
    }

    private val brani = DaDire()
    /** Una canzone nuova la dice appena può: c'è qualcuno, è a riposo e nessuno sta parlando. */
    private fun diceBrano(ora: Long): Boolean {
        if (!canzoni || stato != Stato.RIPOSO || !diGiorno() || ora - presenza > 30_000) return false
        val t = brani.adesso(ora, rumori.suona.silenzio(ora), ora - parlato) ?: return false
        Diario.scrivi("musica: dice la canzone nuova"); timbro = null; risposta(t, false)
        return true
    }

    /** Gliel'hanno chiesto: ascolta ancora qualche secondo in silenzio, e se non la trova riprova una volta. */
    private fun cheCanzone(testo: String) {
        capito(testo)
        if (!microfono) return risposta("Ho il microfono spento, adesso non sento niente.", false)
        if (!canzoni) return risposta("Per riconoscere le canzoni devo chiedere a Shazam, e adesso è spento. Si accende nella mia plancia.", false)
        if (stato != Stato.PENSO) passa(Stato.PENSO)
        tendeLOrecchio = true; suoni.pensa(false); colora(); val questo = ++sguardo
        fun prova(volta: Int) {
            if (questo != sguardo || stato != Stato.PENSO) return
            val wav = musica.ultimi(4) ?: return risposta("Non riesco a sentire bene. Riproviamo?", false)
            casa.canzone(wav, true) { r ->
                if (questo != sguardo || stato != Stato.PENSO) return@canzone
                val s = r?.optString("stato") ?: "guasto"; Diario.scrivi("musica chiesta: $s")
                if (s == "ignota" && volta == 1) ui.postDelayed({ prova(2) }, 6000)
                else risposta(when (s) {
                    "salvata" -> Logica.dice(r!!.getString("titolo"), r.getString("artista"), r.getString("album"))
                    "ignota" -> "Questa non la riconosco. Se alzi un po' il volume e me lo richiedi, riprovo."
                    else -> "Adesso non riesco a cercarla. Richiedimelo fra qualche minuto."
                }, false)
            }
        }
        ui.postDelayed({ prova(1) }, 5000)
    }

    // ---- suoni insegnati

    private lateinit var campioni: Campioni
    @Volatile private var udito = false; private var parlato = 0L; private var spiegato = -10_000L
    private var imparando = 0; private var mancano = 0; private var imparaFino = 0L; private val reagito = HashMap<Int, Long>()
    private val elenco by lazy { java.io.File(filesDir, "suoni.json") }          // così li riconosce anche se il Proxmox è spento
    private fun usa(testo: String) = try {
        val j = org.json.JSONObject(testo); campioni.suoni = Suono.leggi(j)
        j.optJSONArray("animali")?.let { l -> cose.noti = (0 until l.length()).map { l.getJSONObject(it) }.associate { a -> a.getString("nome") to mantelli(a.getJSONArray("colori")) } }; cose.falsi = j.optJSONArray("falsi")?.let(::mantelli).orEmpty()
        true
    } catch (e: org.json.JSONException) { false }
    override fun suoni() = casa.suoni { j ->
        if (j != null) { if (usa(j.toString())) { elenco.writeText(j.toString()); Diario.scrivi("suoni insegnati: ${campioni.suoni.count { it.si.isNotEmpty() }}, animali che riconosce: ${cose.noti.count { it.value.isNotEmpty() }}") } }
        else if (campioni.suoni.isEmpty() && elenco.exists()) usa(elenco.readText())
    }

    /** Il citofono suonato tre volte di fila fa partire la reazione una volta sola. */
    private fun reagisci(s: Suono, ora: Long) { val prima = reagito.put(s.id, ora); if (s.reazione != "{}" && (prima == null || ora - prima >= Udito.PAUSA)) casa.suono(s) }

    private fun insegnato(s: Suono, sicuro: Boolean, wav: ByteArray?, impronta: ByteArray?) {
        val ora = SystemClock.elapsedRealtime(); if (sicuro) { spiegato = ora; reagisci(s, ora) }
        // nel dubbio non fa niente: lo chiede in plancia, e la risposta gli serve da esempio
        if (!sicuro && impronta == null) return
        colFoto { f -> ricorda(Evento(s.tipo.ifEmpty { "suono" }, (if (sicuro) "ho sentito: " else "forse ho sentito: ") + s.nome, if (sicuro && s.reazione != "{}") 2 else 1, foto = f, wav = wav, suono = s.id, sicuro = sicuro, impronta = impronta)) }
    }

    override fun impara(id: Int) {
        if (id == 0 && imparando == 0) return
        if (id > 0 && !microfono) return casa.imparo(id, "spento", 0)
        val prima = imparando; imparando = id; mancano = 3; imparaFino = SystemClock.elapsedRealtime() + 120_000
        if (id > 0) { if (!avanti) davanti(); if (stato != Stato.RIPOSO) { casa.lascia(); zittisci() } }
        campioni.impara(id > 0); segna(guardano || ascoltano); Diario.scrivi(if (id > 0) "imparo un suono" else "smetto di imparare")
        if (id > 0) casa.imparo(id, "ascolto", 0) else { spiegato = SystemClock.elapsedRealtime(); luce(); casa.imparo(prima, "finito", 0); suoni(); if (aVoce != null) imparatoAVoce(prima) }
    }
    private fun esempio(wav: ByteArray?, impronta: ByteArray?, simile: Float) {
        val id = imparando; if (id == 0 || mancano <= 0) return
        if (impronta == null) return casa.imparo(id, if (wav == null) "voce" else "vuoto", 3 - mancano)
        mancano--
        casa.esempio(id, impronta, wav, simile) { ok ->
            if (imparando != id) return@esempio
            if (!ok) { mancano++; casa.imparo(id, "errore", 3 - mancano) } else { casa.imparo(id, "preso", 3 - mancano); if (mancano <= 0) impara(0) }
        }
    }

    // ---- suoni insegnati a voce, e quelli che chiede lui

    private var dopo: (() -> Unit)? = null           // da fare appena finito di parlare
    private var aVoce: String? = null                // nome del suono che gli stanno insegnando a voce
    private var battezza: List<ByteArray>? = null    // aspetta il nome di un suono; vuoto = deve ancora sentirlo
    private var proponi: Pair<Int, String>? = null   // ha chiesto se dirlo ad alta voce quando lo sente

    private fun mieiSuoni(testo: String): Boolean {
        proponi?.let { (id, nome) ->
            proponi = null
            if (Logica.si(testo)) { casa.frase(id, "Sta suonando: $nome.") { ok -> suoni(); risposta(if (ok) "Va bene. Se vuoi anche una notifica, la scegli nella plancia." else "Adesso non ci riesco. Puoi farlo dalla plancia.", false) }; return true }
            if (Logica.no(testo)) { risposta("Va bene, lo riconosco e basta.", false); return true }
        }
        battezza?.let { b ->
            battezza = null
            Logica.nomeSuono(testo)?.let { insegna(it, b); return true }
            if (Logica.no(testo) || Regex("(non lo so|boh|non saprei).*", RegexOption.IGNORE_CASE).matches(testo.trim())) { risposta("Va bene, non importa.", false); return true }
        }
        val nome = Logica.insegna(testo) ?: return false
        if (!fidato()) { risposta("Per insegnarmi un suono chiamami per nome, così sono sicuro che lo dici a me.", false); return true }
        if (!microfono) return false
        if (nome.isEmpty()) { risposta("Volentieri. Che suono è?", true); battezza = emptyList() } else insegna(nome, emptyList())
        return true
    }

    /** [sentiti] = esempi che ha già da parte; senza, se li fa far sentire. */
    private fun insegna(nome: String, sentiti: List<ByteArray>) {
        fun poi(id: Int) {
            if (id == 0) return risposta("Adesso non ci riesco, la memoria non risponde. Riprova più tardi.", false)
            if (sentiti.isEmpty()) { risposta("Va bene. Fammelo sentire tre volte, una alla volta e senza parlare.", false); dopo = { aVoce = nome; impara(id) }; return }
            sentiti.forEach { casa.esempio(id, it, null, 1f) { ok -> if (ok) suoni() } }
            offri(id, nome, "Grazie, adesso lo so.")
        }
        val c = campioni.suoni.find { it.nome.equals(nome, true) }
        if (c != null) poi(c.id) else casa.nuovoSuono(nome, ::poi)
    }
    private fun offri(id: Int, nome: String, prima: String) { risposta("$prima Quando sento «$nome» vuoi che te lo dica ad alta voce?", true); proponi = id to nome }
    private fun imparatoAVoce(id: Int) {
        val nome = aVoce ?: return; aVoce = null; val presi = 3 - mancano
        if (stato != Stato.RIPOSO && stato != Stato.SONNO) return
        if (presi >= 3) offri(id, nome, "Imparato!") else risposta(if (presi == 0) "Non sono riuscito a sentirlo. Prova più vicino, o dalla plancia." else "Ne ho sentiti solo $presi. Li tengo, ma con altri esempi lo riconosco meglio.", false)
    }

    private val ignoti by lazy { Ignoti(try { org.json.JSONArray(fileIgnoti.readText()).let { l -> (0 until l.length()).map { l.getJSONObject(it) } }.mapTo(ArrayList()) { g ->
        Ignoto(g.getJSONArray("i").let { a -> (0 until a.length()).mapTo(ArrayList()) { android.util.Base64.decode(a.getString(it), 0) } }, g.getInt("v"), g.getLong("u"), g.getBoolean("c")) } } catch (_: java.io.IOException) { ArrayList() } catch (_: org.json.JSONException) { ArrayList() }) }
    private val fileIgnoti by lazy { java.io.File(filesDir, "ignoti.json") }
    /** Un suono con delle note che non somiglia a niente. Se torna in momenti diversi chiede che cos'è: a voce se c'è qualcuno di casa, se no in plancia. */
    private fun ignoto(wav: ByteArray, impronta: ByteArray) {
        if (!vigila() || imparando > 0) return
        val ora = System.currentTimeMillis(); val g = ignoti.sente(impronta, ora)
        val p = getSharedPreferences("casa", MODE_PRIVATE)
        val chiede = g != null && ora - p.getLong("chiesto", 0) > 20 * 3600_000L          // al massimo una domanda al giorno
        if (chiede) { g!!.chiesto = true; p.edit().putLong("chiesto", ora).apply() }
        fileIgnoti.writeText(org.json.JSONArray(ignoti.gruppi.map { x -> org.json.JSONObject().put("v", x.volte).put("u", x.ultimo).put("c", x.chiesto).put("i", org.json.JSONArray(x.impronte.map { android.util.Base64.encodeToString(it, android.util.Base64.NO_WRAP) })) }).toString())
        if (!chiede) return
        Diario.scrivi("un suono sconosciuto è tornato: chiede che cos'è")
        ricorda(Evento("ignoto", "sento spesso un suono che non conosco", 1, wav = wav, sicuro = false, impronta = impronta))
        if (stato == Stato.RIPOSO && !davanti.isNullOrEmpty() && diGiorno() && SystemClock.elapsedRealtime() - presenza < 4000) { timbro = null; risposta("Questo suono lo sento spesso, ma non so che cos'è. Me lo dici?", true); battezza = g!!.impronte.toList() }
    }

    private fun ricorda(e: Evento) {
        if (e.corregge && ultimoIgnoto > 0) { Diario.scrivi("guardia: ora so chi era"); casa.identifica(ultimoIgnoto, e.chi); ultimoIgnoto = 0; return }
        if (e.tipo == "persona") ultimoIgnoto = 0
        Diario.scrivi("guardia: ${e.tipo}, importanza ${e.importanza}")          // mai chi
        if (BuildConfig.DEBUG) Log.i("BotProva", "evento ${e.tipo} ${e.importanza} foto ${e.foto?.size} audio ${e.wav?.size}")
        casa.guardia(e, vedetta.vuota) { id ->
            if (e.tipo == "persona" && (e.chi.isEmpty() || e.testo.startsWith("credo"))) ultimoIgnoto = id
            val ora = SystemClock.elapsedRealtime(); descritti.removeAll { ora - it > 24 * 3600_000L }
            // le richieste gratuite del giorno servono soprattutto per parlare: qui al massimo trenta, non più di una ogni due minuti
            if (id == 0 || !foto || e.foto == null || e.tipo == "diretta" || descritti.size >= 30 || descritti.lastOrNull()?.let { ora - it < 120_000 } == true) return@guardia
            descritti.add(ora)
            cose.copri(e.foto, 0) { f -> if (f != null && foto) casa.guarda(f, "Facevi la guardia da solo e hai notato questo: «${e.testo.replace(e.chi.ifEmpty { "\u0000" }, if (e.tipo == "gatto") "un gatto" else "qualcuno di casa")}». In una frase sola di massimo venti parole, chi c'è e che cosa fa? Non descrivere la stanza, i mobili o i quadri. Solo la frase.") { t -> if (t.isNotBlank()) casa.descrivi(id, t) } }
        }
    }

    // ---- diretta

    @Volatile private var ascoltano = false; private var guardano = false
    private var direttaFino = 0L; private val direttaDi = HashMap<String, Long>()
    private val posta = java.util.concurrent.Executors.newSingleThreadExecutor(); @Volatile private var spedisce = false
    override fun diretta(video: Boolean, audio: Boolean, chi: String) {
        val ora = SystemClock.elapsedRealtime(); val aperta = video && telecamera || audio && microfono; val prima = guardano || ascoltano
        guardano = video && telecamera; direttaFino = ora + 25_000
        if (aperta && !prima) {
            Diario.scrivi("diretta aperta")
            if (!avanti) davanti()
            if (direttaDi[chi]?.let { ora - it < 5 * 60_000 } != true) ricorda(Evento("diretta", "$chi ha aperto la diretta" + if (!video) " audio" else if (!audio) " video" else "", 2))
            direttaDi[chi] = ora
        }
        if (!aperta && prima) Diario.scrivi("diretta chiusa")
        segna(aperta); if (!aperta && prima) luce()
        // il suono parte solo col segno già sullo schermo
        ascoltano = audio && microfono
        casa.trasmetti(aperta)
    }
    private fun segna(diretta: Boolean) {
        volto.segno = if (diretta) 2 else if (imparando > 0) 3 else if (sorveglia && (telecamera || microfono)) 1 else 0
        if (volto.segno > 0) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (diretta) window.attributes = window.attributes.apply { screenBrightness = maxOf(screenBrightness, .5f) } else if (stato == Stato.SONNO && dalle + Volto.ADDORMENTA < SystemClock.elapsedRealtime()) buio.run()
    }
    /** Un fotogramma della telecamera, sette al secondo. */
    private fun mostra(b: ByteArray, w: Int, h: Int) {
        if (!guardano || spedisce) return
        spedisce = true; val copia = b.copyOf(); val tipo = if (verso() < 0) 2 else 1
        posta.execute { try { val o = java.io.ByteArrayOutputStream(60_000); android.graphics.YuvImage(copia, android.graphics.ImageFormat.NV21, w, h, null).compressToJpeg(android.graphics.Rect(0, 0, w, h), 62, o); casa.onda(tipo, o.toByteArray(), o.size()) } finally { spedisce = false } }
    }

    // ---- gatti e foto

    private var mossoSveglio = 0L; private var gattoCercato = 0L; private var pausa = 2000
    private var moto = 0L; private var daMoto = 0L          // ultimo movimento, e da quando si muove qualcosa senza soste
    /** Appena arriva qualcuno guarda spesso; se dopo venti secondi si muove ancora (chi lavora lì davanti, la TV) rallenta: prima si prendeva mezzo core. */
    private fun calma(ora: Long) = ora - daMoto > 20_000 && ora - dalle > 20_000
    private val mantelli = ArrayList<Pair<Long, FloatArray>>()          // il gatto davanti adesso, quando è uno solo
    private var insieme = -60_000L                                      // quando ne ha visti due nella stessa occhiata
    private val gattiVisti = ArrayList<Pair<Long, String>>()            // occhiate dell'ultimo mezzo minuto → chi c'era, "" = non sa quale
    private val gattiSegnati = HashMap<String, Long>(); private val gattiSalutati = HashMap<String, Long>()

    private fun mantelli(c: org.json.JSONArray) = (0 until c.length()).map { i -> c.getJSONArray(i).let { x -> FloatArray(x.length()) { k -> x.getDouble(k).toFloat() } } }

    private fun gatti(tutti: List<Cose.Gatto>, scatto: ByteArray?) {
        val l = tutti.filterNot { Logica.falso(it.colori, cose.noti, cose.falsi) }.ifEmpty { return }
        val ora = SystemClock.elapsedRealtime()
        mantelli.removeAll { ora - it.first > 30_000 }
        if (l.size > 1) { insieme = ora; mantelli.clear() } else { mantelli.add(ora to l[0].colori); if (mantelli.size > 8) mantelli.removeAt(0) }
        // con qualcuno davanti si guarda ogni dieci secondi: due occhiate devono starci
        gattiVisti.removeAll { ora - it.first > 25_000 }
        val chi = l.map { it to Logica.gatto(it.colori, cose.noti).orEmpty() }.distinctBy { it.second }; chi.forEach { gattiVisti.add(ora to it.second) }
        // una volta sola può essere un cuscino; «un gatto» senza nome solo se intanto non ne ha riconosciuto nessuno
        for ((g, n) in chi) if (if (n.isEmpty()) gattiVisti.distinctBy { it.first }.size >= 2 && gattiVisti.all { it.second.isEmpty() } else gattiVisti.count { it.second == n } >= 2) gatto(g, n, scatto, ora)
    }

    private fun gatto(g: Cose.Gatto, chi: String, scatto: ByteArray?, ora: Long) {
        if (gattiSegnati[chi].let { it == null || ora - it > 5 * 60_000 }) { gattiSegnati[chi] = ora; Diario.scrivi(if (chi.isEmpty()) "gatto visto" else "gatto riconosciuto"); if (chi.isNotEmpty()) casa.visto(chi) }
        if (vigila()) vedetta.gatto(ora, chi, scatto, java.nio.ByteBuffer.allocate(4 * g.colori.size).order(java.nio.ByteOrder.LITTLE_ENDIAN).also { b -> g.colori.forEach { b.putFloat(it) } }.array())
        if (stato != Stato.RIPOSO) return
        val verso = verso(); presenza = ora; volto.guarda(-g.x * verso, g.y * verso); volto.risposta = Umore.TENEREZZA
        if (!diGiorno() || ora - (gattiSalutati[chi] ?: -SALUTO) < SALUTO || chi.isEmpty() && gattiSalutati.values.any { ora - it < 60_000 }) return
        gattiSalutati[chi] = ora; timbro = null
        risposta(if (chi.isEmpty()) "Ciao, micio!" else "Ciao, $chi!", false); volto.risposta = Umore.TENEREZZA
    }

    private var foto = false                // interruttore in Home Assistant: spento, nessuna foto esce dal telefono
    private var sguardo = 0                 // la risposta a una foto vecchia non si dice più
    private fun guardaFoto(testo: String, dietro: Boolean) {
        capito(testo)
        val questo = ++sguardo
        fun dì(t: String) { if (questo == sguardo && stato == Stato.PENSO) risposta(t.ifBlank { "Scusa, non sono riuscito a guardare bene. Riproviamo?" }, false) }
        if (!foto) return dì("Per guardare le cose devo mandare una foto fuori casa, e adesso non ho il permesso. Si accende nella mia plancia.")
        if (!telecamera || !ho(Manifest.permission.CAMERA)) return dì("Ho la telecamera spenta, adesso non vedo niente.")
        @Suppress("DEPRECATION") val schermo = windowManager.defaultDisplay.rotation * 90
        fun scatta() = vista.scatta(dietro, schermo, BuildConfig.DEBUG) { scatto, gradi ->
            casa.guardato(); sensi()
            if (questo != sguardo) return@scatta          // intanto gli hanno chiesto altro: la foto non esce
            if (scatto == null) return@scatta dì("")
            cose.copri(scatto, gradi) { pronta -> if (pronta == null || !foto) dì("") else casa.guarda(pronta, testo, ::dì) }
        }
        // c'è poca luce: accende la lampada della sua stanza, ma mai di notte e mai se non è sicuro di dov'è
        val prima = volto.lux
        if (!accende || !diGiorno() || prima >= POCA || !dove.sicuro || luci.none { (id, l) -> l.second == dove.stanza && casa.spenta(id) }) return scatta()
        Diario.scrivi("poca luce, accendo"); casa.luce(dove.stanza, dove.migliore())
        val da = SystemClock.elapsedRealtime()
        ui.post(object : Runnable { override fun run() { if (questo == sguardo && volto.lux < prima + 3 && SystemClock.elapsedRealtime() - da < 2500) ui.postDelayed(this, 100) else if (questo == sguardo) scatta() else casa.guardato() } })
    }

    // ---- consapevolezza: dove si trova (vedi Dove.kt), e la sua storia nel server della memoria

    private val dove = Dove(); private var stanze = emptyMap<String, List<String>>(); private var luci = emptyMap<String, Pair<String, String>>()
    private var accende = false                       // interruttore in Home Assistant
    private var mostrata: String? = null              // la stanza scritta in plancia; null = non l'ha ancora letta
    private var postoGuardato = 0L
    private val archivioDove by lazy { java.io.File(filesDir, "dove.json") }

    override fun lampade(stanze: Map<String, List<String>>, lampade: Map<String, Pair<String, String>>) {
        val prima = this.stanze.isEmpty(); this.stanze = stanze; luci = lampade
        if (prima && stanze.isNotEmpty()) {
            try { if (archivioDove.exists()) dove.leggi(archivioDove.readText(), System.currentTimeMillis()) } catch (e: org.json.JSONException) { Diario.scrivi("posti non leggibili", e) }
            casa.vive(org.json.JSONObject().put("avvio", true).put("versione", BuildConfig.VERSION_NAME))
        }
        doveSono()
    }
    override fun lampada(id: String, accesa: Boolean) { if (avanti) luci[id]?.let { dove.lampada(id, it.second, accesa, SystemClock.elapsedRealtime()) } }

    private fun contaLampade(ora: Long) {
        val vista = dove.stanza.takeIf { dove.come == "vista" }
        val cambiato = dove.conta(ora)
        if (dove.misura.isNotEmpty()) { Diario.scrivi("lampade: ${dove.misura}"); dove.misura = "" }
        if (!cambiato) return
        if (vista != null && dove.come == "luce") casa.vive(org.json.JSONObject().put("senso", "posto").put("giusto", dove.stanza == vista))          // la luce dice se guardando aveva indovinato
        Diario.scrivi("lampade: ${if (dove.sicuro) "sa" else "crede di sapere"} dov'è"); doveSono()
    }

    /** Salva, e dice in plancia e alla memoria che cosa crede. */
    private fun doveSono() { crede(); mostrata = dove.stanza.ifEmpty { Casa.NON_SO }; casa.stanza(dove.stanza) }
    private fun crede() { segnaDove(); casa.vive(org.json.JSONObject().put("stanza", dove.stanza).put("come", dove.come).put("sicuro", dove.sicuro)) }
    private var segnato = 0L
    private fun segnaDove() {
        segnato = SystemClock.elapsedRealtime()
        val t = java.io.File(archivioDove.path + ".tmp"); t.writeText(dove.json(System.currentTimeMillis())); t.renameTo(archivioDove)
    }

    /** Cambiata a mano dalla plancia: vale come detta. Il primo valore dopo un collegamento è quello vecchio. */
    private fun scelta(v: String) {
        if (mostrata == null || v == mostrata) { if (mostrata == null) mostrata = v; return }
        if (v in stanze) { dove.detto(v, ""); Diario.scrivi("stanza detta dalla plancia"); mostrata = v; crede() }          // non si riscrive in plancia: due scelte di fila si rincorrerebbero
    }

    /** «Adesso sei in cucina, sulla mensola.» */
    private fun miaStanza(testo: String): Boolean {
        val (s, p) = Dove.detta(testo, stanze, dove.stanza) ?: return false
        if (!fidato()) return false          // può essere la televisione
        capito(testo); val gia = dove.sicuro && dove.stanza == s && (p.isEmpty() || p == dove.punto)
        dove.detto(s, p.ifEmpty { if (dove.stanza == s) dove.punto else "" }); Diario.scrivi("stanza detta a voce"); doveSono()
        risposta(if (gia) "Sì, lo sapevo già." else "Va bene, adesso so dove sono: $s${if (p.isEmpty()) "" else ", $p"}.", false)
        return true
    }

    /** Una volta al minuto, se davanti non si muove niente e ci si vede: impara il posto, o lo cerca. */
    private fun osservaPosto(g: IntArray, colonne: Int) {
        val ora = SystemClock.elapsedRealtime()
        if (stanze.isEmpty() || volto.lux < 8 || ora - moto < 15_000 || ora - postoGuardato < 60_000) return
        postoGuardato = ora
        val noti = dove.postiNoti; dove.misura = ""
        if (dove.guarda(Dove.impronta(g, colonne))) { Diario.scrivi("riconosce il posto guardando"); doveSono() } else if (dove.postiNoti != noti) { Diario.scrivi("posto imparato"); doveSono() }
        if (dove.misura.isNotEmpty()) { Diario.scrivi("posto: ${dove.misura}"); dove.misura = "" }
    }

    /** Le frasi sui gatti e su quello che ha davanti. */
    private fun mieCose(testo: String): Boolean {
        val ora = SystemClock.elapsedRealtime()
        val vicini = mantelli.filter { ora - it.first < 30_000 }.map { it.second }
        Logica.presentaGatto(testo, vicini.isNotEmpty())?.let { n ->
            if (ora - insieme < 30_000) { risposta("Ne vedo due insieme. Fammene vedere uno solo e ridimmelo.", false); return true }
            val visto = vicini.size >= 2
            if (!visto && !fidato()) return false          // può essere la televisione
            capito(testo)
            casa.animale(n, if (visto) vicini else emptyList()) { fatto ->
                if (fatto) { Diario.scrivi(if (visto) "gatto imparato" else "gatto conosciuto solo di nome"); if (visto) gattiSalutati[n] = ora; suoni() }
                risposta(if (!fatto) "Adesso la memoria non mi risponde. Ridimmelo fra un po'." else if (visto) "Ciao $n, piacere di conoscerti!" else "Va bene, $n me lo ricordo. Per riconoscerlo fammelo vedere da vicino e ridimmelo, oppure indicamelo nelle foto della plancia.", false)
                if (fatto && visto) volto.risposta = Umore.TENEREZZA
            }
            return true
        }
        val dietro = Logica.guarda(testo) ?: return false
        // la TV può dire «guarda qui»: la foto parte solo se lo chiedono a lui
        if (!fidato() || !foto && Regex("(che )?(cosa )?vedi\\??", RegexOption.IGNORE_CASE).matches(testo.trim())) return false
        guardaFoto(testo, dietro); return true
    }
    override fun fidato() = !spontaneo || chi().isNotEmpty() && SystemClock.elapsedRealtime() - confermato < 60_000

    private var diversi = 0
    /** È ancora la stessa persona? Due visi di fila che non somigliano e si ricomincia: i ricordi di uno non vanno a un altro. */
    private fun ricontrolla(d: String, impronta: FloatArray) {
        val quanto = (if (d.isEmpty()) viste else volti.noti[d].orEmpty()).maxOfOrNull { Logica.simili(it, impronta) } ?: 0f
        // uno «sconosciuto» poteva essere uno di casa in cattiva luce
        val noto = d.isEmpty() && volti.noti.values.any { l -> l.any { Logica.simili(it, impronta) >= .42f } }
        if (quanto >= .33f && !noto) { diversi = 0; confermato = SystemClock.elapsedRealtime(); return }
        if (++diversi < 2) { guardato = 0L; return }          // subito un altro sguardo
        Diario.scrivi("davanti c'è qualcun altro")
        diversi = 0; davanti = null; parla = null; timbro = null; viste.clear(); viste.add(impronta); voci.ricomincia()
    }

    /** Ciao per nome, o «chi sei?». Una volta ogni dieci minuti a persona, e di notte solo con gli occhi. */
    private fun saluta(chi: String) {
        val ora = SystemClock.elapsedRealtime()
        // a chi non ha voluto dire il nome non lo si richiede ogni dieci minuti
        if (salutati[chi]?.let { ora - it < (if (chi.isEmpty()) 180 else 10) * 60_000 } == true) return
        salutati[chi] = ora
        if (!diGiorno()) return
        if (chi.isNotEmpty()) {
            timbro = null                 // quello di prima poteva essere la TV
            val oggi = java.time.LocalDate.now().toString()
            if (sorveglia && java.time.LocalTime.now().hour < 12 && getSharedPreferences("casa", MODE_PRIVATE).getString("mattino", "") != oggi) return casa.mattino(chi) { t ->
                if (stato != Stato.RIPOSO || davanti != chi) { salutati.remove(chi); return@mattino }          // intanto è successo altro: riprova al prossimo sguardo
                getSharedPreferences("casa", MODE_PRIVATE).edit().putString("mattino", oggi).apply()
                risposta("Buongiorno $chi!" + if (t.isEmpty()) "" else " $t", false)
            }
            risposta("Ciao $chi!", false)
            attacca = microfono && ora >= prossimo && !volto.stanco && tenuti.isEmpty()          // da stanco non ha voglia di chiacchierare
            return
        }
        if (!microfono) return
        risposta("Ciao! Noi due non ci conosciamo ancora. Come ti chiami? Se me lo dici, la prossima volta ti riconosco.", true)
        domanda = true
    }

    /** Dopo il saluto, al massimo una volta all'ora, comincia lui a chiacchierare. */
    private fun attaccaDiscorso() {
        if (!connessa || !microfono) return
        prossimo = SystemClock.elapsedRealtime() + 60 * 60_000
        if (spunti.isEmpty()) spunti.addAll(Logica.SPUNTI.shuffled())
        arrivata = false; iniziativa = true; spontaneo = false
        casa.inizia(spunti.removeFirst())
        passa(Stato.PENSO)
    }

    private var daConfermare: String? = null          // operazione delicata che aspetta un sì
    /** La TV può dire «apri il cancello» e poi «sì»: se non l'hanno chiamato per nome, davanti ci dev'essere qualcuno di casa. */
    override fun sospeso(quale: String): Boolean {
        if (!fidato()) return false
        daConfermare = quale
        return true
    }
    private fun lasciaPerdere() { if (daConfermare != null) { daConfermare = null; casa.rinuncia() } }

    override fun mio(testo: String): Boolean {
        if (voce.inPausa) {
            val fermato = orecchio?.fermato == true
            if (!fermato && Logica.suaVoce(testo, voce.detta)) { capito(testo); Diario.scrivi("era la mia voce"); riprende(); return true }
            // detto sopra la sua voce si trascrive male: se «basta» l'ha sentito anche l'orecchio, poche parole bastano
            if (Logica.taci(testo) || fermato && Logica.nonSue(testo, voce.detta) <= 4) { capito(testo); Diario.scrivi("zittito a voce"); zittisci(); return true }
            if (!domandava && !domanda && Logica.annuisce(testo)) { capito(testo); riprende(); return true }
        }
        if (allarmi.isNotEmpty() && Logica.basta(testo)) { capito(testo); risposta("Va bene.", false); return true }
        daConfermare?.let { quale ->
            if (!Logica.si(testo)) { lasciaPerdere(); if (!Logica.no(testo)) return@let; risposta("Va bene, lascio stare.", false); return true }
            daConfermare = null; Diario.scrivi("operazione confermata")
            capito(testo)
            casa.esegui(quale) { risposta(it, false) }
            return true
        }
        daCancellare?.let { nome ->
            daCancellare = null
            if (!Logica.conferma(testo)) { if (Logica.comando(testo) || testo.split(' ').size > 4) return false; risposta("Va bene, quelli li tengo.", false); return true }
            casa.dimentica(nome) { fatto -> suoni(); risposta(if (fatto) "Fatto, ho cancellato anche i ricordi." else "Adesso non ci riesco, la memoria non risponde. Riprova più tardi.", false) }
            return true
        }
        if (Logica.canzone(testo) && fidato()) { domanda = false; cheCanzone(testo); return true }          // la può chiedere anche la TV
        if (miaStanza(testo) || mieiSuoni(testo) || mieCose(testo)) { domanda = false; return true }
        if (domanda) {
            domanda = false
            if (Logica.comando(testo)) return false
            val nome = Logica.nome(testo)
            if (nome == null && testo.split(' ').size > 4) return false       // non era un nome: è una richiesta vera
            if (nome == null) { risposta("Va bene, come non detto. Piacere lo stesso!", false); return true }
            impara(nome)
            return true
        }
        // non l'aveva capito alla domanda, o si presenta dopo
        if (davanti == "" && viste.isNotEmpty()) Logica.presenta(testo)?.let { impara(it); return true }
        val via = Logica.dimentica(testo)?.ifEmpty { chi() } ?: return false
        if (via.isEmpty()) { risposta("Ora non ti riconosco: dimmi «dimentica» e il tuo nome.", false); return true }
        if (fidato() && volti.noti.keys.none { it.equals(via, true) }) cose.noti.keys.firstOrNull { it.equals(via, true) }?.let { a -> risposta("Vuoi che dimentichi $a, con tutti i suoi ricordi?", true); daCancellare = a; return true }
        val nome = volti.noti.keys.firstOrNull { it.equals(via, true) } ?: return false
        val suo = nome == chi()
        voci.dimentica(nome); vestiti.dimentica(nome); parla = null
        volti.dimentica(nome)                               // non è una persona: magari è una nota per Gemini
        if (via.equals(davanti, true)) { davanti = ""; salutati[""] = SystemClock.elapsedRealtime() }
        // i ricordi li può far cancellare solo la persona stessa
        if (!suo || BuildConfig.MEMORIA.isEmpty()) { risposta("Fatto, ho dimenticato il viso e la voce.", false); return true }
        risposta("Fatto, ho dimenticato il viso e la voce. Vuoi che cancelli per sempre anche i ricordi delle nostre chiacchierate?", true)
        daCancellare = nome
        return true
    }

    private var daCancellare: String? = null          // ha chiesto se cancellare anche i ricordi di questa persona
    private var confermato = 0L                       // ultima volta che il viso davanti era ancora il suo

    private fun impara(nome: String) {
        // chi si presenta col nome di un altro si prenderebbe i suoi ricordi
        val suoi = volti.noti[nome]
        if (suoi != null && viste.none { v -> suoi.any { Logica.simili(v, it) >= .28f } }) {
            Diario.scrivi("nome già preso, viso diverso")
            domanda = true
            return risposta("Conosco già qualcuno che si chiama $nome, e il viso non mi torna. Se siete in due, dimmi un nome un po' diverso.", true)
        }
        confermato = SystemClock.elapsedRealtime()
        volti.impara(nome, viste); davanti = nome; salutati[nome] = SystemClock.elapsedRealtime()
        Diario.scrivi("volto imparato (${viste.size} impronte)")
        risposta("Piacere, $nome! Adesso mi ricordo di te.", false)
    }

    override fun capito(testo: String) { if (stato == Stato.ASCOLTO) { fineFrase(); passa(Stato.PENSO) } }

    override fun risposta(testo: String, continua: Boolean) {
        arrivata = true; iniziativa = false
        if (BuildConfig.DEBUG) Log.i("BotProva", "dice: $testo")          // mai nella versione vera
        if (Logica.zitto(testo)) return ignora()
        fermaAllarme("parlandogli")
        aVuoto = 0; spontaneo = false; aSproposito = 0; domandava = continua
        val sopra = voce.inPausa; if (sopra) { dopo = null; attacca = false }          // quello che stava dicendo non serve più
        // parlava con lui, e il viso dice chi è: impara anche la voce
        timbro?.let { t -> if (!sopra && !davanti.isNullOrEmpty() && chi() == davanti && SystemClock.elapsedRealtime() - confermato < 20_000) voci.impara(davanti!!, t) }; timbro = null
        volto.risposta = Logica.umore(testo)
        // muto: risponde con la faccia. Una domanda che nessuno ha sentito non può avere un sì: si lascia perdere tutto
        if (stato != Stato.PENSO) passa(Stato.PENSO)
        if (!diGiorno()) { passa(Stato.PARLO); ui.postDelayed({ if (stato == Stato.PARLO) zittisci() }, 2000); return }
        voce.parla(testo, { passa(Stato.PARLO) }) {         // la faccia parla solo quando si sente la voce
            fermo()
            val d = dopo; dopo = null
            if (d != null) d()
            else if (attacca) { attacca = false; attaccaDiscorso() }
            else if (continua) chiamato(dopo = true)        // ha fatto una domanda: ascolta subito, senza parola di attivazione
        }
    }

    override fun finita(errore: String?) {
        if (arrivata) return
        if (voce.inPausa && (errore == null || errore.startsWith("stt"))) return riprende()          // non ha detto niente di chiaro
        domanda = false; daCancellare = null; battezza = null; proponi = null; lasciaPerdere()
        if (iniziativa) { iniziativa = false; return fermo() }         // non gli è venuto in mente niente: nessuno gli aveva chiesto nulla
        if (spontaneo) return ignora()
        if (seguito && timbro == null && errore?.startsWith("stt") == true) return fermo()          // ha fatto una domanda e nessuno ha risposto: era solo un rumore
        // silenzio dopo la chiamata: non è un guasto, torna tranquillo
        if (errore == "stt-no-text-recognized" && !seguito && orecchio?.voce == true) risposta("Scusa, c'è rumore e non ho sentito bene. Me lo ripeti?", true)
        else if (errore == null || errore == "stt-no-text-recognized") fermo()
        else if (connessa) risposta(Logica.scusa(errore), false) else passa(Stato.ERRORE)
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun serveAccesso() {
        if (accesso != null) return
        val w = WebView(this).also { accesso = it }
        w.settings.javaScriptEnabled = true; w.settings.domStorageEnabled = true
        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean {
                if (!r.url.toString().startsWith(Casa.RITORNO)) return false
                r.url.getQueryParameter("code")?.let { casa.accedi(it) }
                (w.parent as FrameLayout).removeView(w); w.destroy(); accesso = null
                return true
            }
        }
        (volto.parent as FrameLayout).addView(w)
        w.loadUrl(casa.paginaAccesso)
    }
}

private const val POCA = 12f                      // sotto questi lux una foto viene male
private const val SALUTO = 30 * 60_000L          // ogni quanto risaluta lo stesso gatto

/** Al riavvio del telefono il bot riparte da solo. */
class Accensione : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED)
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
