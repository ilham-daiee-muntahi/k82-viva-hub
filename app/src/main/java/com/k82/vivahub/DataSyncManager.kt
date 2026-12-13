package com.k82.vivahub

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class DataSyncManager(private val context: Context) {

    private val prefs = DataSyncPrefs(context)
    private val dataDir = File(context.filesDir, "data")
    private val stagingDir = File(context.filesDir, "data_staging")

    sealed class SyncResult {
        data class Updated(val changedCount: Int, val totalFiles: Int) : SyncResult()
        data class UpToDate(val totalFiles: Int) : SyncResult()
        data class Error(val message: String) : SyncResult()
    }

    fun isOnline(requireWifi: Boolean = false): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return false
        return if (requireWifi) caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) else true
    }

    fun isAutoSyncDue(): Boolean {
        val interval = prefs.syncInterval
        if (interval == SyncInterval.OFF) return false
        val last = prefs.lastCheckedMs
        if (last <= 0L) return true
        val elapsedMs = System.currentTimeMillis() - last
        return elapsedMs >= interval.hours * 3600_000L
    }

    private fun loadBundledManifestHashes(): MutableMap<String, DataSyncPrefs.FileHash> {
        val out = mutableMapOf<String, DataSyncPrefs.FileHash>()
        try {
            val raw = context.assets.open("data/version.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val filesObj = JSONObject(raw).optJSONObject("files") ?: return out
            val keys = filesObj.keys()
            while (keys.hasNext()) {
                val rel = keys.next()
                val info = filesObj.optJSONObject(rel) ?: continue
                out[rel] = DataSyncPrefs.FileHash(
                    sha256 = info.optString("sha256", ""),
                    gitSha = info.optString("git_sha", "")
                )
            }
        } catch (_: Exception) {}
        return out
    }

    private fun ensureBaselineHashes(): MutableMap<String, DataSyncPrefs.FileHash> {
        val saved = prefs.getLocalHashes()
        if (saved.isNotEmpty()) return saved
        val bundled = loadBundledManifestHashes()
        if (bundled.isNotEmpty()) prefs.setLocalHashes(bundled)
        return bundled
    }

    suspend fun syncNow(
        forceAll: Boolean = false,
        onProgress: ((done: Int, total: Int, currentFile: String) -> Unit)? = null
    ): SyncResult = withContext(Dispatchers.IO) {
        if (!isOnline(requireWifi = false)) {
            return@withContext SyncResult.Error("No internet connection")
        }

        val owner = prefs.repoOwner
        val repo = prefs.repoName
        val branch = prefs.repoBranch
        val localHashes = ensureBaselineHashes()

        // 1. Fetch remote file tree (GitHub Trees API first, then raw version.json fallback)
        val remoteEntries = fetchRemoteTree(owner, repo, branch)
            ?: fetchRemoteVersionManifest(owner, repo, branch)
            ?: return@withContext SyncResult.Error("Could not reach $owner/$repo ($branch)")

        prefs.lastCheckedMs = System.currentTimeMillis()

        val toDownload = mutableListOf<RemoteEntry>()
        for (entry in remoteEntries) {
            if (forceAll) {
                toDownload.add(entry)
                continue
            }
            val local = localHashes[entry.relPath]
            val localFileExists = !prefs.usingSyncedData || File(dataDir, entry.relPath).exists()
            val matches = when {
                !localFileExists -> false
                entry.gitSha.isNotEmpty() && local?.gitSha?.isNotEmpty() == true -> entry.gitSha == local.gitSha
                entry.sha256.isNotEmpty() && local?.sha256?.isNotEmpty() == true -> entry.sha256 == local.sha256
                else -> false
            }
            if (!matches) {
                toDownload.add(entry)
            }
        }

        val remotePaths = remoteEntries.map { it.relPath }.toSet()
        val removedPaths = localHashes.keys.filter { it !in remotePaths }

        if (toDownload.isEmpty() && removedPaths.isEmpty()) {
            return@withContext SyncResult.UpToDate(remoteEntries.size)
        }

        // 2. If switching from bundled to synced for first time, seed synced data dir with unchanged bundled files
        if (!prefs.usingSyncedData) {
            seedUnchangedFromAssets(remoteEntries.filter { it !in toDownload })
        }

        // 3. Stage & verify downloads
        if (stagingDir.exists()) stagingDir.deleteRecursively()
        stagingDir.mkdirs()

        val downloadedHashes = mutableMapOf<String, DataSyncPrefs.FileHash>()
        for ((index, entry) in toDownload.withIndex()) {
            withContext(Dispatchers.Main) {
                onProgress?.invoke(index, toDownload.size, entry.relPath)
            }
            val rawUrl = "https://raw.githubusercontent.com/$owner/$repo/$branch/data/${entry.relPath}"
            val stagedFile = File(stagingDir, entry.relPath)
            stagedFile.parentFile?.mkdirs()

            val computed = downloadAndHash(rawUrl, stagedFile)
                ?: run {
                    stagingDir.deleteRecursively()
                    return@withContext SyncResult.Error("Failed downloading ${entry.relPath}")
                }

            if (entry.gitSha.isNotEmpty() && computed.gitSha != entry.gitSha) {
                stagingDir.deleteRecursively()
                return@withContext SyncResult.Error("Checksum mismatch on ${entry.relPath}")
            }
            if (entry.sha256.isNotEmpty() && computed.sha256 != entry.sha256) {
                stagingDir.deleteRecursively()
                return@withContext SyncResult.Error("SHA-256 mismatch on ${entry.relPath}")
            }
            downloadedHashes[entry.relPath] = computed
        }

        // 4. Move staged files into dataDir atomically per file
        dataDir.mkdirs()
        for (entry in toDownload) {
            val src = File(stagingDir, entry.relPath)
            val dst = File(dataDir, entry.relPath)
            dst.parentFile?.mkdirs()
            if (dst.exists()) dst.delete()
            if (!src.renameTo(dst)) {
                src.copyTo(dst, overwrite = true)
            }
        }
        stagingDir.deleteRecursively()

        // Remove deleted files
        for (rel in removedPaths) {
            File(dataDir, rel).delete()
            localHashes.remove(rel)
        }

        // Update saved hash map
        for ((rel, hash) in downloadedHashes) {
            localHashes[rel] = hash
        }
        prefs.setLocalHashes(localHashes)
        prefs.usingSyncedData = true
        prefs.lastUpdatedMs = System.currentTimeMillis()

        withContext(Dispatchers.Main) {
            onProgress?.invoke(toDownload.size, toDownload.size, "Done")
        }

        SyncResult.Updated(toDownload.size + removedPaths.size, remoteEntries.size)
    }

    fun resetToBundled() {
        if (dataDir.exists()) dataDir.deleteRecursively()
        if (stagingDir.exists()) stagingDir.deleteRecursively()
        prefs.usingSyncedData = false
        prefs.lastUpdatedMs = 0L
        prefs.pendingReloadCount = 0
        prefs.clearLocalHashes()
    }

    private fun seedUnchangedFromAssets(unchanged: List<RemoteEntry>) {
        dataDir.mkdirs()
        for (entry in unchanged) {
            val dst = File(dataDir, entry.relPath)
            if (dst.exists()) continue
            dst.parentFile?.mkdirs()
            try {
                context.assets.open("data/${entry.relPath}").use { input ->
                    FileOutputStream(dst).use { output -> input.copyTo(output) }
                }
            } catch (_: Exception) {}
        }
    }

    private data class RemoteEntry(
        val relPath: String,
        val gitSha: String = "",
        val sha256: String = ""
    )

    private fun fetchRemoteTree(owner: String, repo: String, branch: String): List<RemoteEntry>? {
        return try {
            val url = URL("https://api.github.com/repos/$owner/$repo/git/trees/$branch?recursive=1")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("User-Agent", "K82VivaHub-Android")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            try {
                if (conn.responseCode !in 200..299) return null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val tree = JSONObject(body).optJSONArray("tree") ?: return null
                val out = mutableListOf<RemoteEntry>()
                for (i in 0 until tree.length()) {
                    val item = tree.optJSONObject(i) ?: continue
                    if (item.optString("type") != "blob") continue
                    val path = item.optString("path", "")
                    if (!path.startsWith("data/")) continue
                    val rel = path.removePrefix("data/")
                    if (rel == "version.json" || rel.isEmpty()) continue
                    out.add(RemoteEntry(relPath = rel, gitSha = item.optString("sha", "")))
                }
                if (out.isEmpty()) null else out
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchRemoteVersionManifest(owner: String, repo: String, branch: String): List<RemoteEntry>? {
        return try {
            val url = URL("https://raw.githubusercontent.com/$owner/$repo/$branch/data/version.json")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("User-Agent", "K82VivaHub-Android")
                useCaches = false
            }
            try {
                if (conn.responseCode !in 200..299) return null
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                val filesObj = JSONObject(body).optJSONObject("files") ?: return null
                val keys = filesObj.keys()
                val out = mutableListOf<RemoteEntry>()
                while (keys.hasNext()) {
                    val rel = keys.next()
                    val info = filesObj.optJSONObject(rel) ?: continue
                    out.add(
                        RemoteEntry(
                            relPath = rel,
                            gitSha = info.optString("git_sha", ""),
                            sha256 = info.optString("sha256", "")
                        )
                    )
                }
                if (out.isEmpty()) null else out
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun downloadAndHash(urlStr: String, target: File): DataSyncPrefs.FileHash? {
        return try {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "K82VivaHub-Android")
                useCaches = false
            }
            try {
                if (conn.responseCode !in 200..299) return null
                val bytes = conn.inputStream.use { it.readBytes() }
                if (bytes.isEmpty()) return null
                FileOutputStream(target).use { it.write(bytes) }

                val sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()
                val gitHeader = "blob ${bytes.size}\u0000".toByteArray(Charsets.UTF_8)
                val sha1 = MessageDigest.getInstance("SHA-1").apply {
                    update(gitHeader)
                    update(bytes)
                }.digest().toHex()

                DataSyncPrefs.FileHash(sha256 = sha256, gitSha = sha1)
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
