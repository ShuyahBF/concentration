package org.shuyah.concentration

import android.content.Context

/**
 * Réglages de l'application, gardés dans les préférences du téléphone (aucun serveur). Lus par l'écran principal
 * ET par les deux services (notifications, verrou) : ils partagent donc les mêmes valeurs.
 */
object Reglages {
    private fun p(c: Context) = c.getSharedPreferences("concentration", Context.MODE_PRIVATE)

    // ---- Envoi des paiements à SAWALI (v1.19) : adresse, identifiant du téléphone et clé donnés par SAWALI (menu « Transactions SMS ») ----
    fun sawaliUrl(c: Context) = p(c).getString("sawali_url", "") ?: ""
    fun sawaliSource(c: Context) = p(c).getString("sawali_source", "") ?: ""
    fun sawaliCle(c: Context) = p(c).getString("sawali_cle", "") ?: ""
    fun sawali(c: Context, url: String, source: String, cle: String) = p(c).edit().putString("sawali_url", url.trim()).putString("sawali_source", source.trim()).putString("sawali_cle", cle.trim()).apply()
    /** Envoi automatique à chaque nouveau paiement et après chaque lecture de SMS passés (activé par défaut). */
    /** Message écrit par Liluvine aux appelants WhatsApp refusés par la Concentration (réglé dans l'application, voir MessageAppelants). */
    fun messageAppelants(c: Context) = p(c).getString("message_appelants", "") ?: ""
    fun messageAppelants(c: Context, v: String) = p(c).edit().putString("message_appelants", v).putBoolean("message_appelants_sync", false).apply()
    /** Dernier texte que SAWALI a bien reçu, et vrai tant que le message enregistré n'a pas changé depuis. */
    fun messageAppelantsEnvoye(c: Context) = p(c).getString("message_appelants_envoye", "") ?: ""
    fun messageAppelantsEnvoye(c: Context, v: String) = p(c).edit().putString("message_appelants_envoye", v).putBoolean("message_appelants_sync", true).apply()
    fun messageAppelantsSync(c: Context) = p(c).getBoolean("message_appelants_sync", true)
    // 1.64 : suivi de l'envoi à SAWALI (dernier envoi réussi, dernier échec), affiché dans « Envoi à SAWALI »
    fun envoiSucces(c: Context) = p(c).getLong("sawali_ok_le", 0L)
    fun envoiErreur(c: Context) = p(c).getString("sawali_erreur", "") ?: ""
    fun envoiErreurLe(c: Context) = p(c).getLong("sawali_erreur_le", 0L)
    /** Envoi réussi : l'ancien échec est effacé ; la date n'avance que si des paiements sont réellement partis. */
    fun noterSucces(c: Context, envoyes: Int) {
        val e = p(c).edit().remove("sawali_erreur").remove("sawali_erreur_le")
        if (envoyes > 0) e.putLong("sawali_ok_le", System.currentTimeMillis())
        e.apply()
    }
    fun noterEchec(c: Context, message: String) = p(c).edit().putString("sawali_erreur", message.take(200)).putLong("sawali_erreur_le", System.currentTimeMillis()).apply()
    // 1.65 : dernière lecture automatique de la boîte de réception (version « SMS »)
    fun smsLusLe(c: Context) = p(c).getLong("sms_lus_le", 0L)
    fun smsLusLe(c: Context, ms: Long) = p(c).edit().putLong("sms_lus_le", ms).apply()
    fun sawaliAuto(c: Context) = p(c).getBoolean("sawali_auto", true)
    fun sawaliAuto(c: Context, v: Boolean) = p(c).edit().putBoolean("sawali_auto", v).apply()

    // ---- Codes USSD centralisés par auRor (v1.21) : copie locale (hors ligne), version (ETag) et limites d'envoi ----
    /** Adresse d'auRor (vide = adresse par défaut). */
    fun aurorUrl(c: Context) = p(c).getString("auror_url", "") ?: ""
    fun aurorUrl(c: Context, v: String) = p(c).edit().putString("auror_url", v.trim()).apply()
    /** Dernière copie reçue de la base des codes USSD (texte JSON) et son ETag ; vides tant qu'Internet n'a jamais répondu. */
    fun codesCorps(c: Context) = p(c).getString("codes_corps", "") ?: ""
    fun codesEtag(c: Context) = p(c).getString("codes_etag", "") ?: ""
    fun codes(c: Context, corps: String, etag: String) = p(c).edit().putString("codes_corps", corps).putString("codes_etag", etag).putLong("codes_le", System.currentTimeMillis()).apply()
    fun codesLe(c: Context) = p(c).getLong("codes_le", 0L)
    /** Heures (ms) des derniers codes envoyés à l'opérateur, séparées par des virgules (gardées 24 h) : sert à limiter le nombre d'envois par jour. */
    fun horairesVerif(c: Context): List<Long> = (p(c).getString("verif_horaires", "") ?: "").split(",").mapNotNull { it.toLongOrNull() }
    fun horairesVerif(c: Context, v: List<Long>) = p(c).edit().putString("verif_horaires", v.joinToString(",")).apply()
    /** Moment (ms) depuis lequel un paiement est attendu (0 = aucun) et indicateur « attente échue sans paiement ». */
    fun attenteDepuis(c: Context) = p(c).getLong("attente_depuis", 0L)
    fun attenteDepuis(c: Context, v: Long) = p(c).edit().putLong("attente_depuis", v).apply()
    fun attenteEchue(c: Context) = p(c).getBoolean("attente_echue", false)
    fun attenteEchue(c: Context, v: Boolean) = p(c).edit().putBoolean("attente_echue", v).apply()

    // ---- Lecture de la fenêtre « Infos de l'opérateur » (v1.25) : liste des dernières opérations affichée par le menu de l'opérateur ----
    /** Jusqu'à quand (ms) une fenêtre de l'opérateur peut être lue : 2 minutes après l'appui sur « Lire la liste des dernières opérations ». 0 = jamais. */
    fun menuAttenduJusqua(c: Context) = p(c).getLong("menu_attendu", 0L)
    fun menuAttenduJusqua(c: Context, v: Long) = p(c).edit().putLong("menu_attendu", v).apply()
    /** Dernière liste lue : numéros de transaction (séparés par des espaces) et heure de lecture. */
    fun menuReferences(c: Context): List<String> = (p(c).getString("menu_refs", "") ?: "").split(" ").filter { it.isNotBlank() }
    fun menuLu(c: Context, refs: List<String>, ms: Long) = p(c).edit().putString("menu_refs", refs.joinToString(" ")).putLong("menu_lu", ms).apply()
    fun menuLuLe(c: Context) = p(c).getLong("menu_lu", 0L)

    /** Interrupteur général. */
    fun actif(c: Context) = p(c).getBoolean("actif", true)
    fun actif(c: Context, v: Boolean) = p(c).edit().putBoolean("actif", v).apply()

    // ---- Réseau mobile (v1.8) : solde Internet par code USSD et alerte de seuil ----
    /** Code USSD du solde Internet de la carte SIM de cet emplacement (0 = SIM 1) ; vide si non saisi. */
    fun codeUssd(c: Context, emplacement: Int) = p(c).getString("ussd_$emplacement", "") ?: ""
    fun codeUssd(c: Context, emplacement: Int, v: String) = p(c).edit().putString("ussd_$emplacement", v.trim()).apply()
    /** Volume de départ du forfait de cette carte SIM, en Mo (0 = inconnu). Repli : l'ancien réglage commun de la version 1.8. */
    fun departMo(c: Context, emplacement: Int): Double =
        p(c).getFloat("departMo_$emplacement", p(c).getFloat("departMo", 0f)).toDouble()
    fun departMo(c: Context, emplacement: Int, v: Double) = p(c).edit().putFloat("departMo_$emplacement", v.toFloat()).apply()
    /** Seuil d'alerte en pourcentage du volume de départ (10 par défaut). */
    fun seuilPourcent(c: Context) = p(c).getInt("seuilPourcent", 10)
    fun seuilPourcent(c: Context, v: Int) = p(c).edit().putInt("seuilPourcent", v.coerceIn(1, 90)).apply()
    fun alerteReseau(c: Context) = p(c).getBoolean("alerteReseau", true)
    fun alerteReseau(c: Context, v: Boolean) = p(c).edit().putBoolean("alerteReseau", v).apply()
    /** Vérifier le solde automatiquement toutes les 6 heures. */
    fun verifAuto(c: Context) = p(c).getBoolean("verifAuto", false)
    fun verifAuto(c: Context, v: Boolean) = p(c).edit().putBoolean("verifAuto", v).apply()
    /** Date d'expiration du forfait de cette carte SIM (millisecondes, 0 = inconnue), lue dans la réponse de l'opérateur. */
    fun expirationMs(c: Context, emplacement: Int) = p(c).getLong("expiration_$emplacement", 0L)
    fun expirationMs(c: Context, emplacement: Int, v: Long) = p(c).edit().putLong("expiration_$emplacement", v).apply()
    /** Rappeler l'expiration du forfait (7 jours, 3 jours, le jour même). */
    fun rappelExpiration(c: Context) = p(c).getBoolean("rappelExpiration", true)
    fun rappelExpiration(c: Context, v: Boolean) = p(c).edit().putBoolean("rappelExpiration", v).apply()
    /** Heure du dernier code USSD envoyé à cette carte SIM : un SMS de résultat reçu juste après (3 minutes) est rattaché à cette carte. */
    fun derniereRequete(c: Context, emplacement: Int) = p(c).getLong("requete_$emplacement", 0L)
    fun derniereRequete(c: Context, emplacement: Int, v: Long) = p(c).edit().putLong("requete_$emplacement", v).apply()
    /** Écrit TOUS les réglages sur le stockage du téléphone maintenant (synchrone) ; vrai si l'écriture a réussi. */
    fun enregistrer(c: Context): Boolean = p(c).edit().putLong("enregistreLe", System.currentTimeMillis()).commit()
    fun enregistreLe(c: Context) = p(c).getLong("enregistreLe", 0L)
    /** Intervalle de la vérification automatique, en heures (minimum 1, 6 par défaut). */
    fun intervalleHeures(c: Context) = p(c).getInt("intervalleHeures", Solde.INTERVALLE_DEFAUT_HEURES).coerceAtLeast(1)
    fun intervalleHeures(c: Context, v: Int) = p(c).edit().putInt("intervalleHeures", v.coerceAtLeast(1)).apply()
    /** Remettre le volume de départ à jour quand une recharge est détectée. */
    fun departAuto(c: Context) = p(c).getBoolean("departAuto", true)
    fun departAuto(c: Context, v: Boolean) = p(c).edit().putBoolean("departAuto", v).apply()
    /** Alerte déjà envoyée pour le forfait de cette carte SIM (une seule notification par passage sous le seuil). */
    fun alerteEnvoyee(c: Context, emplacement: Int) = p(c).getBoolean("alerteEnvoyee_$emplacement", false)
    fun alerteEnvoyee(c: Context, emplacement: Int, v: Boolean) = p(c).edit().putBoolean("alerteEnvoyee_$emplacement", v).apply()
    /** Dernière lecture du solde de cette carte SIM : texte de l'opérateur, heure, volume restant en Mo (négatif = aucun volume dans la réponse) et opérateur. */
    fun derniereLecture(c: Context, emplacement: Int, texte: String, heure: Long, restantMo: Double?, operateur: String) =
        p(c).edit().putString("lectureTexte_$emplacement", texte).putLong("lectureHeure_$emplacement", heure)
            .putFloat("restantMo_$emplacement", (restantMo ?: -1.0).toFloat()).putString("lectureOperateur_$emplacement", operateur).apply()
    fun lectureTexte(c: Context, emplacement: Int) = p(c).getString("lectureTexte_$emplacement", "") ?: ""
    fun lectureHeure(c: Context, emplacement: Int) = p(c).getLong("lectureHeure_$emplacement", 0L)
    fun lectureOperateur(c: Context, emplacement: Int) = p(c).getString("lectureOperateur_$emplacement", "") ?: ""
    /** Volume restant lu la dernière fois sur cette carte, en Mo ; null si aucune lecture ou aucun volume dans la réponse (pas de forfait). */
    fun restantMo(c: Context, emplacement: Int): Double? = p(c).getFloat("restantMo_$emplacement", -1f).let { if (it < 0f) null else it.toDouble() }

    /** Niveau 1 : retarder les notifications des applications bloquées. */
    fun notifications(c: Context) = p(c).getBoolean("notifications", true)
    fun notifications(c: Context, v: Boolean) = p(c).edit().putBoolean("notifications", v).apply()

    /** Niveau 2 : verrouiller les applications bloquées. */
    fun verrou(c: Context) = p(c).getBoolean("verrou", false)
    fun verrou(c: Context, v: Boolean) = p(c).edit().putBoolean("verrou", v).apply()

    /** Contacts autorisés : leurs notifications ne sont pas retardées (un nom par ligne, tel qu'il s'affiche dans WhatsApp). */
    fun contacts(c: Context): List<String> = (p(c).getString("contacts", "") ?: "").split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    fun contacts(c: Context, v: List<String>) = p(c).edit().putString("contacts", v.joinToString("\n")).apply()

    /** Niveau 3 : pare-feu (coupe l'accès Internet des applications bloquées). */
    fun pareFeu(c: Context) = p(c).getBoolean("pareFeu", false)
    fun pareFeu(c: Context, v: Boolean) = p(c).edit().putBoolean("pareFeu", v).apply()

    /** Quelles applications ? faux = celles que je choisis (liste « bloquées ») ; vrai = toutes SAUF celles que j'autorise. */
    fun toutSauf(c: Context) = p(c).getBoolean("toutSauf", false)
    fun toutSauf(c: Context, v: Boolean) = p(c).edit().putBoolean("toutSauf", v).apply()

    /** Applications à bloquer (par défaut : WhatsApp et WhatsApp Business si elles sont installées). */
    fun bloquees(c: Context): Set<String> = p(c).getStringSet("bloquees", null)
        ?: Applications.installees(c, setOf("com.whatsapp", "com.whatsapp.w4b"))
    fun bloquees(c: Context, v: Set<String>) = p(c).edit().putStringSet("bloquees", v).apply()

    /** Applications autorisées en mode « toutes sauf » (par défaut : Claude s'il est installé). */
    fun autorisees(c: Context): Set<String> = p(c).getStringSet("autorisees", null)
        ?: Applications.installees(c, setOf("com.anthropic.claude"))
    fun autorisees(c: Context, v: Set<String>) = p(c).edit().putStringSet("autorisees", v).apply()

    /** Plages horaires (par défaut : tous les jours de 20:00 à 07:00). */
    fun plages(c: Context): List<Plage> {
        val t = p(c).getString("plages", null) ?: return listOf(Plage(20 * 60, 7 * 60))
        return t.split(";").mapNotNull { Plage.depuisTexte(it) }
    }
    fun plages(c: Context, v: List<Plage>) = p(c).edit().putString("plages", v.joinToString(";") { it.versTexte() }).apply()

    /** Pause : la concentration est suspendue jusqu'à cet instant (millisecondes) ; 0 = pas de pause. */
    fun pauseJusqua(c: Context) = p(c).getLong("pauseJusqua", 0L)
    fun pauseJusqua(c: Context, v: Long) = p(c).edit().putLong("pauseJusqua", v).apply()
    fun enPause(c: Context) = pauseJusqua(c) > System.currentTimeMillis()

    /**
     * Compteurs de notifications retardées, par application, pour la plage EN COURS (remis à zéro quand une nouvelle plage commence).
     * `finMs` identifie la plage (instant de sa fin, à la minute).
     */
    fun compter(c: Context, paquet: String, finMs: Long) {
        val prefs = p(c)
        val memeplage = prefs.getLong("compteursFin", 0L) == finMs
        val m = if (memeplage) compteurs(c).toMutableMap() else mutableMapOf()
        m[paquet] = (m[paquet] ?: 0) + 1
        prefs.edit().putLong("compteursFin", finMs).putString("compteurs", m.entries.joinToString(";") { it.key + "=" + it.value }).apply()
    }
    /** Nombre de notifications retardées par application (plage en cours, ou dernière plage terminée). */
    fun compteurs(c: Context): Map<String, Int> = (p(c).getString("compteurs", "") ?: "").split(";").mapNotNull {
        val kv = it.split("="); if (kv.size == 2) kv[1].toIntOrNull()?.let { n -> kv[0] to n } else null }.toMap()

    /** Son émis à chaque changement d'état de la concentration (début, fin, pause, reprise). */
    fun son(c: Context) = p(c).getBoolean("son", true)
    fun son(c: Context, v: Boolean) = p(c).edit().putBoolean("son", v).apply()

    /** Dernier état connu (« libre », « active », « pause ») : sert à détecter un changement pour émettre le son. */
    fun dernierEtat(c: Context): String? = p(c).getString("dernierEtat", null)
    fun dernierEtat(c: Context, v: String) = p(c).edit().putString("dernierEtat", v).apply()

    /**
     * Xiaomi : le réglage « Pas de restriction » de la fiche de l'application est propre à MIUI et ne peut pas être lu par Android ;
     * l'utilisateur le confirme lui-même (la ligne « Batterie » passe alors au vert).
     */
    /** 1.58 : vrai dès que le service d'accessibilité a été vu ACTIF au moins une fois : sert à savoir qu'Android l'a COUPÉ (mise à jour) et non qu'il n'a jamais été activé. */
    fun accesDejaActif(c: Context) = p(c).getBoolean("acces_deja_actif", false)
    fun accesDejaActif(c: Context, v: Boolean) = p(c).edit().putBoolean("acces_deja_actif", v).apply()
    /** 1.63 : « garder Concentration en vie » (service au premier plan avec notification discrète) tant que le verrou est allumé. Allumé par défaut. */
    fun garde(c: Context) = p(c).getBoolean("garde", true)
    fun garde(c: Context, v: Boolean) = p(c).edit().putBoolean("garde", v).apply()
    fun batterieConfirmee(c: Context) = p(c).getBoolean("batterieConfirmee", false)
    fun batterieConfirmee(c: Context, v: Boolean) = p(c).edit().putBoolean("batterieConfirmee", v).apply()

    /** Minutes restantes avant la fin de la plage en cours, sans tenir compte de la pause (null si hors plage ou désactivée). */
    fun minutesRestantesPlage(c: Context): Int? {
        if (!actif(c)) return null
        val (jour, min) = Plage.jourEtMinutes()
        return plages(c).mapNotNull { it.minutesRestantes(jour, min) }.maxOrNull()
    }

    /** Minutes restantes avant la fin de la plage en cours, ou null si la concentration n'est pas active maintenant (désactivée ou en pause). */
    fun minutesRestantes(c: Context): Int? = if (enPause(c)) null else minutesRestantesPlage(c)
}
