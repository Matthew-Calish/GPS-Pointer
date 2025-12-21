package com.pstryksoft.gpspointer035.ar

import android.util.Log
import com.google.android.gms.maps.model.LatLng
import com.google.ar.core.Pose
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Quaternion
import io.github.sceneview.ar.arcore.position
import kotlin.math.cos
import kotlin.math.sqrt

fun latLngToPose(origin: LatLng, target: LatLng): Pose {

    Log.d("LatLngDebug", "Origin: $origin, Target: $target")

    val dLat = Math.toRadians(target.latitude - origin.latitude)
    val dLon = Math.toRadians(target.longitude - origin.longitude)

    Log.d("LatLngDebug", "dLat: $dLat, dLon: $dLon")

    val earth = 6378137.0

    val x = dLon * earth * cos(Math.toRadians(origin.latitude))
    val z = dLat * earth

    return Pose(floatArrayOf(x.toFloat(), 0f, -z.toFloat()), floatArrayOf(0f,0f,0f,0f))

}

fun arePosesSimilar(
    a: Pose,
    b: Pose,
    posThreshold: Float = 0.17f
): Boolean {

    val distance = distance(a.position, b.position)

    if (distance > posThreshold){

        return false

    }

    return true
}

fun distance(a: Float3, b: Float3): Float =
    sqrt(
        (a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z)
    )

fun normalize(angle: Float): Float {
    var a = angle % 360
    if (a > 180) a -= 360
    if (a < -180) a += 360
    return a
}

fun extractYawDeg(rotation: Quaternion): Float {
    val siny = 2f * (rotation.w * rotation.y + rotation.x * rotation.z)
    val cosy = 1f - 2f * (rotation.y * rotation.y + rotation.z * rotation.z)
    return Math.toDegrees(kotlin.math.atan2(siny, cosy).toDouble()).toFloat()
}

fun calculatePolygonArea(poses: List<Pose>): Float {
    if (poses.size < 3) return 0f

    var area = 0f
    val origin = poses[0]

    for (i in 1 until poses.size - 1) {
        val a = origin
        val b = poses[i]
        val c = poses[i + 1]

        val ab = floatArrayOf(
            b.tx() - a.tx(),
            b.ty() - a.ty(),
            b.tz() - a.tz()
        )

        val ac = floatArrayOf(
            c.tx() - a.tx(),
            c.ty() - a.ty(),
            c.tz() - a.tz()
        )

        // iloczyn wektorowy AB x AC
        val cross = floatArrayOf(
            ab[1] * ac[2] - ab[2] * ac[1],
            ab[2] * ac[0] - ab[0] * ac[2],
            ab[0] * ac[1] - ab[1] * ac[0]
        )

        val crossLength = kotlin.math.sqrt(
            cross[0] * cross[0] +
                    cross[1] * cross[1] +
                    cross[2] * cross[2]
        )

        area += crossLength * 0.5f
    }

    return area
}
