package org.shuyah.concentration

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings

/**
 * 1.58 : rappel « réactivez l'accessibilité » après une mise à jour.
 * Constat (propriétaire, 28/11/2026) : à chaque installation par ShuyahStore, Android remet « Concentration (verrou) » sur « Désactivé ».
 * L'application ne peut pas le réactiver seule (réglage réservé à l'utilisateur) : elle le DIT tout de suite, par une notification qui ouvre
 * directement l'écran Accessibilité, au lieu de laisser le verrou et la lecture de la liste des opérations s'arrêter sans avertissement.
 * On ne prévient que si le service a déjà été vu actif (`Reglages.accesDejaActif`) : une personne qui ne l'a jamais activé n'est pas dérangée.
 */
object RappelAccessibilite {
    private const val CANAL = "acces"
    private const val ID = 2010

    /** Appelé juste après une mise à jour : si l'accessibilité était active avant et ne l'est plus, notification (après un second contrôle, car Android peut mettre quelques secondes à la rétablir). */
    fun controlerApresMiseAJour(c: Context) {
        try {
            if (!Reglages.accesDejaActif(c)) return
            if (accessibiliteActive(c)) return
            Thread.sleep(6000)                                           // laisse au système le temps de relancer le service tout seul
            if (accessibiliteActive(c)) return
            JournalPare.noter(c, "Accessibilité coupée par la mise à jour : rappel envoyé", sansRepeter = true)
            notifier(c, "Android l'a coupée pendant la mise à jour. Touchez ici, puis activez « Concentration (verrou) » : sans elle, le verrou des applications ne fonctionne pas.")
        } catch (e: Exception) { /* un rappel manqué ne doit jamais faire planter l'application */ }
    }

    /**
     * 1.59 (propriétaire, 05/12/2026 : « l'option d'accessibilité du verrou continue de se désactiver, je réactive toujours manuellement ») : appelé quand le service s'ARRÊTE (hors mise à jour).
     * Si, après 6 secondes, il n'est toujours pas revenu et que le verrou est voulu, notification qui ouvre directement Paramètres → Accessibilité : on n'attend plus de s'apercevoir que le verrou ne protège plus.
     */
    fun controlerApresArret(c: Context) {
        val contexte = c.applicationContext
        Thread {
            try {
                if (!Reglages.accesDejaActif(contexte) || !Reglages.verrou(contexte)) return@Thread
                Thread.sleep(6000)
                if (accessibiliteActive(contexte)) return@Thread
                JournalPare.noter(contexte, "Accessibilité toujours coupée 6 s après l'arrêt du service : rappel envoyé", sansRepeter = true)
                notifier(contexte, "Le service du verrou s'est arrêté (Android l'a désactivé). Touchez ici, puis réactivez « Concentration (verrou) ». Si vous l'avez coupé vous-même, ignorez ce message.")
            } catch (e: Throwable) { /* un rappel manqué ne doit jamais faire planter l'application */ }
        }.start()
    }

    /** Notification : un toucher ouvre Paramètres → Accessibilité. Sans l'autorisation d'afficher des notifications, rien ne s'affiche (l'écran principal montre déjà la ligne rouge). */
    private fun notifier(c: Context, texte: String) {
        if (!Reseau.notificationsAutorisees(c)) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL, "Accessibilité", NotificationManager.IMPORTANCE_HIGH))
        val ouvrir = PendingIntent.getActivity(c, 3, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm.notify(ID, Notification.Builder(c, CANAL).setSmallIcon(android.R.drawable.stat_sys_warning).setContentTitle("Concentration : réactivez l'accessibilité")
            .setContentText(texte).setStyle(Notification.BigTextStyle().bigText(texte)).setContentIntent(ouvrir).setAutoCancel(true).build())
    }

    /** Retire la notification (le service vient de se reconnecter). */
    fun effacer(c: Context) {
        try { c.getSystemService(NotificationManager::class.java).cancel(ID) } catch (e: Exception) { }
    }
}
