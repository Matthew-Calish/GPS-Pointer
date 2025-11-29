package com.pstryksoft.gpspointer035.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

import com.pstryksoft.gpspointer035.database.ProjectMeta

@Composable
fun AddProjectDialog(
    onConfirm: (ProjectMeta) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var author by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    val crsOptions = listOf("EPSG:4326", "EPSG:2178")
    var selectedCrs by remember { mutableStateOf(crsOptions.first()) }
    var crsMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project name") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    label = { Text("Author") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    maxLines = 3
                )

                // CRS dropdown
                Box {
                    OutlinedTextField(
                        value = selectedCrs,
                        onValueChange = {},
                        label = { Text("CRS") },
                        readOnly = true,
                        trailingIcon = {
                            IconButton(onClick = { crsMenuExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    DropdownMenu(
                        expanded = crsMenuExpanded,
                        onDismissRequest = { crsMenuExpanded = false }
                    ) {
                        crsOptions.forEach { crs ->
                            DropdownMenuItem(
                                text = { Text(crs) },
                                onClick = {
                                    selectedCrs = crs
                                    crsMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },

        confirmButton = {
            TextButton(
                onClick = {
                    val now = System.currentTimeMillis()
                    onConfirm(
                        ProjectMeta(
                            id = java.util.UUID.randomUUID().toString(),
                            name = name,
                            author = author.ifBlank { null },
                            description = description.ifBlank { null },
                            createdAt = now,
                            modifiedAt = now,
                            crs = selectedCrs
                        )
                    )
                }
            ) {
                Text("Create")
            }
        },

        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Preview
@Composable
private fun AddPrev() {
    AddProjectDialog({}, {})
}