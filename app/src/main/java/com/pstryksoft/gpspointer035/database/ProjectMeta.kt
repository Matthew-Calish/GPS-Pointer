package com.pstryksoft.gpspointer035.database

import kotlinx.serialization.Serializable

@Serializable
data class ProjectMeta(
    val id: String,
    val name: String,
    val author: String? = null,
    val description: String? = null,
    val createdAt: Long,   // epoch millis
    val modifiedAt: Long,  // epoch millis
    val crs: String = "EPSG:4326",
    val version: Int = 1
)
