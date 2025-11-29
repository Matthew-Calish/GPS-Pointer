package com.pstryksoft.gpspointer035

import android.annotation.SuppressLint
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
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
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Menu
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.CameraPosition
import com.google.maps.android.compose.rememberCameraPositionState
import com.pstryksoft.gpspointer035.Screens.DataScreen
import com.pstryksoft.gpspointer035.Screens.HomeScreen
import com.pstryksoft.gpspointer035.database.GeoFeature
import com.pstryksoft.gpspointer035.database.Geometry
import com.pstryksoft.gpspointer035.database.funs.loadFeaturesGeoJson
import com.pstryksoft.gpspointer035.database.funs.loadProjectIds
import com.pstryksoft.gpspointer035.database.funs.loadProjectMeta
import com.pstryksoft.gpspointer035.database.funs.saveFeaturesGeoJson
import com.pstryksoft.gpspointer035.database.funs.saveProjectMeta
import com.pstryksoft.gpspointer035.dialogs.AddProjectDialog
import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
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


//TODO:




class MainActivity : ComponentActivity() {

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

    }
/*
    override fun onPause() {
        super.onPause()
        mainVM.locationCallback.let {
            mainVM.fusedLocationProviderClient.removeLocationUpdates(it)
        }
    }
*/
    //test
    //sada
    //asdasd
    //gbgbj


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




        setContent {
            val pagerState = rememberPagerState(initialPage = 0) { 2 }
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

                    TabRow(selectedTabIndex = selectedTab, modifier = Modifier.background(MaterialTheme.colorScheme.background)) {
                        tabItems.forEachIndexed { index, tabItem ->
                            Tab(
                                selected = (index == selectedTab),
                                onClick = { selectedTab = index },
                                text = {
                                    Text(text = tabItem.title)
                                },
                                icon = {
                                    Icon(
                                        imageVector =if (selectedTab == index){
                                            tabItem.selectedIcon }
                                        else{
                                            tabItem.unselectedIcon
                                        },
                                        contentDescription = tabItem.title)
                                }
                            )
                        }
                    }
                    when (selectedTab){
                        0 ->HomeScreen(onClick = {

                            //TODO sprawdzenie czyy projekt jest wczytany, toast że dodano punkt
                            mainVM.fileContent = "${mainVM.currentLocation.latitude};${mainVM.currentLocation.longitude};${mainVM.altitude}\n"
                            cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(mainVM.currentLocation, 18f))


                            //appendTextFileInDocuments(this@MainActivity, mainVM.fileName, mainVM.fileContent)
                            val point = Geometry.Point(mainVM.currentLocation)
                            mainVM.addFeature(GeoFeature(mainVM.projectFeaturesMaxId, point))
                            lifecycleScope.launch {
                                saveFeaturesGeoJson(context,
                                    mainVM.currentProjectMeta.value?.id ?: java.util.UUID.randomUUID().toString(), mainVM.currentFeatures)
                            }

                            mainVM.addMarker(mainVM.currentLocation)
                        },
                        onLongClick = {
                            startLongMeasurement()
                        },
                        onClearClick = {clearMarkers()},
                        onStopClick = {
                            stopLongMeasurement()
                        },
                        cameraPositionState,  mainVM)



                        1-> DataScreen(
                            projects = mainVM.projectList,
                            onAddProject = {
                                mainVM.showAddProject = true
                            },
                            onImportProject = {},
                            onDeleteProject = {},
                            onLoadProject = {project ->
                                mainVM.currentProjectMeta.value = project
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


