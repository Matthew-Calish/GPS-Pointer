package com.pstryksoft.gpspointer035

import android.annotation.SuppressLint
import android.app.LocaleConfig
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.location.OnNmeaMessageListener
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.observe
import dev.romainguy.kotlin.math.Float3
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.rememberCameraPositionState

import com.pstryksoft.gpspointer035.database.GeoFeature
import com.pstryksoft.gpspointer035.database.Geometry
import com.pstryksoft.gpspointer035.database.Geometry.*
import com.pstryksoft.gpspointer035.database.funs.loadFeaturesGeoJson
import com.pstryksoft.gpspointer035.database.funs.loadProjectIds
import com.pstryksoft.gpspointer035.database.funs.loadProjectMeta
import com.pstryksoft.gpspointer035.database.funs.saveFeaturesGeoJson
import com.pstryksoft.gpspointer035.database.funs.saveProjectMeta
import com.pstryksoft.gpspointer035.database.lengthMeters
import com.pstryksoft.gpspointer035.dialogs.AddProjectDialog
import com.pstryksoft.gpspointer035.panels.MapMode
import com.pstryksoft.gpspointer035.screens.AR_Screen
import com.pstryksoft.gpspointer035.screens.DataScreen
import com.pstryksoft.gpspointer035.screens.HomeScreen
import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
import io.github.sceneview.collision.Quaternion
import io.github.sceneview.collision.Vector3
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import kotlin.math.*
import kotlin.math.asin
import kotlin.math.atan2






class MainActivity : ComponentActivity(), SensorEventListener {

    private val mainVM: MainViewModel by viewModels{
        ViewModelProvider.AndroidViewModelFactory.getInstance(application)
    }
    private val permission = arrayOf(
        android.Manifest.permission.ACCESS_COARSE_LOCATION,
        android.Manifest.permission.ACCESS_FINE_LOCATION,)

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

        mainVM.accelerometer?.let { sensor ->
            // Użyj bezpośrednio mainVM.sensorManager zamiast mainVM.getSensorManager()
            mainVM.sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        }

        // Zamiast mainVM.getMagnetometer()?.let { ... } użyj bezpośrednio mainVM.magnetometer
        mainVM.magnetometer?.let { sensor ->
            mainVM.sensorManager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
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

        mainVM.sensorManager.unregisterListener(this)
        Log.d("Sensors", "Sensors unregistered")

    }




    private val gravityMatrix = FloatArray(3)
    private val geomagneticMatrix = FloatArray(3)

    override fun onSensorChanged(event: SensorEvent) {
//        Log.d("AR_HEADING", "Sensor changed")
        // Sprawdzamy, który sensor wysłał dane
        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            // Kopiujemy dane do naszej tablicy gravityMatrix
            System.arraycopy(event.values, 0, gravityMatrix, 0, event.values.size)
        } else if (event.sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
            // Kopiujemy dane do naszej tablicy geomagneticMatrix
            System.arraycopy(event.values, 0, geomagneticMatrix, 0, event.values.size)
        }

        // Wywołujemy funkcję obliczającą orientację
        calculateOrientation()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Możesz logować zmiany dokładności lub ignorować tę metodę
        Log.d("LatLngDebug", "Accuracy changed for ${sensor?.name}: $accuracy")
    }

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

            // Tutaj wywołaj funkcję korygującą scenę
            correctArSceneOrientation(currentHeading)
        }
        else{
            Log.d("AR_HEADING", "Getrotationmatrix blad")
        }
    }


    fun correctArSceneOrientation(currentHeading: Float) {
        // Sprawdzamy, czy kąt korekcyjny jest już ustawiony
        if (mainVM.rotationCorrectionAngle == null) {

            // Zapisujemy azymut (kierunek Północy), gdy AR zaczyna śledzić
            val initialHeading = currentHeading

            // Kąt obrotu, który jest stałą korekcyjną na czas trwania sesji
            // Ten kąt PÓŹNIEJ OBRÓCI punkty z układu geo (+Z=Północ) do układu AR (+Z=Kamera)

//            mainVM.rotationCorrectionAngle = initialHeading

            Log.d("AR Compass", "Initial AR Heading set to: $initialHeading")
        }
        else{
//            Log.d("AR_HEADING", "Blad")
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
                    Log.d("AltitudeLog", altitudeMSL.toString())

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

            val filteredLocations = mainVM.locationList.filter { it.accuracy <= 10 }

            val avgLatitude = filteredLocations.map { it.latitude }.average()
            val avgLongitude = filteredLocations.map { it.longitude }.average()
            val avgAltitude = filteredLocations.map { it.altitude }.average()
            val avgAccuracy = filteredLocations.map { it.accuracy }.average().toFloat()

            mainVM.fileContent = "${avgLatitude};${avgLongitude};${avgAltitude}\n"
            appendTextFileInDocuments(this@MainActivity, mainVM.fileName, mainVM.fileContent)
            mainVM.addMarker(mainVM.currentLocation)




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

    //creating text file with points data
    private fun appendTextFileInDocuments(context: Context, fileName: String, content: String) {
        if (fileName.isEmpty()) {
            Toast.makeText(context, context.getString(R.string.filenameEmpty), Toast.LENGTH_LONG).show()
            return
        }

        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.RELATIVE_PATH
        )

        val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} = ? AND ${MediaStore.Files.FileColumns.RELATIVE_PATH} = ?"
        val selectionArgs = arrayOf("$fileName.txt", "${Environment.DIRECTORY_DOCUMENTS}/")

        val cursor: Cursor? = context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            null
        )

        val uri: Uri? = if (cursor != null && cursor.moveToFirst()) {
            val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID))
            ContentUris.withAppendedId(collection, id)
        } else {
            val contentValues = ContentValues().apply {
                put(MediaStore.Files.FileColumns.DISPLAY_NAME, "$fileName.txt")
                put(MediaStore.Files.FileColumns.MIME_TYPE, "text/plain")
                put(MediaStore.Files.FileColumns.RELATIVE_PATH, Environment.DIRECTORY_DOCUMENTS)
            }
            context.contentResolver.insert(collection, contentValues)
        }

        cursor?.close()

        if (uri != null) {
            mainVM.projectUri = mutableStateOf(uri)
            var outputStream: OutputStream? = null
            try {
                outputStream = context.contentResolver.openOutputStream(uri, "wa")
                if (outputStream != null) {
                    outputStream.write(content.toByteArray())
                    outputStream.flush()
                    Toast.makeText(context, context.getString(R.string.appenSucces), Toast.LENGTH_SHORT).show()
                }
            } catch (e: IOException) {
                e.printStackTrace()
                Toast.makeText(context, context.getString(R.string.appenFail), Toast.LENGTH_SHORT).show()
            } finally {
                outputStream?.close()
            }
        } else {
            Toast.makeText(context,context.getString(R.string.createFail), Toast.LENGTH_SHORT).show()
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


        val rotationAngle = -azimuth

        val rotationQuaternion = Quaternion.axisAngle(Vector3.up(), rotationAngle)
        mainVM.rotation = rotationQuaternion.toEulerAngles()

        mainVM.isWorldNodeOriented = true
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



    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

        val context = applicationContext


        MapsInitializer.initialize(this, MapsInitializer.Renderer.LATEST){}

        //load projects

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





//        mainVM.setupSensors(context = this)



        setContent {

            mainVM.orientationAngles.observe(this) { angles ->

                if (!mainVM.isWorldNodeOriented && mainVM.arSessionIsTracking) {
                    val azimuth = angles[0] // Azymut w stopniach
                    Log.d("LatLngDebug", "Azimuth: $azimuth")
                    orientWorldNode(azimuth)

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
                pagerState.animateScrollToPage(selectedTab)
            }

            LaunchedEffect(pagerState.currentPage){
                selectedTab = pagerState.currentPage
            }


            GPSpointer035Theme {


                if(mainVM.showAddProject){
                    AddProjectDialog(
                        onConfirm = {projectMeta ->
                            mainVM.projectList.add(projectMeta)
                            var succes = false
                            lifecycleScope.launch {
                                succes = saveProjectMeta(context, projectMeta.id, projectMeta.name, projectMeta.author, projectMeta.description, projectMeta.createdAt, projectMeta.modifiedAt, projectMeta.crs, projectMeta.version)
                            }


                            mainVM.showAddProject = false
                                    },
                        onDismiss = {mainVM.showAddProject = false}
                    )
                }





                Column(modifier = Modifier.fillMaxSize()){

                    TabRow(
                        selectedTabIndex = selectedTab,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        tabItems.forEachIndexed { index, tabItem ->
                            Tab(
                                selected = (index == selectedTab),
                                onClick = { selectedTab = index },
                                text = {
                                    Text(
                                        text = tabItem.title,
                                        color = Color.LightGray)
                                },
                                icon = {
                                    Icon(
                                        imageVector =if (selectedTab == index){
                                            tabItem.selectedIcon }
                                        else{
                                            tabItem.unselectedIcon
                                        },
                                        tint = Color.LightGray,
                                        contentDescription = tabItem.title)
                                },

                            )
                        }
                    }
                    when (selectedTab){
                        0 -> {

                            when(mainVM.locationIsReadyAR){
                                true -> {



                                    AR_Screen(viewModel = mainVM)
                                }
                                false -> {}
                            }

                        }

                        1 ->HomeScreen(onClick = {
                            mainVM.fileContent = "${mainVM.currentLocation.latitude};${mainVM.currentLocation.longitude};${mainVM.altitude}\n"

                            cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(mainVM.currentLocation, 18f))


                            //appendTextFileInDocuments(this@MainActivity, mainVM.fileName, mainVM.fileContent)
                            when(mainVM.currentMode){
                                MapMode.POINT -> {
                                    val point = Point(mainVM.currentLocation)
                                    mainVM.addFeature(GeoFeature(mainVM.projectFeaturesMaxId.toString(), point))
                                    mainVM.projectFeaturesMaxId += 1
                                    lifecycleScope.launch {
                                        saveFeaturesGeoJson(context,
                                            mainVM.currentProjectMeta.value?.id ?: UUID.randomUUID().toString(), mainVM.currentFeatures)
                                    }
                                }
                                MapMode.POLYGON -> {
                                    val loc = mainVM.currentLocation
                                    val features = mainVM.currentFeatures
                                    val lastIndex = features.size - 1

                                    // -- helpery --
                                    fun haversineDistance(a: LatLng, b: LatLng): Double {
                                        val R = 6_371_000.0 // meters
                                        val lat1 = Math.toRadians(a.latitude)
                                        val lat2 = Math.toRadians(b.latitude)
                                        val dLat = lat2 - lat1
                                        val dLon = Math.toRadians(b.longitude - a.longitude)
                                        val sinDLat = Math.sin(dLat / 2.0)
                                        val sinDLon = Math.sin(dLon / 2.0)
                                        val aa = sinDLat * sinDLat + Math.cos(lat1) * Math.cos(lat2) * sinDLon * sinDLon
                                        val c = 2.0 * Math.atan2(Math.sqrt(aa), Math.sqrt(1.0 - aa))
                                        return R * c
                                    }

                                    // planar projection around central latitude (good for small/medium polygons)
                                    fun latLonToXY(p: LatLng, lat0Rad: Double): Pair<Double, Double> {
                                        val R = 6_371_000.0
                                        val x = R * Math.toRadians(p.longitude) * Math.cos(lat0Rad)
                                        val y = R * Math.toRadians(p.latitude)
                                        return x to y
                                    }

                                    fun polygonAreaMeters2(ring: List<LatLng>): Double {
                                        if (ring.size < 3) return 0.0
                                        // use equirectangular projection around mean latitude, then shoelace
                                        val lat0Rad = Math.toRadians(ring.map { it.latitude }.average())
                                        val pts = ring.map { latLonToXY(it, lat0Rad) }
                                        var sum = 0.0
                                        for (i in pts.indices) {
                                            val (x1, y1) = pts[i]
                                            val (x2, y2) = pts[(i + 1) % pts.size]
                                            sum += x1 * y2 - x2 * y1
                                        }
                                        return abs(sum) * 0.5
                                    }

                                    fun polygonPerimeterMeters(ring: List<LatLng>): Double {
                                        if (ring.size < 2) return 0.0
                                        var perim = 0.0
                                        for (i in 0 until ring.size - 1) perim += haversineDistance(ring[i], ring[i + 1])
                                        // close the ring (last -> first)
                                        perim += haversineDistance(ring.last(), ring.first())
                                        return perim
                                    }
                                    // -- koniec helperów --

                                    if (lastIndex >= 0 && features[lastIndex].geometry is Geometry.Polygon) {
                                        // dopisz punkt do istniejącego Polygon (używamy outer ring = rings[0])
                                        val lastFeature = features[lastIndex]
                                        val oldRings = (lastFeature.geometry as Geometry.Polygon).rings
                                        val outer = if (oldRings.isNotEmpty()) oldRings[0] else emptyList()
                                        val newOuter = outer.toMutableList().apply { add(loc) }
                                        val newRings = listOf(newOuter) + oldRings.drop(1) // zachowaj inne pierścienie jeśli są
                                        val newFeature = lastFeature.copy(geometry = Polygon(newRings))

                                        // oblicz pole i obwód na podstawie outer ring (jeśli ≥3 wierzchołków)
                                        val area = polygonAreaMeters2(newOuter)
                                        val perimeter = polygonPerimeterMeters(newOuter)

                                        mainVM.currentArea = area
                                        mainVM.currentPerimeter = perimeter

                                        features[lastIndex] = newFeature
                                    } else {
                                        // utwórz nowy Polygon z jednym punktem (kolejne kliknięcia będą dopisywać wierzchołki)
                                        val newId = mainVM.projectFeaturesMaxId.toString()
                                        val polygon =
                                            Polygon(listOf(listOf(loc))) // rings: pierwszy (outer) ring z pojedynczym punktem
                                        features.add(GeoFeature(id = newId, geometry = polygon))
                                        mainVM.projectFeaturesMaxId += 1

                                        // przy jednym wierzchołku pole i obwód to 0
                                        mainVM.currentArea = 0.0
                                        mainVM.currentPerimeter = 0.0
                                    }

                                    lifecycleScope.launch {
                                        saveFeaturesGeoJson(
                                            context,
                                            mainVM.currentProjectMeta.value?.id ?: UUID.randomUUID().toString(),
                                            mainVM.currentFeatures
                                        )
                                    }
                                }

                                MapMode.LINE -> {
                                    val loc = mainVM.currentLocation

                                    val features = mainVM.currentFeatures
                                    val lastIndex = features.size - 1

                                    if (lastIndex >= 0 && features[lastIndex].geometry is Geometry.LineString) {
                                        // dopisz punkt do istniejącego LineString
                                        val lastFeature = features[lastIndex]
                                        val oldCoords = (lastFeature.geometry as Geometry.LineString).coords
                                        val newCoords = oldCoords.toMutableList().apply { add(loc) }
                                        val newFeature = lastFeature.copy(geometry = LineString(newCoords))
                                        mainVM.currentLineLength = (features[lastIndex].geometry as Geometry.LineString).lengthMeters()

                                        features[lastIndex] = newFeature
                                    } else {
                                        // utwórz nowy LineString z jednym punktem (kolejne kliknięcia będą dopisywać)
                                        val newId = mainVM.projectFeaturesMaxId.toString()
                                        val line = LineString(listOf(loc))
                                        features.add(GeoFeature(id = newId, geometry = line))
                                        mainVM.projectFeaturesMaxId += 1
                                    }

                                    lifecycleScope.launch {
                                        saveFeaturesGeoJson(
                                            context,
                                            mainVM.currentProjectMeta.value?.id ?: UUID.randomUUID().toString(),
                                            mainVM.currentFeatures
                                        )
                                    }
                                }

                                MapMode.POLAR -> {
                                    Log.d("Mode", "Polar Mode")

                                    val currentLocation = mainVM.currentLocation
                                    val features = mainVM.currentFeatures
                                    val earthRadiusMeters = 6_371_000.0

                                    fun calculateTargetPoint(
                                        startPoint: LatLng,
                                        distanceMeters: Double,
                                        bearingDegrees: Double
                                    ): LatLng {
                                        val startLatitudeRad = Math.toRadians(startPoint.latitude)
                                        val startLongitudeRad = Math.toRadians(startPoint.longitude)
                                        val bearingRad = Math.toRadians(bearingDegrees)
                                        val angularDistance = distanceMeters / earthRadiusMeters

                                        val targetLatitudeRad = asin(
                                            sin(startLatitudeRad) * cos(angularDistance) +
                                                    cos(startLatitudeRad) * sin(angularDistance) * cos(bearingRad)
                                        )

                                        val longitudeDelta = atan2(
                                            sin(bearingRad) * sin(angularDistance) * cos(startLatitudeRad),
                                            cos(angularDistance) -
                                                    sin(startLatitudeRad) * sin(targetLatitudeRad)
                                        )

                                        val targetLongitudeRad = startLongitudeRad + longitudeDelta

                                        return LatLng(
                                            Math.toDegrees(targetLatitudeRad),
                                            Math.toDegrees(targetLongitudeRad)
                                        )
                                    }





                                        val bearingDegrees = mainVM.angleDegrees
                                        val distanceMeters = mainVM.distanceMeters

                                        val calculatedTargetPoint = calculateTargetPoint(
                                            startPoint = mainVM.basePoint,
                                            distanceMeters = distanceMeters,
                                            bearingDegrees = bearingDegrees
                                        )

                                        mainVM.targetPoint = calculatedTargetPoint

                                        // dodaj linię base -> target
                                        val newFeatureId = mainVM.projectFeaturesMaxId.toString()
                                        val polarLine = LineString(
                                            listOf(mainVM.basePoint, calculatedTargetPoint)
                                        )
                                        val point1 = Point(mainVM.basePoint)
                                        val point2 = Point(calculatedTargetPoint)

                                        features.add(
                                            GeoFeature(
                                                id = newFeatureId,
                                                geometry = polarLine
                                            )
                                        )
                                        mainVM.projectFeaturesMaxId += 1
                                        features.add(
                                            GeoFeature(
                                                id = mainVM.projectFeaturesMaxId.toString(),
                                                point1
                                            )
                                        )
                                    mainVM.projectFeaturesMaxId += 1
                                    features.add(
                                        GeoFeature(
                                            id = mainVM.projectFeaturesMaxId.toString(),
                                            point2
                                        )
                                    )

                                        mainVM.projectFeaturesMaxId += 1
                                        mainVM.currentLineLength = distanceMeters


                                    lifecycleScope.launch {
                                        saveFeaturesGeoJson(
                                            context = context,
                                            projectId = mainVM.currentProjectMeta.value?.id
                                                ?: UUID.randomUUID().toString(),
                                            features = mainVM.currentFeatures
                                        )
                                    }
                                }

                            }


                            mainVM.addMarker(mainVM.currentLocation)
                        },
                        onLongClick = {
                            startLongMeasurement()
                        },
                        onClearClick = {
                            clearMarkers() },
                        onStopClick = {
                            stopLongMeasurement()
                        },
                        cameraPositionState,  mainVM)



                        2-> DataScreen(
                            projects = mainVM.projectList,
                            onAddProject = {
                                mainVM.showAddProject = true
                            },
                            onImportProject = {},
                            onDeleteProject = {},
                            onLoadProject = {project ->
                                mainVM.currentProjectMeta.value = project
                                mainVM.currentFeatures.clear()
                                lifecycleScope.launch {
                                    if (mainVM.currentProjectMeta.value != null){
                                        val features = loadFeaturesGeoJson(context, mainVM.currentProjectMeta.value!!.id )
                                        if(!features.isNullOrEmpty()){
                                            mainVM.currentFeatures =  features as MutableList<GeoFeature>
                                        }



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

data class TabItem(
    val title: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)


