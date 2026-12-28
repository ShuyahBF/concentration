package org.shuyah.concentration

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context

/**
 * NOUVEL ESSAI D'ENVOI À SAWALI (1.64) : tâche confiée à Android, lancée dès qu'un réseau est disponible, avec une attente qui double après chaque échec
 * (1 min, 2 min, 4 min… 5 h au plus). Elle survit à l'arrêt de l'application et au redémarrage du téléphone. Un « Arrêt forcé » de l'application par
 * le système l'annule : l'envoi est alors repris à la prochaine ouverture de Concentration.
 */
class ServiceReessaiEnvoi : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        val app = applicationContext
        if (!Reglages.sawaliAuto(app) || !EnvoiSawali.configure(Reglages.sawaliSource(app), Reglages.sawaliCle(app))) return false
        Thread {
            val encore = try { EnvoiSawali.envoyer(app).reessayer } catch (e: Exception) { true }
            jobFinished(params, encore)                     // true : Android reprogramme avec une attente plus longue
        }.start()
        return true                                        // le travail continue dans le fil ci-dessus
    }

    override fun onStopJob(params: JobParameters) = true   // interrompu (réseau perdu…) : à refaire

    companion object {
        private const val NUMERO = 6401

        fun programmer(c: Context) {
            try {
                val tache = JobInfo.Builder(NUMERO, ComponentName(c, ServiceReessaiEnvoi::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setBackoffCriteria(60_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                    .setPersisted(true)
                    .build()
                c.getSystemService(JobScheduler::class.java)?.schedule(tache)
            } catch (e: Exception) { /* jamais bloquant : l'envoi immédiat a lieu quand même */ }
        }

        fun annuler(c: Context) { try { c.getSystemService(JobScheduler::class.java)?.cancel(NUMERO) } catch (e: Exception) { } }
    }
}
