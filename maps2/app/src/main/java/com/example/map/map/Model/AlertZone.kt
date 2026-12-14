package com.example.map.map.model

data class AlertZone(
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double
) {
    fun contains(lat: Double, lng: Double): Boolean {
        return lat in minLat..maxLat &&
                lng in minLng..maxLng
    }

    companion object {
        fun fromCorners(
            firstLat: Double,
            firstLng: Double,
            secondLat: Double,
            secondLng: Double
        ): AlertZone {
            return AlertZone(
                minLat = minOf(firstLat, secondLat),
                maxLat = maxOf(firstLat, secondLat),
                minLng = minOf(firstLng, secondLng),
                maxLng = maxOf(firstLng, secondLng)
            )
        }
    }
}
