package com.pstryksoft.gpspointer035

import android.annotation.SuppressLint
import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog


@SuppressLint("DefaultLocale")
@Composable
fun LongMesDialog(    onConfirm:()->Unit,  viewModel: MainViewModel) {
    Dialog(onDismissRequest = {}){


            OutlinedCard(
                shape = RoundedCornerShape(25.dp)
            ){
                Column(modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "Long Measurement")
                    Text(text = "${String.format("%02d",viewModel.timeHour)}:${String.format("%02d",viewModel.timeMinutes)}:${String.format("%02d",viewModel.timeSeconds)}", modifier = Modifier, fontSize = 35.sp, color = Color.LightGray)
//                    Text(text = "Estimated accuracy: ${String.format("%2.1f",viewModel.longMesAccuracy)}m")
                    Text(text = "Measurements: ${viewModel.longMeasurementsCount}")
                    Button(onClick = {
                        onConfirm()
                        viewModel.isLongMesOn = false
                    })
                    {
                        Text(text = stringResource(id = R.string.stop))
                    }
                }
            }



    }
//    modifier = Modifier.wrapContentSize(),
//    onDismissRequest = {  },
//    confirmButton = {
//        Button(onClick = {
//            viewModel.isLongMesOn = false
//            onConfirm()
//        }) {
//            Text(text = stringResource(id = R.string.stop))
//        }
//    },
//    title = { Text(text = stringResource(id = R.string.LongMes)) },
//    text = { Text(text =  "Test") },

}

@Preview
@Composable
private fun Preview() {
    LongMesDialog( onConfirm = {}, MainViewModel(application = Application()))
}