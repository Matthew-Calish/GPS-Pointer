package com.pstryksoft.gpspointer035.database
import com.google.android.gms.maps.model.*

data class GeoFeature(
    val id: String,
    val geometry: Geometry,
    val properties: Map<String, String>? = null
)



fun GeoFeature.toGoogleMapsObject(): Any {
    return when (val g = this.geometry) {

        is Geometry.Point -> {
            MarkerOptions()
                .position(g.coord)
                .title(properties?.get("name") ?: id)
        }

        is Geometry.LineString -> {
            PolylineOptions().apply {
                g.coords.forEach { add(it) }
                color(0xFF0000FF.toInt())  // niebieski (przykład)
                width(5f)
            }
        }

        is Geometry.Polygon -> {
            PolygonOptions().apply {

                // Zewnętrzny pierścień
                g.rings.firstOrNull()?.forEach { add(it) }

                // Dziury (inners)
                g.rings.drop(1).forEach { hole ->
                    addHole(hole)
                }

                strokeWidth(4f)
                strokeColor(0xFFFF0000.toInt())   // czerwony
                fillColor(0x3300FF00)             // półtransparentny zielony
            }
        }
    }
}
