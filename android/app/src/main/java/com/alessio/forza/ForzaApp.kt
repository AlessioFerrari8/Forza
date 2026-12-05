package com.alessio.forza

import android.app.Application
import com.alessio.forza.platform.RestTimer

class ForzaApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        RestTimer.ensureChannels(this)
    }
}