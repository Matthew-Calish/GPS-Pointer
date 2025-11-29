package com.pstryksoft.gpspointer035.database.funs

import java.io.File

fun loadProjectIds(baseDir: File): List<String> {
    if (!baseDir.exists() || !baseDir.isDirectory) return emptyList()

    return baseDir
        .listFiles()
        ?.filter { it.isDirectory }
        ?.map { it.name }
        ?: emptyList()
}