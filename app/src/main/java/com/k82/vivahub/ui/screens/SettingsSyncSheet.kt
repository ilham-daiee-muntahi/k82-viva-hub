package com.k82.vivahub.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.k82.vivahub.data.SyncInterval
import com.k82.vivahub.model.AppThemeMode
import com.k82.vivahub.model.CardDensity
import com.k82.vivahub.model.ColorPaletteMode
import com.k82.vivahub.model.ReadingFont
import com.k82.vivahub.model.UiSettings
import com.k82.vivahub.ui.MainViewModel
import java.text.DateFormat
import java.util.Date
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSyncSheet(
    vm: MainViewModel,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: () -> Unit,
    onFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val settings: UiSettings = vm.uiSettings

    var intervalMenuExpanded by remember { mutableStateOf(false) }
    var showAdvancedRepo by remember { mutableStateOf(false) }
    var repoSlugDraft by remember(vm.repoOwner, vm.repoName) { mutableStateOf("${vm.repoOwner}/${vm.repoName}") }
    var repoBranchDraft by remember(vm.repoBranch) { mutableStateOf(vm.repoBranch) }
    var syncResultNote by remember { mutableStateOf<String?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var showClearHlConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Settings & Data Sync",
                style = MaterialTheme.typography.headlineSmall,
                color = cs.onSurface
            )

            // DATA SYNC SECTION
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Question Bank Data Sync", style = MaterialTheme.typography.titleMedium, color = cs.primary)

                    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
                    val sourceLine = if (vm.usingSyncedData) {
                        "Synced from ${vm.repoOwner}/${vm.repoName} (${vm.repoBranch})"
                    } else {
                        "Bundled offline data (${vm.repoOwner}/${vm.repoName})"
                    }
                    val checkedLine = if (vm.lastCheckedMs > 0L) fmt.format(Date(vm.lastCheckedMs)) else "Never"
                    val updatedLine = if (vm.lastUpdatedMs > 0L) fmt.format(Date(vm.lastUpdatedMs)) else "Bundled"

                    Text(sourceLine, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
                    Text(
                        "Last checked: $checkedLine · Last updated: $updatedLine",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )

                    if (vm.isSyncing) {
                        if (vm.syncProgressTotal > 0) {
                            LinearProgressIndicator(
                                progress = { vm.syncProgressDone.toFloat() / vm.syncProgressTotal.toFloat() },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (vm.syncCurrentFile.isNotBlank()) {
                            Text(
                                text = if (vm.syncProgressTotal > 0) {
                                    "Downloading (${vm.syncProgressDone}/${vm.syncProgressTotal}): ${vm.syncCurrentFile}"
                                } else {
                                    vm.syncCurrentFile
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.primary
                            )
                        }
                    }

                    syncResultNote?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.bodySmall, color = cs.primary)
                    }

                    Button(
                        onClick = {
                            vm.triggerManualSync { msg ->
                                syncResultNote = msg
                                onFeedback(msg)
                            }
                        },
                        enabled = !vm.isSyncing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Check & Update Now")
                    }

                    ExposedDropdownMenuBox(
                        expanded = intervalMenuExpanded,
                        onExpandedChange = { intervalMenuExpanded = !intervalMenuExpanded }
                    ) {
                        OutlinedTextField(
                            value = vm.syncInterval.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Auto-update interval") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = intervalMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = intervalMenuExpanded,
                            onDismissRequest = { intervalMenuExpanded = false }
                        ) {
                            SyncInterval.entries.forEach { interval ->
                                DropdownMenuItem(
                                    text = { Text(interval.label) },
                                    onClick = {
                                        vm.setSyncSchedule(interval, vm.wifiOnly)
                                        intervalMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Auto-update on Wi-Fi only", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = vm.wifiOnly,
                            onCheckedChange = { vm.setSyncSchedule(vm.syncInterval, it) }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(onClick = { showAdvancedRepo = !showAdvancedRepo }) {
                            Text(if (showAdvancedRepo) "Hide repository config" else "Repository config")
                        }
                        if (vm.usingSyncedData) {
                            TextButton(onClick = { showResetConfirm = true }) {
                                Text("Reset to bundled", color = cs.error)
                            }
                        }
                    }

                    AnimatedVisibility(visible = showAdvancedRepo) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = repoSlugDraft,
                                onValueChange = { repoSlugDraft = it },
                                label = { Text("GitHub repository (owner/repo)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = repoBranchDraft,
                                onValueChange = { repoBranchDraft = it },
                                label = { Text("Branch") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = {
                                    val parts = repoSlugDraft.trim().split("/")
                                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                                        vm.saveRepoConfig(parts[0], parts[1], repoBranchDraft)
                                        onFeedback("Repository updated")
                                    } else {
                                        onFeedback("Use format owner/repo")
                                    }
                                }
                            ) {
                                Text("Save repository")
                            }
                        }
                    }
                }
            }

            // APPEARANCE SECTION
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Material 3 Appearance", style = MaterialTheme.typography.titleMedium, color = cs.primary)

                    Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AppThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { vm.updateSettings { it.copy(themeMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Text("Color Palette", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ColorPaletteMode.entries.forEach { pal ->
                            FilterChip(
                                selected = settings.paletteMode == pal,
                                onClick = { vm.updateSettings { it.copy(paletteMode = pal) } },
                                label = { Text(pal.label) }
                            )
                        }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Answer Font Size", style = MaterialTheme.typography.labelLarge)
                            Text("${settings.answerFontSizeSp.roundToInt()} sp", color = cs.primary)
                        }
                        Slider(
                            value = settings.answerFontSizeSp,
                            onValueChange = { v -> vm.updateSettings { it.copy(answerFontSizeSp = v) } },
                            valueRange = 12f..22f
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reading Font", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ReadingFont.entries.forEach { f ->
                                FilterChip(
                                    selected = settings.readingFont == f,
                                    onClick = { vm.updateSettings { it.copy(readingFont = f) } },
                                    label = { Text(f.label) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("List Density", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CardDensity.entries.forEach { d ->
                                FilterChip(
                                    selected = settings.cardDensity == d,
                                    onClick = { vm.updateSettings { it.copy(cardDensity = d) } },
                                    label = { Text(d.label) }
                                )
                            }
                        }
                    }
                }
            }

            // BACKUP & DATA SECTION
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Backup & Highlights", style = MaterialTheme.typography.titleMedium, color = cs.primary)
                    Text(
                        "Export all mastery progress, SRS schedules, bookmarks, notes, and highlights across all 3 subjects, or import unified / website JSON backups.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onExportJsonBackup, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Export JSON")
                        }
                        OutlinedButton(onClick = onImportJsonBackup, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(6.dp))
                            Text("Import JSON")
                        }
                    }
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                    OutlinedButton(
                        onClick = { showClearHlConfirm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = cs.error, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(6.dp))
                        Text("Clear All Highlights", color = cs.error)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Reset to Bundled Data?") },
            text = { Text("Deletes downloaded question bank updates and restores the APK bundled data. Your progress, notes, and highlights are kept.") },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetConfirm = false
                    vm.resetToBundledData { onFeedback("Restored bundled question banks") }
                }) {
                    Text("Reset", color = cs.error)
                }
            }
        )
    }

    if (showClearHlConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHlConfirm = false },
            title = { Text("Clear All Highlights?") },
            text = { Text("Removes all saved text highlights across all subjects. You can restore them with Highlighter Undo while this session stays open.") },
            dismissButton = {
                TextButton(onClick = { showClearHlConfirm = false }) { Text("Cancel") }
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearHlConfirm = false
                    val n = vm.highlighter.clearAllHighlights()
                    onFeedback(if (n > 0) "Cleared $n highlight(s) — use Undo to restore" else "No highlights to clear")
                }) {
                    Text("Clear", color = cs.error)
                }
            }
        )
    }
}
