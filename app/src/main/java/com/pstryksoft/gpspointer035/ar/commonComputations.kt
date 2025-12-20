package com.pstryksoft.gpspointer035.ar

import android.util.Log
import com.google.android.gms.maps.model.LatLng
import com.google.ar.core.Pose
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Quaternion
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