package com.pstryksoft.gpspointer035.map

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Surface
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.Polygon
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.pstryksoft.gpspointer035.MainViewModel
import com.pstryksoft.gpspointer035.R
import com.pstryksoft.gpspointer035.database.GeoFeature
import com.pstryksoft.gpspointer035.database.Geometry
import kotlinx.coroutines.delay
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin


@SuppressLint("UnrememberedMutableState")
@Composable
fun MapWithFeatures(
    viewModel: MainViewModel,
    cameraPositionState: CameraPositionState,
    features: MutableList<GeoFeature>,
    currentLocation: LatLng? = null
) {
    val context = LocalContext.current

    GoogleMap(
        cameraPositionState = cameraPositionState,
        properties = MapProperties(mapType = MapType.SATELLITE),
        modifier = Modifier
            .height(350.dp)
            .fillMaxWidth()
            .background(color = colorResource(R.color.background_dark)),
    ) {

        currentLocation?.let { loc ->
            // marker na aktualnej pozycji
            Marker(
                state = MarkerState(position = loc),
                title = "Current location",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)

            )

            // punkt na północ (np. 50 metrów)
            val northPoint = remember(loc) {
                destinationLatLng(loc, 50.0, 0.0) // 0° = północ
            }

            // ikona strzałki (z wektora). Recompute gdy zmieni się pozycja
            val arrowDescriptor = remember(loc) {
                bitmapDescriptorFromVector(context, R.drawable.ic_arrow_up)
            }

            // linia od pozycji do punktu północnego
            Polyline(
                points = listOf(loc, northPoint),
                clickable = false,
                width = 8f,
                color = Color.Red
            )

            // marker ze strzałką na końcu linii (strzałka skierowana 'w górę' w pliku wektora -> pokazuje północ)
            Marker(
                state = MarkerState(position = northPoint),
                title = "North",
                icon = arrowDescriptor,
                anchor = Offset(0.5f, 0.5f)
                // anchor domyślnie (0.5, 1.0) — jeśli trzeba przesunąć, ustaw anchor = Offset(x,y)
            )
        }

        // renderowanie GeoFeature -> odpowiednie composable
        features.forEach { feature ->
            key(feature.id) { // stabilność stanu przy recomposition
                when (val g = feature.geometry) {

                    is Geometry.Point -> {
                        Marker(
                            state = MarkerState(position = g.coord),
                            title = feature.properties?.get("name") ?: feature.id,
                            snippet = feature.properties?.get("description"),
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
                            onClick = {
                                // opcjonalne zachowanie po kliknięciu
                                false
                            }
                        )
                    }

                    is Geometry.LineString -> {
                        Polyline(
                            points = g.coords,
                            clickable = true,
                            // strokeWidth i kolor możesz ustawić w opcjach Polyline, poniżej przykładowo:
                            // strokeWidth = 6f, // (jeśli API maps-compose wspiera)
                            color = Color.Green
                        )
                    }

                    is Geometry.Polygon -> {
                        val outer = g.rings.firstOrNull() ?: emptyList()
                        val holes = if (g.rings.size > 1) g.rings.drop(1) else emptyList()

                        Polygon(
                            points = outer,
                            holes = holes,
                            clickable = true,
                            strokeColor = Color.Green,
                            fillColor = Color.Green.copy(alpha = 0.3f)

                            // strokeWidth, strokeColor, fillColor można ustawić jeśli potrzebne
                        )
                    }
                }
            }
        }
    }
}

fun destinationLatLng(start: LatLng, distanceMeters: Double, bearingDeg: Double): LatLng {
    val radius = 6371000.0 //
    val bearing = Math.toRadians(bearingDeg)
    val lat1 = Math.toRadians(start.latitude)
    val lon1 = Math.toRadians(start.longitude)
    val dDivR = distanceMeters / radius

    val lat2 = asin(sin(lat1) * cos(dDivR) + cos(lat1) * sin(dDivR) * cos(bearing))
    val lon2 = lon1 + atan2(
        sin(bearing) * sin(dDivR) * cos(lat1),
        cos(dDivR) - sin(lat1) * sin(lat2)
    )

    return LatLng(Math.toDegrees(lat2), Math.toDegrees(lon2))
}

fun bitmapDescriptorFromVector(context: Context, @DrawableRes vectorResId: Int): BitmapDescriptor {
    val vectorDrawable = ContextCompat.getDrawable(context, vectorResId)!!
    val width = vectorDrawable.intrinsicWidth.takeIf { it > 0 } ?: 64
    val height = vectorDrawable.intrinsicHeight.takeIf { it > 0 } ?: 64
    vectorDrawable.setBounds(0, 0, width, height)
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    vectorDrawable.draw(canvas)
    return BitmapDescriptorFactory.fromBitmap(bitmap)
}
