package com.pstryksoft.gpspointer035.screens

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.MarkerState
import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
import com.pstryksoft.gpspointer035.LongMesDialog
import com.pstryksoft.gpspointer035.MainViewModel
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember

import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.LatLng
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
fun HomeScreen(onClick:(String) -> Unit,onLongClick:()->Unit, onClearClick:()-> Unit, onStopClick:()->Unit, cameraPositionState: CameraPositionState, viewModel: MainViewModel) {


    val markerState = remember { MarkerState(position = viewModel.currentLocation) }


    LaunchedEffect(viewModel.currentLocation) {
        markerState.position = viewModel.currentLocation

        if(viewModel.currentLocation != LatLng(0.0, 0.0) && viewModel.onOpenLocationZoom){
            viewModel.onOpenLocationZoom = false
            cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(viewModel.currentLocation, 18f))
        }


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
                    verticalArrangement = Arrangement.Top
                ) {
                    MapWithFeatures(
                        viewModel = viewModel,
                        cameraPositionState = cameraPositionState,
                        features = viewModel.currentFeatures,
                        currentLocation = viewModel.currentLocation
                    )
                    MapControlsPanel(
                        viewModel,
                        viewModel.currentProjectMeta.value?.name ?: "No selected",
                        viewModel.currentMode,
                        onModeChange = {mode ->
                            viewModel.currentMode = mode
                        },
                        onClearClick = {onClearClick()},
                        onLocateClick = {cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(viewModel.currentLocation, 18f))},
                        onAddPoint = {onClick("point")},
                        onHomeClick = {},
                        onLongClick = {onLongClick()})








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
            IconButton(onClick = {onClearClick()}) { Icon(Icons.Filled.Delete, contentDescription = null) }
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
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MapMode.entries.forEach { mode ->
                FilterChip(
                    selected = mode == currentMode,
                    onClick = { onModeChange(mode) },
                    label = {
                        Text(
                            text = mode.name
                                .lowercase()
                                .replaceFirstChar { it.uppercaseChar() }
                        )
                    },
                    leadingIcon = {
                        Icon(mode.icon, contentDescription = null)
                    }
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
    modifier: Modifier = Modifier,
    showCopyIcon: Boolean = true,
    enableLongPressToCopy: Boolean = true
) {
    fun fmt(value: Double) = String.format(Locale.US, "%.5f", value)
    fun fmtM(value: Double) = String.format(Locale.US, "%.2f", value)


    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    val copyText = buildString {
        append("${stringResource(id = R.string.Lat)}: ${fmt(latitude)}\n")
        append("${stringResource(id = R.string.Lng)}: ${fmt(longitude)}\n")
        append("${stringResource(id = R.string.Alt)}: ${fmtM(altitude)}\n")
        append("${stringResource(id = R.string.Acc)}: ${fmtM(accuracy)}")
    }

    val copyAction = {
        clipboard.setText(AnnotatedString(copyText))
        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    // Dodajemy detekcję długiego naciśnięcia jeśli włączone
    val baseModifier = if (enableLongPressToCopy) {
        modifier.pointerInput(Unit) {
            detectTapGestures(onLongPress = { copyAction() })
        }
    } else modifier

    Card(
        modifier = baseModifier
            .padding(4.dp)
            .widthIn(min = 160.dp)
            .wrapContentHeight(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier
                .padding(10.dp)
                .align(Alignment.TopStart),
                horizontalAlignment = Alignment.Start
            ) {
                Text(text = stringResource(id = R.string.Lat), fontSize = 11.sp)
                Text(text = fmt(latitude), fontSize = 20.sp, modifier = Modifier.padding(bottom = 6.dp))

                Text(text = stringResource(id = R.string.Lng), fontSize = 11.sp)
                Text(text = fmt(longitude), fontSize = 20.sp, modifier = Modifier.padding(bottom = 6.dp))

                Text(text = stringResource(id = R.string.Alt), fontSize = 11.sp)
                Text(text = fmtM(altitude), fontSize = 20.sp, modifier = Modifier.padding(bottom = 6.dp))

                Text(text = stringResource(id = R.string.Acc), fontSize = 11.sp)
                Text(text = fmtM(accuracy), fontSize = 20.sp)
            }

            if (showCopyIcon) {
                IconButton(
                    onClick = copyAction,
                    modifier = Modifier
                        .size(33.dp)
                        .align(Alignment.BottomEnd)
                        .size(32.dp)

                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy Coordinates"
                    )
                }
            }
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

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
            Icon(Icons.Filled.SatelliteAlt, contentDescription = null, modifier = Modifier.padding(end = 8.dp).size(18.dp))
            Text(text = connectedSatellitesCount.toString(), fontSize = 18.sp)
            Box(
                modifier = Modifier
                    .padding(20.dp, 5.dp, 20.dp, 5.dp)
                    .width(2.dp)
                    .height(50.dp)
                    .background(Color(0xFF919191),
                            RoundedCornerShape(1.dp)
                        ))
            Column {
                Text(text = stringResource(id = R.string.Gnss), fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))

                val fix = connectedSatellitesCount >= 6
                Text(
                    text = if (fix) stringResource(id = R.string.Fix) else stringResource(id = R.string.NFix),
                    fontSize = 18.sp,
                    color = if (fix) Color(0xFF3dad39) else Color(0xFFFA0000),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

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


        MapTopBar(fileName = fileName, showPanel = viewModel.showModePanel, onClearClick = {viewModel.removeFeature()}, onLocateClick = onLocateClick, onShowPanelClick = {viewModel.showModePanel =!viewModel.showModePanel})
        if(viewModel.showModePanel){
            Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxWidth()) {
                ModeSelector(currentMode = currentMode, onModeChange = onModeChange, modifier = Modifier.align(Alignment.CenterStart))
            }
        }
        when(viewModel.currentMode){
            MapMode.POINT -> {
                PointPanel(viewModel=viewModel, onAddPoint, onLongClick = {onLongClick()}, )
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



