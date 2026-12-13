package com.pyanrubbel.smarthub

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class SmartHubDiagnosticEvent(
    val timestampMillis: Long,
    val category: String,
    val message: String
)

private val ROUTE_DIAGNOSTIC_CATEGORIES = setOf("Navigation", "Maps", "OSM")

internal fun latestRouteDiagnostic(
    events: List<SmartHubDiagnosticEvent>
): SmartHubDiagnosticEvent? =
    events.lastOrNull { it.category in ROUTE_DIAGNOSTIC_CATEGORIES }

internal object SmartHubDiagnostics {
    private const val MAX_EVENTS = 20
    private val _events = MutableStateFlow<List<SmartHubDiagnosticEvent>>(emptyList())
    val events = _events.asStateFlow()

    @Synchronized
    fun record(category: String, message: String) {
        _events.value = (_events.value + SmartHubDiagnosticEvent(
            timestampMillis = System.currentTimeMillis(),
            category = category,
            message = message
        )).takeLast(MAX_EVENTS)
    }

    @Synchronized
    fun clear() {
        _events.value = emptyList()
    }
}
