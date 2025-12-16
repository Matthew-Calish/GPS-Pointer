package com.pstryksoft.gpspointer035.panels

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.google.android.gms.maps.model.LatLng
import com.pstryksoft.gpspointer035.MainViewModel
import com.pstryksoft.gpspointer035.screens.SatelliteCard

@Composable
fun PolarPanel(
    viewModel: MainViewModel,
    onAddPoint: () -> Unit,
    onLongClick: () -> Unit
) {
    var isPanelExpanded by remember { mutableStateOf(false) }
    val expandedWidth = 320.dp
    val animatedWidth by animateDpAsState(targetValue = if (isPanelExpanded) expandedWidth else 0.dp)

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier
            .fillMaxWidth()
            .padding(1.dp)) {

            Box(
                modifier = Modifier
                    .weight(0.45f)
                    .padding(4.dp)
            ) {

                Card(
                    modifier = Modifier
                        .padding(8.dp)
                        .wrapContentWidth()
                        .shadow(4.dp, RoundedCornerShape(12.dp)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {

                    val basePoint: LatLng = viewModel.basePoint

                    Text(
                        text = "Base point",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(text = "Lat: %.6f".format(basePoint.latitude), fontSize = 12.sp)
                    Text(text = "Lng: %.6f".format(basePoint.longitude), fontSize = 12.sp)

                    Spacer(modifier = Modifier.height(6.dp))

                    val angle = viewModel.angleDegrees
                    val distance = viewModel.distanceMeters

                    Text(text = "Angle: %.2f°".format(angle), fontSize = 12.sp)
                    Text(text = "Distance: %.2f m".format(distance), fontSize = 12.sp)

                    Spacer(modifier = Modifier.height(6.dp))

//                        val targetPoint: LatLng = viewModel.targetPoint
//                        Text(text = "Target", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
//                        Text(text = "Lat: %.6f".format(targetPoint.latitude), fontSize = 12.sp)
//                        Text(text = "Lng: %.6f".format(targetPoint.longitude), fontSize = 12.sp)
                    Button(
                        onClick = { isPanelExpanded = true },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(text = "Edit")
                    }


                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .padding(start = 1.dp)
            ) {

                SatelliteCard(
                    connectedSatellitesCount = viewModel.connectedSatellitesCount.intValue,
                    polygonVisible = viewModel.polygonVisibility,
                    areaKm2 = viewModel.calculateArea(viewModel.markers),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(6.dp))

//                Box(
//                    modifier = Modifier
//                        .fillMaxWidth()
//                        .background(
//                            MaterialTheme.colorScheme.surfaceVariant,
//                            RoundedCornerShape(12.dp)
//                        )
//                        .padding(12.dp)
//                ) {
//                    Text(
//                        text = "Length: %.2f m".format(viewModel.currentLineLength),
//                        fontSize = 18.sp,
//                        color = MaterialTheme.colorScheme.onSurfaceVariant
//                    )
//                }

                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight()
                        .padding(4.dp)
                        .combinedClickable(
                            onClick = { onAddPoint() },
                            onLongClick = { onLongClick() }
                        )
                        .background(
                            MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Add Point",
                        fontSize = 20.sp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }

        if (isPanelExpanded) {
            val scrollState = rememberScrollState()

            Box(
                modifier = Modifier
                    .zIndex(2f)
                    .width(animatedWidth)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(topEnd = 12.dp, bottomEnd = 12.dp))
                    .padding(12.dp)
            ) {
                Column(modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)) {

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(text = "Polar Settings", fontSize = 16.sp)
                        Text(text = "Close", modifier = Modifier
                            .clickable { isPanelExpanded = false }
                            .padding(8.dp), color = MaterialTheme.colorScheme.primary)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val basePoint: LatLng = viewModel.basePoint
                    Text(text = "Base point", fontSize = 13.sp)
                    Text(text = "Lat: %.6f".format(basePoint.latitude), fontSize = 12.sp)
                    Text(text = "Lng: %.6f".format(basePoint.longitude), fontSize = 12.sp)

                    Spacer(modifier = Modifier.height(10.dp))

                    var angleText by remember { mutableStateOf(viewModel.angleDegrees.toString()) }
                    var distanceText by remember { mutableStateOf(viewModel.distanceMeters.toString()) }
                    var altitudeText by remember { mutableStateOf(viewModel.altitudeMeters?.toString() ?: "") }

                    OutlinedTextField(
                        value = angleText,
                        onValueChange = { angleText = it },
                        label = { Text("Angle (degrees)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = distanceText,
                        onValueChange = { distanceText = it },
                        label = { Text("Distance (meters)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = altitudeText,
                        onValueChange = { altitudeText = it },
                        label = { Text("Altitude (optional, meters)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    val parsedAngle = angleText.toDoubleOrNull()
                    val parsedDistance = distanceText.toDoubleOrNull()
                    val previewTarget = if (parsedAngle != null && parsedDistance != null) {
                        calculatePolarDestination(basePoint.latitude, basePoint.longitude, parsedAngle, parsedDistance)
                    } else {
                        Pair(viewModel.targetPoint.latitude, viewModel.targetPoint.longitude)
                    }

                    Text(text = "Preview target", fontSize = 13.sp)
                    Text(text = "Lat: %.6f".format(previewTarget.first), fontSize = 12.sp)
                    Text(text = "Lng: %.6f".format(previewTarget.second), fontSize = 12.sp)

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = { isPanelExpanded = false }) {
                            Text(text = "Close")
                        }

                        Button(modifier = Modifier.weight(1f), onClick = {
                            val az = angleText.toDoubleOrNull()
                            val dist = distanceText.toDoubleOrNull()
                            val alt = altitudeText.toDoubleOrNull()

                            viewModel.angleDegrees = angleText.toDoubleOrNull()!!
                            viewModel.distanceMeters = distanceText.toDoubleOrNull()!!
                            //viewModel.altitudeMeters = altitudeText.toDoubleOrNull()!!
                            viewModel.basePoint = viewModel.currentLocation



//                            if (az != null && dist != null) {
//                                val dest = calculatePolarDestination(basePoint.latitude, basePoint.longitude, az, dist)
//
//                                try {
//                                    viewModel.angleDegrees = az
//                                    viewModel.distanceMeters = dist
//                                    if (alt != null) {
//                                        viewModel.altitudeMeters = alt
//                                    }
//                                    viewModel.targetPoint = LatLng(dest.first, dest.second)
//                                } catch (e: Exception) {
//                                }
//
//                                isPanelExpanded = false
//                            }
                        }) {
                            Text(text = "Confirm")
                        }
                    }

                    // extra spacer to ensure content can scroll above bottom bar
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

private fun calculatePolarDestination(
    startLatitude: Double,
    startLongitude: Double,
    bearingDegrees: Double,
    distanceMeters: Double
): Pair<Double, Double> {
    val earthRadius = 6371000.0
    val startLatitudeRadians = Math.toRadians(startLatitude)
    val startLongitudeRadians = Math.toRadians(startLongitude)
    val bearingRadians = Math.toRadians(bearingDegrees)
    val angularDistance = distanceMeters / earthRadius

    val destinationLatitudeRadians =
        Math.asin(
            Math.sin(startLatitudeRadians) * Math.cos(angularDistance) +
                    Math.cos(startLatitudeRadians) * Math.sin(angularDistance) * Math.cos(bearingRadians)
        )

    val destinationLongitudeRadians =
        startLongitudeRadians +
                Math.atan2(
                    Math.sin(bearingRadians) * Math.sin(angularDistance) * Math.cos(startLatitudeRadians),
                    Math.cos(angularDistance) - Math.sin(startLatitudeRadians) * Math.sin(destinationLatitudeRadians)
                )

    val destinationLatitude = Math.toDegrees(destinationLatitudeRadians)
    var destinationLongitude = Math.toDegrees(destinationLongitudeRadians)
    destinationLongitude = ((destinationLongitude + 540) % 360) - 180
    return Pair(destinationLatitude, destinationLongitude)
}
