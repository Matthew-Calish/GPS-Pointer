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