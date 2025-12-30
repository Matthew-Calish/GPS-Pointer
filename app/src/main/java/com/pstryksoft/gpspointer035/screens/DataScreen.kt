package com.pstryksoft.gpspointer035.screens




import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pstryksoft.gpspointer035.database.ProjectMeta
import com.pstryksoft.gpspointer035.ui.theme.GPSpointer035Theme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataScreen(
    projects: List<ProjectMeta>,
    onAddProject: () -> Unit,
    onImportProject: () -> Unit,
    onLoadProject: (ProjectMeta) -> Unit,
    onDeleteProject: (ProjectMeta) -> Unit,
    onExportProject: (ProjectMeta) -> Unit
) {
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
            .withZone(ZoneId.systemDefault())
    }

    var sheetProject by remember { mutableStateOf<ProjectMeta?>(null) }
    var showDeleteDialogFor by remember { mutableStateOf<ProjectMeta?>(null) }

    // Main content
    GPSpointer035Theme {
        Surface(modifier = Modifier.fillMaxSize(),color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                // Top buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onAddProject, modifier = Modifier.weight(1f)) {
                        Text(text = "Add project")
                    }
                    OutlinedButton(onClick = onImportProject, modifier = Modifier.weight(1f)) {
                        Text(text = "Import project")
                    }
                }

                // List of projects
                if (projects.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "No project jet", style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(projects, key = { it.id }) { project ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = { /* opcjonalnie: wybór/akcja */ },
                                        onLongClick = { showDeleteDialogFor = project }
                                    ),
                                shape = RoundedCornerShape(8.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = project.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val desc = project.description?.takeIf { it.isNotBlank() }
                                            ?: "No description"
                                        Text(
                                            text = desc,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)){
                                            Button(
                                                onClick = { onLoadProject(project) },
                                                contentPadding = PaddingValues(
                                                    horizontal = 12.dp,
                                                    vertical = 6.dp
                                                ),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text("Load")
                                            }
                                            OutlinedButton(onClick = {onExportProject(project)},
                                                contentPadding = PaddingValues(
                                                    horizontal = 12.dp,
                                                    vertical = 6.dp
                                                ),
                                                shape = RoundedCornerShape(12.dp)
                                                ) {
                                                Text("Export")
                                            }
                                        }


                                        IconButton(
                                            onClick = { sheetProject = project }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = "Info"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom sheet with project details
            val selected = sheetProject
            if (selected != null) {
                ModalBottomSheet(
                    onDismissRequest = { sheetProject = null },
                    dragHandle = { /* standard drag handle provided by Material3 */ }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(text = selected.name, style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = selected.description?.ifBlank { "No description" } ?: "No description",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(12.dp))

                        val created = Instant.ofEpochMilli(selected.createdAt)
                        val modified = Instant.ofEpochMilli(selected.modifiedAt)
                        Text(
                            text = "ID: ${selected.id}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Author: ${selected.author ?: "—"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Created: ${dateFormatter.format(created)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Modified: ${dateFormatter.format(modified)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "CRS: ${selected.crs}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Version: ${selected.version}",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { sheetProject = null }) {
                                Text("Close")
                            }
                        }
                    }
                }
            }

            // Delete confirmation dialog (shown on long press)
            val toDelete = showDeleteDialogFor
            if (toDelete != null) {
                AlertDialog(
                    onDismissRequest = { showDeleteDialogFor = null },
                    title = { Text("Delete this project?") },
                    text = { Text("Are you sure you want to delete project \"${toDelete.name}\"?") },
                    confirmButton = {
                        TextButton(onClick = {
                            onDeleteProject(toDelete)
                            showDeleteDialogFor = null
                        }) {
                            Text("Delete")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDeleteDialogFor = null }) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun dataScreenPreview() {
    val sample = remember {
        mutableStateListOf(
            ProjectMeta(
                id = "1",
                name = "Projekt A",
                author = "Patryk",
                description = "Przykładowy projekt A z dłuższym opisem, który zostanie obcięty w widoku listy.",
                createdAt = System.currentTimeMillis() - 86_400_000,
                modifiedAt = System.currentTimeMillis(),
                crs = "EPSG:4326",
                version = 1
            ),
            ProjectMeta(
                id = "2",
                name = "Projekt B",
                author = null,
                description = null,
                createdAt = System.currentTimeMillis() - 2_000_000,
                modifiedAt = System.currentTimeMillis() - 1_000_000,
                crs = "EPSG:2180",
                version = 2
            )
        )
    }

    // Replace with your app theme if needed
    MaterialTheme {
        DataScreen(
            projects = sample,
            onAddProject = { /*TODO*/ },
            onImportProject = { /*TODO*/ },
            onLoadProject = { /*TODO*/ },
            onDeleteProject = { /*TODO*/ },
            onExportProject = {}
        )
    }
}
