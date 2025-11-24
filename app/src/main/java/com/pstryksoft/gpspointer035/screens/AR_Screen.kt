package com.pstryksoft.gpspointer035.screens

import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.util.Log
import android.view.MotionEvent
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.filament.Engine
import com.google.android.gms.maps.model.LatLng
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.pstryksoft.gpspointer035.MainViewModel
import com.pstryksoft.gpspointer035.R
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
import kotlin.math.cos
import kotlin.math.sin


@Composable
fun AR_Screen(viewModel: MainViewModel){

    GPSpointer035Theme {

        Surface(
            modifier = Modifier,
            color = MaterialTheme.colorScheme.background
        ) {
//            val origin = remember { mutableStateOf(viewModel.currentLocation) }
            val origin = remember { mutableStateOf(LatLng(20.007688,50.0193)) }

            val engine = rememberEngine()
            val modelLoader = rememberModelLoader(engine)
            val materialLoader = rememberMaterialLoader(engine)
            val cameraNode = rememberARCameraNode(engine)
            val childNodes = rememberNodes()
            val view = rememberView(engine)
            val collisionSystem = rememberCollisionSystem(view)
            val sessionState = remember { mutableStateOf<Session?>(null) }

            val modelInstance = remember {
                mutableListOf<ModelInstance>()
            }

            val trackingFailureReason = remember {
                mutableStateOf<TrackingFailureReason?>(null)
            }

            val frame = remember {
                mutableStateOf<Frame?>(null)
            }
            val orientation = remember { mutableStateOf<Pose?>(null) }


            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter
            ){

                ARScene(
                    modifier = Modifier.fillMaxSize(),
                    childNodes = childNodes,
                    engine = engine,
                    view = view,
                    cameraNode = cameraNode,
                    materialLoader = materialLoader,
                    modelLoader = modelLoader,
                    collisionSystem = collisionSystem,
                    planeRenderer = false,
                    onTrackingFailureChanged = {
                        trackingFailureReason.value = it
                    },
                    onSessionUpdated = { session, updatedFrame ->
                        frame.value = updatedFrame
                        orientation.value = frame.value?.camera?.displayOrientedPose
//                        Log.d("Orientation", orientation.value.toString())

                        sessionState.value = session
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
                                    model = viewModel.defaultModel
                                )
                                childNodes += model
                            }
                        }
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 26.dp, start = 16.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ){
                    //LOCATION

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .background(color = MaterialTheme.colorScheme.background, shape = CircleShape)
                            .clip(CircleShape)
                            .clickable {



                                val poseLocation = cameraNode.pose?.compose(
                                    Pose.makeTranslation(0f, -0.5f, 0f)
                                )

                                if (frame.value?.camera?.trackingState == TrackingState.TRACKING) {

                                    val anchor = sessionState.value?.createAnchor(poseLocation)

                                    anchor?.let {
                                        val node = createAnchorNode(
                                            engine = engine,
                                            modelLoader = modelLoader,
                                            modelInstance = modelInstance,
                                            materialLoader = materialLoader,
                                            anchor = it,
                                            model = viewModel.defaultModel
                                        )
                                        childNodes += node
                                    }
                                }




                            },
                        contentAlignment = Alignment.Center
                    ){
                        Icon(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            imageVector = Icons.Filled.LocationOn,
                            tint = Color.LightGray,
                            contentDescription = null)
                    }



                    //ADD POINT

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .background(color = MaterialTheme.colorScheme.background, shape = CircleShape)
                            .clip(CircleShape)
                            .clickable {

                                val poseInFront = cameraNode.pose?.compose(
                                    Pose.makeTranslation(0f, 0f, -1f)
                                )

                                if (frame.value?.camera?.trackingState == TrackingState.TRACKING) {

                                    val anchor = sessionState.value?.createAnchor(poseInFront)
                                    anchor?.let {
                                        val node = createAnchorNode(
                                            engine = engine,
                                            modelLoader = modelLoader,
                                            modelInstance = modelInstance,
                                            materialLoader = materialLoader,
                                            anchor = it,
                                            model = viewModel.defaultModel
                                        )
                                        childNodes += node
                                    }
                                }


                            },
                        contentAlignment = Alignment.Center
                    ){
                        Icon(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            imageVector = Icons.Filled.Add,
                            tint = Color.LightGray,
                            contentDescription = null)
                    }


                    //POINTS FROM GNSS

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .background(color = MaterialTheme.colorScheme.background, shape = CircleShape)
                            .clip(CircleShape)
                            .clickable {

                                val testPoints = listOf(
                                    LatLng(20.007688,50.01929),
                                    LatLng(20.007688,50.01931)
                                )

                                testPoints.forEachIndexed { index, pointLatLng ->

                                    val bearing = quaternionToYaw(orientation.value?.qx()!!,orientation.value?.qy()!!,orientation.value?.qz()!!,orientation.value?.qw()!!)
                                    Log.d("Orientation", bearing.toString())

                                    val pose = latLngToPose(origin.value, pointLatLng, bearing)

                                    val anchor = sessionState.value?.createAnchor(pose)

                                    anchor?.let {
                                        val node = createAnchorNode(
                                            engine = engine,
                                            modelLoader = modelLoader,
                                            modelInstance = modelInstance,
                                            materialLoader = materialLoader,
                                            anchor = it,
                                            model = viewModel.defaultModel
                                        )
                                        childNodes += node
                                    }
                                }

                            },
                        contentAlignment = Alignment.Center
                    ){
                        Icon(
                            modifier = Modifier.fillMaxSize().padding(16.dp),
                            imageVector = Icons.Filled.Download,
                            tint = Color.LightGray,
                            contentDescription = null)
                    }


                }
            }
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
        scaleToUnits = 0.3f,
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


    return anchorNode
}


fun latLngToPose(origin: LatLng, target: LatLng, bearing: Float): Pose {

    Log.d("LatLngDebug", "Origin: $origin, Target: $target")

    val dLat = Math.toRadians(target.latitude - origin.latitude)
    val dLon = Math.toRadians(target.longitude - origin.longitude)

    Log.d("LatLngDebug", "dLat: $dLat, dLon: $dLon")

    val earth = 6378137.0

    val x = dLon * earth * cos(Math.toRadians(origin.latitude))
    val z = dLat * earth

    val (rx, rz) = rotateByBearing(x.toFloat(), z.toFloat(), bearing)

    Log.d("LatLngDebug", "x: $x, y: 0, z: $z")

    return Pose(floatArrayOf(rx, 0f, rz), floatArrayOf(0f, 0f, 0f, 1f))
}

fun rotateByBearing(x: Float, z: Float, bearing: Float): Pair<Float, Float> {
    val rad = Math.toRadians(bearing.toDouble())
    val rotatedX = (x * cos(rad) - z * sin(rad)).toFloat()
    val rotatedZ = (x * sin(rad) + z * cos(rad)).toFloat()
    return rotatedX to rotatedZ
}

fun quaternionToYaw(qx: Float, qy: Float, qz: Float, qw: Float): Float {
    val t3 = 2.0 * (qw * qz + qx * qy)
    val t4 = 1.0 - 2.0 * (qy * qy + qz * qz)
    val yaw = Math.atan2(t3, t4)
    return Math.toDegrees(yaw).toFloat()
}

