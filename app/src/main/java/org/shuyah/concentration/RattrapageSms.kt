package org.shuyah.concentration

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * LECTURE AUTOMATIQUE DES SMS (1.65, version « SMS » seulement) : comme auRor direct, les paiements sont lus DANS LA BOÎTE DE RÉCEPTION et non plus
 * seulement dans les notifications. Un SMS manqué (notification coupée, application arrêtée) est rattrapé à la lecture suivante.
 * Trois déclencheurs : l'arrivée d'un SMS, l'ouverture de Concentration, et un contrôle toutes les 15 minutes.
 */
object RattrapageSms {
    private const val JOUR = 24 * 60 * 60 * 1000L
    private const val NUMERO = 6402

    /** Depuis quand relire : 30 jours la première fois, ensuite depuis la dernière lecture moins un jour de marge. */
    fun depuis(derniereLecture: Long, maintenant: Long) = if (derniereLecture <= 0) maintenant - 30 * JOUR else derniereLecture - JOUR

    /** Même paiement déjà lu dans sa notification (sans numéro de transaction) : même sens, même montant, à 10 minutes près. */
    fun memePaiement(a: Paiements.Paiement, b: Paiements.Paiement) =
        a.genre == b.genre && a.montant == b.montant && kotlin.math.abs(a.recuLeMs - b.recuLeMs) <= 10 * 60 * 1000L

    fun actif(c: Context) = ImportSms.lectureDirecteDisponible() && ImportSms.autorisationAccordee(c)

    /** Lit les SMS récents et envoie les nouveaux paiements à SAWALI. Bloquant : hors de l'écran. Rend le nombre de nouveaux paiements. */
    @Synchronized fun rattraper(c: Context): Int {
        if (!actif(c)) return 0
        val maintenant = System.currentTimeMillis()
        val debut = depuis(Reglages.smsLusLe(c), maintenant)
        val base = Historique.de(c)
        val connus = base.paiements(debut - JOUR)
        val nouveaux = ArrayList<Paiements.Paiement>()
        c.contentResolver.query(Uri.parse("content://sms/inbox"), arrayOf("address", "date", "body"), "date >= ?", arrayOf(debut.toString()), "date ASC")?.use { q ->
            while (q.moveToNext()) {
                val p = Paiements.analyser(q.getString(0) ?: "", q.getString(2) ?: "", q.getLong(1)) ?: continue
                if (p.reference == null && connus.any { memePaiement(it, p) }) continue
                nouveaux += p
            }
        } ?: return 0
        val ajoutes = base.ajouterPaiements(nouveaux)          // les doublons (même numéro de transaction) sont refusés par la base
        Reglages.smsLusLe(c, maintenant)
        if (ajoutes > 0) EnvoiSawali.envoyerEnArrierePlan(c)
        return ajoutes
    }

    /** Contrôle périodique confié à Android (15 minutes au plus court), conservé après un redémarrage. */
    fun programmer(c: Context) {
        if (!actif(c)) return
        try {
            val planif = c.getSystemService(JobScheduler::class.java) ?: return
            if (planif.getPendingJob(NUMERO) != null) return
            planif.schedule(JobInfo.Builder(NUMERO, ComponentName(c, ServiceRattrapageSms::class.java)).setPeriodic(15 * 60_000L).setPersisted(true).build())
        } catch (e: Exception) { /* jamais bloquant */ }
    }

    /** Lecture et programmation, en arrière-plan. */
    fun lancer(c: Context, fin: () -> Unit = {}) {
        val app = c.applicationContext
        Thread { try { programmer(app); rattraper(app) } catch (e: Exception) { } finally { fin() } }.start()
    }
}

/** Contrôle périodique des SMS. */
class ServiceRattrapageSms : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        RattrapageSms.lancer(this) { jobFinished(params, false) }
        return true
    }
    override fun onStopJob(params: JobParameters) = false
}

/** Arrivée d'un SMS (déclaré dans la version « SMS » seulement) : lecture quelques secondes après, le temps qu'il soit rangé dans la boîte. */
class RecepteurSms : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != "android.provider.Telephony.SMS_RECEIVED") return
        val attente = goAsync()
        val app = c.applicationContext
        Thread { try { Thread.sleep(5000); RattrapageSms.rattraper(app) } catch (e: Exception) { } finally { attente.finish() } }.start()
    }
}
