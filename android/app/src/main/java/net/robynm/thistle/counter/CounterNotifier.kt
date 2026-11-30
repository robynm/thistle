// An ongoing notification for the counter with "Show on lock screen" on: dot, name,
// − count +. Only one counter can be shown, because phones bundle an app's notifications
// once there are more than a couple, and a bundled one loses its buttons. The buttons
// are in the collapsed view, so they work without expanding the notification.
//
// sync() is called whenever counters or the pinned counter change (see ThistleApp), and
// directly from the receivers, whose process may end before a coroutine would run. It
// only re-posts when the shown counter changed.
package net.robynm.thistle.counter

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import net.robynm.thistle.R
import net.robynm.thistle.ThistleApp
import net.robynm.thistle.data.Log
import net.robynm.thistle.model.Counter
import net.robynm.thistle.model.CounterColor
import net.robynm.thistle.ui.MainActivity
import net.robynm.thistle.ui.kindFill

object CounterNotifier {
    private const val CHANNEL = "counters"
    private const val NOTIFICATION_ID = 2
    private var shown: Counter? = null
    private var warnedDisabled = false

    fun syncNow(context: Context) {
        sync(context, ThistleApp.store.data.value.counters, ThistleApp.settings.lockCounters.value)
    }

    @Synchronized
    fun sync(context: Context, counters: List<Counter>, pinned: Set<String>) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(manager)
        val want = counters.firstOrNull { it.id in pinned }
        val active = manager.activeNotifications.filter { it.id == NOTIFICATION_ID }

        // Earlier versions posted one notification per counter, tagged with its id.
        active.filter { it.tag != null }.forEach { manager.cancel(it.tag, NOTIFICATION_ID) }

        if (want == null) {
            if (shown != null || active.any { it.tag == null }) manager.cancel(NOTIFICATION_ID)
            shown = null
            return
        }

        if (!manager.areNotificationsEnabled()) {
            if (!warnedDisabled) Log.warn("counter.notify.disabled", "id" to want.id)
            warnedDisabled = true
        } else {
            warnedDisabled = false
        }

        if (want == shown && active.any { it.tag == null }) return
        try {
            manager.notify(NOTIFICATION_ID, build(context, want))
            shown = want
        } catch (e: Exception) {
            Log.error("counter.notify.failed", "id" to want.id, "error" to e.toString())
        }
    }

    private fun ensureChannel(manager: NotificationManager) {
        if (manager.getNotificationChannel(CHANNEL) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Counters", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "The counter you've chosen to show on the lock screen"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
    }

    private fun build(context: Context, c: Counter): Notification {
        val name = c.name.ifEmpty { "Untitled counter" }
        val color = kindFill(CounterColor.of(c.color).kind)
        val views = RemoteViews(context.packageName, R.layout.notification_counter).apply {
            setTextViewText(R.id.name, name)
            setTextViewText(R.id.count, if (c.done) "Done" else c.count.toString())
            c.detail?.let {
                setTextViewText(R.id.detail, it)
                setViewVisibility(R.id.detail, View.VISIBLE)
            }
            // Done: + does nothing (see Counter.stepped), so it's shown faded.
            setFloat(R.id.plus, "setAlpha", if (c.done) 0.35f else 1f)
            setInt(R.id.dot, "setColorFilter", color)
            setInt(R.id.plus_bg, "setColorFilter", color)
            setOnClickPendingIntent(R.id.minus, stepIntent(context, c.id, -1))
            setOnClickPendingIntent(R.id.plus, stepIntent(context, c.id, 1))
            setContentDescription(R.id.minus, "Count down $name")
            setContentDescription(R.id.plus, "Count up $name")
        }
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            // Read by accessibility services and used where the custom layout isn't shown.
            .setContentTitle(if (c.done) "$name: done" else "$name: ${c.count}")
            .setContentText(c.detail)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(views)
            // Always the brand green; the counter's color is on the dot and the + button.
            .setColor(context.getColor(R.color.brand))
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            // Not setSilent: Android files silent notifications in a minimized section on
            // the lock screen, where the custom layout and its buttons aren't shown. The
            // channel has no sound or vibration, so this still makes no noise.
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(open)
            .build()
    }

    // The data URI makes − and + distinct PendingIntents.
    private fun stepIntent(context: Context, id: String, delta: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, CounterReceiver::class.java)
            .setAction(CounterReceiver.ACTION_STEP)
            .setData(Uri.parse("thistle://counter/${Uri.encode(id)}/$delta"))
            .putExtra(CounterReceiver.EXTRA_ID, id)
            .putExtra(CounterReceiver.EXTRA_DELTA, delta),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}
