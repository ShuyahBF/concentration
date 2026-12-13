package org.shuyah.concentration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Logique pure du message des appelants refusés : nettoyage, validation et corps JSON. */
class MessageAppelantsTest {
    @Test fun nettoyageNormaliseLesEspaces() {
        assertEquals("Bonjour à tous", MessageAppelants.nettoyer("  Bonjour   à \t tous \r"))
        assertEquals(MessageAppelants.MAX, MessageAppelants.nettoyer("a".repeat(900)).length)
    }
    @Test fun valideSiVideOuAssezLong() {
        assertTrue(MessageAppelants.valide(""))
        assertTrue(MessageAppelants.valide("Merci"))
        assertFalse(MessageAppelants.valide("ok"))
    }
    @Test fun corpsJsonEchappeGuillemetsEtRetours() {
        assertEquals("{\"message\":\"Je suis \\\"occupé\\\"\\nrappel plus tard\"}", MessageAppelants.corpsJson("Je suis \"occupé\"\nrappel plus tard"))
    }
}
