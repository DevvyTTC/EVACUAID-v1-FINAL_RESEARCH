package com.application.optimizedevacuaid.core

/** Versioned, invented test content. No live warning, phone number or delivery claim. */
object TaskFixtures {
    const val VERSION = "evacuaid-simulation-v1"
    const val SOS_LATITUDE = 14.3900
    const val SOS_LONGITUDE = 121.0430
    const val SOS_MESSAGE = "SOS research simulation; no emergency dispatch or contact is notified."
    data class Entry(val id: String, val title: String, val detail: String)
    fun alerts() = listOf(
        Entry("alert-1", "Earthquake drill — simulation", "Intensity V scenario; this is a test advisory, not a live warning."),
        Entry("alert-2", "Practice assembly — simulation", "Practice reviewing the designated meeting point with your group."),
        Entry("alert-3", "Drill completed — simulation", "Local fixture only. No emergency authority issued this message."))
    fun contacts() = listOf(
        Entry("contact-1", "Sample emergency coordinator", "TEST CONTACT — no callable number"),
        Entry("contact-2", "Sample family contact", "TEST CONTACT — no callable number"),
        Entry("contact-3", "Sample school contact", "TEST CONTACT — no callable number"))
    // Synthetic geometry for drawing tests, NEVER used as an operational road route.
    val route = RouteResult.Success(listOf(Coordinate(14.3900, 121.0430),
        Coordinate(14.3910, 121.0430), Coordinate(14.3910, 121.0440),
        Coordinate(14.3920, 121.0440)), 441.0)
}
