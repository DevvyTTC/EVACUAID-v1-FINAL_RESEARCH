package com.application.optimizedevacuaid.data

/** Offline reference content, separate from the controlled research fixtures. */
data class ReferenceSource(val label: String, val url: String, val checkedOn: String = "2026-10-18")
data class Hotline(val id: String, val name: String, val number: String, val source: ReferenceSource)
data class SafetyGuideline(val id: String, val title: String, val detail: String, val source: ReferenceSource)

object HelpResources {
    val national = ReferenceSource("PH government emergency hotline directory", "https://ehotlines.e.gov.ph/")
    val city = ReferenceSource("Muntinlupa DDRM", "https://ddrm.muntinlupacity.gov.ph/awareness-and-training/")
    val earthquake = ReferenceSource("PIA: PHIVOLCS earthquake guidance",
        "https://pia.gov.ph/features/phivolcs-shares-tips-on-how-to-deal-with-aftershocks-2/")
    val facilityDirectory = ReferenceSource("Muntinlupa DDRM published facility list",
        "https://ddrm.muntinlupacity.gov.ph/wp-content/uploads/2025/05/evacuation-centers-and-locations_.pdf")

    // Exact published short codes/mobile numbers; no ambiguous landline normalization.
    val hotlines = listOf(
        Hotline("national", "Philippines national emergency hotline", "911", national),
        Hotline("city", "Muntinlupa emergency hotline", "137-175", city),
        Hotline("city-smart", "Muntinlupa DDRM — Smart", "0921-542-7123", city),
        Hotline("city-globe", "Muntinlupa DDRM — Globe", "0927-257-9322", city)
    )
    val guidelines = listOf(
        SafetyGuideline("prepare", "Before an earthquake",
            "Keep a go bag accessible with water, food, medicine, a flashlight, important documents and hygiene supplies. Discuss your evacuation plan with your household.", city),
        SafetyGuideline("shaking", "During shaking and aftershocks",
            "Duck down and protect your head and neck under a sturdy table or desk. If no shelter is nearby, protect your head and neck with your arms. Hold on until shaking stops.", earthquake),
        SafetyGuideline("after", "After shaking stops",
            "Expect aftershocks. Report damage to the proper authorities and request an assessment; this app cannot assess building safety.", earthquake),
        SafetyGuideline("evacuate", "Follow official evacuation instructions",
            "Monitor city, DDRM and barangay advisories. Proceed to an officially designated safe area when advised. Coordinate with personnel on arrival and wait for official clearance before returning home.", city)
    )
}
