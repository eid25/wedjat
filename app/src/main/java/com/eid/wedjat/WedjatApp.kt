package com.eid.wedjat

import android.app.Application
import android.util.Log

class WedjatApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // GeckoView runs child processes that re-enter Application.onCreate.
        // Only the main process builds the container (and the GeckoRuntime).
        if (applicationContext.packageName != currentProcessName()) {
            Log.i(TAG, "child process ${currentProcessName()}: skipping container")
            return
        }
        container = AppContainer(this)
    }

    private fun currentProcessName(): String? =
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            getProcessName()
        } else {
            null
        }

    companion object {
        const val TAG = "Wedjat"
    }
}
