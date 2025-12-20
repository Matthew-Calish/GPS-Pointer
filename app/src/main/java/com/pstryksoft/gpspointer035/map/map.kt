package com.pstryksoft.gpspointer035.map

import android.annotation.SuppressLint
import android.view.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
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


@SuppressLint("UnrememberedMutableState")
@Composable
fun MapWithFeatures(
    viewModel: MainViewModel,
    cameraPositionState: CameraPositionState,
    features: List<GeoFeature>,              // pochodzi z ViewModel: mutableStateListOf<GeoFeature>()
    currentLocation: LatLng? = null
) {

    GoogleMap(
        cameraPositionState = cameraPositionState,
        properties = MapProperties(mapType = MapType.SATELLITE),
        modifier = Modifier
            .height(350.dp)
            .fillMaxWidth()
            .background(color = colorResource(R.color.background_dark)),
    ) {
        // opcjonalny marker bieżącej pozycji
        currentLocation?.let { loc ->
            Marker(
                state = MarkerState(position = loc),
                title = "Current location",
                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)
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
