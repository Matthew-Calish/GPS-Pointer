package com.pstryksoft.gpspointer035.database

import com.google.android.gms.maps.model.LatLng

sealed class Geometry {
    data class Point(val coord: LatLng) : Geometry()
    data class LineString(val coords: List<LatLng>) : Geometry()
    /**
     * Polygon: lista pierścieni (first = outer ring, others = holes).
     * Każdy pierścień to lista LatLng (pierścień powinien być zamknięty lub nie — przy zapisie GeoJSON dopychamy pierwszy punkt na koniec jeśli trzeba).
     */
    data class Polygon(val rings: List<List<LatLng>>) : Geometry()
}




fun Geometry.LineString.lengthMeters(): Double {
    if (coords.size < 2) return 0.0

    var total = 0.0
    for (i in 0 until coords.size - 1) {
        val start = coords[i]
        val end = coords[i + 1]

        val results = FloatArray(1)
        android.location.Location.distanceBetween(
            start.latitude, start.longitude,
            end.latitude, end.longitude,
            results
        )
        total += results[0]
    }
    return total
}
