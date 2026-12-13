package org.shuyah.concentration

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * MESSAGE DES APPELANTS WHATSAPP REFUSÉS (1.62).
 *
 * Quand la Concentration de SAWALI refuse un appel WhatsApp, Liluvine écrit à l'appelant un message. Ce message se règle ICI, dans l'application :
 *  - il est TOUJOURS enregistré d'abord sur le téléphone (aucun profil SAWALI n'est nécessaire pour le rédiger) ;
 *  - dès que le téléphone est relié à SAWALI (identifiant + clé de « Envoi à SAWALI »), il lui est envoyé : PUT <adresse>/api/transactions-sms/v1/message-appelants
 *    (en-têtes X-Source et X-Cle, corps {"message": "…"}) ; SAWALI l'utilise alors en priorité sur le texte de la Concentration ;
 *  - message vide = SAWALI reprend le texte de sa propre Concentration.
 * La logique pure (nettoyage, validation, corps JSON) est testée (MessageAppelantsTest) ; le réseau est bloquant : à appeler hors de l'écran.
 */
object MessageAppelants {
    const val MIN = 5            // même minimum que SAWALI
    const val MAX = 600          // même maximum que SAWALI
    private val http = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
    private val JSON = "application/json; charset=utf-8".toMediaType()

    /** Texte nettoyé : espaces normalisés, retours Windows retirés, borné à MAX caractères. */
    fun nettoyer(brut: String): String = brut.replace("\r", "").replace(Regex("[ \t]+"), " ").trim().take(MAX)

    /** Vide (= reprendre le texte de SAWALI) ou d'au moins MIN caractères. */
    fun valide(texte: String): Boolean = texte.isEmpty() || texte.length >= MIN

    /** Corps JSON du contrat : {"message": "…"} avec échappement correct. */
    fun corpsJson(texte: String) = "{\"message\":\"${EnvoiSawali.echapper(texte)}\"}"

    /** Le message enregistré sur le téléphone n'est-il pas encore celui que SAWALI connaît ? */
    fun aEnvoyer(c: Context) = !Reglages.messageAppelantsSync(c)

    /** Bilan lisible d'un envoi. */
    data class Bilan(val reussi: Boolean, val message: String)

    /** Envoie le message enregistré à SAWALI (bloquant). Sans lien SAWALI : rien n'est envoyé, le message reste enregistré sur le téléphone. */
    fun envoyer(c: Context): Bilan {
        val source = Reglages.sawaliSource(c); val cle = Reglages.sawaliCle(c)
        if (!EnvoiSawali.configure(source, cle)) return Bilan(false, "Enregistré sur ce téléphone. Il sera envoyé à SAWALI dès que le téléphone y sera relié (« Envoi à SAWALI »).")
        val texte = Reglages.messageAppelants(c)
        return try {
            val requete = Request.Builder().url(EnvoiSawali.adresse(Reglages.sawaliUrl(c)) + "/api/transactions-sms/v1/message-appelants")
                .header("X-Source", source.trim()).header("X-Cle", cle.trim()).put(corpsJson(texte).toRequestBody(JSON)).build()
            http.newCall(requete).execute().use { r ->
                val corps = r.body?.string() ?: ""
                if (r.code == 200) {
                    Reglages.messageAppelantsEnvoye(c, texte)
                    Bilan(true, if (texte.isEmpty()) "SAWALI reprendra le texte de sa Concentration." else "Message envoyé à SAWALI : Liluvine l'écrira aux appelants refusés.")
                } else {
                    val detail = try { JSONObject(corps).optString("detail") } catch (e: Exception) { "" }
                    Bilan(false, "SAWALI a refusé le message (" + (detail.ifBlank { EnvoiSawali.messageHttp(r.code) }) + "). Il reste enregistré sur ce téléphone.")
                }
            }
        } catch (e: Exception) { Bilan(false, "Réseau indisponible : le message reste enregistré sur ce téléphone et partira au prochain essai.") }
    }
}
