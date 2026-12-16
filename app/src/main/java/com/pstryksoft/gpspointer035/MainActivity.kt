package com.pstryksoft.gpspointer035

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.SensorManager
import android.location.LocationManager
import android.location.OnNmeaMessageListener
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.CAMERA
    )

    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO
    )



    private var longMeasurementJob: Job? = null


    private fun hasLocationPermissions(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasFineLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasCameraPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onResume() {
        super.onResume()

        val granted = hasLocationPermissions(this)
        mainVM.hasLocationPermission = granted
        mainVM.hasCameraPermission = hasCameraPermission(this)
        if (granted) {
            mainVM.locationRequired = true
            startLocationUpdates()
            if (hasFineLocationPermission(this)) {
                mainVM.startTrackingSatellites(this)
            }
        }
    }

    override fun onPause() {
        super.onPause()

        if (mainVM.isFusedLocationInitialized) {
            mainVM.locationCallback.let {
                mainVM.fusedLocationProviderClient.removeLocationUpdates(it)
            }
        }
        mainVM.stopTrackingSatellites()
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
        if (!hasLocationPermissions(this) || !mainVM.isFusedLocationInitialized) return

        mainVM.locationCallback.let {
            val locationRequest = LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, 100
            )
                .setWaitForAccurateLocation(false)
                .setMinUpdateIntervalMillis(1000)
                .setMaxUpdateDelayMillis(100)
                .build()

            try {
                mainVM.fusedLocationProviderClient.requestLocationUpdates(
                    locationRequest,
                    it,
                    Looper.getMainLooper()
                )
            } catch (e: SecurityException) {
                Log.w("Location", "Missing location permission in startLocationUpdates", e)
            }
        }
    }

    @SuppressLint("ServiceCast", "MissingPermission")
    @Composable
    fun LocationPermissionEffects(
        context: Context,
        onRequestPermissions: () -> Unit
    ) {
        LaunchedEffect(Unit) {
            val granted = hasLocationPermissions(context)
            mainVM.hasLocationPermission = granted
            if (granted) {
                mainVM.locationRequired = true
                startLocationUpdates()
                if (hasFineLocationPermission(context)) {
                    mainVM.startTrackingSatellites(context)
                }
            } else {
                onRequestPermissions()
            }
        }

        val myLocationManager = remember { getSystemService(LOCATION_SERVICE) as LocationManager }

        DisposableEffect(mainVM.hasLocationPermission) {
            val nmeaListener = OnNmeaMessageListener { message, _ ->
                if (message.startsWith("\$GPGGA")) {
                    val tokens = message.split(",")
                    if (tokens.size > 11) {
                        val altitudeEllipsoidal = tokens[9].toDoubleOrNull() ?: return@OnNmeaMessageListener
                        val geoidHeight = tokens[11].toDoubleOrNull() ?: return@OnNmeaMessageListener
                        val altitudeMSL = altitudeEllipsoidal - geoidHeight
                        // mainVM.altitude = altitudeMSL
                    }
                }
            }

            var registered = false
            if (mainVM.hasLocationPermission && hasFineLocationPermission(context)) {
                try {
                    myLocationManager.addNmeaListener(nmeaListener, null)
                    registered = true
                } catch (e: SecurityException) {
                    Log.w("NMEA", "Cannot register NMEA listener without fine location permission", e)
                }
            }

            onDispose {
                if (registered) {
                    myLocationManager.removeNmeaListener(nmeaListener)
                }
            }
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
        mainVM.fusedLocationProviderClient = LocationServices.getFusedLocationProviderClient(this)
        mainVM.hasLocationPermission = hasLocationPermissions(this)
        mainVM.hasCameraPermission = hasCameraPermission(this)

        //load projects

        loadProjects(context)
//        mainVM.setupSensors(context = this)



        setContent {

            mainVM.orientationAngles.observe(this) { eulerAngles ->

                mainVM.azimuth = eulerAngles[0]

                if (mainVM.lastAzimuths.size >= 10) {
                    mainVM.lastAzimuths.removeFirst()
                }

                mainVM.lastAzimuths.add(mainVM.azimuth)

                mainVM.meanAzimuth = mainVM.lastAzimuths.average().toFloat()

            }

            val configuration = LocalConfiguration.current
            val screenWidth = configuration.screenWidthDp
            val screenHeight = configuration.screenHeightDp

            val pagerState = rememberPagerState(initialPage = 1) { 2 }
            var selectedTab by remember{ mutableIntStateOf(pagerState.currentPage) }


            val savedWords by mainVM.getWords(this).collectAsState(initial = emptyList())
            val context = LocalContext.current

            val launchMultiplePermissions = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) {
                val isGranted = hasLocationPermissions(context)
                mainVM.hasLocationPermission = isGranted
                mainVM.hasCameraPermission = hasCameraPermission(context)
                if (isGranted) {
                    mainVM.locationRequired = true
                    startLocationUpdates()
                    if (hasFineLocationPermission(context)) {
                        mainVM.startTrackingSatellites(context)
                    }
                    Toast.makeText(context, context.getString(R.string.PermisGranted), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.PermisDenied), Toast.LENGTH_SHORT).show()
                }
            }

            val cameraPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                mainVM.hasCameraPermission = isGranted || hasCameraPermission(context)
            }

            LocationPermissionEffects(
                context = this@MainActivity,
                onRequestPermissions = { launchMultiplePermissions.launch(permission) }
            )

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
                                if (!mainVM.hasLocationPermission) {
                                    LocationPermissionRequiredScreen(
                                        onRequestPermission = { launchMultiplePermissions.launch(permission) },
                                        onOpenSettings = {
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", packageName, null)
                                            )
                                            startActivity(intent)
                                        }
                                    )
                                } else if (!mainVM.hasCameraPermission) {
                                    CameraPermissionRequiredScreen(
                                        onRequestPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                        onOpenSettings = {
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", packageName, null)
                                            )
                                            startActivity(intent)
                                        }
                                    )
                                } else if (mainVM.locationIsReadyAR) {
                                    AR_Screen(viewModel = mainVM)
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize().padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Waiting for accurate GNSS fix (< 40 m)...",
                                            color = Color.LightGray,
                                            fontSize = 16.sp,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }

                            1 -> {
                                if (!mainVM.hasLocationPermission) {
                                    LocationPermissionRequiredScreen(
                                        onRequestPermission = { launchMultiplePermissions.launch(permission) },
                                        onOpenSettings = {
                                            val intent = Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.fromParts("package", packageName, null)
                                            )
                                            startActivity(intent)
                                        }
                                    )
                                } else {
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
                                }
                            }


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

@Composable
fun LocationPermissionRequiredScreen(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = colorResource(R.color.background_light)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = Color.LightGray,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Location Permission Required",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Grant fine location permission to load the map, monitor GNSS satellites, and perform field measurements.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Grant Location Permission")
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onOpenSettings) {
                    Text(text = "Open App Settings", color = Color.LightGray)
                }
            }
        }
    }
}

@Composable
fun CameraPermissionRequiredScreen(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = colorResource(R.color.background_light)
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = Color.LightGray,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Camera Permission Required",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Grant camera permission to initialize the Augmented Reality surveying scene.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.LightGray,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "Grant Camera Permission")
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onOpenSettings) {
                    Text(text = "Open App Settings", color = Color.LightGray)
                }
            }
        }
    }
}


