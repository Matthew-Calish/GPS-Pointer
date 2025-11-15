package com.pstryksoft.gpspointer035.database.funs

import android.content.Context
import android.util.Log
import com.google.android.gms.maps.model.LatLng
import com.pstryksoft.gpspointer035.database.GeoFeature
import com.pstryksoft.gpspointer035.database.Geometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import java.io.File



import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull


private fun latLngToPositionArray(latLng: LatLng) = buildJsonArray {
    add(JsonPrimitive(latLng.longitude))
    add(JsonPrimitive(latLng.latitude))
}

// ensure ring is closed (first == last)
private fun ensureRingClosure(ring: List<LatLng>): List<LatLng> {
    if (ring.isEmpty()) return ring
    val first = ring.first()
    val last = ring.last()
    return if (first.latitude == last.latitude && first.longitude == last.longitude) ring
    else ring + first
}

// helper: Any? -> JsonElement (supports String, Number, Boolean, null; falls back to toString())
private fun anyToJsonElement(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is Boolean -> JsonPrimitive(value)
    is Number -> JsonPrimitive(value)
    is String -> JsonPrimitive(value)
    else -> JsonPrimitive(value.toString())
}

/**
 * Zapisuje listę feature'ów do projects/{projectId}/features.geojson
 * Zwraca true przy powodzeniu, false przy błędzie.
 */
suspend fun saveFeaturesGeoJson(
    context: Context,
    projectId: String,
    features: List<GeoFeature>
): Boolean = withContext(Dispatchers.IO) {
    try {
        val projectsDir = File(context.filesDir, "projects")
        val projectDir = File(projectsDir, projectId)
        if (!projectDir.exists()) {
            if (!projectDir.mkdirs()) {
                Log.e("saveFeaturesGeoJson", "Nie można utworzyć katalogu: ${projectDir.path}")
                return@withContext false
            }
        }

        // build features array
        val featuresJsonArray = buildJsonArray {
            for (f in features) {
                val geometryJson: JsonElement = when (val g = f.geometry) {
                    is Geometry.Point -> buildJsonObject {
                        put("type", JsonPrimitive("Point"))
                        put("coordinates", latLngToPositionArray(g.coord))
                    }
                    is Geometry.LineString -> buildJsonObject {
                        put("type", JsonPrimitive("LineString"))
                        val coordsArray = buildJsonArray {
                            for (p in g.coords) add(latLngToPositionArray(p))
                        }
                        put("coordinates", coordsArray)
                    }
                    is Geometry.Polygon -> buildJsonObject {
                        put("type", JsonPrimitive("Polygon"))
                        val ringsArray = buildJsonArray {
                            for (ring in g.rings) {
                                val closed = ensureRingClosure(ring)
                                val ringJson = buildJsonArray {
                                    for (p in closed) add(latLngToPositionArray(p))
                                }
                                add(ringJson)
                            }
                        }
                        put("coordinates", ringsArray)
                    }
                }

                val props = buildJsonObject {
                    val map = f.properties ?: emptyMap()
                    for ((k, v) in map) {
                        put(k, anyToJsonElement(v))
                    }
                }

                val featureObj = buildJsonObject {
                    put("type", JsonPrimitive("Feature"))
                    put("id", JsonPrimitive(f.id))
                    put("geometry", geometryJson)
                    put("properties", props)
                }

                add(featureObj)
            }
        }

        val featureCollection = buildJsonObject {
            put("type", JsonPrimitive("FeatureCollection"))
            put("features", featuresJsonArray)
        }

        val json = Json { prettyPrint = true }
        val outFile = File(projectDir, "features.geojson")
        // serializuj JsonElement przez JsonElement.serializer()
        outFile.writeText(json.encodeToString(JsonElement.serializer(), featureCollection))
        return@withContext true
    } catch (e: Exception) {
        Log.e("saveFeaturesGeoJson", "Błąd zapisu features.geojson", e)
        return@withContext false
    }
}





suspend fun loadFeaturesGeoJson(
    context: Context,
    projectId: String
): List<GeoFeature>? = withContext(Dispatchers.IO) {
    try {
        val file = File(context.filesDir, "projects/$projectId/features.geojson")
        if (!file.exists()) return@withContext null

        val text = file.readText()
        val rootEl = Json.parseToJsonElement(text)
        val rootObj = rootEl.jsonObject

        // podstawowa weryfikacja typu
        val type = rootObj["type"]?.jsonPrimitive?.contentOrNull
        if (type == null || type != "FeatureCollection") {
            Log.e("loadFeaturesGeoJson", "Nieprawidłowy typ root: $type")
            return@withContext null
        }

        val featuresArray = rootObj["features"] ?: return@withContext emptyList<GeoFeature>()
        if (featuresArray !is JsonArray) return@withContext emptyList<GeoFeature>()

        val result = mutableListOf<GeoFeature>()

        fun jsonElementToAny(el: JsonElement): Any? {
            return when (el) {
                is JsonNull -> null
                is JsonPrimitive -> {
                    el.booleanOrNull
                        ?: el.longOrNull
                        ?: el.doubleOrNull
                        ?: el.content
                }
                is JsonArray -> el.map { jsonElementToAny(it) }
                is JsonObject -> el.mapValues { jsonElementToAny(it.value) }
                else -> null
            }
        }

        fun positionToLatLng(posEl: JsonElement): LatLng? {
            if (posEl !is JsonArray) return null
            if (posEl.size < 2) return null
            val lonEl = posEl[0]
            val latEl = posEl[1]
            val lon = (lonEl as? JsonPrimitive)?.doubleOrNull
            val lat = (latEl as? JsonPrimitive)?.doubleOrNull
            if (lon == null || lat == null) return null
            return LatLng(lat, lon)
        }

        for (featEl in featuresArray) {
            if (featEl !is JsonObject) continue
            val featObj = featEl

            val idVal = featObj["id"]?.let {
                when (it) {
                    is JsonPrimitive -> it.content
                    else -> it.toString()
                }
            } ?: java.util.UUID.randomUUID().toString()

            val geometryEl = featObj["geometry"] ?: continue
            val geometryObj = geometryEl.jsonObject
            val geomType = geometryObj["type"]?.jsonPrimitive?.contentOrNull ?: continue
            val coordsEl = geometryObj["coordinates"] ?: continue

            val geometry: Geometry? = when (geomType) {
                "Point" -> {
                    val p = positionToLatLng(coordsEl)
                    if (p != null) Geometry.Point(p) else null
                }
                "LineString" -> {
                    if (coordsEl !is JsonArray) null
                    else {
                        val coords = coordsEl.mapNotNull { positionToLatLng(it) }
                        Geometry.LineString(coords)
                    }
                }
                "Polygon" -> {
                    if (coordsEl !is JsonArray) null
                    else {
                        val rings = coordsEl.mapNotNull { ringEl ->
                            if (ringEl !is JsonArray) return@mapNotNull null
                            val ring = ringEl.mapNotNull { positionToLatLng(it) }
                            if (ring.isEmpty()) null else ring
                        }
                        Geometry.Polygon(rings)
                    }
                }
                // obsłuż inne geometry types jeśli potrzebne (MultiPoint, MultiLineString, MultiPolygon)
                else -> null
            }

            if (geometry == null) continue

            val propsMap: Map<String, Any?> = featObj["properties"]?.let { pEl ->
                if (pEl is JsonObject) {
                    pEl.mapValues { (_, v) -> jsonElementToAny(v) }
                } else emptyMap()
            } ?: emptyMap()

            val feature = GeoFeature(
                id = idVal,
                geometry = geometry,
                properties = (if (propsMap.isEmpty()) null else propsMap) as Map<String, String>?
            )
            result.add(feature)
        }

        return@withContext result
    } catch (e: Exception) {
        Log.e("loadFeaturesGeoJson", "Błąd odczytu features.geojson dla $projectId", e)
        return@withContext null
    }
}