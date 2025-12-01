package com.pstryksoft.gpspointer035.panels

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatShapes
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.Place

enum class MapMode(val icon: androidx.compose.ui.graphics.vector.ImageVector, val labelRes: Int) {
    POINT(Icons.Filled.Place, /*R.string.mode_point*/ 0),
    POLYGON(Icons.Filled.FormatShapes, /*R.string.mode_polygon*/ 0),
    LINE(Icons.Filled.LinearScale, /*R.string.mode_line*/ 0)
}