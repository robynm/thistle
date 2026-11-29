package net.robynm.thistle

import android.app.Application
import net.robynm.thistle.data.Settings
import net.robynm.thistle.data.Store
import net.robynm.thistle.run.RunController

class ThistleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        settings = Settings(this)
        RunController.init(this)
    }

    companion object {
        lateinit var store: Store
            private set
        lateinit var settings: Settings
            private set
    }
}
