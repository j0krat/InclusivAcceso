package org.inclusiv.acceso

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceRulesTest {
    private val place = Place("node/1", "Biblioteca Central", "biblioteca", "yes", 40.0, -3.0, "", "")

    @Test fun searchesNameIgnoringCaseAndWhitespace() {
        assertTrue(PlaceRules.matches(place, "  CENTRAL ", false))
    }
    @Test fun searchesType() {
        assertTrue(PlaceRules.matches(place, "biblioteca", false))
    }
    @Test fun rejectsUnmatchedSearch() {
        assertFalse(PlaceRules.matches(place, "hospital", false))
    }
    @Test fun emptySearchIncludesPlaces() {
        assertTrue(PlaceRules.matches(place, "", false))
    }
    @Test fun fullAccessFilterRejectsLimitedAndUnknown() {
        assertTrue(PlaceRules.matches(place, "", true))
        assertFalse(PlaceRules.matches(place.copy(access = "limited"), "", true))
        assertFalse(PlaceRules.matches(place.copy(access = "unknown"), "", true))
    }
    @Test fun limitedAccessAppearsWithoutFullFilter() {
        assertTrue(PlaceRules.matches(place.copy(access = "limited"), "", false))
    }
    @Test fun accessLabelsDistinguishUncertainty() {
        assertEquals("Acceso indicado como completo", PlaceRules.accessText("yes"))
        assertEquals("Acceso limitado", PlaceRules.accessText("limited"))
        assertEquals("Sin acceso indicado", PlaceRules.accessText("no"))
        assertEquals("Accesibilidad desconocida", PlaceRules.accessText("unknown"))
    }
}
