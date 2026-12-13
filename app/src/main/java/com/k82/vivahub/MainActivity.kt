package com.k82.vivahub

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.k82.vivahub.ui.MainViewModel
import com.k82.vivahub.ui.WorkspaceShell
import com.k82.vivahub.ui.theme.K82VivaTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()
    private var pendingExportText: String? = null

    private val createJsonDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingExportText
        pendingExportText = null
        if (uri != null && content != null) {
            writeTextToUri(uri, content, "Backup exported")
        }
    }

    private val createMarkdownDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        val content = pendingExportText
        pendingExportText = null
        if (uri != null && content != null) {
            writeTextToUri(uri, content, "Digest exported")
        }
    }

    private val openBackupDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        try {
            val raw = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: return@registerForActivityResult
            vm.importBackupJson(raw, merge = true).onSuccess { res ->
                Toast.makeText(
                    this,
                    "Imported ${res.itemCount} item(s) & ${res.highlightCount} highlight(s)",
                    Toast.LENGTH_LONG
                ).show()
            }.onFailure { err ->
                Toast.makeText(this, "Import failed: ${err.message}", Toast.LENGTH_LONG).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Could not read file: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            K82VivaTheme(
                settings = vm.uiSettings,
                activeSubject = vm.activeSubject
            ) {
                WorkspaceShell(
                    vm = vm,
                    onExportBackupJson = {
                        pendingExportText = vm.exportBackupJson()
                        createJsonDocumentLauncher.launch("k82-viva-backup.json")
                    },
                    onImportBackupJson = {
                        openBackupDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onExportDigestMarkdown = { filename, md ->
                        pendingExportText = md
                        createMarkdownDocumentLauncher.launch(filename)
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.pendingReloadPromptCount = vm.prefs.pendingReloadCount
    }

    private fun writeTextToUri(uri: android.net.Uri, text: String, successMsg: String) {
        try {
            contentResolver.openOutputStream(uri)?.use { out ->
                out.write(text.toByteArray(Charsets.UTF_8))
            }
            Toast.makeText(this, successMsg, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Export failed: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }
}
