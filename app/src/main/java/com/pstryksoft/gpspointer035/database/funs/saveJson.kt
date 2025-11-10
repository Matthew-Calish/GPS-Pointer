package com.pstryksoft.gpspointer035.database.funs

import android.content.Context
import android.util.Log
import com.pstryksoft.gpspointer035.database.ProjectMeta

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Zapisuje project.json do: {context.filesDir}/projects/{projectId}/project.json
 * Zwraca true przy powodzeniu, false przy błędzie.
 */
suspend fun saveProjectMeta(
    context: Context,
    id: String,
    name: String,
    author: String?,
    description: String?,
    createdAt: Long,
    modifiedAt: Long,
    crs: String,
    version: Int
): Boolean = withContext(Dispatchers.IO) {
    try {
        val meta = ProjectMeta(
            id = id,
            name = name,
            author = author,
            description = description,
            createdAt = createdAt,
            modifiedAt = modifiedAt,
            crs = crs,
            version = version
        )

        val projectsDir = File(context.filesDir, "projects")
        val projectDir = File(projectsDir, id)
        if (!projectDir.exists()) {
            if (!projectDir.mkdirs()) {
                Log.e("saveProjectMeta", "Nie udało się utworzyć katalogu: ${projectDir.path}")
                return@withContext false
            }
        }

        val json = Json { prettyPrint = true }
        val outFile = File(projectDir, "project.json")
        outFile.writeText(json.encodeToString(meta))
        return@withContext true
    } catch (e: Exception) {
        Log.e("saveProjectMeta", "Błąd zapisu metadanych", e)
        return@withContext false
    }
}