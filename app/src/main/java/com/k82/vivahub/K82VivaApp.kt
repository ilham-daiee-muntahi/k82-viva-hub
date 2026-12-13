package com.k82.vivahub

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.color.DynamicColors

class K82VivaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = DataSyncPrefs(this)
        AppCompatDelegate.setDefaultNightMode(prefs.themeNightMode)
        DynamicColors.applyToActivitiesIfAvailable(this)

        if (!prefs.hasInitializedSchedule) {
            prefs.hasInitializedSchedule = true
            DataSyncWorker.schedule(this, prefs.syncInterval, prefs.wifiOnly)
        }
    }
}
