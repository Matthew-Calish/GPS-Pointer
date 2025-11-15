package com.pstryksoft.gpspointer035.Screens

import android.annotation.SuppressLint
import android.app.Application
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pstryksoft.gpspointer035.MainViewModel
import com.pstryksoft.gpspointer035.R
import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme



@Composable
fun DataScreen(onClick:(String) -> Unit, onDeleteClick:(String) -> Unit, initialFileName: String, fileContent: String, viewModel: MainViewModel) {
    var fileName by remember { mutableStateOf(initialFileName) }


    var isExpanded by remember {
        mutableStateOf(false)
    }
    val context = LocalContext.current

    GPSpointer035Theme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background){
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = context.getString(R.string.chooseProj), fontSize = 11.sp, modifier = Modifier
                    .padding(10.dp, 1.dp)
                    .align(Alignment.Start))
                ChooseProjectMenu(viewModel)
                val modifier1 = Modifier
                    .padding(5.dp)
                Row{
                    OpenFileButton(uriState = viewModel.projectUri, viewModel = viewModel, modifier1)
                    Button(onClick = {viewModel.showDialog = true}, modifier=modifier1, shape = RoundedCornerShape(5.dp)) {
                        Text(text = context.getString(R.string.delPr))
                    }
                    DeleteProjectDialog(showDialog = viewModel.showDialog, onConfirm = {
                        onDeleteClick("")
                        viewModel.showDialog = false
                    }, onDismiss = {
                        viewModel.showDialog = false
                    })
                }


                Text(text = context.getString(R.string.crtNewPr), fontSize = 11.sp, modifier = Modifier
                    .padding(10.dp, 1.dp)
                    .align(Alignment.Start))
                TextField(value = fileName, onValueChange = { newValue -> fileName = newValue },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp, 5.dp),
                    label = { Text(text = context.getString(R.string.fname)) }
                )


                Button(
                    onClick = { onClick(fileName) }, modifier = modifier1, shape = RoundedCornerShape(5.dp)

                ) {
                    Text(text = context.getString(R.string.saveToFile))
                }
            }
        }
    }
}

@Composable
fun ChooseProjectMenu(viewModel: MainViewModel) {
    val context = LocalContext.current
    var isExpanded by remember { mutableStateOf(false) }
    val items by viewModel.getWords(context).collectAsState(initial = listOf("measurement"))



    var selectedItem by remember { mutableStateOf(items[0]) }

    Box(modifier = Modifier.fillMaxWidth()) {

        TextField(
            value = selectedItem,
            onValueChange = {},
            readOnly = true,
            trailingIcon = {
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    Modifier.clickable { isExpanded = !isExpanded }
                )
            },
            modifier = Modifier
                .padding(10.dp, 5.dp)
                .fillMaxWidth()
                .clickable { isExpanded = !isExpanded }
        )

        DropdownMenu(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false },
            modifier = Modifier
                .padding(10.dp, 5.dp)
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(text = item) },
                    onClick = {
                        selectedItem = item
                        viewModel.clearMarkers()
                        viewModel.fileName = selectedItem
                        viewModel.getUri(context)
                        viewModel.projectUri.value?.let { uri ->
                            val projectContent = viewModel.readLatLngFromFile(context, uri)
                            for (i in projectContent){
                                viewModel.addMarker(i)
                            }
                        }
                        if(viewModel.markers.size<3){
                            viewModel.polygonVisibility = false
                        }
                        isExpanded = false
                    }
                )
            }
        }
    }
}

@Composable
fun OpenFileButton(uriState: MutableState<Uri?>, viewModel: MainViewModel, modifier: Modifier) {
    val context = LocalContext.current
    Button(onClick = {
        uriState.value?.let { uri ->
            viewModel.openFile(context, uri)
        } ?: run {
            Toast.makeText(context, context.getString(R.string.AddPntFirst), Toast.LENGTH_SHORT).show()
        }
    }, modifier = modifier,
        shape = RoundedCornerShape(5.dp)) {
        Text(text = context.getString(R.string.OnenPr))
    }
}



@Composable
fun DeleteProjectDialog(
    showDialog: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (showDialog) {
        AlertDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(stringResource(id = R.string.del))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(id = R.string.canc))
                }
            },
            title = { Text(stringResource(id = R.string.confirmDel)) },
            text = { Text(stringResource(id = R.string.confirmDelReally)) }
        )
    }
}





@SuppressLint("ViewModelConstructorInComposable")
@Preview(showBackground = true, showSystemUi = true)
@Composable
fun Preview() {
    GPSpointer035Theme {
        DataScreen(onClick = {}, onDeleteClick = {}, "", "aaa", MainViewModel(application = Application()))
    }
}