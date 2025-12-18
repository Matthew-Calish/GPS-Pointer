package com.pstryksoft.gpspointer035.screens

import android.content.Context
import android.util.Log
import android.view.MotionEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.outlined.CompassCalibration
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
import io.github.sceneview.ar.ARScene
import io.github.sceneview.math.Position
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.node.ModelNode
import io.github.sceneview.node.Node

import com.google.android.filament.Engine
import com.google.android.gms.maps.model.LatLng
import com.google.ar.core.Anchor
import com.google.ar.core.Config
import com.google.ar.core.Frame
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState

import com.google.ar.sceneform.rendering.ViewAttachmentManager
import com.pstryksoft.gpspointer035.MainViewModel
import com.pstryksoft.gpspointer035.R
import com.pstryksoft.gpspointer035.database.Geometry
import dev.romainguy.kotlin.math.Float3
import dev.romainguy.kotlin.math.Quaternion
import io.github.sceneview.ar.ARSceneView
import io.github.sceneview.ar.arcore.createAnchorOrNull
import io.github.sceneview.ar.arcore.isValid
import io.github.sceneview.ar.node.AnchorNode
import io.github.sceneview.ar.rememberARCameraNode
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.node.CubeNode

import io.github.sceneview.rememberCollisionSystem
import io.github.sceneview.rememberEngine
import io.github.sceneview.rememberMaterialLoader
import io.github.sceneview.rememberModelLoader
import io.github.sceneview.rememberNode
import io.github.sceneview.rememberNodes
import io.github.sceneview.rememberOnGestureListener
import io.github.sceneview.rememberScene
import io.github.sceneview.rememberView

import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sqrt


@Composable
fun AR_Screen(viewModel: MainViewModel){

    GPSpointer035Theme {

        val ownerView = remember { mutableStateOf<android.view.View?>(null) }

        val context = LocalContext.current


        Surface(
            modifier = Modifier,
            color = MaterialTheme.colorScheme.background
        ) {

            LaunchedEffect(Unit) {
                viewModel.measurementPoints = mutableListOf()
            }


            val origin = remember { mutableStateOf(viewModel.currentLocation) }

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

            val compassNode = rememberNode(engine)
            compassNode.parent = worldNode

            ModelNode(
                modelInstance = getModelInstance(
                    modelPath = "models/compass.glb",
                    modelLoader = modelLoader,
                    pools = modelPools
                ),
                scaleToUnits = 1f
            ).apply {

                rotation = Float3(90f, 180f, 0f)
                position = Position(0f, -1f, 0f)
                isEditable = false
//                isVisible = true
                parent = compassNode
            }


            LaunchedEffect(viewModel.arSessionIsTracking) {

                if(viewModel.arSessionIsTracking){

                    viewModel.rotation = Float3(0f, viewModel.meanAzimuth, 0f)
                    worldNode.rotation = viewModel.rotation!!

                    childNodes += worldNode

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

                        val cameraPose = frame.value!!.camera.pose

                        compassNode.worldPosition = Position(
                            cameraPose.tx(),
                            cameraPose.ty() - 1.0f,
                            cameraPose.tz()
                        )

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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 26.dp, start = 16.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ){

                    //LOCATION

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .background(
                                color = MaterialTheme.colorScheme.background,
                                shape = CircleShape
                            )
                            .clip(CircleShape)
                            .clickable {


                                val poseLocation = cameraNode.pose?.compose(
                                    Pose.makeTranslation(0f, -0.25f, 0f)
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

                                viewModel.measurementPoints.add(poseLocation!!)

                                if (viewModel.measurementPoints.size >= 2) {
                                    val start =
                                        viewModel.measurementPoints[viewModel.measurementPoints.size - 2]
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
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            imageVector = Icons.Filled.LocationOn,
                            tint = Color.LightGray,
                            contentDescription = null)
                    }



                    //ADD POINT

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .background(
                                color = MaterialTheme.colorScheme.background,
                                shape = CircleShape
                            )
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
                                    val start =
                                        viewModel.measurementPoints[viewModel.measurementPoints.size - 2]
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
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            imageVector = Icons.Filled.Add,
                            tint = Color.LightGray,
                            contentDescription = null)
                    }


                    //POINTS FROM GNSS

                    Box(
                        modifier = Modifier
                            .size(70.dp)
                            .background(
                                color = MaterialTheme.colorScheme.background,
                                shape = CircleShape
                            )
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
                                        size = Float3(0.5f, 0.5f, 0.5f),
                                        materialInstance =
                                            when (index) {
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
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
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

                    AnimatedVisibility(
                        visible = viewModel.showInfoAR,
                        enter = fadeIn(tween(800)),
                        exit = fadeOut(tween(800))
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(top = 20.dp)
                                .width(170.dp)
                                .background(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.background
                                )
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {

                                    viewModel.showInfoAR = !viewModel.showInfoAR

                                },
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ){
                            Text(
                                modifier = Modifier
                                    .padding(10.dp),
                                text = "Azimuth: " + String.format("%.2f", viewModel.azimuth),
                                fontSize = 17.sp,
                                color = Color.LightGray
                            )

                            Text(
                                modifier = Modifier
                                    .padding(10.dp),
                                text = "Cam Quat: " + String.format("%.2f", normalize(extractYawDeg(cameraNode.quaternion))),
                                fontSize = 17.sp,
                                color = Color.LightGray
                            )
                        }
                    }
                }


                //KALIBRACJA

                AnimatedVisibility(
                    visible = viewModel.showCalibrationButtons,
                    enter = fadeIn(tween(800)),
                    exit = fadeOut(tween(800))
                ) {

                    var isSceneCalibrationVisible by remember { mutableStateOf(true) }
                    var isCompassCalibrationVisible by remember { mutableStateOf(true) }

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {

                        AnimatedVisibility(
                            visible = isSceneCalibrationVisible,
                            enter = fadeIn(tween(800)),
                            exit = fadeOut(tween(800))
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(bottom = 10.dp)
                                    .width(160.dp)
                                    .background(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.background
                                    )
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {
                                        viewModel.lastCameraQuaternion = normalize(extractYawDeg(cameraNode.quaternion))
                                        isSceneCalibrationVisible = false
                                    },
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ){
                                Text(
                                    modifier = Modifier
                                        .padding(10.dp),
                                    text = "Zorinetuj scenę",
                                    fontSize = 17.sp,
                                    color = colorResource(R.color.teal_200)
                                )
                            }
                        }


                        AnimatedVisibility(
                            visible = isCompassCalibrationVisible,
                            enter = fadeIn(tween(800)),
                            exit = fadeOut(tween(800))
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(bottom = 130.dp)
                                    .width(160.dp)
                                    .background(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.background
                                    )
                                    .clip(RoundedCornerShape(20.dp))
                                    .clickable {

                                        Log.d("CompassDebug", "Azimuth: ${viewModel.meanAzimuth}")
                                        Log.d("CompassDebug", "Camera Rotation: ${cameraNode.rotation.y}")
                                        Log.d("CompassDebug", "Camera Quaternion: ${Math.toDegrees(cameraNode.quaternion.y.toDouble()).toFloat()}")
                                        Log.d("CompassDebug", "CameraYaw: ${viewModel.lastCameraQuaternion}")

                                        val rotationY = viewModel.meanAzimuth + viewModel.lastCameraQuaternion

                                        worldNode.rotation = Float3(0f, rotationY, 0f)
                                        Log.d("CompassDebug", "RotationY: $rotationY")
                                        Log.d("CompassDebug", "Rotation: ${worldNode.rotation}")

                                        compassNode.isVisible = true
                                        isCompassCalibrationVisible = false
                                        viewModel.showCalibrationButtons = false

                                    },
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ){
                                Text(
                                    modifier = Modifier
                                        .padding(10.dp),
                                    text = "Zorientuj kompas",
                                    fontSize = 17.sp,
                                    color = colorResource(R.color.teal_200)
                                )
                            }
                        }

                }


                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Top,
                    horizontalAlignment = Alignment.End
                ) {

                    Box(
                        modifier = Modifier
                            .padding(top = 25.dp, end = 5.dp)
                            .size(45.dp)
                            .background(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.background
                            )
                            .clip(CircleShape)
                            .clickable {
                                viewModel.showInfoAR = !viewModel.showInfoAR
                            },
                        contentAlignment = Alignment.Center
                    ){
                        Icon(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(7.dp),
                            imageVector = Icons.Outlined.Info,
                            tint = Color.LightGray,
                            contentDescription = null

                        )
                    }

                    Box(
                        modifier = Modifier
                            .padding(top = 10.dp, end = 5.dp)
                            .size(45.dp)
                            .background(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.background
                            )
                            .clip(CircleShape)
                            .clickable {
                                viewModel.showCalibrationButtons = !viewModel.showCalibrationButtons
                            },
                        contentAlignment = Alignment.Center
                    ){
                        Icon(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(7.dp),
                            imageVector = Icons.Outlined.CompassCalibration,
                            tint = Color.LightGray,
                            contentDescription = null

                        )
                    }
                }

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

    val startPos = Float3(start.tx(), start.ty(), start.tz())
    val endPos = Float3(end.tx(), end.ty(), end.tz())

    val dir = endPos - startPos
    val distance = distance(startPos, endPos)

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

    createLineNode(
        viewModel,
        node,
        distance,
        modelPools = modelPools,
        modelLoader
    )

    createTextNode(
        viewModel = viewModel,
        parentNode = node,
        distance = distance,
        modelLoader = modelLoader,
        modelPools = modelPools
    )

    return node
}

fun createLineNode(
    viewModel: MainViewModel,
    parentNode: Node,
    distance: Float,
    modelPools: MutableMap<String, MutableList<ModelInstance>>,
    modelLoader: ModelLoader
){

    ModelNode(
        modelInstance = getModelInstance(
            modelPath = viewModel.cylinderModel,
            modelLoader = modelLoader,
            pools = modelPools
        ),
        centerOrigin = Float3(0f, 0f, 0f)
    ).apply {
        rotation = Float3(
            90f,
            0f,
            90f
        )
        scale = Float3(
            0.02f,
            distance/2,
            0.02f,
        )
        parent = parentNode
    }


}

fun createTextNode(
    viewModel: MainViewModel,
    parentNode: Node,
    distance: Float,
    modelLoader: ModelLoader,
    modelPools: MutableMap<String, MutableList<ModelInstance>>,

){


    val text = String.format(Locale.US, "%.2f m", distance)

    val totalWidth = text.sumOf {
        (viewModel.charWidths[it] ?: 0.05f).toDouble()
    }.toFloat()

    var cursorZ = -totalWidth / 2f


    text.forEach { char ->
        val modelPath = modelForChar(char) ?: run {
            cursorZ += viewModel.charWidths[char] ?: 0.03f
            return@forEach
        }

        ModelNode(
            modelInstance = getModelInstance(
                modelPath = modelPath,
                modelLoader = modelLoader,
                pools = modelPools
            )
        ).apply {
            position = Float3(0f, 0.05f, cursorZ)
            rotation = Float3(0f, -90f, 0f)
            scale = Float3(0.07f)
            parent = parentNode
        }

        cursorZ += viewModel.charWidths[char] ?: 0.05f
    }


}

fun modelForChar(c: Char): String? =
    when (c) {
        '0','1','2','3','4','5','6','7','8','9' -> "models/$c.glb"
        '.' -> "models/dot.glb"
        'm' -> "models/m.glb"
        ' ' -> null // tylko odstęp
        else -> null
    }

fun distance(a: Float3, b: Float3): Float =
    sqrt(
        (a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y) + (a.z - b.z) * (a.z - b.z)
    )

fun normalize(angle: Float): Float {
    var a = angle % 360
    if (a > 180) a -= 360
    if (a < -180) a += 360
    return a
}

fun extractYawDeg(rotation: Quaternion): Float {
    val siny = 2f * (rotation.w * rotation.y + rotation.x * rotation.z)
    val cosy = 1f - 2f * (rotation.y * rotation.y + rotation.z * rotation.z)
    return Math.toDegrees(kotlin.math.atan2(siny, cosy).toDouble()).toFloat()
}