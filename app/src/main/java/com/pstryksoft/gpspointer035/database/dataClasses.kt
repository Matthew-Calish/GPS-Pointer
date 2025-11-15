package com.pstryksoft.gpspointer035.database


data class GeoFeature(
    val id: String,
    val geometry: Geometry,
    val properties: Map<String, String>? = null
)