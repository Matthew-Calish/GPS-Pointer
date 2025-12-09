package com.pstryksoft.gpspointer035.panels

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AirlineStops
import androidx.compose.material.icons.filled.FormatShapes
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Place
import com.pstryksoft.gpspointer035.R

enum class MapMode(val icon: androidx.compose.ui.graphics.vector.ImageVector, val labelRes: Int) {
    POINT(Icons.Filled.Place, R.string.mode_point),
    POLYGON(Icons.Filled.FormatShapes, R.string.mode_polygon),
    LINE(Icons.Filled.LinearScale, R.string.mode_line),
    POLAR(Icons.Filled.AirlineStops, R.string.mode_polar)
}