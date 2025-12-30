package com.pstryksoft.gpspointer035.exportManager

// Plik: ShapefileExporter.kt

import android.content.Context
import com.google.android.gms.maps.model.LatLng
import com.pstryksoft.gpspointer035.database.GeoFeature
import com.pstryksoft.gpspointer035.database.Geometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory
import java.io.*
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.*
import kotlin.math.max
import kotlin.math.min





// --- GŁÓWNA FUNKCJA ---
suspend fun exportProjectToShapefiles(
    context: Context,
    projectId: String,
    features: List<GeoFeature>,
    outputDir: File,               // katalog docelowy zapisu (user-accessible)
    baseName: String = "project_$projectId",
    crs: String? = "EPSG:4326"     // używane do .prj (jeśli EPSG:4326 -> WGS84 w postaci WKT)
): Boolean = withContext(Dispatchers.IO) {
    try {
        if (!outputDir.exists()) {
            if (!outputDir.mkdirs()) return@withContext false
        }

        if (features.isEmpty()) return@withContext false

        // Grupuj po typie geometrii
        val groups = features.groupBy { f ->
            when (f.geometry) {
                is Geometry.Point -> "Point"
                is Geometry.LineString -> "LineString"
                is Geometry.Polygon -> "Polygon"
                else -> "Unknown"
            }
        }

        val geometryFactory = GeometryFactory()

        for ((geomType, list) in groups) {
            if (geomType == "Unknown" || list.isEmpty()) continue

            val suffix = when (geomType) {
                "Point" -> "_points"
                "LineString" -> "_lines"
                "Polygon" -> "_polygons"
                else -> "_$geomType"
            }
            val name = "$baseName$suffix"
            val shpFile = File(outputDir, "$name.shp")
            val shxFile = File(outputDir, "$name.shx")
            val dbfFile = File(outputDir, "$name.dbf")
            val prjFile = File(outputDir, "$name.prj")

            // Przygotuj rekordy: dla każdego feature -> JTS geometry + properties map
            val records = mutableListOf<ShpRecord>()

            // Zbierz wszystkie klucze właściwości -> określimy pola DBF
            val allKeys = mutableSetOf<String>()

            fun ensureRingClosure(ring: List<LatLng>): List<LatLng> {
                if (ring.isEmpty()) return ring
                val first = ring.first()
                val last = ring.last()
                return if (first.latitude == last.latitude && first.longitude == last.longitude) ring else ring + first
            }

            for (f in list) {
                val props = f.properties?.mapValues { (_, v) -> v?.toString() ?: "" } ?: emptyMap()
                allKeys.addAll(props.keys)

                val jtsGeom = when (val g = f.geometry) {
                    is Geometry.Point -> {
                        val c = g.coord
                        geometryFactory.createPoint(Coordinate(c.longitude, c.latitude))
                    }
                    is Geometry.LineString -> {
                        val coords = g.coords.map { Coordinate(it.longitude, it.latitude) }.toTypedArray()
                        geometryFactory.createLineString(coords)
                    }
                    is Geometry.Polygon -> {
                        val rings = g.rings.map { ring ->
                            val closed = ensureRingClosure(ring)
                            val arr = closed.map { Coordinate(it.longitude, it.latitude) }.toTypedArray()
                            geometryFactory.createLinearRing(arr)
                        }
                        when {
                            rings.isEmpty() -> geometryFactory.createPolygon()
                            rings.size == 1 -> geometryFactory.createPolygon(rings[0])
                            else -> {
                                val shell = rings[0]
                                val holes = rings.drop(1).toTypedArray()
                                geometryFactory.createPolygon(shell, holes)
                            }
                        }
                    }
                    else -> null
                } ?: continue

                // Tworzymy prosty ShpRecord (geom + properties + optional id)
                records.add(ShpRecord(jtsGeom, props.mapValues { it.value }, f.id))
            }

            // Przygotuj DBF - określ pola jako Character; długość pola = max długość wartości w tej kolumnie (min 1) z capem maxFieldWidth
            val maxFieldWidth = 254
            val fieldDefs = allKeys.map { key ->
                val maxLen = records.map { it.properties[key]?.length ?: 0 }.maxOrNull() ?: 1
                val len = max(1, min(maxFieldWidth, maxLen))
                FieldDef(sanitizeFieldName(key), key, len)
            }

            // Zadbaj, aby nazwy pól w DBF były unikalne i krótkie (max 11)
            val uniqueFieldDefs = makeUniqueFieldDefs(fieldDefs)

            // Oblicz bounding box (dla nagłówka shp/shx)
            var minX = Double.POSITIVE_INFINITY
            var minY = Double.POSITIVE_INFINITY
            var maxX = Double.NEGATIVE_INFINITY
            var maxY = Double.NEGATIVE_INFINITY

            for (r in records) {
                val env = r.jtsGeom.envelopeInternal
                minX = min(minX, env.minX)
                minY = min(minY, env.minY)
                maxX = max(maxX, env.maxX)
                maxY = max(maxY, env.maxY)
            }
            if (minX.isInfinite()) { minX = 0.0; minY = 0.0; maxX = 0.0; maxY = 0.0 }

            // Stwórz zawartości rekordów SHP i indeksy SHX
            val shpStream = ByteArrayOutputStream()
            val shxStream = ByteArrayOutputStream()

            // Rezerwujemy miejsce na header (100 bytes) - dopiszemy właściwy header później
            shpStream.write(ByteArray(100))
            shxStream.write(ByteArray(100))

            val shpRecordsBytes = mutableListOf<ByteArray>() // treści każdego rekordu (wraz z 8b nagłówkiem)
            val shxRecords = mutableListOf<Pair<Int, Int>>() // (offsetWords, contentLengthWords)

            var recordNumber = 1
            var currentOffsetBytes = 100 // aktualny offset od początku pliku shp (w bajtach), zaczynamy po headerze
            for (r in records) {
                val contentBytes = buildShpRecordContent(r.jtsGeom, geomType)
                // record header 8 bytes + contentBytes length
                val contentLengthWords = (contentBytes.size / 2) // długość w słowach (2 bajty)
                val recordHeader = ByteArrayOutputStream()
                // record number (big endian)
                recordHeader.write(intToBytesBE(recordNumber))
                // content length in 16-bit words (big endian)
                recordHeader.write(intToBytesBE(contentLengthWords))
                val fullRecord = ByteArrayOutputStream()
                fullRecord.write(recordHeader.toByteArray())
                fullRecord.write(contentBytes)
                val fullBytes = fullRecord.toByteArray()
                shpRecordsBytes.add(fullBytes)

                // offset for SHX is offset to start of this record (in 16-bit words)
                val offsetWords = currentOffsetBytes / 2
                shxRecords.add(Pair(offsetWords, contentLengthWords))

                currentOffsetBytes += fullBytes.size
                recordNumber += 1
            }

            // Zapisz wszystkie rekordy do shpStream oraz wpisy do shxStream (po headerze)
            for (b in shpRecordsBytes) shpStream.write(b)
            // Zapisz shx content: kolejne 8-bajtowe wpisy offset/contentLength (oba BE, 4 bytes each)
            for ((offsetWords, lengthWords) in shxRecords) {
                shxStream.write(intToBytesBE(offsetWords))
                shxStream.write(intToBytesBE(lengthWords))
            }

            val shpBytes = shpStream.toByteArray()
            val shxBytes = shxStream.toByteArray()

            // Popraw nagłówki (100 bytes) dla obu plików
            val shpFinal = ByteArrayOutputStream()
            shpFinal.write(buildShpHeaderBytes(
                fileLengthBytes = shpBytes.size,
                shapeType = shapeTypeCode(geomType),
                minX = minX, minY = minY, maxX = maxX, maxY = maxY
            ))
            // dołącz rekordy (bez pierwszych 100, bo header już mamy)
            shpFinal.write(shpBytes, 100, shpBytes.size - 100)
            val finalShp = shpFinal.toByteArray()

            val shxFinal = ByteArrayOutputStream()
            shxFinal.write(buildShpHeaderBytes(
                fileLengthBytes = shxBytes.size,
                shapeType = shapeTypeCode(geomType),
                minX = minX, minY = minY, maxX = maxX, maxY = maxY
            ))
            shxFinal.write(shxBytes, 100, shxBytes.size - 100)
            val finalShx = shxFinal.toByteArray()

            // Zapisz pliki
            FileOutputStream(shpFile).use { it.write(finalShp) }
            FileOutputStream(shxFile).use { it.write(finalShx) }

            // Zapisz DBF (prosty writer)
            writeDbfFile(dbfFile, uniqueFieldDefs, records)

            // Zapisz PRJ - jeśli crs == EPSG:4326 -> wpisz WGS84 WKT; w przeciwnym razie zapisz ciąg crs jeśli wygląda jak WKT, inaczej zapisz EPSG string
            val prjContent = if (crs == null) {
                wgs84Wkt()
            } else {
                if (crs.equals("EPSG:4326", ignoreCase = true)) wgs84Wkt() else crs
            }
            prjFile.writeText(prjContent)

        }

        return@withContext true
    } catch (e: Exception) {
        e.printStackTrace()
        return@withContext false
    }
}

// --- POMOCNICZE STRUKTURY I FUNKCJE ---

private data class FieldDef(val shortName: String, val originalName: String, val length: Int)

private fun sanitizeFieldName(name: String): String {
    // DBF field name: max 11 chars, alnum + underscore preferred
    val cleaned = name.trim().replace(Regex("[^A-Za-z0-9_]"), "_")
    return if (cleaned.length <= 11) cleaned else cleaned.substring(0, 11)
}

private fun makeUniqueFieldDefs(fields: List<FieldDef>): List<FieldDef> {
    val used = HashMap<String, Int>()
    val result = mutableListOf<FieldDef>()
    for (f in fields) {
        var short = f.shortName
        if (used.containsKey(short)) {
            var i = used[short] ?: 1
            var candidate = short
            while (used.containsKey(candidate)) {
                val suffix = "_${i}"
                candidate = if (short.length + suffix.length <= 11) (short + suffix) else (short.substring(0, 11 - suffix.length) + suffix)
                i++
            }
            used[short] = i
            short = candidate
        }
        used[short] = 1
        result.add(FieldDef(short, f.originalName, f.length))
    }
    return result
}

private fun shapeTypeCode(geomType: String): Int = when (geomType) {
    "Point" -> 1
    "LineString" -> 3
    "Polygon" -> 5
    else -> 0
}

private fun buildShpRecordContent(geom: org.locationtech.jts.geom.Geometry, geomType: String): ByteArray {
    val baos = ByteArrayOutputStream()
    // shape type (little endian)
    baos.write(intToBytesLE(shapeTypeCode(geomType)))
    when (geomType) {
        "Point" -> {
            // X, Y doubles (LE)
            val p = geom.coordinate
            baos.write(doubleToBytesLE(p.x))
            baos.write(doubleToBytesLE(p.y))
        }
        "LineString" -> {
            val coords = geom.coordinates
            val xmin = coords.minOf { it.x }
            val ymin = coords.minOf { it.y }
            val xmax = coords.maxOf { it.x }
            val ymax = coords.maxOf { it.y }
            baos.write(doubleToBytesLE(xmin))
            baos.write(doubleToBytesLE(ymin))
            baos.write(doubleToBytesLE(xmax))
            baos.write(doubleToBytesLE(ymax))
            baos.write(intToBytesLE(1)) // numParts: single part -> 1
            baos.write(intToBytesLE(coords.size)) // numPoints
            // parts: start index 0
            baos.write(intToBytesLE(0))
            // points:
            for (c in coords) {
                baos.write(doubleToBytesLE(c.x))
                baos.write(doubleToBytesLE(c.y))
            }
        }
        "Polygon" -> {
            // For JTS polygon: get shells and holes as sequences of coordinates.
            // We'll decompose into parts: each linear ring is a part.
            val parts = mutableListOf<Array<Coordinate>>()
            when (geom) {
                is org.locationtech.jts.geom.Polygon -> {
                    val shell = geom.exteriorRing
                    parts.add(shell.coordinates)

                    for (i in 0 until geom.numInteriorRing) {
                        parts.add(geom.getInteriorRingN(i).coordinates)
                    }
                }
                else -> {
                    // fallback: treat whole geometry coords as one ring
                    parts.add(geom.coordinates)
                }
            }
            val allCoords = parts.flatMap { it.asList() }
            val xmin = allCoords.minOfOrNull { it.x } ?: 0.0
            val ymin = allCoords.minOfOrNull { it.y } ?: 0.0
            val xmax = allCoords.maxOfOrNull { it.x } ?: 0.0
            val ymax = allCoords.maxOfOrNull { it.y } ?: 0.0
            baos.write(doubleToBytesLE(xmin))
            baos.write(doubleToBytesLE(ymin))
            baos.write(doubleToBytesLE(xmax))
            baos.write(doubleToBytesLE(ymax))
            baos.write(intToBytesLE(parts.size))
            val numPoints = parts.sumOf { it.size }
            baos.write(intToBytesLE(numPoints))
            var idx = 0
            for (p in parts) {
                baos.write(intToBytesLE(idx))
                idx += p.size
            }
            for (p in parts) {
                for (c in p) {
                    baos.write(doubleToBytesLE(c.x))
                    baos.write(doubleToBytesLE(c.y))
                }
            }
        }
    }
    return baos.toByteArray()
}

// --- NAGLOWEK SHP/SHX (100 bytes) ---
private fun buildShpHeaderBytes(fileLengthBytes: Int, shapeType: Int, minX: Double, minY: Double, maxX: Double, maxY: Double): ByteArray {
    val header = ByteArrayOutputStream()
    // file code 9994 big endian
    header.write(intToBytesBE(9994))
    // unused 5 ints
    header.write(intToBytesBE(0))
    header.write(intToBytesBE(0))
    header.write(intToBytesBE(0))
    header.write(intToBytesBE(0))
    header.write(intToBytesBE(0))
    // file length in 16-bit words (big endian) (file length in bytes / 2)
    val fileLengthWords = fileLengthBytes / 2
    header.write(intToBytesBE(fileLengthWords))
    // version (little endian) 1000
    header.write(intToBytesLE(1000))
    // shape type (little endian)
    header.write(intToBytesLE(shapeType))
    // bbox doubles little endian
    header.write(doubleToBytesLE(minX))
    header.write(doubleToBytesLE(minY))
    header.write(doubleToBytesLE(maxX))
    header.write(doubleToBytesLE(maxY))
    // zmin zmax mmin mmax (zeros)
    header.write(doubleToBytesLE(0.0))
    header.write(doubleToBytesLE(0.0))
    header.write(doubleToBytesLE(0.0))
    header.write(doubleToBytesLE(0.0))
    val bytes = header.toByteArray()
    // ensure header is exactly 100 bytes
    return if (bytes.size == 100) bytes else {
        val padded = ByteArray(100)
        System.arraycopy(bytes, 0, padded, 0, min(bytes.size, 100))
        padded
    }
}

// --- DBF WRITER (prosty: wszystkie pola Character 'C') ---
private fun writeDbfFile(dbfFile: File, fields: List<FieldDef>, records: List<ShpRecord>) {
    // number of records
    val numRecords = records.size
    val headerLength = 32 + fields.size * 32 + 1
    val recordLength = 1 + fields.sumOf { it.length } // deletion flag + fields

    FileOutputStream(dbfFile).use { fos ->
        val baos = ByteArrayOutputStream()
        // header
        val version: Byte = 0x03 // dBase III
        baos.write(byteArrayOf(version))
        val date = Calendar.getInstance()
        baos.write((date.get(Calendar.YEAR) - 1900) and 0xFF)
        baos.write((date.get(Calendar.MONTH) + 1) and 0xFF)
        baos.write((date.get(Calendar.DAY_OF_MONTH)) and 0xFF)
        baos.write(intToBytesLE(numRecords))
        baos.write(shortToBytesLE(headerLength.toShort()))
        baos.write(shortToBytesLE(recordLength.toShort()))
        baos.write(ByteArray(20)) // reserved
        // field descriptors
        for (f in fields) {
            val nameBytes = f.shortName.toByteArray(Charsets.US_ASCII)
            val descriptor = ByteArray(32)
            System.arraycopy(nameBytes, 0, descriptor, 0, min(nameBytes.size, 11))
            descriptor[11] = 'C'.code.toByte() // field type
            // field data address 4..7 (unused) -> zeros
            descriptor[16] = f.length.toByte() // field length
            descriptor[17] = 0x00 // decimal count
            baos.write(descriptor)
        }
        baos.write(0x0D) // header terminator

        // records
        for (r in records) {
            baos.write(' '.code) // deletion flag (space)
            for (f in fields) {
                val raw = r.properties[f.originalName] ?: ""
                val s = raw.toString()
                val bytes = s.toByteArray(Charsets.UTF_8)
                val fieldBytes = ByteArray(f.length) { ' '.code.toByte() }
                val copyLen = min(bytes.size, f.length)
                System.arraycopy(bytes, 0, fieldBytes, 0, copyLen)
                baos.write(fieldBytes)
            }
        }

        // End of file marker 0x1A
        baos.write(0x1A)
        fos.write(baos.toByteArray())
    }
}

// --- KONWERSJE bajtów ---
private fun intToBytesBE(value: Int): ByteArray {
    val buf = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN)
    buf.putInt(value)
    return buf.array()
}
private fun intToBytesLE(value: Int): ByteArray {
    val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
    buf.putInt(value)
    return buf.array()
}
private fun shortToBytesLE(value: Short): ByteArray {
    val buf = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN)
    buf.putShort(value)
    return buf.array()
}
private fun doubleToBytesLE(value: Double): ByteArray {
    val buf = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
    buf.putDouble(value)
    return buf.array()
}

// --- WGS84 WKT prosty (użyteczny dla .prj) ---
private fun wgs84Wkt(): String {
    // prosty WKT for WGS84 (EPSG:4326)
    return """
        GEOGCS["WGS 84",
            DATUM["WGS_1984",
                SPHEROID["WGS 84",6378137,298.257223563]],
            PRIMEM["Greenwich",0],
            UNIT["degree",0.0174532925199433]]
    """.trimIndent()
}



data class ShpRecord(
    val jtsGeom: org.locationtech.jts.geom.Geometry,
    val properties: Map<String, String> = emptyMap(),
    val originalId: String? = null
)
