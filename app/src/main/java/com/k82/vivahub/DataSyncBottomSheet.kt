package com.k82.vivahub

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class DataSyncBottomSheet : BottomSheetDialogFragment() {

    var onDataReloadRequested: ((changedCount: Int) -> Unit)? = null

    private lateinit var prefs: DataSyncPrefs
    private lateinit var manager: DataSyncManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.bottom_sheet_sync, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val ctx = requireContext()
        prefs = DataSyncPrefs(ctx)
        manager = DataSyncManager(ctx)

        val tvStatus = view.findViewById<TextView>(R.id.tvSyncStatus)
        val tvLast = view.findViewById<TextView>(R.id.tvLastSynced)
        val progress = view.findViewById<LinearProgressIndicator>(R.id.syncProgress)
        val tvDetail = view.findViewById<TextView>(R.id.tvSyncProgressDetail)
        val btnSyncNow = view.findViewById<MaterialButton>(R.id.btnSyncNow)
        val actvInterval = view.findViewById<AutoCompleteTextView>(R.id.actvSyncInterval)
        val switchWifi = view.findViewById<MaterialSwitch>(R.id.switchWifiOnly)
        val btnAdv = view.findViewById<MaterialButton>(R.id.btnToggleAdvanced)
        val layoutAdv = view.findViewById<LinearLayout>(R.id.layoutAdvancedRepo)
        val etRepoSlug = view.findViewById<TextInputEditText>(R.id.etRepoSlug)
        val etRepoBranch = view.findViewById<TextInputEditText>(R.id.etRepoBranch)
        val btnSaveRepo = view.findViewById<MaterialButton>(R.id.btnSaveRepoConfig)
        val btnReset = view.findViewById<MaterialButton>(R.id.btnResetBundled)

        fun refreshStatusViews() {
            tvStatus.text = if (prefs.usingSyncedData) {
                "Source: Synced from ${prefs.repoOwner}/${prefs.repoName} (${prefs.repoBranch})"
            } else {
                "Source: Bundled APK Data (${prefs.repoOwner}/${prefs.repoName})"
            }
            val fmt = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            val checkedStr = if (prefs.lastCheckedMs > 0L) fmt.format(Date(prefs.lastCheckedMs)) else "Never"
            val updatedStr = if (prefs.lastUpdatedMs > 0L) fmt.format(Date(prefs.lastUpdatedMs)) else "Bundled"
            tvLast.text = "Last checked: $checkedStr  ·  Last updated: $updatedStr"
            btnReset.isEnabled = prefs.usingSyncedData
        }

        refreshStatusViews()

        // Interval dropdown
        val intervals = SyncInterval.entries
        val labels = intervals.map { it.label }
        actvInterval.setAdapter(ArrayAdapter(ctx, android.R.layout.simple_list_item_1, labels))
        actvInterval.setText(prefs.syncInterval.label, false)
        actvInterval.setOnItemClickListener { _, _, position, _ ->
            val chosen = intervals[position]
            prefs.syncInterval = chosen
            DataSyncWorker.schedule(ctx, chosen, prefs.wifiOnly)
        }

        // Wi-Fi switch
        switchWifi.isChecked = prefs.wifiOnly
        switchWifi.setOnCheckedChangeListener { _, checked ->
            prefs.wifiOnly = checked
            DataSyncWorker.schedule(ctx, prefs.syncInterval, checked)
        }

        // Advanced repo settings
        etRepoSlug.setText("${prefs.repoOwner}/${prefs.repoName}")
        etRepoBranch.setText(prefs.repoBranch)
        btnAdv.setOnClickListener {
            layoutAdv.visibility = if (layoutAdv.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        btnSaveRepo.setOnClickListener {
            val slug = etRepoSlug.text?.toString()?.trim().orEmpty()
            val parts = slug.split("/")
            if (parts.size != 2 || parts[0].isBlank() || parts[1].isBlank()) {
                Snackbar.make(view, "Use format owner/repo", Snackbar.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.repoOwner = parts[0].trim()
            prefs.repoName = parts[1].trim()
            prefs.repoBranch = etRepoBranch.text?.toString()?.trim().orEmpty().ifEmpty { "main" }
            refreshStatusViews()
            Snackbar.make(view, "Repository updated", Snackbar.LENGTH_SHORT).show()
        }

        // Manual Sync
        btnSyncNow.setOnClickListener {
            btnSyncNow.isEnabled = false
            btnReset.isEnabled = false
            progress.visibility = View.VISIBLE
            progress.isIndeterminate = true
            tvDetail.visibility = View.VISIBLE
            tvDetail.text = "Checking GitHub repository…"

            viewLifecycleOwner.lifecycleScope.launch {
                val res = manager.syncNow(forceAll = false) { done, total, currentFile ->
                    if (total > 0) {
                        progress.isIndeterminate = false
                        progress.max = total
                        progress.progress = done
                        tvDetail.text = "Downloading ($done/$total): $currentFile"
                    }
                }
                progress.visibility = View.GONE
                btnSyncNow.isEnabled = true
                refreshStatusViews()

                when (res) {
                    is DataSyncManager.SyncResult.Updated -> {
                        tvDetail.text = "Updated ${res.changedCount} file(s). Reloading…"
                        prefs.pendingReloadCount = 0
                        onDataReloadRequested?.invoke(res.changedCount)
                        dismissAllowingStateLoss()
                    }
                    is DataSyncManager.SyncResult.UpToDate -> {
                        tvDetail.text = "Already up to date (${res.totalFiles} data files checked)"
                    }
                    is DataSyncManager.SyncResult.Error -> {
                        tvDetail.text = "Sync failed: ${res.message}"
                    }
                }
            }
        }

        // Reset to bundled
        btnReset.setOnClickListener {
            MaterialAlertDialogBuilder(ctx)
                .setTitle("Reset to Bundled Data?")
                .setMessage("Deletes downloaded updates and restores the question banks packaged in the APK. Your highlights, notes, bookmarks, and SRS progress are kept.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reset") { _, _ ->
                    manager.resetToBundled()
                    refreshStatusViews()
                    onDataReloadRequested?.invoke(1)
                    dismissAllowingStateLoss()
                }
                .show()
        }
    }
}
