package org.prandoni.bot

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tiene vivo il bot quando lo schermo è spento o c'è un'altra finestra davanti: senza, Android toglie il microfono dopo un minuto
 * e poi chiude l'app («excessive cpu», successo il 23/12/2026).
 */
class Guardia : Service() {
    private lateinit var sveglio: PowerManager.WakeLock

    @SuppressLint("WakelockTimeout")        // il telefono sta sempre attaccato al caricatore
    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("bot", "Green Apple acceso", NotificationManager.IMPORTANCE_MIN))
        startForeground(1, Notification.Builder(this, "bot").setSmallIcon(R.drawable.icona).setContentTitle("Green Apple è in ascolto").build())
        sveglio = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bot:guardia").apply { acquire() }
    }

    override fun onStartCommand(i: Intent?, f: Int, n: Int) = START_NOT_STICKY
    override fun onDestroy() { sveglio.release(); super.onDestroy() }
    override fun onBind(i: Intent?): IBinder? = null
}

/** Diario su file, perché quello di Android si cancella dopo un paio d'ore. Solo stati ed errori: mai quello che si dice in casa. */
object Diario {
    private var file: File? = null
    private val ora = SimpleDateFormat("dd/MM HH:mm:ss.SSS", Locale.ITALY)

    fun apri(ctx: Context) { file = ctx.getExternalFilesDir(null)?.let { File(it, "diario.txt") }
        // se si blocca Android lo riavvia da solo (è la schermata Home), ma senza questa riga non se ne saprebbe niente
        val prima = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e -> scrivi("BLOCCATO in ${t.name}: ${e.javaClass.simpleName} ${e.stackTrace.firstOrNull { "prandoni" in it.className }}"); prima?.uncaughtException(t, e) }
    }

    @Synchronized fun scrivi(testo: String, e: Throwable? = null) {
        Log.i("Bot", testo, e)
        val f = file ?: return
        try {
            if (f.length() > 500_000) f.renameTo(File(f.parent, "diario-vecchio.txt"))
            f.appendText("${ora.format(Date())} $testo${e?.let { " ($it)" } ?: ""}\n")
        } catch (x: IOException) { Log.w("Bot", "diario", x) }
    }
}
