package com.pstryksoft.gpspointer035.database.funs

import android.content.Context
import java.io.File

fun deleteProject(projectId: String, context: Context) {
    File(context.filesDir, "projects/$projectId").deleteRecursively()
}