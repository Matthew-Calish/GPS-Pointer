package com.pstryksoft.gpspointer035.screens

import android.net.Uri
import android.os.Build
import android.view.MotionEvent
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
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
import com.google.android.filament.Engine
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.TrackingFailureReason
import io.github.sceneview.ar.arcore.createAnchorOrNull
import io.github.sceneview.ar.arcore.isValid
import io.github.sceneview.ar.node.AnchorNode
import io.github.sceneview.ar.rememberARCameraNode
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.node.CubeNode
import io.github.sceneview.rememberCameraNode
import io.github.sceneview.rememberCollisionSystem
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNodes
import io.github.sceneview.rememberOnGestureListener
import io.github.sceneview.rememberView


@Composable
fun AR_Screen(){

    GPSpointer035Theme {

        Surface(
            modifier = Modifier,
            color = MaterialTheme.colorScheme.background
        ) {

            val engine = rememberEngine()
            val modelLoader = rememberModelLoader(engine)
            val materialLoader = rememberMaterialLoader(engine)
            val cameraNode = rememberARCameraNode(engine)
            val childNodes = rememberNodes()
            val view = rememberView(engine)
            val collisionSystem = rememberCollisionSystem(view)

            val modelInstance = remember {
                mutableListOf<ModelInstance>()
            }

            val trackingFailureReason = remember {
                mutableStateOf<TrackingFailureReason?>(null)
            }

            val frame = remember {
                mutableStateOf<Frame?>(null)
            }

            val sceneView = remember { mutableStateOf<ARSceneView?>(null) }

            var modelNode = remember { mutableStateOf<ModelNode?>(null) }

            ARScene(
                modifier = Modifier.fillMaxSize(),
                childNodes = childNodes,
                engine = engine,
                view = view,
                cameraNode = cameraNode,
                materialLoader = materialLoader,
                modelLoader = modelLoader,
                collisionSystem = collisionSystem,
                planeRenderer = true,
                onTrackingFailureChanged = {
                    trackingFailureReason.value = it
                },
                onSessionUpdated = { session, updatedFrame ->
                    frame.value = updatedFrame
                },
                sessionConfiguration = { session, config ->  
                    config.depthMode = when(session.isDepthModeSupported(Config.DepthMode.AUTOMATIC)){
                        true -> Config.DepthMode.AUTOMATIC
                        false -> Config.DepthMode.DISABLED

                    }
                    config.lightEstimationMode = Config.LightEstimationMode.ENVIRONMENTAL_HDR
                },
                onGestureListener = rememberOnGestureListener(
                    onSingleTapConfirmed = { mev: MotionEvent, node: Node? ->
                        if(node == null){}
                        val hitTestResult = frame.value?.hitTest(mev.x, mev.y)

                        hitTestResult?.firstOrNull{
                            it.isValid(
                                depthPoint = false,
                                point = false
                            )
                        }?.createAnchorOrNull()?.let{
                            val model = createAnchorNode(
                                engine = engine,
                                modelLoader = modelLoader,
                                modelInstance = modelInstance,
                                materialLoader = materialLoader,
                                anchor = it,
                                model = "models/diabel.glb"
                            )
                            childNodes += model
                        }
                    }
                )
            )



        }

    }

}


fun createAnchorNode(
    engine: Engine,
    modelLoader: ModelLoader,
    modelInstance: MutableList<ModelInstance>,
    materialLoader: MaterialLoader,
    anchor: Anchor,
    model: String
): AnchorNode {
    val anchorNode = AnchorNode(engine = engine, anchor = anchor)
    val modelNode = ModelNode(
        modelInstance = modelInstance.apply {
            if(isEmpty()){
                this += modelLoader.createInstancedModel(model, 10)
            }
        }.removeAt(modelInstance.lastIndex),
        scaleToUnits = 0.2f,
    ).apply {
        isEditable = true
    }

    val boundingBox = CubeNode(
        engine = engine,
        size = modelNode.extents,
        center = modelNode.center,
        materialInstance = materialLoader.createColorInstance(Color.LightGray)

    ).apply {
        isVisible = false
    }
    modelNode.addChildNode(boundingBox)
    anchorNode.addChildNode(modelNode)
    listOf(modelNode, anchorNode).forEach {
        it.onEditingChanged = { isEditing ->
            boundingBox.isVisible = isEditing.isNotEmpty()
        }
    }
    return anchorNode
}
