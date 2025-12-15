package com.pstryksoft.gpspointer035.screens

import android.util.Log
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
import io.github.sceneview.ar.ARScene
import io.github.sceneview.math.Position
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.node.ModelNode
import io.github.sceneview.node.Node

import com.google.android.filament.Engine
import com.google.android.filament.gltfio.MaterialProvider
import com.google.android.gms.maps.model.LatLng
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.google.ar.sceneform.rendering.ShapeFactory
import com.pstryksoft.gpspointer035.MainViewModel
import com.pstryksoft.gpspointer035.R
import com.pstryksoft.gpspointer035.database.Geometry
import dev.romainguy.kotlin.math.Float3
import io.github.sceneview.ar.arcore.createAnchorOrNull
import io.github.sceneview.ar.arcore.isValid
import io.github.sceneview.ar.node.AnchorNode
import io.github.sceneview.ar.rememberARCameraNode
import io.github.sceneview.collision.Vector3
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.node.CubeNode
import io.github.sceneview.node.CylinderNode
import io.github.sceneview.node.LightNode
import io.github.sceneview.rememberCollisionSystem
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMainLightNode
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNode
import io.github.sceneview.rememberNodes
import io.github.sceneview.rememberOnGestureListener
import io.github.sceneview.rememberScene
import io.github.sceneview.rememberView
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt


@Composable
fun AR_Screen(viewModel: MainViewModel){

    GPSpointer035Theme {

        Surface(
            modifier = Modifier,
            color = MaterialTheme.colorScheme.background
        ) {
            val context = LocalContext.current

            val origin = remember { mutableStateOf(viewModel.currentLocation) }
//            val origin = remember { mutableStateOf(LatLng(50.019795, 20.007814)) }

            val engine = rememberEngine()
            val scene = rememberScene(engine)

            val modelLoader = rememberModelLoader(engine)
            val materialLoader = rememberMaterialLoader(engine)
            val modelPools = remember {
                mutableMapOf<String, MutableList<ModelInstance>>()
            }

            val cameraNode = rememberARCameraNode(engine)
            val childNodes = rememberNodes()

            val view = rememberView(engine)
            val collisionSystem = rememberCollisionSystem(view)
            val sessionState = remember { mutableStateOf<Session?>(null) }


            val trackingFailureReason = remember {
                mutableStateOf<TrackingFailureReason?>(null)
            }

            val frame = remember {
                mutableStateOf<Frame?>(null)
            }

            val worldNode = rememberNode(engine)

            worldNode.position = Float3(0f, 0f, 0f)

            worldNode.isPositionEditable = true
            worldNode.isRotationEditable = true
            worldNode.isScaleEditable = true


            LaunchedEffect(viewModel.arSessionIsTracking) {

                if(viewModel.arSessionIsTracking){

                    childNodes += worldNode
                    viewModel.rotation = Float3(0f, viewModel.meanAzimuth, 0f)

                    Log.d("LatLngDebug", "WorldNode oriented")
                    Log.d("LatLngDebug", "Correction: ${viewModel.rotation!!}")
                    Log.d("LatLngDebug", "Rotation before correction "+worldNode.worldRotation.toString())

                    worldNode.rotation = viewModel.rotation!!

                    Log.d("LatLngDebug", "Rotation after correction "+worldNode.worldRotation.toString())

                }
            }


            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter
            ){

                ARScene(
                    modifier = Modifier.fillMaxSize(),
                    childNodes = childNodes,
                    engine = engine,
                    scene = scene,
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
//                        orientation.value = frame.value?.camera?.displayOrientedPose
//                        Log.d("Orientation", orientation.value.toString())

                        sessionState.value = session

                        viewModel.arSessionIsTracking = updatedFrame.camera.trackingState == TrackingState.TRACKING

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
                                    viewModel = viewModel,
                                    engine = engine,
                                    modelLoader = modelLoader,
                                    modelPools = modelPools,
                                    materialLoader = materialLoader,
                                    anchor = it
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
                                            viewModel = viewModel,
                                            engine = engine,
                                            modelLoader = modelLoader,
                                            modelPools = modelPools,
                                            materialLoader = materialLoader,
                                            anchor = it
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
                                            viewModel = viewModel,
                                            engine = engine,
                                            modelLoader = modelLoader,
                                            modelPools = modelPools,
                                            materialLoader = materialLoader,
                                            anchor = it
                                        )
                                        childNodes += node
                                    }
                                }

                                viewModel.measurementPoints.add(poseInFront!!)

                                if (viewModel.measurementPoints.size >= 2) {
                                    val start = viewModel.measurementPoints[viewModel.measurementPoints.size - 2]
                                    val end = viewModel.measurementPoints.last()

                                    childNodes += createMeasurement(
                                        viewModel = viewModel,
                                        engine = engine,
                                        modelPools = modelPools,
                                        modelLoader = modelLoader,
                                        start = start,
                                        end = end
                                    )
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

                                val offset = 4f

                                val directions = listOf(
                                    Position(0f, 0f, -offset),
                                    Position(0f, 0f, offset),
                                    Position(offset, 0f, 0f),
                                    Position(-offset, 0f, 0f)
                                )

                                directions.forEachIndexed { index, pose ->

                                    val cube = CubeNode(
                                        engine = engine,
                                        size = Float3(0.5f,0.5f,0.5f),
                                        materialInstance =
                                            when(index){
                                                0 -> {
                                                    materialLoader.createColorInstance(Color.Red)
                                                }
                                                else -> {
                                                    materialLoader.createColorInstance(Color.Green)
                                                }
                                            }

                                    ).apply {
                                        parent = worldNode
                                        position = pose

                                    }

                                    worldNode.addChildNode(cube)
                                }

                                Log.d("LatLngDebug", "Features: ${viewModel.currentFeatures}")
                                viewModel.currentFeatures.forEachIndexed { index, feature ->

                                    val geometry = feature.geometry as Geometry.Point
                                    Log.d("LatLngDebug", "Point: ${geometry.coord}")

                                    val pose = latLngToPose(origin.value, geometry.coord)

                                    val anchor = sessionState.value?.createAnchor(pose)

                                    anchor?.let {
                                        val node = createAnchorNode(
                                            viewModel = viewModel,
                                            engine = engine,
                                            modelLoader = modelLoader,
                                            modelPools = modelPools,
                                            materialLoader = materialLoader,
                                            anchor = it
                                        )
//                                        childNodes += node
                                        worldNode.addChildNode(node)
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

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Top,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier
                            .padding(top = 20.dp)
                            .width(160.dp)
                            .background(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.background),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ){
                        Text(
                            modifier = Modifier
                                .padding(10.dp),
                            text = "Azimuth: " + String.format("%.2f", viewModel.azimuth),
                            fontSize = 17.sp,
                            color = Color.LightGray)
                    }
                }

//                Column(
//                    modifier = Modifier.fillMaxSize(),
//                    verticalArrangement = Arrangement.Bottom,
//                    horizontalAlignment = Alignment.CenterHorizontally
//                ) {
//                    Row(
//                        modifier = Modifier
//                            .padding(bottom = 110.dp)
//                            .width(120.dp)
//                            .background(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.background)
//                            .clip(RoundedCornerShape(20.dp))
//                            .clickable {
//
////                                viewModel.rotationQuaternion = dev.romainguy.kotlin.math.Quaternion.fromAxisAngle(Float3(0f, 1f, 0f), -viewModel.azimuth)
//                                viewModel.rotation = Float3(0f, viewModel.meanAzimuth, 0f)
//                                viewModel.isAzimuthReady = true
//                            },
//                        verticalAlignment = Alignment.CenterVertically,
//                        horizontalArrangement = Arrangement.Center
//                    ){
//                        Text(
//                            modifier = Modifier
//                                .padding(10.dp),
//                            text = when(viewModel.isWorldNodeOriented){
//                                true -> {
//                                    "Zorientowano"
//                                }
//                                false -> {
//                                    "Zorientuj scenę"
//                                }
//                            },
//                            fontSize = 12.sp,
//                            color = colorResource(R.color.teal_200))
//                    }
//                }

            }
        }
    }
}


fun createAnchorNode(
    viewModel: MainViewModel,
    engine: Engine,
    modelLoader: ModelLoader,
    modelPools: MutableMap<String, MutableList<ModelInstance>>,
    materialLoader: MaterialLoader,
    anchor: Anchor
): AnchorNode {

    val anchorNode = AnchorNode(engine = engine, anchor = anchor)
    val modelNode = ModelNode(
        modelInstance = getModelInstance(
            modelPath = viewModel.defaultModel,
            modelLoader = modelLoader,
            pools = modelPools
        ),
        scaleToUnits = 0.3f,
    ).apply {
        isEditable = true
    }

    val boundingBox = CubeNode(
        engine = engine,
        size = modelNode.extents,
        center = modelNode.center,
        materialInstance = materialLoader.createColorInstance(
            color = Color.White,
            roughness = 1.0f,     // MAT
            reflectance = 0.0f    // zero odbić
        )

    ).apply {
        isVisible = false
    }

    modelNode.addChildNode(boundingBox)
    anchorNode.addChildNode(modelNode)


    return anchorNode
}

fun getModelInstance(
    modelPath: String,
    modelLoader: ModelLoader,
    pools: MutableMap<String, MutableList<ModelInstance>>,
    poolSize: Int = 100
): ModelInstance {

    val pool = pools.getOrPut(modelPath) {
        modelLoader.createInstancedModel(modelPath, poolSize).toMutableList()
    }

    return pool.removeAt(pool.lastIndex)
}


fun latLngToPose(origin: LatLng, target: LatLng): Pose {

    Log.d("LatLngDebug", "Origin: $origin, Target: $target")

    val dLat = Math.toRadians(target.latitude - origin.latitude)
    val dLon = Math.toRadians(target.longitude - origin.longitude)

    Log.d("LatLngDebug", "dLat: $dLat, dLon: $dLon")

    val earth = 6378137.0

    val x = dLon * earth * cos(Math.toRadians(origin.latitude))
    val z = dLat * earth



//    val (rx, rz) = rotateByBearing(x.toFloat(), z.toFloat(), -rotationCorrectionAngle)

//    Log.d("LatLngDebug", "x: $x, y: 0, z: $z")

    return Pose(floatArrayOf(x.toFloat(), 0f, -z.toFloat()), floatArrayOf(0f,0f,0f,0f))

//    return Pose(floatArrayOf(rx, 0f, rz), floatArrayOf(0f,0f,0f,0f))
}

fun createMeasurement(
    viewModel: MainViewModel,
    engine: Engine,
    modelPools: MutableMap<String, MutableList<ModelInstance>>,
    modelLoader: ModelLoader,
    start: Pose,
    end: Pose): Node {

    val lineNode = createLineNode(
        viewModel,
        engine,
        modelPools = modelPools,
        modelLoader,
        start,
        end
    )

    return lineNode

//    val distance = distanceBetween(start, end)
//    val label = String.format("%.2f m", distance)
//
//    val textNode = createTextNode(context, label, lineNode.worldPosition)
//    childNodes += textNode
}

fun createLineNode(
    viewModel: MainViewModel,
    engine: Engine,
    modelPools: MutableMap<String, MutableList<ModelInstance>>,
    modelLoader: ModelLoader,
    start: Pose,
    end: Pose
): Node {

    val startPos = Float3(start.tx(), start.ty(), start.tz())
    val endPos = Float3(end.tx(), end.ty(), end.tz())

    val dir = endPos - startPos
    val length = distance(startPos, endPos)

    val center = (startPos + endPos) * 0.5f

    val node = Node(engine)
    node.worldPosition = center

    val yaw = atan2(dir.x, dir.z)
    val pitch = -atan2(dir.y, sqrt(dir.x * dir.x + dir.z * dir.z))

    val yawDeg = Math.toDegrees(yaw.toDouble()).toFloat()
    val pitchDeg = Math.toDegrees(pitch.toDouble()).toFloat()

    // Obrót w stronę drugiego punktu
    node.worldRotation = Float3(
        pitchDeg,
        yawDeg,
        0f
    )

    Log.d("RotationDebug", node.worldRotation.toString())

    ModelNode(
        modelInstance = getModelInstance(
            modelPath = viewModel.cylinderModel,
            modelLoader = modelLoader,
            pools = modelPools
        ),
        centerOrigin = Float3(0f, 0f, 0f)
    ).apply {
        scale = Float3(
            0.1f,
            0.1f,
            length / 2f
        )
        parent = node
    }

    return node
}

fun distance(a: Float3, b: Float3): Float =
    sqrt(
        (a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z)
    )
