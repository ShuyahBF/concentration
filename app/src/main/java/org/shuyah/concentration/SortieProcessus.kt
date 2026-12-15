package org.shuyah.concentration

import android.app.ActivityManager
import android.content.Context
import android.os.Build

/**
 * 1.63 (propriétaire, 15/12/2026 : « le bouton d'accessibilité de Concentration disparaît toujours », vidéo : service repassé sur « Désactivé »
 * sans aucune ligne « Service d'accessibilité ARRÊTÉ » dans le journal).
 *
 * Pour un développeur WinDev : quand Android (ou la surcouche Xiaomi HyperOS) TUE l'application d'un coup, aucun code de l'application ne s'exécute :
 * rien ne peut donc être noté au moment de l'arrêt. Mais Android GARDE la raison de chaque arrêt ; au démarrage suivant, on la relit
 * (`getHistoricalProcessExitReasons`, Android 11 et plus) et on l'écrit dans le journal du pare-feu (Niveau 3), en français.
 * Le cas qui nous intéresse : l'ARRÊT FORCÉ (bouton « Forcer l'arrêt », nettoyage des applications récentes ou économiseur de Xiaomi). Android retire alors
 * le service d'accessibilité de la liste des services activés : le verrou ET le bouton d'accessibilité disparaissent jusqu'à une réactivation à la main.
 */
object SortieProcessusLogique {
    // Codes d'Android (ApplicationExitInfo.REASON_…), recopiés ici pour que la traduction se teste sans téléphone
    const val ARRET_FORCE = 10          // REASON_USER_REQUESTED : « Forcer l'arrêt », nettoyage des récents, économiseur du fabricant
    const val ARRET_UTILISATEUR = 11    // REASON_USER_STOPPED : session de l'utilisateur arrêtée

    /** Vrai si cet arrêt fait perdre l'accessibilité (Android désactive les services d'accessibilité d'une application arrêtée de force). */
    fun coupeAccessibilite(raison: Int) = raison == ARRET_FORCE || raison == ARRET_UTILISATEUR

    /** La raison d'Android, en français. `detail` : précision donnée par le système (ex. « stop org.shuyah.concentration due to … »), gardée telle quelle car elle nomme le coupable. */
    fun libelle(raison: Int, detail: String?): String {
        val texte = when (raison) {
            1 -> "l'application s'est fermée elle-même"
            2 -> "tuée par un signal du système"
            3 -> "mémoire insuffisante : Android a libéré de la place"
            4 -> "plantage de l'application"
            5 -> "plantage d'un composant natif"
            6 -> "l'application ne répondait plus"
            7 -> "échec au démarrage"
            8 -> "une autorisation a été modifiée"
            9 -> "consommation excessive (batterie ou processeur)"
            ARRET_FORCE -> "ARRÊT FORCÉ (« Forcer l'arrêt », nettoyage des applications récentes ou économiseur de batterie) : Android désactive alors l'accessibilité"
            ARRET_UTILISATEUR -> "session de l'utilisateur arrêtée : Android désactive alors l'accessibilité"
            12 -> "un composant dont elle dépendait s'est arrêté"
            14 -> "arrêtée par le gel des applications en arrière-plan"
            15 -> "l'état de l'application a changé (désactivée, données effacées…)"
            16 -> "mise à jour de l'application"
            else -> "arrêtée par le système (raison $raison)"
        }
        val precision = detail?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
        return "Dernier arrêt de l'application : $texte" + if (precision != null) " [$precision]" else ""
    }
}

object SortieProcessus {
    private const val FICHIER = "sortie_processus"
    @Volatile private var releve = false

    private fun p(c: Context) = c.getSharedPreferences(FICHIER, Context.MODE_PRIVATE)

    /** La dernière raison d'arrêt relevée (texte en français), ou null. Affichée au Niveau 2 quand l'accessibilité est coupée. */
    fun derniere(c: Context): String? = try { p(c).getString("texte", null) } catch (e: Throwable) { null }

    /** Vrai si le dernier arrêt relevé est un arrêt forcé (celui qui coupe l'accessibilité). */
    fun dernierArretForce(c: Context): Boolean = try { SortieProcessusLogique.coupeAccessibilite(p(c).getInt("raison", 0)) } catch (e: Throwable) { false }

    /**
     * À appeler une fois par démarrage du processus (fait par `Plantage.installer`) : note dans le journal du pare-feu les arrêts pas encore notés.
     * Travail fait dans un fil à part : rien ne ralentit l'ouverture de l'écran. Ne lève jamais d'exception.
     */
    fun relever(c: Context) {
        if (releve || Build.VERSION.SDK_INT < 30) return
        releve = true
        val contexte = c.applicationContext
        Thread {
            try {
                val am = contexte.getSystemService(ActivityManager::class.java)
                val dejaNote = p(contexte).getLong("instant", 0L)
                // Les 5 derniers arrêts, du plus récent au plus ancien ; on ne garde que ceux pas encore notés, remis dans l'ordre du temps
                val nouveaux = am.getHistoricalProcessExitReasons(null, 0, 5).filter { it.timestamp > dejaNote }.sortedBy { it.timestamp }
                for (s in nouveaux) {
                    val texte = SortieProcessusLogique.libelle(s.reason, s.description)
                    val heure = java.text.SimpleDateFormat("dd/MM HH:mm:ss", java.util.Locale.FRANCE).format(java.util.Date(s.timestamp))
                    JournalPare.noter(contexte, "$texte (arrêt du $heure)")
                    p(contexte).edit().putLong("instant", s.timestamp).putInt("raison", s.reason).putString("texte", "$texte (le $heure)").apply()
                }
            } catch (e: Throwable) { /* un relevé manqué ne doit jamais gêner l'application */ }
        }.start()
    }
}
