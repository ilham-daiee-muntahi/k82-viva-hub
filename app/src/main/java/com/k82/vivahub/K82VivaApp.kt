package com.k82.vivahub

import android.app.Application
import com.k82.vivahub.data.DataSyncPrefs
import com.k82.vivahub.data.DataSyncWorker

class K82VivaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = DataSyncPrefs(this)
        if (!prefs.hasInitializedSchedule) {
            prefs.hasInitializedSchedule = true
            DataSyncWorker.schedule(this, prefs.syncInterval, prefs.wifiOnly)
        }
    }
}
