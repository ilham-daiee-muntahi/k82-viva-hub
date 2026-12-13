package com.k82.vivahub

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.Menu
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.JsResult
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.badge.BadgeDrawable
import com.google.android.material.badge.BadgeUtils
import com.google.android.material.badge.ExperimentalBadgeUtils
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: DataSyncPrefs
    private lateinit var syncManager: DataSyncManager
    private lateinit var assetLoader: WebViewAssetLoader

    private lateinit var rootView: View
    private lateinit var topAppBar: MaterialToolbar
    private lateinit var btnSubjectSwitcher: MaterialButton
    private lateinit var webLoadProgress: LinearProgressIndicator
    private lateinit var webView: WebView
    private lateinit var bottomNav: BottomNavigationView

    private var currentSubject: Subject = Subject.ANATOMY
    private var suppressNavCallback = false
    private var digestBadge: BadgeDrawable? = null

    private var fileUploadCallback: ValueCallback<Array<Uri>>? = null
    private var pendingExportContent: String? = null

    private val openDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val cb = fileUploadCallback
        fileUploadCallback = null
        if (cb != null) {
            cb.onReceiveValue(if (uri != null) arrayOf(uri) else null)
        }
    }

    private val createDocumentLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val content = pendingExportContent
        pendingExportContent = null
        if (uri != null && content != null) {
            try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                Snackbar.make(rootView, "Exported successfully", Snackbar.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Snackbar.make(rootView, "Export failed: ${e.message}", Snackbar.LENGTH_LONG).show()
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = DataSyncPrefs(this)
        syncManager = DataSyncManager(this)
        currentSubject = Subject.fromId(prefs.activeSubjectId)

        rootView = findViewById(R.id.rootCoordinator)
        topAppBar = findViewById(R.id.topAppBar)
        btnSubjectSwitcher = findViewById(R.id.btnSubjectSwitcher)
        webLoadProgress = findViewById(R.id.webLoadProgress)
        webView = findViewById(R.id.webView)
        bottomNav = findViewById(R.id.bottomNav)

        assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/web/", PrefixedAssetsPathHandler(this, "web"))
            .addPathHandler("/data/", LocalDataPathHandler(this))
            .build()

        setupTopAppBar()
        setupBottomNav()
        setupWebView()
        setupBackNavigation()

        loadSubject(currentSubject, initial = true)
        maybeCheckLaunchAutoSync()
    }

    override fun onResume() {
        super.onResume()
        checkPendingBackgroundReload()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        injectM3Tokens()
    }

    @androidx.annotation.OptIn(ExperimentalBadgeUtils::class)
    private fun setupTopAppBar() {
        topAppBar.setNavigationOnClickListener {
            evalJs("window.__K82_TOGGLE_SIDEBAR__ && window.__K82_TOGGLE_SIDEBAR__()")
        }

        btnSubjectSwitcher.setOnClickListener {
            showSubjectPickerDialog()
        }

        topAppBar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_digest -> {
                    evalJs("window.__K82_OPEN_DIGEST__ && window.__K82_OPEN_DIGEST__()")
                    true
                }
                R.id.action_sync -> {
                    openSyncBottomSheet()
                    true
                }
                R.id.action_settings -> {
                    evalJs("window.__K82_OPEN_SETTINGS__ && window.__K82_OPEN_SETTINGS__()")
                    true
                }
                R.id.action_theme -> {
                    showAppThemeDialog()
                    true
                }
                R.id.action_about -> {
                    evalJs("window.__K82_OPEN_ABOUT__ && window.__K82_OPEN_ABOUT__()")
                    true
                }
                else -> false
            }
        }

        topAppBar.post {
            val badge = BadgeDrawable.create(this).apply {
                isVisible = false
                maxCharacterCount = 3
            }
            BadgeUtils.attachBadgeDrawable(badge, topAppBar, R.id.action_digest)
            digestBadge = badge
        }
    }

    private fun setupBottomNav() {
        bottomNav.setOnItemSelectedListener { item ->
            if (suppressNavCallback) return@setOnItemSelectedListener true
            val viewName = when (item.itemId) {
                R.id.nav_bank -> "bank"
                R.id.nav_finder -> "finder"
                R.id.nav_mock -> "mock"
                R.id.nav_flash -> "flash"
                else -> "bank"
            }
            evalJs("window.__K82_SWITCH_VIEW__ && window.__K82_SWITCH_VIEW__('$viewName')")
            true
        }
        updateBottomNavMenu(currentSubject)
    }

    private fun updateBottomNavMenu(subject: Subject) {
        suppressNavCallback = true
        bottomNav.menu.clear()
        bottomNav.inflateMenu(
            if (subject.supportsFinder) R.menu.bottom_nav_anatomy else R.menu.bottom_nav_standard
        )
        bottomNav.selectedItemId = R.id.nav_bank
        suppressNavCallback = false
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = true
            builtInZoomControls = false
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        }

        webView.addJavascriptInterface(AndroidJsBridge(), "AndroidBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url
                if (url.host == "appassets.androidplatform.net") return false
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, url))
                } catch (_: Exception) {}
                return true
            }

            override fun onPageFinished(view: WebView, url: String?) {
                super.onPageFinished(view, url)
                webLoadProgress.visibility = View.GONE
                injectM3Tokens()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                fileUploadCallback?.onReceiveValue(null)
                fileUploadCallback = filePathCallback
                openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                return true
            }

            override fun onJsAlert(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                MaterialAlertDialogBuilder(this@MainActivity)
                    .setMessage(message ?: "")
                    .setPositiveButton("OK") { _, _ -> result?.confirm() }
                    .setOnCancelListener { result?.cancel() }
                    .show()
                return true
            }

            override fun onJsConfirm(
                view: WebView?,
                url: String?,
                message: String?,
                result: JsResult?
            ): Boolean {
                MaterialAlertDialogBuilder(this@MainActivity)
                    .setMessage(message ?: "")
                    .setPositiveButton("Confirm") { _, _ -> result?.confirm() }
                    .setNegativeButton("Cancel") { _, _ -> result?.cancel() }
                    .setOnCancelListener { result?.cancel() }
                    .show()
                return true
            }
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript(
                    "(function(){ return window.__K82_HANDLE_BACK__ ? Boolean(window.__K82_HANDLE_BACK__()) : false; })()"
                ) { raw ->
                    if (raw != "true") {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            }
        })
    }

    private fun loadSubject(subject: Subject, initial: Boolean = false) {
        currentSubject = subject
        prefs.activeSubjectId = subject.id
        btnSubjectSwitcher.text = subject.title
        updateBottomNavMenu(subject)
        if (!initial) {
            digestBadge?.isVisible = false
        }
        webLoadProgress.visibility = View.VISIBLE
        webView.loadUrl(subject.assetUrl)
    }

    private fun showSubjectPickerDialog() {
        val subjects = Subject.entries
        val items = subjects.map { "${it.title}\n${it.subtitle}" }.toTypedArray()
        val checked = subjects.indexOf(currentSubject).coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle("Switch Subject")
            .setSingleChoiceItems(items, checked) { dialog, which ->
                val picked = subjects[which]
                dialog.dismiss()
                if (picked != currentSubject) {
                    loadSubject(picked)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAppThemeDialog() {
        val modes = listOf(
            "Follow System (Material You)" to AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            "Light Mode" to AppCompatDelegate.MODE_NIGHT_NO,
            "Dark Mode" to AppCompatDelegate.MODE_NIGHT_YES
        )
        val labels = modes.map { it.first }.toTypedArray()
        val currentIdx = modes.indexOfFirst { it.second == prefs.themeNightMode }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(this)
            .setTitle("App Theme")
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                val chosenMode = modes[which].second
                prefs.themeNightMode = chosenMode
                dialog.dismiss()
                AppCompatDelegate.setDefaultNightMode(chosenMode)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openSyncBottomSheet() {
        val tag = "DataSyncBottomSheet"
        if (supportFragmentManager.findFragmentByTag(tag) != null) return
        DataSyncBottomSheet().apply {
            onDataReloadRequested = { changedCount ->
                webView.clearCache(true)
                webLoadProgress.visibility = View.VISIBLE
                webView.reload()
                Snackbar.make(
                    rootView,
                    "Data updated ($changedCount file${if (changedCount == 1) "" else "s"})",
                    Snackbar.LENGTH_SHORT
                ).show()
            }
        }.show(supportFragmentManager, tag)
    }

    private fun checkPendingBackgroundReload() {
        val pending = prefs.pendingReloadCount
        if (pending > 0) {
            Snackbar.make(
                rootView,
                "Updated $pending question data file(s) in background",
                Snackbar.LENGTH_LONG
            ).setAction("Reload") {
                prefs.pendingReloadCount = 0
                webView.clearCache(true)
                webLoadProgress.visibility = View.VISIBLE
                webView.reload()
            }.show()
        }
    }

    private fun maybeCheckLaunchAutoSync() {
        if (!syncManager.isAutoSyncDue()) return
        if (!syncManager.isOnline(requireWifi = prefs.wifiOnly)) return
        lifecycleScope.launch {
            val res = syncManager.syncNow(forceAll = false)
            if (res is DataSyncManager.SyncResult.Updated && res.changedCount > 0) {
                Snackbar.make(
                    rootView,
                    "Auto-updated ${res.changedCount} data file(s) from GitHub",
                    Snackbar.LENGTH_LONG
                ).setAction("Reload") {
                    webView.clearCache(true)
                    webLoadProgress.visibility = View.VISIBLE
                    webView.reload()
                }.show()
            }
        }
    }

    private fun injectM3Tokens() {
        val json = M3TokenExtractor.buildTokensJson(this)
        evalJs("window.__K82_APPLY_M3_TOKENS__ && window.__K82_APPLY_M3_TOKENS__($json)")
    }

    private fun evalJs(script: String) {
        webView.evaluateJavascript(script, null)
    }

    inner class AndroidJsBridge {
        @JavascriptInterface
        fun saveFile(filename: String, mimeType: String, content: String) {
            runOnUiThread {
                pendingExportContent = content
                createDocumentLauncher.launch(filename)
            }
        }

        @JavascriptInterface
        fun printPage(jobTitle: String) {
            runOnUiThread {
                val pm = getSystemService(PRINT_SERVICE) as? PrintManager ?: return@runOnUiThread
                val adapter = webView.createPrintDocumentAdapter(jobTitle)
                pm.print(jobTitle, adapter, PrintAttributes.Builder().build())
            }
        }

        @JavascriptInterface
        fun onViewChanged(viewName: String) {
            runOnUiThread {
                val targetId = when (viewName) {
                    "bank" -> R.id.nav_bank
                    "finder" -> if (currentSubject.supportsFinder) R.id.nav_finder else R.id.nav_bank
                    "mock" -> R.id.nav_mock
                    "flash" -> R.id.nav_flash
                    else -> R.id.nav_bank
                }
                if (bottomNav.selectedItemId != targetId) {
                    suppressNavCallback = true
                    bottomNav.selectedItemId = targetId
                    suppressNavCallback = false
                }
            }
        }

        @JavascriptInterface
        fun onDigestCountChanged(count: Int) {
            runOnUiThread {
                digestBadge?.apply {
                    isVisible = count > 0
                    number = count
                }
            }
        }

        @JavascriptInterface
        fun openSyncDialog() {
            runOnUiThread {
                openSyncBottomSheet()
            }
        }
    }
}
