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
    private val vista = Vista({ g, n -> volto.rifletti(g, n, verso()) }, ::visto)
    private var orecchio: Orecchio? = null
    private lateinit var volti: Volti
    private lateinit var voci: Voci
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
    private fun stato() = Corpo(carica, inCarica, gradi, vista.accesa, volto.lux, minuti(tornato, 15), minuti(spostato), minuti(svegliato, Int.MAX_VALUE) ?: 0)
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

    /** Da scarico tiene lo schermo più basso, per durare di più. */
    private fun luce() { if (stato != Stato.SONNO) window.attributes = window.attributes.apply { screenBrightness = luminosita / 100f * if (stato().scarico) .6f else 1f } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        voce = Voce(this); volti = Volti(this); voci = Voci(this)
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
            val forza = intent.getStringExtra("voce")?.toFloat() ?: .7f; volto.livello = { forza }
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
        i.getStringExtra("davanti")?.let { davanti = it; presenza = SystemClock.elapsedRealtime() }
        i.getStringExtra("dici")?.let { risposta(it, false) }
        val f = i.getStringExtra("senti") ?: return
        orecchio?.finto = java.io.File(filesDir, "frasi/" + java.io.File(f).name).inputStream().apply { skip(44) }
    }

    private var giuX = 0f; private var giuY = 0f; private var striscia = false; private var toccato = 0L
    /** Mentre parla un tocco lo zittisce. Se no: strisciare è una carezza, premere un occhio lo fa arrabbiare, toccare altrove è chiamarlo. */
    @SuppressLint("ClickableViewAccessibility")
    private fun tocca(v: View, e: MotionEvent): Boolean {
        toccato = SystemClock.elapsedRealtime()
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

    private fun zittisci() { attacca = false; domanda = false; daCancellare = null; voce.zitta(); fermo() }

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
        if (stato == Stato.SONNO && !diGiorno() || stato != Stato.SONNO && stato != Stato.RIPOSO) return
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
            if (vicina && !prima && stato == Stato.PARLO) { Diario.scrivi("zittito con la mano"); zittisci() }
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
        override fun onSensorChanged(e: SensorEvent) { if (luxFinti == null) volto.lux = e.values[0]
            // su questo telefono il secondo valore è la temperatura di colore; con poca luce non è affidabile
            if (caloreFinto == null && e.values[0] >= 3) e.values.getOrNull(1)?.let { volto.calore = Logica.calore(it) } }
        override fun onAccuracyChanged(s: Sensor, a: Int) {}
    }
    private var caloreFinto: Float? = null
    private var luxFinti: Float? = null      // solo per le prove
    override fun onPause() {
        getSystemService(SensorManager::class.java).unregisterListener(luxometro)
        avanti = false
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
        orecchio?.chiudi(); vista.spegni(); voce.chiudi(); casa.chiudi(); volti.chiudi(); voci.chiudi(); suoni.chiudi(); atmosfera.chiudi()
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
            orecchio = Orecchio({ runOnUiThread { chiamato() } }, { runOnUiThread { chiamato(true) } }, { casa.audio(it); voci.sente(it) }).also { o ->
                o.frasi = frasi; o.start()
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
        orecchio?.sveglio = stato == Stato.RIPOSO && connessa && SystemClock.elapsedRealtime() >= sordoFino
        if (stato == Stato.RIPOSO || stato == Stato.SONNO) orecchio?.modo = Orecchio.Modo.VEGLIA
        else if (stato != Stato.ASCOLTO) orecchio?.modo = Orecchio.Modo.FERMO
    }

    private fun passa(s: Stato) {
        Diario.scrivi("stato $s")
        if (s == Stato.SONNO) { volti.conto.let { Diario.scrivi("visi: ${it[1]} in ${it[0]} sguardi, largo ${it[2]}, buoni ${viste.size}, luce ${volto.lux.toInt()} lux") }; volti.ricomincia(); davanti = null; viste.clear(); domanda = false; daCancellare = null; parla = null; timbro = null; voci.ricomincia() }      // la prossima volta riguarda chi è
        // chiamato per nome si sveglia zitto: il microfono sta già ascoltando. Di notte sempre zitto
        ui.removeCallbacks(nanna)
        if (s == Stato.SONNO) ui.postDelayed(nanna, Volto.ADDORMENTA - 900) else if (assopito) { assopito = false; suoni.zitto(); if (s != Stato.ASCOLTO && diGiorno()) { suoni.sveglia(); sordoFino = maxOf(sordoFino, SystemClock.elapsedRealtime() + 900); ui.postDelayed(::veglia, 950) } }     // non deve sentire sé stesso
        if (stato == Stato.PENSO != (s == Stato.PENSO)) suoni.pensa(s == Stato.PENSO && !spontaneo)      // forse non parlavano con lui: pensa in silenzio
        guardaMano(s == Stato.PARLO)
        if (stato == Stato.SONNO && s != Stato.SONNO || svegliato == 0L) svegliato = SystemClock.elapsedRealtime()
        stato = s; dalle = SystemClock.elapsedRealtime(); volto.stato = s
        ui.removeCallbacks(buio)
        if (s == Stato.SONNO) ui.postDelayed(buio, Volto.ADDORMENTA) else {
            luce()
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        veglia(); colora()
    }

    /** Il sottofondo segue l'emozione; mentre parla si abbassa, mentre ascolta e dorme tace. */
    private fun colora() = atmosfera.prova(sentita, when {
        !sottofondo || !connessa || !diGiorno() || volto.stanco -> 0f
        stato == Stato.RIPOSO -> .7f; stato == Stato.PENSO -> 1f; stato == Stato.PARLO -> .3f; else -> 0f
    })

    private fun diGiorno() = java.time.LocalTime.now().hour in 7..22
    /** Gli occhi si stanno chiudendo per l'ultima volta. */
    private val nanna = Runnable { assopito = true; if (diGiorno()) suoni.nanna() }
    /** Finito di addormentarsi: luce bassa, poi lo schermo si spegne da solo col tempo impostato nel telefono. */
    private val buio = Runnable {
        window.attributes = window.attributes.apply { screenBrightness = luminosita / 400f }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    /** Torna tranquillo: a riposo se Home Assistant c'è, altrimenti scollegato. */
    private fun fermo() { presenza = SystemClock.elapsedRealtime(); passa(if (connessa) Stato.RIPOSO else Stato.SCOLLEGATO) }

    private val battito = object : Runnable {
        override fun run() {
            val ora = SystemClock.elapsedRealtime()
            if (!comeSto()) when (stato) {
                Stato.RIPOSO, Stato.SCOLLEGATO -> if (accesso == null && ora - maxOf(presenza, dalle) > riposo * 1000L) passa(Stato.SONNO)
                Stato.ERRORE -> if (ora - dalle > 2000) fermo()
                // qualcun altro continua a parlare: dopo 10 secondi si risponde a quello che si è sentito
                Stato.ASCOLTO -> if (ora - dalle > 10_000) { orecchio?.modo = Orecchio.Modo.FERMO; casa.basta(); fineFrase(); passa(Stato.PENSO) }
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

    private var spontaneo = false          // ha cominciato ad ascoltare da solo, senza essere chiamato
    private var vistoPrima = 0L            // presenza prima di mettersi ad ascoltare
    private var aVuoto = 0; private var sordoFino = 0L

    /** Era la TV, o parlavano fra loro: torna com'era, senza restare sveglio per questo. */
    private fun ignora() {
        Diario.scrivi("non era per me"); timbro = null
        fermo(); presenza = vistoPrima; dalle = vistoPrima
        // con la TV accesa davanti finirebbe in un'ora le richieste gratuite del giorno: dopo cinque a vuoto per un minuto serve il nome
        if (++aVuoto >= 5) { aVuoto = 0; sordoFino = SystemClock.elapsedRealtime() + 60_000; veglia(); ui.postDelayed(::veglia, 60_100) }
    }

    private var parla: String? = null               // chi è secondo la voce, null se non è sicuro
    private var timbro: FloatArray? = null          // impronta dell'ultima frase
    /** Se il viso dice uno e la voce un altro non è nessuno dei due: meglio senza ricordi che con quelli di un altro. */
    override fun chi() = davanti.orEmpty().let { v -> if (v.isEmpty()) parla.orEmpty() else if ((parla == null || parla == v) && timbro?.let { voci.altra(v, it) } != true) v else "" }

    private fun fineFrase() { val da = SystemClock.elapsedRealtime(); voci.fine { i ->
        Diario.scrivi("timbro ${if (i == null) "troppo corto" else "pronto"} dopo ${SystemClock.elapsedRealtime() - da} ms")
        timbro = i; parla = voci.chi(i, davanti == "")
        if (parla != null) Diario.scrivi("voce riconosciuta")              // mai chi
    } }
    override fun nomi() = frasi
    override fun diretto(testo: String): Boolean {
        if (frasi.any { testo.contains(it, true) }) spontaneo = false
        return !spontaneo
    }

    /** Parola di attivazione sentita, tocco sullo schermo, oppure ([solo]) qualcuno parla mentre è sveglio. */
    private fun chiamato(solo: Boolean = false) {
        if (stato == Stato.SONNO && !solo && !microfono) { if (!avanti) davanti(); return fermo() }          // toccato: almeno si sveglia
        if (stato != Stato.RIPOSO && (stato != Stato.SONNO || solo) || !microfono) return
        spontaneo = solo; vistoPrima = maxOf(presenza, dalle)
        if (!avanti) davanti()
        if (!connessa) return if (solo) fermo() else risposta(Logica.scusa("scollegato"), false)
        presenza = SystemClock.elapsedRealtime()
        arrivata = false
        casa.ascolta()
        timbro = null; voci.inizia(orecchio?.modello)
        orecchio?.modo = Orecchio.Modo.INVIO
        passa(Stato.ASCOLTO)
    }

    @Suppress("DEPRECATION")
    private fun verso() = if (windowManager.defaultDisplay.rotation == Surface.ROTATION_270) -1 else 1

    /** [x], [y] nell'immagine della telecamera; chi guarda lo schermo la vede allo specchio. */
    private fun visto(x: Float, y: Float, viso: Boolean) {
        val ora = SystemClock.elapsedRealtime()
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
        connessa = si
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
                "bot_parola" -> chiesta = v
                "bot_volume" -> v.toFloatOrNull()?.let {
                    val a = getSystemService(AudioManager::class.java)
                    a.setStreamVolume(AudioManager.STREAM_MUSIC, (it / 100 * a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).roundToInt(), 0)
                }
                "bot_luminosita" -> v.toFloatOrNull()?.let { luminosita = it.roundToInt().coerceIn(5, 100) }
                "bot_riposo" -> v.toFloatOrNull()?.let { riposo = it.roundToInt() }
                "bot_sottofondo" -> { sottofondo = v == "on"; colora() }
                "bot_microfono" -> microfono = v == "on"
                "bot_telecamera" -> telecamera = v == "on"
            }
        }
        luce()
        sensi()
    }

    /** Appena sveglio guarda chi ha davanti, due volte al secondo, finché non lo sa. */
    private fun osserva(b: ByteArray, w: Int, h: Int) {
        val ora = SystemClock.elapsedRealtime()
        if (stato != Stato.RIPOSO && !domanda && !(stato == Stato.ASCOLTO && davanti != null) || ora - guardato < (if (davanti != null && !domanda) 4000 else 450)) return
        guardato = ora
        volti.guarda(b, w, h, verso() < 0) { impronta ->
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
        if (salutati[chi]?.let { ora - it < 10 * 60_000 } == true) return
        salutati[chi] = ora
        if (!diGiorno()) return
        if (chi.isNotEmpty()) {
            timbro = null                 // quello di prima poteva essere la TV
            risposta("Ciao $chi!", false)
            attacca = microfono && ora >= prossimo && !volto.stanco          // da stanco non ha voglia di chiacchierare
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

    override fun mio(testo: String): Boolean {
        daCancellare?.let { nome ->
            daCancellare = null
            if (!Logica.conferma(testo)) { if (Logica.comando(testo) || testo.split(' ').size > 4) return false; risposta("Va bene, quelli li tengo.", false); return true }
            casa.dimentica(nome) { fatto -> risposta(if (fatto) "Fatto, ho cancellato anche i ricordi." else "Adesso non ci riesco, la memoria non risponde. Riprova più tardi.", false) }
            return true
        }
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
        val nome = volti.noti.keys.firstOrNull { it.equals(via, true) } ?: return false
        val suo = nome == chi()
        voci.dimentica(nome); parla = null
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
        if (Logica.zitto(testo)) return ignora()
        aVuoto = 0; spontaneo = false
        // parlava con lui, e il viso dice chi è: impara anche la voce
        timbro?.let { t -> if (!davanti.isNullOrEmpty() && chi() == davanti && SystemClock.elapsedRealtime() - confermato < 20_000) voci.impara(davanti!!, t) }; timbro = null
        volto.risposta = Logica.umore(testo)
        if (stato != Stato.PENSO) passa(Stato.PENSO)
        voce.parla(testo, { passa(Stato.PARLO) }) {         // la faccia parla solo quando si sente la voce
            fermo()
            if (attacca) { attacca = false; attaccaDiscorso() }
            else if (continua) chiamato()        // ha fatto una domanda: ascolta subito, senza parola di attivazione
        }
    }

    override fun finita(errore: String?) {
        if (arrivata) return
        domanda = false; daCancellare = null
        if (iniziativa) { iniziativa = false; return fermo() }         // non gli è venuto in mente niente: nessuno gli aveva chiesto nulla
        if (spontaneo) return ignora()
        // silenzio dopo la chiamata: non è un guasto, torna tranquillo
        if (errore == null || errore == "stt-no-text-recognized") fermo()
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

/** Al riavvio del telefono il bot riparte da solo. */
class Accensione : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED)
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
