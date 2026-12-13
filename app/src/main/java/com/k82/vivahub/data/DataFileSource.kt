package com.k82.vivahub.data

import android.content.Context
import java.io.File

class DataFileSource(private val context: Context) {
    private val localDataRoot = File(context.filesDir, "data").canonicalFile

    fun readText(relativePath: String): String {
        val clean = relativePath.trimStart('/')
        require(!clean.contains("..")) { "Invalid relative path: $relativePath" }
        val localFile = File(localDataRoot, clean).canonicalFile
        if (localFile.path.startsWith(localDataRoot.path) && localFile.isFile) {
            return localFile.readText(Charsets.UTF_8)
        }
        return context.assets.open("data/$clean").bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    fun exists(relativePath: String): Boolean {
        val clean = relativePath.trimStart('/')
        if (clean.contains("..")) return false
        val localFile = File(localDataRoot, clean).canonicalFile
        if (localFile.path.startsWith(localDataRoot.path) && localFile.isFile) return true
        return try {
            context.assets.open("data/$clean").close()
            true
        } catch (_: Exception) {
            false
        }
    }
}
