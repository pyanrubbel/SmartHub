package com.pyanrubbel.smarthub

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartHubDiagnosticsTest {
    @After
    fun clearEvents() {
        SmartHubDiagnostics.clear()
    }

    @Test
    fun keepsOnlyTheMostRecentTwentyEvents() {
        repeat(25) { index ->
            SmartHubDiagnostics.record("BLE", "event-$index")
        }

        val events = SmartHubDiagnostics.events.value
        assertEquals(20, events.size)
        assertEquals("event-5", events.first().message)
        assertEquals("event-24", events.last().message)
    }

    @Test
    fun clearRemovesDiagnosticHistory() {
        SmartHubDiagnostics.record("Maps", "Rute berhasil dihitung")

        SmartHubDiagnostics.clear()

        assertTrue(SmartHubDiagnostics.events.value.isEmpty())
    }

    @Test
    fun latestRouteDiagnosticIncludesOsmAndNavigationEvents() {
        val events = listOf(
            SmartHubDiagnosticEvent(1, "Maps", "Rute Google selesai"),
            SmartHubDiagnosticEvent(2, "OSM", "Pencarian POI gagal"),
            SmartHubDiagnosticEvent(3, "Cuaca", "Data berhasil diperbarui")
        )

        assertEquals(events[1], latestRouteDiagnostic(events))
        val latestNavigation = SmartHubDiagnosticEvent(4, "Navigation", "Lokasi akurat didapat")
        assertEquals(latestNavigation, latestRouteDiagnostic(events + latestNavigation))
    }

    @Test
    fun latestRouteDiagnosticReturnsNullWithoutRouteEvents() {
        assertEquals(
            null,
            latestRouteDiagnostic(
                listOf(SmartHubDiagnosticEvent(1, "Cuaca", "Data berhasil diperbarui"))
            )
        )
    }
}
