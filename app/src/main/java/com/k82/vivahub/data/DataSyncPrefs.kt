package com.k82.vivahub.data

import android.content.Context
import com.k82.vivahub.model.AppThemeMode
import com.k82.vivahub.model.CardDensity
import com.k82.vivahub.model.ColorPaletteMode
import com.k82.vivahub.model.ReadingFont
import com.k82.vivahub.model.Subject
import com.k82.vivahub.model.UiSettings
import org.json.JSONObject

enum class SyncInterval(val label: String, val hours: Long) {
    OFF("Off (Manual only)", 0L),
    DAILY("Every day", 24L),
    EVERY_3_DAYS("Every 3 days", 72L),
    WEEKLY("Every week", 168L),
    BIWEEKLY("Every 14 days", 336L),
    MONTHLY("Every 30 days", 720L);

    companion object {
        fun fromName(name: String?): SyncInterval = entries.firstOrNull { it.name == name } ?: WEEKLY
    }
}

class DataSyncPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("k82_viva_sync_prefs", Context.MODE_PRIVATE)

    var repoOwner: String
        get() = prefs.getString(KEY_REPO_OWNER, DEFAULT_OWNER) ?: DEFAULT_OWNER
        set(value) = prefs.edit().putString(KEY_REPO_OWNER, value.trim().ifEmpty { DEFAULT_OWNER }).apply()

    var repoName: String
        get() = prefs.getString(KEY_REPO_NAME, DEFAULT_REPO) ?: DEFAULT_REPO
        set(value) = prefs.edit().putString(KEY_REPO_NAME, value.trim().ifEmpty { DEFAULT_REPO }).apply()

    var repoBranch: String
        get() = prefs.getString(KEY_REPO_BRANCH, DEFAULT_BRANCH) ?: DEFAULT_BRANCH
        set(value) = prefs.edit().putString(KEY_REPO_BRANCH, value.trim().ifEmpty { DEFAULT_BRANCH }).apply()

    var syncInterval: SyncInterval
        get() = SyncInterval.fromName(prefs.getString(KEY_SYNC_INTERVAL, SyncInterval.WEEKLY.name))
        set(value) = prefs.edit().putString(KEY_SYNC_INTERVAL, value.name).apply()

    var wifiOnly: Boolean
        get() = prefs.getBoolean(KEY_WIFI_ONLY, false)
        set(value) = prefs.edit().putBoolean(KEY_WIFI_ONLY, value).apply()

    var lastCheckedMs: Long
        get() = prefs.getLong(KEY_LAST_CHECKED_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_CHECKED_MS, value).apply()

    var lastUpdatedMs: Long
        get() = prefs.getLong(KEY_LAST_UPDATED_MS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_UPDATED_MS, value).apply()

    var usingSyncedData: Boolean
        get() = prefs.getBoolean(KEY_USING_SYNCED, false)
        set(value) = prefs.edit().putBoolean(KEY_USING_SYNCED, value).apply()

    var pendingReloadCount: Int
        get() = prefs.getInt(KEY_PENDING_RELOAD, 0)
        set(value) = prefs.edit().putInt(KEY_PENDING_RELOAD, value).apply()

    var hasInitializedSchedule: Boolean
        get() = prefs.getBoolean(KEY_INIT_SCHEDULE, false)
        set(value) = prefs.edit().putBoolean(KEY_INIT_SCHEDULE, value).apply()

    var activeSubjectId: String
        get() = prefs.getString(KEY_ACTIVE_SUBJECT, Subject.ANATOMY.id) ?: Subject.ANATOMY.id
        set(value) = prefs.edit().putString(KEY_ACTIVE_SUBJECT, value).apply()

    var lastOpenedQuestionId: String?
        get() = prefs.getString(KEY_LAST_QUESTION_ID, null)
        set(value) = prefs.edit().putString(KEY_LAST_QUESTION_ID, value).apply()

    fun loadUiSettings(): UiSettings = UiSettings(
        themeMode = AppThemeMode.fromName(prefs.getString(KEY_UI_THEME, null)),
        paletteMode = ColorPaletteMode.fromName(prefs.getString(KEY_UI_PALETTE, null)),
        uiScalePercent = prefs.getInt(KEY_UI_SCALE_PCT, 100).coerceIn(85, 125),
        answerFontSizeSp = prefs.getFloat(KEY_UI_FONT_SIZE, 14f).coerceIn(12f, 22f),
        readingFont = ReadingFont.fromName(prefs.getString(KEY_UI_FONT_FAMILY, null)),
        cardDensity = CardDensity.fromName(prefs.getString(KEY_UI_DENSITY, null)),
        uiMotionEnabled = prefs.getBoolean(KEY_UI_MOTION, true)
    )

    fun saveUiSettings(s: UiSettings) {
        prefs.edit()
            .putString(KEY_UI_THEME, s.themeMode.name)
            .putString(KEY_UI_PALETTE, s.paletteMode.name)
            .putInt(KEY_UI_SCALE_PCT, s.uiScalePercent)
            .putFloat(KEY_UI_FONT_SIZE, s.answerFontSizeSp)
            .putString(KEY_UI_FONT_FAMILY, s.readingFont.name)
            .putString(KEY_UI_DENSITY, s.cardDensity.name)
            .putBoolean(KEY_UI_MOTION, s.uiMotionEnabled)
            .apply()
    }

    fun getLocalHashes(): MutableMap<String, FileHash> {
        val raw = prefs.getString(KEY_FILE_HASHES, null) ?: return mutableMapOf()
        val out = mutableMapOf<String, FileHash>()
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val item = obj.optJSONObject(k) ?: continue
                out[k] = FileHash(
                    sha256 = item.optString("sha256", ""),
                    gitSha = item.optString("git_sha", "")
                )
            }
        } catch (_: Exception) {}
        return out
    }

    fun setLocalHashes(map: Map<String, FileHash>) {
        val obj = JSONObject()
        for ((k, v) in map) {
            val item = JSONObject()
            item.put("sha256", v.sha256)
            item.put("git_sha", v.gitSha)
            obj.put(k, item)
        }
        prefs.edit().putString(KEY_FILE_HASHES, obj.toString()).apply()
    }

    fun clearLocalHashes() {
        prefs.edit().remove(KEY_FILE_HASHES).apply()
    }

    data class FileHash(val sha256: String, val gitSha: String)

    companion object {
        const val DEFAULT_OWNER = "ilham-daiee-muntahi"
        const val DEFAULT_REPO = "k82-viva-hub"
        const val DEFAULT_BRANCH = "main"

        private const val KEY_REPO_OWNER = "repo_owner"
        private const val KEY_REPO_NAME = "repo_name"
        private const val KEY_REPO_BRANCH = "repo_branch"
        private const val KEY_SYNC_INTERVAL = "sync_interval"
        private const val KEY_WIFI_ONLY = "wifi_only"
        private const val KEY_LAST_CHECKED_MS = "last_checked_ms"
        private const val KEY_LAST_UPDATED_MS = "last_updated_ms"
        private const val KEY_USING_SYNCED = "using_synced"
        private const val KEY_PENDING_RELOAD = "pending_reload"
        private const val KEY_INIT_SCHEDULE = "init_schedule"
        private const val KEY_ACTIVE_SUBJECT = "active_subject"
        private const val KEY_LAST_QUESTION_ID = "last_question_id"
        private const val KEY_FILE_HASHES = "file_hashes"
        private const val KEY_UI_THEME = "ui_theme"
        private const val KEY_UI_PALETTE = "ui_palette"
        private const val KEY_UI_SCALE_PCT = "ui_scale_pct"
        private const val KEY_UI_FONT_SIZE = "ui_font_size"
        private const val KEY_UI_FONT_FAMILY = "ui_font_family"
        private const val KEY_UI_DENSITY = "ui_density"
        private const val KEY_UI_MOTION = "ui_motion"
    }
}
