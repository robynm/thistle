package net.robynm.thistle.counter

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import net.robynm.thistle.ThistleApp
import net.robynm.thistle.data.Counters
import net.robynm.thistle.data.Log

// The − and + buttons on a counter's notification. Saves the change to disk before
// returning, since the app may not be running and its process can end straight after.
class CounterReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_STEP) return
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val delta = intent.getIntExtra(EXTRA_DELTA, 0)
        if (Counters.step(id, delta) == null) Log.warn("counter.step.missing", "id" to id)
        ThistleApp.store.flush()
        CounterNotifier.syncNow(context)
    }

    companion object {
        const val ACTION_STEP = "net.robynm.thistle.COUNTER_STEP"
        const val EXTRA_ID = "id"
        const val EXTRA_DELTA = "delta"
    }
}

// Notifications don't survive a reboot or an app update, so put the counters back.
class RestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        CounterNotifier.syncNow(context)
    }
}
