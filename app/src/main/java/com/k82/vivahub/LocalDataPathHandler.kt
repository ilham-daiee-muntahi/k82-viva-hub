package com.k82.vivahub

import android.content.Context
import android.webkit.WebResourceResponse
import androidx.webkit.WebViewAssetLoader
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

class PrefixedAssetsPathHandler(
    private val context: Context,
    private val assetPrefix: String
) : WebViewAssetLoader.PathHandler {
    override fun handle(path: String): WebResourceResponse? {
        val clean = path.trimStart('/').replace("..", "")
        val fullPath = if (assetPrefix.isEmpty()) clean else "$assetPrefix/$clean"
        return try {
            val stream: InputStream = context.assets.open(fullPath)
            WebResourceResponse(mimeFor(clean), "UTF-8", stream)
        } catch (_: Exception) {
            null
        }
    }
}

class LocalDataPathHandler(
    private val context: Context
) : WebViewAssetLoader.PathHandler {

    private val localRoot = File(context.filesDir, "data").canonicalFile

    override fun handle(path: String): WebResourceResponse? {
        val clean = path.trimStart('/')
        if (clean.isEmpty() || clean.contains("..")) return null

        val headers = mapOf(
            "Cache-Control" to "no-store, no-cache, must-revalidate",
            "Pragma" to "no-cache"
        )
        val mime = mimeFor(clean)

        // 1. Check synced override in filesDir/data/
        try {
            val candidate = File(localRoot, clean).canonicalFile
            if (candidate.path.startsWith(localRoot.path) && candidate.isFile) {
                return WebResourceResponse(
                    mime,
                    "UTF-8",
                    200,
                    "OK",
                    headers,
                    FileInputStream(candidate)
                )
            }
        } catch (_: Exception) {}

        // 2. Fall back to bundled APK assets/data/
        return try {
            val stream = context.assets.open("data/$clean")
            WebResourceResponse(mime, "UTF-8", 200, "OK", headers, stream)
        } catch (_: Exception) {
            null
        }
    }
}

private fun mimeFor(path: String): String = when {
    path.endsWith(".html", ignoreCase = true) -> "text/html"
    path.endsWith(".css", ignoreCase = true) -> "text/css"
    path.endsWith(".js", ignoreCase = true) -> "application/javascript"
    path.endsWith(".json", ignoreCase = true) -> "application/json"
    path.endsWith(".svg", ignoreCase = true) -> "image/svg+xml"
    path.endsWith(".png", ignoreCase = true) -> "image/png"
    else -> "application/octet-stream"
}
