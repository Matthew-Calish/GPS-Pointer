package com.pstryksoft.gpspointer035.screens

import android.annotation.SuppressLint
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.Polygon
import com.pstryksoft.gpspointer035.LongMesDialog
import com.pstryksoft.gpspointer035.MainViewModel
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.shadow
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.maps.CameraUpdateFactory
import java.util.Locale

import com.pstryksoft.gpspointer035.R
import com.pstryksoft.gpspointer035.map.MapWithFeatures
import com.pstryksoft.gpspointer035.panels.LinePanel
import com.pstryksoft.gpspointer035.panels.MapMode
import com.pstryksoft.gpspointer035.panels.PointPanel
import com.pstryksoft.gpspointer035.panels.PolarPanel
import com.pstryksoft.gpspointer035.panels.PolygonPanel


@OptIn(ExperimentalFoundationApi::class)
@SuppressLint("DefaultLocale")
@Composable
fun HomeScreen(onClick:(String) -> Unit,onLongClick:()->Unit, onClearClick:(String)-> Unit, onStopClick:()->Unit, cameraPositionState: CameraPositionState, viewModel: MainViewModel) {


    val markerState = remember { MarkerState(position = viewModel.currentLocation) }


    LaunchedEffect(viewModel.currentLocation) {
        markerState.position = viewModel.currentLocation
    }
    GPSpointer035Theme {
            Surface(
                modifier = Modifier,
                color = MaterialTheme.colorScheme.background
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    MapWithFeatures(
                        cameraPositionState = cameraPositionState,
                        features = viewModel.currentFeatures,
                        currentLocation = viewModel.currentLocation
                    )

//                    GoogleMap(
//                        modifier = Modifier
//                            .height(350.dp)
//                            .fillMaxWidth()
//                            .background(Color.LightGray),
//                        cameraPositionState = cameraPositionState,
//                        properties = MapProperties(mapType = MapType.SATELLITE)
//                    ) {
//                        Marker(
//                            state = markerState,
//                            title = "CurrentLocation",
//                            snippet = "Your Current location",
//                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)
//                        )
//
//                        viewModel.markers.forEach { location ->
//                            Marker(
//                                state = MarkerState(position = location),
//                                title = "New Marker",
//                                snippet = "Added marker",
//                                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
//                            )
//                        }
//                        if (viewModel.polygonVisibility) {
//
//                            Polygon(
//                                points = viewModel.markers,
//                                fillColor = Color(0x3300FF00),
//                                strokeColor = Color(0xFF00FF00),
//                                strokeWidth = 5f
//                            )
//
//                        }
//
//                    }


                    val context = LocalContext.current

                    //                        Button(onClick = {
//                            if(viewModel.markers.size>=3){
//                                viewModel.polygonVisibility = !viewModel.polygonVisibility
//                            }
//                            else{
//                                Toast.makeText(context, R.string.smallPrErr, Toast.LENGTH_SHORT).show()
//                            }},modifier = Modifier.padding(2.dp, 0.dp)
//                            ) {
//                            if (viewModel.polygonVisibility){
//                                Icon(imageVector = Icons.Filled.CheckBox, contentDescription = "")
//                            }
//                            else{
//                                Icon(imageVector = Icons.Filled.CheckBoxOutlineBlank, contentDescription = "")
//                            }
//
//                        }
                    MapControlsPanel(
                        viewModel,
                        viewModel.currentProjectMeta.value?.name ?: "No selected",
                        viewModel.currentMode,
                        onModeChange = {mode ->
                            viewModel.currentMode = mode
                        },
                        onClearClick = {onClearClick},
                        onLocateClick = {cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(viewModel.currentLocation, 18f))},
                        onAddPoint = {onClick("point")},
                        onHomeClick = {},
                        onLongClick = {onLongClick})








                    when (viewModel.isLongMesOn) {
                        true -> {
                            LongMesDialog(onConfirm = { onStopClick() }, viewModel)
                        }

                        false -> {}
                    }


                }


            }
    }
}







@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapTopBar(
    fileName: String,
    showPanel: Boolean,
    onClearClick: () -> Unit,
    onLocateClick: () -> Unit,
    onShowPanelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TopAppBar(
        title = {
            val display = if (fileName.length > 12) fileName.take(12) + "..." else fileName
            Text(text = display, fontSize = 20.sp)
        },
        actions = {
            IconButton(onClick = onClearClick) { Icon(Icons.Filled.Delete, contentDescription = null) }
            IconButton(onClick = onLocateClick) { Icon(Icons.Filled.MyLocation, contentDescription = null) }
            IconButton(onClick = onShowPanelClick) {
                if(showPanel){
                    Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
                }else {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null)
                }
                }


        },
        modifier = modifier
    )
}

@Composable
fun ModeSelector(
    currentMode: MapMode,
    onModeChange: (MapMode) -> Unit,
    modifier: Modifier = Modifier
) {
    // Horyzontalny, czytelny i nowoczesny wybór trybu używający FilterChip (Material3)
    Card(
        modifier = modifier
            .padding(8.dp)
            .wrapContentWidth()
            .shadow(4.dp, RoundedCornerShape(12.dp)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            MapMode.entries.forEach { mode ->
                FilterChip(
                    selected = mode == currentMode,
                    onClick = { onModeChange(mode) },
                    label = { Text(text = mode.name.lowercase().replaceFirstChar { it.uppercaseChar() }) },
                    leadingIcon = { Icon(mode.icon, contentDescription = null) },
                    modifier = Modifier.padding(end = 6.dp)
                )
            }
        }
    }
}

@Composable
fun CoordinatesCard(
    latitude: Double,
    longitude: Double,
    altitude: Double,
    accuracy: Double,
    modifier: Modifier = Modifier
) {
    // Zawsze pokazujemy 4 miejsca po przecinku — użycie Locale.US zapewnia kropkę zamiast przecinka
    fun fmt(value: Double) = String.format(Locale.US, "%.4f", value)

    Card(
        modifier = modifier
            .padding(4.dp)
            .widthIn(min = 160.dp)
            .wrapContentHeight(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.Start) {
            Text(text = stringResource(id = R.string.Lat), fontSize = 11.sp)
            Text(text = fmt(latitude), fontSize = 20.sp, modifier = Modifier.padding(bottom = 6.dp))

            Text(text = stringResource(id =R.string.Lng), fontSize = 11.sp)
            Text(text = fmt(longitude), fontSize = 20.sp, modifier = Modifier.padding(bottom = 6.dp))

            Text(text = stringResource(id = R.string.Alt), fontSize = 11.sp)
            Text(text = fmt(altitude), fontSize = 20.sp, modifier = Modifier.padding(bottom = 6.dp))

            Text(text = stringResource(id = R.string.Acc), fontSize = 11.sp)
            Text(text = fmt(accuracy), fontSize = 20.sp)
        }
    }
}

@Composable
fun SatelliteCard(
    connectedSatellitesCount: Int,
    polygonVisible: Boolean,
    areaKm2: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .padding(4.dp)
            .fillMaxWidth()
            .wrapContentHeight(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.SatelliteAlt, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(text = connectedSatellitesCount.toString(), fontSize = 18.sp)
            }

            Text(text = stringResource(id = R.string.Gnss), fontSize = 10.sp, modifier = Modifier.padding(top = 6.dp))

            val fix = connectedSatellitesCount >= 6
            Text(
                text = if (fix) stringResource(id = R.string.Fix) else stringResource(id = R.string.NFix),
                fontSize = 18.sp,
                color = if (fix) Color(0xFF3dad39) else Color(0xFFFA0000),
                modifier = Modifier.padding(top = 4.dp)
            )

//            Text(text = stringResource(id = R.string.area), fontSize = 10.sp, modifier = Modifier.padding(top = 8.dp))
//            Text(text = if (polygonVisible) areaKm2 else "0.0000 km²", fontSize = 18.sp)
        }
    }
}

@Composable
fun MapControlsPanel(
    viewModel: MainViewModel, // wstaw właściwy typ ViewModel
    fileName: String,
    currentMode: MapMode,
    onModeChange: (MapMode) -> Unit,
    onClearClick: () -> Unit,
    onLocateClick: () -> Unit,
    onAddPoint: () -> Unit,
    onLongClick: () -> Unit,
    onHomeClick: () -> Unit,
    modifier: Modifier = Modifier
) {


        MapTopBar(fileName = fileName, showPanel = viewModel.showModePanel, onClearClick = onClearClick, onLocateClick = onLocateClick, onShowPanelClick = {viewModel.showModePanel =!viewModel.showModePanel})
        if(viewModel.showModePanel){
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxWidth()) {
                ModeSelector(currentMode = currentMode, onModeChange = onModeChange, modifier = Modifier.align(Alignment.CenterStart))
            }
        }
        when(viewModel.currentMode){
            MapMode.POINT -> {
                PointPanel(viewModel=viewModel, onAddPoint, onLongClick = {onLongClick})
            }
            MapMode.POLYGON -> {
                PolygonPanel(viewModel=viewModel, onAddPoint, onLongClick = {onLongClick})
            }
            MapMode.LINE -> {
                LinePanel(viewModel=viewModel, onAddPoint, onLongClick = {onLongClick})
            }

            MapMode.POLAR -> {
                PolarPanel(viewModel=viewModel, onAddPoint, onLongClick = {onLongClick})
            }
        }



}



