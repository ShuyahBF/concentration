package org.shuyah.concentration

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder

/**
 * 1.63 : GARDE EN VIE. Tant que le verrou (niveau 2) est voulu, ce petit service « au premier plan » tourne avec une notification discrète.
 *
 * Pour un développeur WinDev : sans lui, entre deux plages, Concentration n'a plus rien qui tourne ; Android (et surtout Xiaomi HyperOS) la considère
 * comme inutile et l'ARRÊTE, ce qui désactive le service d'accessibilité : le verrou et le bouton d'accessibilité disparaissent.
 * Une application qui a un service au premier plan est beaucoup moins arrêtée. Ce service ne fait RIEN d'autre que rester là (aucune donnée lue ni envoyée).
 * Il ne protège pas d'un arrêt forcé demandé à la main (nettoyage des récents sans cadenas) : voir les conseils Xiaomi de l'écran principal.
 */
class ServiceGarde : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            // Importance minimale : pas de son, pas d'icône dans la barre d'état, seulement une ligne repliée dans le volet
            nm.createNotificationChannel(NotificationChannel(CANAL, "Maintien en arrière-plan", NotificationManager.IMPORTANCE_MIN))
            val ouvrir = PendingIntent.getActivity(this, 4, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n = Notification.Builder(this, CANAL).setSmallIcon(android.R.drawable.ic_lock_idle_lock).setContentTitle("Concentration veille")
                .setContentText("Garde le verrou actif en arrière-plan.").setContentIntent(ouvrir).setOngoing(true).build()
            if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(ID, n)
            actif = true
        } catch (t: Throwable) {
            // Refus du système (démarrage depuis l'arrière-plan…) : noté, jamais propagé ; réessayé au prochain contrôle
            JournalPare.noter(this, "Garde en vie refusée par le système : ${t.javaClass.simpleName} ${t.message ?: ""}".take(200), sansRepeter = true)
            actif = false; stopSelf()
        }
        return START_STICKY
    }

    override fun onDestroy() { actif = false; super.onDestroy() }

    companion object {
        private const val CANAL = "garde"
        private const val ID = 2011
        @Volatile var actif = false

        /** Vrai si la garde doit tourner : verrou allumé ET option « garder en vie » allumée (allumée par défaut). */
        fun voulue(c: Context) = Reglages.verrou(c) && Reglages.garde(c)

        /** Met la garde dans l'état voulu. Appelée à chaque changement de réglage, réveil, redémarrage du téléphone et (re)démarrage du service d'accessibilité. */
        fun synchroniser(c: Context) {
            val contexte = c.applicationContext
            try {
                if (voulue(contexte)) { if (!actif) contexte.startForegroundService(Intent(contexte, ServiceGarde::class.java)) }
                else if (actif) contexte.stopService(Intent(contexte, ServiceGarde::class.java))
            } catch (t: Throwable) {
                JournalPare.noter(contexte, "Garde en vie non démarrée : ${t.javaClass.simpleName} ${t.message ?: ""}".take(200), sansRepeter = true)
            }
        }
    }
}
