package com.pstryksoft.gpspointer035.ar

import android.util.Log
import androidx.compose.ui.graphics.Color
import com.google.android.filament.Engine
import com.google.ar.core.Anchor
import com.google.ar.core.Pose
import com.pstryksoft.gpspointer035.MainViewModel
import dev.romainguy.kotlin.math.Float3
import io.github.sceneview.ar.node.AnchorNode
import io.github.sceneview.loaders.MaterialLoader
import io.github.sceneview.loaders.ModelLoader
import io.github.sceneview.math.Position
import io.github.sceneview.model.ModelInstance
import io.github.sceneview.node.CubeNode
import io.github.sceneview.node.ModelNode
import io.github.sceneview.node.Node
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.sqrt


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

fun createMeasurementNodes(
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

fun createCompassNode(
    compassNode: Node,
    modelLoader: ModelLoader,
    modelPools: MutableMap<String, MutableList<ModelInstance>>,
){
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
        parent = compassNode
    }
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

fun modelForChar(c: Char): String? =
    when (c) {
        '0','1','2','3','4','5','6','7','8','9' -> "models/$c.glb"
        '.' -> "models/dot.glb"
        'm' -> "models/m.glb"
        ' ' -> null // tylko odstęp
        else -> null
    }