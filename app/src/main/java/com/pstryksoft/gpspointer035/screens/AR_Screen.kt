package com.pstryksoft.gpspointer035.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import com.google.ar.sceneform.rendering.ModelRenderable

import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
import io.github.sceneview.ar.ARScene
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.math.Position
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.node.ModelNode
import io.github.sceneview.node.Node

import androidx.core.net.toUri


@Composable
fun AR_Screen(){

    GPSpointer035Theme {

        Surface(
            modifier = Modifier,
            color = MaterialTheme.colorScheme.background
        ) {


            val sceneView = remember { mutableStateOf<ARSceneView?>(null) }

            var modelNode = remember { mutableStateOf<ModelNode?>(null) }

            ARScene(

            )



        }

    }

}