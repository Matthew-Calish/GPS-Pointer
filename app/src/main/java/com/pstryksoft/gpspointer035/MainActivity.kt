package com.pstryksoft.gpspointer035

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.SensorManager
import android.location.LocationManager
import android.location.OnNmeaMessageListener
import android.os.Bundle
import android.os.Environment
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import dev.romainguy.kotlin.math.Float3
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.rememberCameraPositionState
import com.pstryksoft.gpspointer035.database.GeoFeature
import com.pstryksoft.gpspointer035.database.funs.deleteProject
import com.pstryksoft.gpspointer035.database.funs.loadFeaturesGeoJson
import com.pstryksoft.gpspointer035.database.funs.loadProjectIds
import com.pstryksoft.gpspointer035.database.funs.loadProjectMeta
import com.pstryksoft.gpspointer035.database.funs.saveProjectMeta
import com.pstryksoft.gpspointer035.dialogs.AddProjectDialog
import com.pstryksoft.gpspointer035.exportManager.exportProjectToShapefiles
import com.pstryksoft.gpspointer035.screens.AR_Screen
import com.pstryksoft.gpspointer035.screens.DataScreen
import com.pstryksoft.gpspointer035.screens.HomeScreen
import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
import io.github.sceneview.collision.Quaternion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.asin
import kotlin.math.atan2






class MainActivity : ComponentActivity() {

    private val mainVM: MainViewModel by viewModels{
        ViewModelProvider.AndroidViewModelFactory.getInstance(application)
    }
    private val permission = arrayOf(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION,)

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO
    )



    private var longMeasurementJob: Job? = null


    override fun onResume() {
        super.onResume()

        if (mainVM.locationRequired){
            startLocationUpdates()
            mainVM.startTrackingSatellites(this)
        }


    }

    override fun onPause() {
        super.onPause()
//        mainVM.locationCallback.let {
//            mainVM.fusedLocationProviderClient.removeLocationUpdates(it)
//        }

        mainVM.locationCallback.let {
            mainVM.fusedLocationProviderClient.removeLocationUpdates(it)
        }

    }




    private val gravityMatrix = FloatArray(3)
    private val geomagneticMatrix = FloatArray(3)





    private var currentHeading = 0f // Zapisany aktualny kąt azymutu

    private fun calculateOrientation() {

        val R = FloatArray(9) // Macierz rotacji
        val I = FloatArray(9) // Macierz inklinacji (niewykorzystana, ale wymagana)

        // 1. Oblicz macierz rotacji na podstawie danych z sensorów

        val success = SensorManager.getRotationMatrix(
            R, // Macierz wyjściowa
            I, // Macierz inklinacji (może być null, ale lepiej podać tablicę)
            gravityMatrix,
            geomagneticMatrix
        )

        if (success) {

            val orientationAngles = FloatArray(3)

            // 2. Przekształć macierz rotacji na kąty Eulera (radiany)
            SensorManager.getOrientation(R, orientationAngles)

            // orientationAngles[0] to azymut (Yaw) w radianach
            // orientationAngles[1] to pitch (przechył)
            // orientationAngles[2] to roll (toczenie)

            // Przekształć azymut na stopnie
            val radians = orientationAngles[0]
            var degrees = Math.toDegrees(radians.toDouble()).toFloat()

            // Zmień zakres z (-180, 180) na (0, 360), gdzie 0 to Północ
            if (degrees < 0) {
                degrees += 360
            }

            // Zapisz azymut (heading), np. 0 to Północ, 90 to Wschód
            currentHeading = degrees

        }
        else{
            Log.d("AR_HEADING", "Getrotationmatrix blad")
        }
    }


    @SuppressLint("MissingPermission")
    private fun startLocationUpdates() {
        mainVM.locationCallback.let {
            val locationRequest = LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, 100
            )
                .setWaitForAccurateLocation(false)
                .setMinUpdateIntervalMillis(1000)
                .setMaxUpdateDelayMillis(100)
                .build()

            mainVM.fusedLocationProviderClient.requestLocationUpdates(
                locationRequest,
                it,
                Looper.getMainLooper()
            )
        }
    }

    @SuppressLint("ServiceCast")
    @Composable
    fun Location(context: Context) {
        val launchMultiplePermissions = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()){
                permissionMaps ->
            val areGranted = permissionMaps.values.reduce {acc, next -> acc && next}
            if(areGranted){
                mainVM.locationRequired = true
                startLocationUpdates()

                Toast.makeText(context, context.getString(R.string.PermisGranted) , Toast.LENGTH_SHORT).show()
            }
            else{
                Toast.makeText(context, context.getString(R.string.PermisDenied), Toast.LENGTH_SHORT).show()
            }
        }

        LaunchedEffect(Unit) {
            if (permission.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }){
                //get location
                startLocationUpdates()
                //altitudeMsl()
            }
            else{
                launchMultiplePermissions.launch(permission)
            }
        }
        //altitude
        val myLocationManager = getSystemService(LOCATION_SERVICE) as LocationManager


        LaunchedEffect(Unit) {
            val nmeaListener = OnNmeaMessageListener { message, timestamp ->
                if (message.startsWith("\$GPGGA")) {
                    val tokens = message.split(",")
                    val altitudeEllipsoidal = tokens[9].toDoubleOrNull() ?: return@OnNmeaMessageListener
                    val geoidHeight = tokens[11].toDoubleOrNull() ?: return@OnNmeaMessageListener

                    val altitudeMSL = altitudeEllipsoidal - geoidHeight


                    //mainVM.altitude = altitudeMSL
                }
            }

            myLocationManager.addNmeaListener(nmeaListener, null)

        }


    }


    private fun startLongMeasurement() {
        mainVM.locationList.clear() // Wyczyszczenie poprzednich danych
        mainVM.isLongMesOn = true
        longMeasurementJob?.cancel()

        longMeasurementJob = scope.launch {
            while (isActive && mainVM.isLongMesOn) {
                delay(1000)
                mainVM.timeSeconds += 1
                if (mainVM.timeSeconds == 60) {
                    mainVM.timeSeconds = 0
                    mainVM.timeMinutes += 1
                }
                if (mainVM.timeMinutes == 60) {
                    mainVM.timeMinutes = 0
                    mainVM.timeHour += 1
                }
            }
        }
    }

    private fun stopLongMeasurement(){

        mainVM.timeMinutes = 0
        mainVM.timeSeconds = 0
        mainVM.timeHour = 0
        mainVM.longMesAccuracy = 0f

        if (mainVM.locationList.isNotEmpty()) {

            val filteredLocations = mainVM.locationList.filter { it.accuracy <= 15 }


            if (filteredLocations.isEmpty()){
                Toast.makeText(this@MainActivity, this.getString(R.string.longMesError), Toast.LENGTH_SHORT).show()
                longMeasurementJob?.cancel()
                return
            }

            val avgLatitude = filteredLocations.map { it.latitude }.average()
            val avgLongitude = filteredLocations.map { it.longitude }.average()
            val avgAltitude = filteredLocations.map { it.altitude }.average()
            val avgAccuracy = filteredLocations.map { it.accuracy }.average().toFloat()

            mainVM.longMeasuredLocation = LatLng(avgLatitude, avgLongitude)




//            mainVM.fileContent = "${avgLatitude};${avgLongitude};${avgAltitude}\n"
//            appendTextFileInDocuments(this@MainActivity, mainVM.fileName, mainVM.fileContent)
//            mainVM.addMarker(mainVM.currentLocation)




            //onResult(LatLng(avgLatitude, avgLongitude), avgAltitude, avgAccuracy)
        } else {
            Toast.makeText(this@MainActivity, this.getString(R.string.longMesError), Toast.LENGTH_SHORT).show()
        }
        longMeasurementJob?.cancel()
    }








    @Composable
    fun StartLocationTracking(viewModel: MainViewModel, context: Context) {
        LaunchedEffect(Unit) {
            viewModel.startTrackingSatellites(context)
        }
    }


    private fun clearMarkers(){
        mainVM.clearMarkers()
        Toast.makeText(this@MainActivity, R.string.markerClr, Toast.LENGTH_SHORT).show()
    }

    private fun orientWorldNode(azimuth: Float) {
        // Azymut to kąt od północy. Chcemy obrócić nasz świat wirtualny,
        // aby jego oś -Z (kierunek "do przodu") wskazywała północ.
        // Domyślnie oś -Z sceny wskazuje kierunek, w którym patrzyła kamera na starcie.
        // Obrót wykonujemy wokół osi Y (oś pionowa, "w górę").



        val angleRad = Math.toRadians(-azimuth.toDouble()).toFloat()

        mainVM.rotationQuaternion = dev.romainguy.kotlin.math.Quaternion.fromAxisAngle(Float3(0f, 1f, 0f), -azimuth)


//        mainVM.rotation = rotationQuaternion.toEulerAngles()

        mainVM.isAzimuthReady = true
    }

    fun Quaternion.toEulerAngles(): Float3 {
        // Konwersja quaternion -> Euler (radiany)
        val ysqr = y * y

        // roll (X)
        val t0 = 2f * (w * x + y * z)
        val t1 = 1f - 2f * (x * x + ysqr)
        val roll = atan2(t0, t1)

        // pitch (Y)
        var t2 = 2f * (w * y - z * x)
        t2 = t2.coerceIn(-1f, 1f)
        val pitch = asin(t2)

        // yaw (Z)
        val t3 = 2f * (w * z + x * y)
        val t4 = 1f - 2f * (ysqr + z * z)
        val yaw = atan2(t3, t4)

        return Float3(roll, pitch, yaw)
    }
    fun loadProjects(context: Context) {
        mainVM.projectIDsToLoad.clear()
        mainVM.projectList.clear()

        val projectsDir = File(this.filesDir, "projects")
        val ids = loadProjectIds(projectsDir)
        if (ids.isNotEmpty()){
            mainVM.projectIDsToLoad =  ids as MutableList<String>
            lifecycleScope.launch {
                mainVM.projectIDsToLoad.forEach { id->
                    loadProjectMeta(context, id)?.let { meta ->
                        mainVM.projectList.add(meta)
                    }

                }
            }
        }

    }







    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        val context = applicationContext


        MapsInitializer.initialize(this, MapsInitializer.Renderer.LATEST){}

        //load projects

        loadProjects(context)
//        mainVM.setupSensors(context = this)



        setContent {

            var azimuthCounter = 0

            mainVM.orientationAngles.observe(this) { angles ->

                val azimuth = angles[0] // Azymut w stopniach

                azimuthCounter += 1

                if(azimuthCounter == 70){

                    mainVM.azimuth = azimuth

                    if(mainVM.lastAzimuths.size < 5){
                        mainVM.lastAzimuths.add(azimuth)
                    }else{
                        mainVM.lastAzimuths.removeAt(0)
                        mainVM.lastAzimuths.add(azimuth)
                    }

                    var sum = 0f
                    for(a in mainVM.lastAzimuths){
                        sum += a
                    }
                    mainVM.meanAzimuth = sum/mainVM.lastAzimuths.size

                    azimuthCounter = 0

                }

            }

            val configuration = LocalConfiguration.current
            val screenWidth = configuration.screenWidthDp
            val screenHeight = configuration.screenHeightDp

            val pagerState = rememberPagerState(initialPage = 1) { 2 }
            var selectedTab by remember{ mutableIntStateOf(pagerState.currentPage) }


            val savedWords by mainVM.getWords(this).collectAsState(initial = emptyList())
            val context = LocalContext.current




            mainVM.fusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(this)
            Location(this@MainActivity)
            StartLocationTracking(viewModel = mainVM, context = this)

            val cameraPositionState = rememberCameraPositionState{
                position = CameraPosition.fromLatLngZoom(mainVM.currentLocation, 20f)
            }

            val tabItems = listOf(
                TabItem(
                    title = "AR",
                    selectedIcon = Icons.Filled.CameraAlt,
                    unselectedIcon = Icons.Outlined.CameraAlt
                ),
                TabItem(
                    title = "Measure",
                    selectedIcon = Icons.Filled.LocationOn,
                    unselectedIcon = Icons.Outlined.LocationOn
                ),
                TabItem(
                    title = "Data",
                    selectedIcon = Icons.Filled.Menu,
                    unselectedIcon = Icons.Outlined.Menu
                )
            )
            LaunchedEffect(selectedTab){
                enableEdgeToEdge()
                pagerState.animateScrollToPage(selectedTab)
            }

            LaunchedEffect(pagerState.currentPage){
                selectedTab = pagerState.currentPage
            }
            GPSpointer035Theme {
                Surface(
                    color = colorResource(R.color.background_dark)
                ) {


                    if (mainVM.showAddProject) {
                        AddProjectDialog(
                            onConfirm = { projectMeta ->
                                mainVM.projectList.add(projectMeta)
                                var succes = false
                                lifecycleScope.launch {
                                    succes = saveProjectMeta(
                                        context,
                                        projectMeta.id,
                                        projectMeta.name,
                                        projectMeta.author,
                                        projectMeta.description,
                                        projectMeta.createdAt,
                                        projectMeta.modifiedAt,
                                        projectMeta.crs,
                                        projectMeta.version
                                    )
                                }


                                mainVM.showAddProject = false
                            },
                            onDismiss = { mainVM.showAddProject = false }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .systemBarsPadding()
                    )
                    {

                        TabRow(
                            selectedTabIndex = selectedTab,
                            modifier = Modifier,
                            containerColor = colorResource(R.color.background_light),
                            indicator = { tabPositions ->
                                TabRowDefaults.Indicator(
                                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                    color = Color.LightGray
                                )
                            }
                        ) {
                            tabItems.forEachIndexed { index, tabItem ->
                                Tab(
                                    selected = (index == selectedTab),
                                    onClick = { selectedTab = index },
                                    text = {
                                        Text(
                                            text = tabItem.title,
                                            color = Color.LightGray
                                        )
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selectedTab == index) {
                                                tabItem.selectedIcon
                                            } else {
                                                tabItem.unselectedIcon
                                            },
                                            tint = Color.LightGray,
                                            contentDescription = tabItem.title
                                        )
                                    },

                                    )
                            }
                        }
                        when (selectedTab) {
                            0 -> {
                                when (mainVM.locationIsReadyAR) {
                                    true -> {

                                        AR_Screen(viewModel = mainVM)
                                    }

                                    false -> {}
                                }

                            }

                            1 ->
                                HomeScreen(
                                    onClick = {
                                        Toast.makeText(context, "Point added", Toast.LENGTH_SHORT)
                                            .show()
                                        makeMes(
                                            mainVM,
                                            cameraPositionState,
                                            context,
                                            lifecycleScope,
                                            mainVM.currentLocation
                                        )
                                    },
                                    onLongClick = {
                                        Toast.makeText(
                                            context,
                                            "Long mes started",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        startLongMeasurement()
                                    },
                                    onClearClick = {

                                        mainVM.removeFeature()
                                    },
                                    onStopClick = {
                                        stopLongMeasurement()
                                        makeMes(
                                            mainVM,
                                            cameraPositionState,
                                            context,
                                            lifecycleScope,
                                            mainVM.longMeasuredLocation
                                        )
                                    },
                                    cameraPositionState, mainVM
                                )


                            2 -> DataScreen(
                                projects = mainVM.projectList,
                                onAddProject = {
                                    mainVM.showAddProject = true
                                },
                                onImportProject = {},
                                onDeleteProject = { project ->
                                    deleteProject(project.id, context)
                                    loadProjects(context)
                                },
                                onLoadProject = { project ->
                                    mainVM.currentProjectMeta.value = project
                                    mainVM.currentFeatures.clear()
                                    lifecycleScope.launch {
                                        if (mainVM.currentProjectMeta.value != null) {
                                            val features = loadFeaturesGeoJson(
                                                context,
                                                mainVM.currentProjectMeta.value!!.id
                                            )
                                            if (!features.isNullOrEmpty()) {
                                                val mutableFeatures =
                                                    features as MutableList<GeoFeature>
                                                mainVM.currentFeatures =
                                                    mutableStateListOf<GeoFeature>().apply {
                                                        addAll(mutableFeatures)
                                                    }
                                            }
                                        }

                                    }
                                    Toast.makeText(context, "Project loaded", Toast.LENGTH_SHORT)
                                        .show()
                                },
                                onExportProject = { project ->
                                    Log.d("export", "export Start")


                                    lifecycleScope.launch {
                                        try {
                                            val features = loadFeaturesGeoJson(context, project.id)
                                            val baseDir =
                                                context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
                                            val exportDir =
                                                File(baseDir, "export/export_${project.name}")
                                            exportDir.mkdirs()

                                            if (!features.isNullOrEmpty()) {
                                                Log.d("export", "features ready")

                                                val suscces = exportProjectToShapefiles(
                                                    context = context,
                                                    projectId = project.id,
                                                    features = features,
                                                    outputDir = exportDir,
                                                    baseName = project.name,
                                                    crs = project.crs
                                                )
                                                if (suscces) {
                                                    Toast.makeText(
                                                        context, "Project exported successfully",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                } else {
                                                    Toast.makeText(
                                                        context, "Project export error",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                                Log.d("export", "features export: $suscces")
                                            } else {
                                                Log.d("export", "features empty")
                                            }
                                        } catch (e: Exception) {
                                            Log.d("export", "error $e")
                                        }


                                    }


                                }

                            )


                        }
                    }

                }
            }
        }
    }
}

data class TabItem(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)


