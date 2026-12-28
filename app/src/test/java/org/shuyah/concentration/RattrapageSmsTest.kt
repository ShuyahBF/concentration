package org.shuyah.concentration

import org.junit.Assert.*
import org.junit.Test

/** Tests de la lecture automatique des SMS (logique pure) : fenêtre relue et doublons avec la notification. */
class RattrapageSmsTest {
    private fun p(ms: Long, montant: Long = 2000, genre: String = "RECETTE") = Paiements.Paiement("OrangeMoney", ms, genre, montant, "Awa", null, "reçu", null)

    @Test fun fenetreRelue() {
        val jour = 86_400_000L
        assertEquals(100 * jour - 30 * jour, RattrapageSms.depuis(0, 100 * jour))
        assertEquals(99 * jour - jour, RattrapageSms.depuis(99 * jour, 100 * jour))
    }

    @Test fun doublonDeLaNotification() {
        assertTrue(RattrapageSms.memePaiement(p(1_000_000), p(1_000_000 + 60_000)))
        assertFalse(RattrapageSms.memePaiement(p(1_000_000), p(1_000_000 + 11 * 60_000)))
        assertFalse(RattrapageSms.memePaiement(p(1_000_000), p(1_000_000, montant = 2500)))
        assertFalse(RattrapageSms.memePaiement(p(1_000_000), p(1_000_000, genre = "DEPENSE")))
    }
}
