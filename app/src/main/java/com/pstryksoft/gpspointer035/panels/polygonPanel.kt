package com.pstryksoft.gpspointer035.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pstryksoft.gpspointer035.MainViewModel
import com.pstryksoft.gpspointer035.R
import com.pstryksoft.gpspointer035.screens.CoordinatesCard
import com.pstryksoft.gpspointer035.screens.SatelliteCard

@Composable
fun PolygonPanel(
    viewModel: MainViewModel,
    onAddPoint: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(modifier = Modifier.padding(1.dp)) {

        CoordinatesCard(
            latitude = viewModel.currentLocation.latitude,
            longitude = viewModel.currentLocation.longitude,
            altitude = viewModel.altitude,
            accuracy = viewModel.accuracy,
            modifier = Modifier.weight(0.45f)
        )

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

            // === NOWY PANEL Z DŁUGOŚCIĄ LINII ===
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(12.dp)
            ) {
                Column {
                    Text(
                        text = "Perimeter: %.2f m".format(viewModel.currentPerimeter),
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Area: %.2f m".format(viewModel.currentArea),
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                }

            }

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
                    text = stringResource(id = R.string.AddP),
                    fontSize = 20.sp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}