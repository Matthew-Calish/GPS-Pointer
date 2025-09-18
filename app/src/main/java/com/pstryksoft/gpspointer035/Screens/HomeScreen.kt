package com.pstryksoft.gpspointer035.Screens

import android.annotation.SuppressLint
import android.app.Application
import android.graphics.Paint.Align
import android.icu.text.DecimalFormat
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.maps.android.SphericalUtil
import com.google.maps.android.compose.CameraPositionState
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.currentCameraPositionState
import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.Polygon
import com.pstryksoft.gpspointer035.LongMesDialog
import com.pstryksoft.gpspointer035.MainViewModel
import com.pstryksoft.gpspointer035.R

@OptIn(ExperimentalFoundationApi::class)
@SuppressLint("DefaultLocale")
@Composable
fun HomeScreen(onClick:(String) -> Unit,onLongClick:()->Unit, onClearClick:(String)-> Unit, onStopClick:()->Unit, cameraPositionState: CameraPositionState, viewModel: MainViewModel) {

    GPSpointer035Theme {
            Surface(
                modifier = Modifier,
                color = MaterialTheme.colorScheme.background
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom) {

                    GoogleMap(
                        modifier = Modifier
                            .height(350.dp)
                            .fillMaxWidth()
                            .background(Color.LightGray),
                        cameraPositionState = cameraPositionState,
                        properties = MapProperties(mapType = MapType.SATELLITE)
                    ) {
                        Marker(
                            state = MarkerState(position = viewModel.currentLocation),
                            title = "CurrentLocation",
                            snippet = "Your Current location",
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_BLUE)
                        )

                        viewModel.markers.forEach { location ->
                            Marker(
                                state = MarkerState(position = location),
                                title = "New Marker",
                                snippet = "Added marker",
                                icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED)
                            )
                        }
                        if(viewModel.polygonVisibility){




                            Polygon(
                                points = viewModel.markers,
                                fillColor = Color(0x3300FF00),
                                strokeColor = Color(0xFF00FF00),
                                strokeWidth = 5f
                            )

                        }

                    }
                    val context = LocalContext.current
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        Text(text = if (viewModel.fileName.length>8){
                            viewModel.fileName.take(8) + "..."
                        }
                        else{
                            viewModel.fileName
                        },
                            Modifier.padding(10.dp), fontSize = 23.sp)
                        Button(onClick = { onClearClick("Clear") }, modifier = Modifier.padding(2.dp, 0.dp)) {
                            Icon(imageVector =  Icons.Filled.Delete, contentDescription = R.string.delMark.toString())
                        }
                        Button(onClick = {cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(viewModel.currentLocation, 18f))},
                            modifier = Modifier) {
                            Icon(Icons.Filled.MyLocation, R.string.find.toString())
                        }
                        Button(onClick = {
                            if(viewModel.markers.size>=3){
                                viewModel.polygonVisibility = !viewModel.polygonVisibility
                            }
                            else{
                                Toast.makeText(context, R.string.smallPrErr, Toast.LENGTH_SHORT).show()
                            }},modifier = Modifier.padding(2.dp, 0.dp)
                            ) {
                            if (viewModel.polygonVisibility){
                                Icon(imageVector = Icons.Filled.CheckBox, contentDescription = "")
                            }
                            else{
                                Icon(imageVector = Icons.Filled.CheckBoxOutlineBlank, contentDescription = "")
                            }

                        }
                    }
                    Row{
                        Box(modifier = Modifier
                            .padding(horizontal = 0.dp, vertical = 5.dp)
                            .fillMaxHeight()
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                RoundedCornerShape(16.dp)
                            )
                        ){

                            Box(contentAlignment = Alignment.Center){
                                Column {
                                    Text(text = stringResource(id = R.string.Lat), fontSize = 11.sp, modifier = Modifier.padding(10.dp, 1.dp))
                                    Text(text = String.format("%4.4f",viewModel.currentLocation.latitude).replace(",", "."),
                                        fontSize = 25.sp,
                                        modifier = Modifier.padding(15.dp, 0.dp)
                                    )

                                    Text(text = stringResource(id = R.string.Lng), fontSize = 11.sp, modifier = Modifier.padding(10.dp, 1.dp))
                                    Text(text = String.format("%4.4f",viewModel.currentLocation.longitude).replace(",", "."),
                                        fontSize = 25.sp,
                                        modifier = Modifier.padding(15.dp, 0.dp)
                                    )

                                    Text(text = stringResource(id = R.string.Alt), fontSize = 11.sp, modifier = Modifier.padding(10.dp, 1.dp))
                                    Text(text = String.format("%4.4f",viewModel.altitude).replace(",", "."),
                                        fontSize = 25.sp,
                                        modifier = Modifier.padding(15.dp, 0.dp)
                                    )

                                    Text(text = stringResource(id = R.string.Acc), fontSize = 11.sp, modifier = Modifier.padding(10.dp, 1.dp))
                                    Text(text = String.format("%4.4f",viewModel.accuracy).replace(",", "."),
                                        fontSize = 25.sp,
                                        modifier = Modifier.padding(15.dp, 0.dp)
                                    )
                                }

                            }
                            /*
                            Text(text = "Lat:\t${String.format("%.4f",viewModel.currentLocation.latitude).replace(",", ".")}\n" +
                                    "Lng:\t${String.format("%.4f",viewModel.currentLocation.longitude).replace(",", ".")}\n" +
                                    "Alt:\t\t${String.format("%.4f",viewModel.altitude).replace(",", ".")}\n" +
                                    "Acc:\t\t${String.format("%.4f",viewModel.accuracy).replace(",", ".")}",
                                Modifier.padding(10.dp), fontSize = 23.sp)

                             */


                        }
//
                        Column(modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp)){
                            Box(modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    RoundedCornerShape(16.dp)
                                )
                                .fillMaxWidth())

                            {
                                Column {
                                    //Text(text = stringResource(id = R.string.Sat), fontSize = 15.sp, modifier = Modifier.padding(10.dp, 3.dp))
                                    Row {
                                        Icon(imageVector = Icons.Filled.SatelliteAlt, contentDescription = "", modifier = Modifier.padding(10.dp, 10.dp))
                                        Text(text = viewModel.connectedSatellitesCount.intValue.toString(),
                                            fontSize = 20.sp,
                                            modifier = Modifier.padding(0.dp, 8.dp)
                                        )

                                    }


                                    Text(text = stringResource(id = R.string.Gnss), fontSize = 10.sp, modifier = Modifier.padding(10.dp, 3.dp))
                                    if (viewModel.currentLocation.latitude.toFloat() != 0f &&
                                        viewModel.currentLocation.latitude.toFloat() != 0f &&
                                        viewModel.connectedSatellitesCount.intValue >= 6){
                                        Text(text = stringResource(id = R.string.Fix),
                                            fontSize = 20.sp,
                                            modifier = Modifier.padding(15.dp, 0.dp),
                                            color = Color(0xFF3dad39)
                                        )
                                    }
                                    else{
                                        Text(text = stringResource(id = R.string.NFix),
                                            fontSize = 20.sp,
                                            modifier = Modifier.padding(15.dp, 0.dp),
                                            color = Color(0xFFFA0000)
                                        )
                                    }
                                    Text(text = stringResource(id=R.string.area), fontSize = 10.sp, modifier = Modifier.padding(10.dp, 3.dp))
                                    if(viewModel.polygonVisibility){
                                        Text(text = "${viewModel.calculateArea(viewModel.markers)} km²",
                                            fontSize = 20.sp,
                                            modifier = Modifier.padding(15.dp, 0.dp)
                                        )
                                    }
                                    else{
                                        Text(text = "0.0 km²",
                                            fontSize = 20.sp,
                                            modifier = Modifier.padding(15.dp, 0.dp)
                                        )
                                    }

                                }



                            }
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 0.dp, vertical = 5.dp)
                                    .fillMaxSize()
                                    .combinedClickable (
                                        onClick={onClick("home")},
                                        onLongClick = { onLongClick()})

                                    .background(
                                        MaterialTheme.colorScheme.primary,
                                        RoundedCornerShape(16.dp)
                                    ),
                                contentAlignment = Alignment.Center

                            ) {
                                Text(text = stringResource(id = R.string.AddP), fontSize = 25.sp)
                            }
                        }
                    }



                }


                when(viewModel.isLongMesOn){
                    true->{LongMesDialog(onConfirm = {onStopClick()}, viewModel)}
                    false -> {}
                }


            }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun GreetingPreview() {
    GPSpointer035Theme {
        HomeScreen(onClick = {}, onLongClick = {}, onClearClick = {}, onStopClick = {}, cameraPositionState = currentCameraPositionState, MainViewModel(application = Application()))
    }
}