package com.pstryksoft.gpspointer035.exportManager

//import android.content.Context
//import android.util.Log
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.withContext
//import org.geotools.data.DataUtilities
//import org.geotools.data.DefaultTransaction
//import org.geotools.data.Transaction
//import org.geotools.data.shapefile.ShapefileDataStore
//import org.geotools.data.shapefile.ShapefileDataStoreFactory
//import org.geotools.feature.simple.SimpleFeatureBuilder
//import org.geotools.feature.simple.SimpleFeatureTypeBuilder
//import org.geotools.referencing.CRS
//import org.locationtech.jts.geom.GeometryFactory
//import org.locationtech.jts.geom.Point
//import org.locationtech.jts.geom.LineString
//import org.locationtech.jts.geom.Polygon
//import org.opengis.feature.simple.SimpleFeature
//import java.io.File
//import java.io.Serializable
//import java.net.MalformedURLException
//import java.nio.charset.Charset
//import java.util.*
//
//suspend fun exportFeaturesToShapefiles(
//    context: Context,
//    projectId: String,
//    features: List<GeoFeature>,
//    outputDir: File,                  // miejsce docelowe - najlepiej wybrane przez użytkownika (SAF) lub publiczny katalog
//    baseName: String = "project_$projectId",
//    crsCode: String? = null            // np. "EPSG:4326" - jeśli null użyjemy WGS84
//): Boolean = withContext(Dispatchers.IO) {
//    try {
//        if (!outputDir.exists()) {
//            if (!outputDir.mkdirs()) {
//                Log.e("exportShp", "Nie można utworzyć katalogu: ${outputDir.path}")
//                return@withContext false
//            }
//        }
//
//        if (features.isEmpty()) return@withContext false
//
//        // Grupuj po typie geometrii: "Point", "LineString", "Polygon"
//        val groups = features.groupBy { f ->
//            when (f.geometry) {
//                is Geometry.Point -> "Point"
//                is Geometry.LineString -> "LineString"
//                is Geometry.Polygon -> "Polygon"
//                else -> "Unknown"
//            }
//        }
//
//        val geometryFactory = GeometryFactory()
//
//        // Parsuj CRS
//        val crs = try {
//            if (!crsCode.isNullOrBlank()) CRS.decode(crsCode) else CRS.decode("EPSG:4326")
//        } catch (e: Exception) {
//            Log.w("exportShp", "Nie można zdekodować CRS '$crsCode', używam WGS84", e)
//            CRS.decode("EPSG:4326")
//        }
//
//        for ((geomType, list) in groups) {
//            if (geomType == "Unknown" || list.isEmpty()) continue
//
//            // nazwa pliku per typ
//            val suffix = when (geomType) {
//                "Point" -> "_points"
//                "LineString" -> "_lines"
//                "Polygon" -> "_polygons"
//                else -> "_$geomType"
//            }
//            val baseFileName = "$baseName$suffix"
//            val shpFile = File(outputDir, "$baseFileName.shp")
//            val shpUrl = try {
//                shpFile.toURI().toURL()
//            } catch (ex: MalformedURLException) {
//                Log.e("exportShp", "Błąd URL do pliku shp", ex)
//                return@withContext false
//            }
//
//            // Buduj SimpleFeatureType - geometry + properties (wszystkie STRING)
//            val sftBuilder = SimpleFeatureTypeBuilder()
//            sftBuilder.setName(baseFileName)
//            sftBuilder.setCRS(crs)
//            when (geomType) {
//                "Point" -> sftBuilder.add("the_geom", Point::class.java)
//                "LineString" -> sftBuilder.add("the_geom", LineString::class.java)
//                "Polygon" -> sftBuilder.add("the_geom", Polygon::class.java)
//            }
//
//            // Collect all property keys from grupy
//            val allKeys = list.flatMap { f -> f.properties?.keys ?: emptySet<String>() }.toSet()
//            for (k in allKeys) {
//                // zapisujemy wszystko jako String, żeby uniknąć mapowania typów (możesz rozszerzyć)
//                sftBuilder.add(k, String::class.java)
//            }
//
//            val featureType = sftBuilder.buildFeatureType()
//
//            // utwórz datastore
//            val params: MutableMap<String, Serializable> = HashMap()
//            params["url"] = shpUrl
//            val factory = ShapefileDataStoreFactory()
//            val dataStore = factory.createNewDataStore(params) as ShapefileDataStore
//            dataStore.charset = Charset.forName("UTF-8")
//            dataStore.createSchema(featureType)
//
//            // Dla .prj - spróbuj zapisać WKT CRS jeżeli możliwe
//            try {
//                val prjFile = File(outputDir, "$baseFileName.prj")
//                val wkt = CRS.toWKT(crs)
//                prjFile.writeText(wkt)
//            } catch (e: Exception) {
//                Log.w("exportShp", "Nie udało się wygenerować pliku .prj", e)
//            }
//
//            // Przygotuj dodawanie cech
//            val featureStore = dataStore.featureSource as org.geotools.data.simple.SimpleFeatureStore
//            val featuresCollection = org.geotools.feature.DefaultFeatureCollections.newCollection()
//            val featureBuilder = SimpleFeatureBuilder(featureType)
//
//            for ((index, f) in list.withIndex()) {
//                // konwertuj GeoFeature -> JTS Geometry
//                val jtsGeom = when (val g = f.geometry) {
//                    is Geometry.Point -> {
//                        val c = g.coord
//                        geometryFactory.createPoint(org.locationtech.jts.geom.Coordinate(c.longitude, c.latitude))
//                    }
//                    is Geometry.LineString -> {
//                        val coords = g.coords.map { org.locationtech.jts.geom.Coordinate(it.longitude, it.latitude) }
//                        geometryFactory.createLineString(coords.toTypedArray())
//                    }
//                    is Geometry.Polygon -> {
//                        // pierwszy ring jako shell, pozostałe jako holes (jeśli są)
//                        val rings = g.rings.map { ring ->
//                            val closed = ensureRingClosure(ring)
//                            val arr = closed.map { org.locationtech.jts.geom.Coordinate(it.longitude, it.latitude) }.toTypedArray()
//                            geometryFactory.createLinearRing(arr)
//                        }
//                        when {
//                            rings.isEmpty() -> null
//                            rings.size == 1 -> geometryFactory.createPolygon(rings[0])
//                            else -> {
//                                val shell = rings[0]
//                                val holes = rings.drop(1).toTypedArray()
//                                geometryFactory.createPolygon(shell, holes)
//                            }
//                        }
//                    }
//                    else -> null
//                } ?: continue
//
//                featureBuilder.add(jtsGeom)
//
//                // dodaj pola właściwości jako String
//                for (k in allKeys) {
//                    val v = f.properties?.get(k)?.toString()
//                    featureBuilder.set(k, v)
//                }
//
//                val featureId = f.id.ifBlank { "$baseFileName.$index" }
//                val feature = featureBuilder.buildFeature(featureId)
//                featuresCollection.add(feature)
//            }
//
//            // transaction - zapisz
//            val transaction: Transaction = DefaultTransaction("create")
//            try {
//                featureStore.transaction = transaction
//                featureStore.addFeatures(featuresCollection)
//                transaction.commit()
//            } catch (e: Exception) {
//                Log.e("exportShp", "Błąd zapisu shapefile ${shpFile.path}", e)
//                try { transaction.rollback() } catch (_: Exception) {}
//                return@withContext false
//            } finally {
//                try { transaction.close() } catch (_: Exception) {}
//                dataStore.dispose()
//            }
//        }
//
//        return@withContext true
//    } catch (e: Exception) {
//        Log.e("exportShp", "Nieoczekiwany błąd eksportu", e)
//        return@withContext false
//    }
//}
