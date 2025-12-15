package com.pstryksoft.gpspointer035

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.activity.contextaware.ContextAware
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.CameraPositionState
import com.pstryksoft.gpspointer035.database.GeoFeature
import com.pstryksoft.gpspointer035.database.Geometry
import com.pstryksoft.gpspointer035.database.Geometry.LineString
import com.pstryksoft.gpspointer035.database.Geometry.Point
import com.pstryksoft.gpspointer035.database.Geometry.Polygon
import com.pstryksoft.gpspointer035.database.funs.saveFeaturesGeoJson
import com.pstryksoft.gpspointer035.database.lengthMeters
import com.pstryksoft.gpspointer035.panels.MapMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

fun makeMes(mainVM: MainViewModel, cameraPositionState: CameraPositionState, context: Context, lifecycleScope: CoroutineScope, currentLoaction: LatLng){

    Toast.makeText(context,"Point Added", Toast.LENGTH_SHORT ).show()
    mainVM.fileContent = "${currentLoaction.latitude};${currentLoaction.longitude};${mainVM.altitude}\n"

    cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(currentLoaction, 18f))


    //appendTextFileInDocuments(this@MainActivity, mainVM.fileName, mainVM.fileContent)
    when(mainVM.currentMode){
        MapMode.POINT -> {
            val point = Point(currentLoaction)
            mainVM.addFeature(GeoFeature(mainVM.projectFeaturesMaxId.toString(), point))
            mainVM.projectFeaturesMaxId += 1
            lifecycleScope.launch {
                saveFeaturesGeoJson(context,
                    mainVM.currentProjectMeta.value?.id ?: UUID.randomUUID().toString(), mainVM.currentFeatures)
            }
        }
        MapMode.POLYGON -> {
            val loc = currentLoaction
            val features = mainVM.currentFeatures
            val lastIndex = features.size - 1

            // -- helpery --
            fun haversineDistance(a: LatLng, b: LatLng): Double {
                val earthR = 6_371_000.0 // meters
                val lat1 = Math.toRadians(a.latitude)
                val lat2 = Math.toRadians(b.latitude)
                val dLat = lat2 - lat1
                val dLon = Math.toRadians(b.longitude - a.longitude)
                val sinDLat = Math.sin(dLat / 2.0)
                val sinDLon = Math.sin(dLon / 2.0)
                val aa = sinDLat * sinDLat + Math.cos(lat1) * Math.cos(lat2) * sinDLon * sinDLon
                val c = 2.0 * Math.atan2(Math.sqrt(aa), Math.sqrt(1.0 - aa))
                return earthR * c
            }

            // planar projection around central latitude (good for small/medium polygons)
            fun latLonToXY(p: LatLng, lat0Rad: Double): Pair<Double, Double> {
                val R = 6_371_000.0
                val x = R * Math.toRadians(p.longitude) * Math.cos(lat0Rad)
                val y = R * Math.toRadians(p.latitude)
                return x to y
            }

            fun polygonAreaMeters2(ring: List<LatLng>): Double {
                if (ring.size < 3) return 0.0
                // use equirectangular projection around mean latitude, then shoelace
                val lat0Rad = Math.toRadians(ring.map { it.latitude }.average())
                val pts = ring.map { latLonToXY(it, lat0Rad) }
                var sum = 0.0
                for (i in pts.indices) {
                    val (x1, y1) = pts[i]
                    val (x2, y2) = pts[(i + 1) % pts.size]
                    sum += x1 * y2 - x2 * y1
                }
                return abs(sum) * 0.5
            }

            fun polygonPerimeterMeters(ring: List<LatLng>): Double {
                if (ring.size < 2) return 0.0
                var perim = 0.0
                for (i in 0 until ring.size - 1) perim += haversineDistance(ring[i], ring[i + 1])
                // close the ring (last -> first)
                perim += haversineDistance(ring.last(), ring.first())
                return perim
            }
            // -- koniec helperów --

            if (lastIndex >= 0 && features[lastIndex].geometry is Geometry.Polygon) {
                // dopisz punkt do istniejącego Polygon (używamy outer ring = rings[0])
                val lastFeature = features[lastIndex]
                val oldRings = (lastFeature.geometry as Geometry.Polygon).rings
                val outer = if (oldRings.isNotEmpty()) oldRings[0] else emptyList()
                val newOuter = outer.toMutableList().apply { add(loc) }
                val newRings = listOf(newOuter) + oldRings.drop(1) // zachowaj inne pierścienie jeśli są
                val newFeature = lastFeature.copy(geometry = Polygon(newRings))

                // oblicz pole i obwód na podstawie outer ring (jeśli ≥3 wierzchołków)
                val area = polygonAreaMeters2(newOuter)
                val perimeter = polygonPerimeterMeters(newOuter)

                mainVM.currentArea = area
                mainVM.currentPerimeter = perimeter

                features[lastIndex] = newFeature
            } else {
                // utwórz nowy Polygon z jednym punktem (kolejne kliknięcia będą dopisywać wierzchołki)
                val newId = mainVM.projectFeaturesMaxId.toString()
                val polygon =
                    Polygon(listOf(listOf(loc))) // rings: pierwszy (outer) ring z pojedynczym punktem
                features.add(GeoFeature(id = newId, geometry = polygon))
                mainVM.projectFeaturesMaxId += 1

                // przy jednym wierzchołku pole i obwód to 0
                mainVM.currentArea = 0.0
                mainVM.currentPerimeter = 0.0
            }

            lifecycleScope.launch {
                saveFeaturesGeoJson(
                    context,
                    mainVM.currentProjectMeta.value?.id ?: UUID.randomUUID().toString(),
                    mainVM.currentFeatures
                )
            }
        }

        MapMode.LINE -> {
            val loc = currentLoaction

            val features = mainVM.currentFeatures
            val lastIndex = features.size - 1

            if (lastIndex >= 0 && features[lastIndex].geometry is Geometry.LineString) {
                // dopisz punkt do istniejącego LineString
                val lastFeature = features[lastIndex]
                val oldCoords = (lastFeature.geometry as Geometry.LineString).coords
                val newCoords = oldCoords.toMutableList().apply { add(loc) }
                val newFeature = lastFeature.copy(geometry = LineString(newCoords))
                mainVM.currentLineLength = (features[lastIndex].geometry as Geometry.LineString).lengthMeters()

                features[lastIndex] = newFeature
            } else {
                // utwórz nowy LineString z jednym punktem (kolejne kliknięcia będą dopisywać)
                val newId = mainVM.projectFeaturesMaxId.toString()
                val line = LineString(listOf(loc))
                features.add(GeoFeature(id = newId, geometry = line))
                mainVM.projectFeaturesMaxId += 1
            }

            lifecycleScope.launch {
                saveFeaturesGeoJson(
                    context,
                    mainVM.currentProjectMeta.value?.id ?: UUID.randomUUID().toString(),
                    mainVM.currentFeatures
                )
            }
        }

        MapMode.POLAR -> {
            Log.d("Mode", "Polar Mode")

            val currentLocation = currentLoaction
            val features = mainVM.currentFeatures
            val earthRadiusMeters = 6_371_000.0

            fun calculateTargetPoint(
                startPoint: LatLng,
                distanceMeters: Double,
                bearingDegrees: Double
            ): LatLng {
                val startLatitudeRad = Math.toRadians(startPoint.latitude)
                val startLongitudeRad = Math.toRadians(startPoint.longitude)
                val bearingRad = Math.toRadians(bearingDegrees)
                val angularDistance = distanceMeters / earthRadiusMeters

                val targetLatitudeRad = asin(
                    sin(startLatitudeRad) * cos(angularDistance) +
                            cos(startLatitudeRad) * sin(angularDistance) * cos(bearingRad)
                )

                val longitudeDelta = atan2(
                    sin(bearingRad) * sin(angularDistance) * cos(startLatitudeRad),
                    cos(angularDistance) -
                            sin(startLatitudeRad) * sin(targetLatitudeRad)
                )

                val targetLongitudeRad = startLongitudeRad + longitudeDelta

                return LatLng(
                    Math.toDegrees(targetLatitudeRad),
                    Math.toDegrees(targetLongitudeRad)
                )
            }





            val bearingDegrees = mainVM.angleDegrees
            val distanceMeters = mainVM.distanceMeters

            val calculatedTargetPoint = calculateTargetPoint(
                startPoint = mainVM.basePoint,
                distanceMeters = distanceMeters,
                bearingDegrees = bearingDegrees
            )

            mainVM.targetPoint = calculatedTargetPoint

            // dodaj linię base -> target
            val newFeatureId = mainVM.projectFeaturesMaxId.toString()
            val polarLine = LineString(
                listOf(mainVM.basePoint, calculatedTargetPoint)
            )
            val point1 = Point(mainVM.basePoint)
            val point2 = Point(calculatedTargetPoint)

            features.add(
                GeoFeature(
                    id = newFeatureId,
                    geometry = polarLine
                )
            )
            mainVM.projectFeaturesMaxId += 1
            features.add(
                GeoFeature(
                    id = mainVM.projectFeaturesMaxId.toString(),
                    point1
                )
            )
            mainVM.projectFeaturesMaxId += 1
            features.add(
                GeoFeature(
                    id = mainVM.projectFeaturesMaxId.toString(),
                    point2
                )
            )

            mainVM.projectFeaturesMaxId += 1
            mainVM.currentLineLength = distanceMeters


            lifecycleScope.launch {
                saveFeaturesGeoJson(
                    context = context,
                    projectId = mainVM.currentProjectMeta.value?.id
                        ?: UUID.randomUUID().toString(),
                    features = mainVM.currentFeatures
                )
            }
        }

    }


    mainVM.addMarker(currentLoaction)
}