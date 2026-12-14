package com.example.map.map.repository

import android.util.Log
import com.example.map.map.model.RouteResponse
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

class RouteRepository {

    fun getRoute(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double
    ): List<List<Double>> {
        val url = buildRouteUrl(startLat, startLon, endLat, endLon)
        val responseJson = executeGet(url)
        val routeResponse = parseRouteResponse(responseJson)

        val firstRoute = routeResponse.routes.firstOrNull()
            ?: throw IllegalStateException("La API de rutas no devolvio rutas.")

        return firstRoute.geometry.coordinates.filter { coordinate ->
            coordinate.size >= 2
        }
    }

    private fun buildRouteUrl(
        startLat: Double,
        startLon: Double,
        endLat: Double,
        endLon: Double
    ): String {
        return "https://router.project-osrm.org/route/v1/driving/" +
            "$startLon,$startLat;$endLon,$endLat?overview=full&geometries=geojson"
    }

    private fun executeGet(urlString: String): String {

        val connection =
            URL(urlString).openConnection() as HttpURLConnection

        connection.requestMethod = "GET"

        connection.connectTimeout = 15000
        connection.readTimeout = 15000

        connection.setRequestProperty(
            "User-Agent",
            "Mozilla/5.0"
        )

        connection.setRequestProperty(
            "Accept",
            "application/json"
        )

        connection.setRequestProperty(
            "Connection",
            "close"
        )

        try {

            val statusCode = connection.responseCode

            Log.d(
                "ROUTE_DEBUG",
                "HTTP status rutas: $statusCode"
            )

            if (statusCode !in 200..299) {

                val errorBody =
                    connection.errorStream
                        ?.bufferedReader()
                        ?.readText()

                Log.e(
                    "ROUTE_DEBUG",
                    "Error body: $errorBody"
                )

                throw IllegalStateException(
                    "Error HTTP en rutas: $statusCode"
                )
            }

            BufferedReader(
                InputStreamReader(connection.inputStream)
            ).use { reader ->

                return reader.readText()
            }

        } finally {

            connection.disconnect()
        }
    }

    private fun parseRouteResponse(json: String): RouteResponse {
        val root = JSONObject(json)
        val routesJson = root.optJSONArray("routes")
            ?: throw IllegalStateException("Respuesta de rutas sin campo routes.")

        val routes = mutableListOf<RouteResponse.Route>()
        for (routeIndex in 0 until routesJson.length()) {
            val routeJson = routesJson.getJSONObject(routeIndex)
            val geometryJson = routeJson.getJSONObject("geometry")
            val coordinatesJson = geometryJson.getJSONArray("coordinates")

            val coordinates = mutableListOf<List<Double>>()
            for (coordIndex in 0 until coordinatesJson.length()) {
                val coordArray = coordinatesJson.getJSONArray(coordIndex)
                if (coordArray.length() >= 2) {
                    coordinates.add(
                        listOf(
                            coordArray.getDouble(0),
                            coordArray.getDouble(1)
                        )
                    )
                }
            }

            routes.add(
                RouteResponse.Route(
                    geometry = RouteResponse.Geometry(coordinates = coordinates)
                )
            )
        }

        return RouteResponse(routes = routes)
    }
}
