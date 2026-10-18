package com.application.optimizedevacuaid.data

import org.osmdroid.util.GeoPoint

// Prototype records retained from 579b3c7. Operating status and safety are NOT verified.
data class EvacuationCenter(
    val id: String,
    val name: String,
    val location: GeoPoint,
    val address: String = "",
    val identityPending: Boolean = false
)

/** Identity conflicts and unknown IDs must never become routable through a deep link. */
fun prototypeCenterForMap(id: String?): EvacuationCenter? =
    MUNTINLUPA_EVACUATION_CENTERS.firstOrNull { it.id == id && !it.identityPending }

// Extensible list of Evacuation Centers in Muntinlupa City
val MUNTINLUPA_EVACUATION_CENTERS = listOf(
    EvacuationCenter(
        id = "1",
        // 14.383257000150186, 121.05268195864382
        name = "Muntinlupa Sports Complex",
        location = GeoPoint(14.383257000150186, 121.05268195864382),
        address = "Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "2",
        // 14.383994869923994, 121.05227694510569
        name = "Muntinlupa Science High School Gym",
        location = GeoPoint(14.383994869923994, 121.05227694510569),
        address = "999 Buendia St, Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "3",
        // 14.390597617191357, 121.05019099270976
        name = "Poblacion Barangay Hall Center",
        location = GeoPoint(14.390597617191357, 121.05019099270976),
        address = "Poblacion, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "4",
        // 14.420905012611978, 121.04916177408185
        name = "Alabang Elementary School Gym",
        location = GeoPoint(14.420905012611978, 121.04916177408185),
        address = "Alabang, Muntinlupa City",
        identityPending = true
    ),
    EvacuationCenter(
        id = "5",
        // 14.3800400856, 121.0513122004
        name = "Tunasan Pavilion",
        location = GeoPoint(14.3800400856, 121.0513122004),
        address = "93J2+2G7, Arandia St, Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "6",
        // 14.3811606315, 121.0516687629
        name = "Alabang Elementary School Gym",
        location = GeoPoint(14.3811606315, 121.0516687629),
        address = "207 Buendia St, Tunasan, Muntinlupa City",
        identityPending = true
    ),
    EvacuationCenter(
        id = "7",
        // 14.3802890564, 121.0518961388
        name = "Tunasan Covered Court",
        location = GeoPoint(14.3802890564, 121.0518961388),
        address = "199 Buendia St, Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "8",
        name = "JRF Covered Court Victoria Homes",
        location = GeoPoint(14.3625060496, 121.0142122776),
        address = "9267+XJM, Don P. Reyes Ave., Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "9",
        // 14.360106616, 121.0113217029
        name = "Victoria Homes Elementary School",
        location = GeoPoint(14.360106616, 121.0113217029),
        address = "Don P. Reyes Ave., Victoria Homes Subd., Tunasan, Muntinlupa City"
    ),
    EvacuationCenter(
        id = "10",
        // 14.3874719485, 121.0485729066
        name = "Laguerta Covered Court",
        location = GeoPoint(14.3874719485, 121.0485729066),
        address = "92PX+W69, Laguerta Centennial Avenue, Tunasan, Muntinlupa City"
    ),
)
