package com.example.map.map.model

/**
 * Modelo minimo de la respuesta de OSRM para este prototipo.
 * Solo representamos lo necesario para construir la polilinea.
 */
data class RouteResponse(
    val routes: List<Route>
) {
    data class Route(
        val geometry: Geometry
    )

    data class Geometry(
        val coordinates: List<List<Double>>
    )
}
