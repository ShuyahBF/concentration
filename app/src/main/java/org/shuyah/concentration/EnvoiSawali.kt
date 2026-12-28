package org.shuyah.concentration

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * ENVOI DES PAIEMENTS À SAWALI : les paiements de la base du téléphone sont envoyés par lots à SAWALI (menu « Transactions SMS », administrateur), qui les affiche avec
 * les mêmes filtres que l'historique d'auRor et peut les associer à une plateforme (ALBARKA…). Chaque paiement n'est envoyé qu'une fois (colonne `envoye`) ; SAWALI refuse
 * de toute façon les doublons.
 *
 * Contrat d'échange v1 (SAWALI lot 389) :
 *   POST <adresse>/api/transactions-sms/v1/envoi    en-têtes X-Source: <identifiant du téléphone>, X-Cle: <clé>
 *   corps {"paiements":[{"adresse","recu_le_ms","genre","montant","tiers","solde","reference","corps"}, …]}   (300 au plus)
 * Les trois réglages (adresse, identifiant, clé) sont donnés par SAWALI quand on ajoute le téléphone ; la clé n'est montrée qu'une fois.
 * La partie « corps JSON » est une logique pure testée (EnvoiSawaliTest) ; l'envoi réseau est en arrière-plan, jamais sur l'écran.
 */
object EnvoiSawali {
    const val URL_PAR_DEFAUT = "https://api.sawalismartsystems.com"
    const val LOT = 300                                    // plafond du contrat v1
    private val http = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build()
    private val JSON = "application/json; charset=utf-8".toMediaType()

    /** Bilan d'un envoi : paiements envoyés pendant cet appel, restant à envoyer, message lisible. */
    data class Bilan(val envoyes: Int, val restants: Int, val message: String, val reussi: Boolean, val reessayer: Boolean = false)

    /** Texte JSON correctement échappé (guillemets, barres obliques inverses, retours à la ligne, caractères de contrôle). */
    fun echapper(s: String): String = buildString {
        for (ch in s) when {
            ch == '"' -> append("\\\""); ch == '\\' -> append("\\\\"); ch == '\n' -> append("\\n"); ch == '\r' -> append("\\r"); ch == '\t' -> append("\\t")
            ch < ' ' -> append("\\u%04x".format(ch.code)); else -> append(ch)
        }
    }

    /** Corps JSON du contrat v1 pour ces paiements. */
    fun corpsJson(liste: List<Paiements.Paiement>): String = "{\"paiements\":[" + liste.joinToString(",") { p ->
        "{\"adresse\":\"${echapper(p.adresse)}\",\"recu_le_ms\":${p.recuLeMs},\"genre\":\"${p.genre}\",\"montant\":${p.montant},\"tiers\":\"${echapper(p.tiers)}\"," +
            "\"solde\":${p.soldeApres ?: "null"},\"reference\":${p.reference?.let { "\"${echapper(it)}\"" } ?: "null"},\"corps\":\"${echapper(p.corps)}\"}"
    } + "]}"

    /** Adresse du serveur nettoyée (sans barre finale) ; vide = adresse par défaut. */
    fun adresse(brut: String) = brut.trim().trimEnd('/').ifBlank { URL_PAR_DEFAUT }

    /** Les réglages sont-ils complets ? (adresse facultative) */
    fun configure(source: String, cle: String) = source.trim().length >= 4 && cle.trim().length >= 8

    /** Message lisible d'un code HTTP renvoyé par SAWALI. */
    fun messageHttp(code: Int) = when (code) {
        200 -> "envoi réussi"
        401 -> "identifiant ou clé refusés par SAWALI : vérifiez-les (la clé n'est montrée qu'une fois ; sinon retirez le téléphone dans SAWALI et ajoutez-le de nouveau)"
        422 -> "envoi mal formé"
        in 500..599 -> "serveur SAWALI momentanément indisponible"
        else -> "réponse inattendue ($code)"
    }

    /** Réponse de SAWALI : (enregistrés, déjà connus, ignorés). */
    data class Recu(val acceptees: Int, val doublons: Int, val ignorees: Int)

    fun lireReponse(corps: String): Recu? = try {
        org.json.JSONObject(corps).let { Recu(it.getInt("acceptees"), it.getInt("doublons"), it.getInt("ignorees")) }
    } catch (e: Exception) { null }

    /** Message après un envoi réussi : ce que SAWALI a fait, et le paiement le plus récent qui est parti (date, sens, montant). */
    fun messageSucces(total: Int, recu: Recu, dernierMs: Long, genre: String, montant: Long): String {
        val date = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.FRANCE).format(java.util.Date(dernierMs))
        val sens = if (genre == "RECETTE") "reçu" else "payé"
        return "$total paiement(s) envoyé(s) à SAWALI : ${recu.acceptees} enregistré(s), ${recu.doublons} déjà connu(s), ${recu.ignorees} ignoré(s). Le plus récent : $date, $sens $montant FCFA."
    }

    /** Un échec vaut-il un nouvel essai automatique ? Oui sans réseau (null), serveur indisponible ou saturé ; non si la clé est refusée ou l'envoi mal formé. */
    fun reessayable(code: Int?) = code == null || code == 408 || code == 429 || code >= 500

    /** Envoie les paiements en attente et note le résultat (affiché à l'écran : un échec n'est plus jamais silencieux). */
    @Synchronized fun envoyer(c: Context): Bilan {
        val bilan = envoyerLots(c)
        if (bilan.reussi) Reglages.noterSucces(c, bilan.envoyes)
        else if (configure(Reglages.sawaliSource(c), Reglages.sawaliCle(c))) Reglages.noterEchec(c, bilan.message)
        return bilan
    }

    /** Envoie TOUS les paiements en attente, par lots de 300 ; s'arrête au premier échec (le reste partira au prochain essai). Bloquant : à appeler hors de l'écran. */
    private fun envoyerLots(c: Context): Bilan {
        val source = Reglages.sawaliSource(c); val cle = Reglages.sawaliCle(c)
        val base = Historique.de(c)
        if (!configure(source, cle)) return Bilan(0, base.nombreNonEnvoyes(), "Envoi non configuré : saisissez l'identifiant et la clé donnés par SAWALI.", false)
        var total = 0
        var recu = Recu(0, 0, 0)
        var dernier: Paiements.Paiement? = null
        while (true) {
            val lot = base.nonEnvoyes(LOT)
            if (lot.isEmpty()) return Bilan(total, 0, dernier?.let { messageSucces(total, recu, it.recuLeMs, it.genre, it.montant) } ?: "Rien à envoyer : tout est déjà dans SAWALI.", true)
            var reponse: Recu? = null
            val code = try {
                val requete = Request.Builder().url(adresse(Reglages.sawaliUrl(c)) + "/api/transactions-sms/v1/envoi").header("X-Source", source).header("X-Cle", cle)
                    .post(corpsJson(lot).toRequestBody(JSON)).build()
                http.newCall(requete).execute().use { if (it.code == 200) reponse = lireReponse(it.body?.string().orEmpty()); it.code }
            } catch (e: Exception) { return Bilan(total, base.nombreNonEnvoyes(), "réseau indisponible : " + (e.message ?: e.javaClass.simpleName), false, reessayable(null)) }
            if (code != 200) return Bilan(total, base.nombreNonEnvoyes(), messageHttp(code), false, reessayable(code))
            base.marquerEnvoyes(lot.map { it.id }); total += lot.size
            reponse?.let { recu = Recu(recu.acceptees + it.acceptees, recu.doublons + it.doublons, recu.ignorees + it.ignorees) }
            dernier = (lot + listOfNotNull(dernier)).maxByOrNull { it.recuLeMs }
        }
    }

    /**
     * Envoi en arrière-plan (nouveau paiement reçu, lecture de SMS passés, ouverture de l'application) : seulement si c'est configuré, activé et s'il y a
     * quelque chose à envoyer ; ne bloque jamais l'appelant. 1.64 : un nouvel essai est d'abord confié à Android (ServiceReessaiEnvoi) : il reste
     * programmé même si l'application est arrêtée pendant l'envoi ou si le réseau manque, et il est annulé dès que l'envoi a réussi.
     */
    fun envoyerEnArrierePlan(c: Context) {
        val app = c.applicationContext
        if (!Reglages.sawaliAuto(app) || !configure(Reglages.sawaliSource(app), Reglages.sawaliCle(app))) return
        Thread {
            try {
                if (Historique.de(app).nombreNonEnvoyes() == 0) return@Thread
                ServiceReessaiEnvoi.programmer(app)
                val b = envoyer(app)
                if (b.reessayer) ServiceReessaiEnvoi.programmer(app) else ServiceReessaiEnvoi.annuler(app)
            } catch (e: Exception) { /* le nouvel essai programmé reprendra */ }
        }.start()
    }
}
