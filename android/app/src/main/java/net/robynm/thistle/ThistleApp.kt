package net.robynm.thistle

import android.app.Application
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import net.robynm.thistle.counter.CounterNotifier
import net.robynm.thistle.data.Settings
import net.robynm.thistle.data.Store
import net.robynm.thistle.run.RunController

class ThistleApp : Application() {
    override fun onCreate() {
        super.onCreate()
        store = Store(this)
        settings = Settings(this)
        RunController.init(this)

        // Keeps counter notifications in step with any change, wherever it was made.
        MainScope().launch {
            combine(store.data.map { it.counters }.distinctUntilChanged(), settings.lockCounters) { c, p -> c to p }
                .collect { (counters, pinned) -> CounterNotifier.sync(this@ThistleApp, counters, pinned) }
        }
    }

    companion object {
        lateinit var store: Store
            private set
        lateinit var settings: Settings
            private set
    }
}
