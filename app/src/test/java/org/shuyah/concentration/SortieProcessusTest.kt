package org.shuyah.concentration

import org.junit.Assert.*
import org.junit.Test

/** 1.63 : la raison d'arrêt donnée par Android est traduite en français ; seul l'arrêt forcé (ou de session) est signalé comme coupant l'accessibilité. */
class SortieProcessusTest {
    @Test fun l_arret_force_coupe_l_accessibilite() {
        assertTrue(SortieProcessusLogique.coupeAccessibilite(10))
        assertTrue(SortieProcessusLogique.coupeAccessibilite(11))
        for (r in listOf(1, 2, 3, 4, 6, 9, 13, 16)) assertFalse(SortieProcessusLogique.coupeAccessibilite(r))
    }

    @Test fun le_libelle_est_en_francais_et_garde_la_precision_du_systeme() {
        val l = SortieProcessusLogique.libelle(10, " stop org.shuyah.concentration due to from pid 1234 ")
        assertTrue(l.startsWith("Dernier arrêt de l'application : ARRÊT FORCÉ"))
        assertTrue(l.endsWith("[stop org.shuyah.concentration due to from pid 1234]"))
        assertFalse(SortieProcessusLogique.libelle(3, null).contains("["))
        assertFalse(SortieProcessusLogique.libelle(3, "   ").contains("["))
        assertTrue(SortieProcessusLogique.libelle(99, null).contains("raison 99"))
    }

    @Test fun une_precision_trop_longue_est_coupee() {
        val l = SortieProcessusLogique.libelle(2, "x".repeat(500))
        assertTrue(l.length < 250)
    }
}
