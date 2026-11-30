// Keeps a run alive while the phone is locked or the app is in the background, and
// shows it as a media player on the lock screen with Play/Pause and Skip icon buttons.
// There is deliberately no Stop or Back: the run can only be ended from the run screen.
//
// The player comes from a media session plus a MediaStyle notification. No audio is
// played and audio focus is never taken, so music in another app keeps playing; the two
// players then share the lock screen's media area. Its color comes from the artwork, a
// plain square of the step's color.
//
// The title starts with the time left in the step, so the notification and session are
// updated once a second (RunController ticks on each whole second while the screen is
// off). Android 12 draws the player's buttons from the notification's actions; Android 13
// and later draw them from the session, so both are wired up.
//
// The service stops itself when the run is done or left. It holds a partial wake lock
// while the run isn't paused, so step changes and beeps happen on time with the screen off.
package net.robynm.thistle.run

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import net.robynm.thistle.R
import net.robynm.thistle.data.Log
import net.robynm.thistle.model.Kind
import net.robynm.thistle.model.fmtClock
import net.robynm.thistle.ui.MainActivity
import net.robynm.thistle.ui.kindFill

class RunService : Service() {
    private val scope = MainScope()
    private var job: Job? = null
    private lateinit var wakeLock: PowerManager.WakeLock
    private lateinit var manager: NotificationManager
    private lateinit var session: MediaSessionCompat
    private val artwork = mutableMapOf<Kind, Bitmap>()
    // What the posted notification shows, so unchanged ticks don't re-post it.
    private var shownKey: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Running timer", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "The timer that's running, with Pause and Skip"
                setSound(null, null)
                enableVibration(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            },
        )
        wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Thistle:run")
            .apply { setReferenceCounted(false) }
        session = MediaSessionCompat(this, "Thistle").apply {
            setSessionActivity(openApp())
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    if (RunController.state.value?.paused == true) RunController.togglePause()
                }

                override fun onPause() {
                    if (RunController.state.value?.paused == false) RunController.togglePause()
                }

                override fun onSkipToNext() = RunController.skip()
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> RunController.togglePause()
            ACTION_SKIP -> RunController.skip()
        }
        // startForeground must be called for every start, even one that ends at once.
        val st = RunController.state.value
        val notification = if (st != null && !st.done) build(st) else placeholder()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.error("run.service.start.failed", "error" to e.toString())
            stopSelf()
            return START_NOT_STICKY
        }
        if (job == null) job = scope.launch { RunController.state.collect { render(it) } }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        session.isActive = false
        session.release()
        if (wakeLock.isHeld) wakeLock.release()
        super.onDestroy()
    }

    private fun render(st: RunState?) {
        if (st == null || st.done) {
            shownKey = null
            if (wakeLock.isHeld) wakeLock.release()
            session.isActive = false
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        if (st.paused) {
            if (wakeLock.isHeld) wakeLock.release()
        } else if (!wakeLock.isHeld) {
            // A safety limit in case the run is never ended; far longer than any workout.
            wakeLock.acquire(6 * 60 * 60 * 1000L)
        }
        val key = "${st.index}|${st.paused}|${secondsLeft(st)}"
        if (key == shownKey) return
        shownKey = key
        updateSession(st)
        manager.notify(NOTIFICATION_ID, build(st))
    }

    private fun secondsLeft(st: RunState) = (st.remainingMs + 999) / 1000

    // "0:23 · Burpees": the time left in the step comes first so it's easy to read at a glance.
    private fun titleText(st: RunState) = "${fmtClock(secondsLeft(st))} · ${st.segment.name}"

    private fun roundText(st: RunState): String {
        val seg = st.segment
        return if (seg.kind != Kind.READY && seg.reps > 1) "Round ${seg.rep} of ${seg.reps}" else ""
    }

    private fun updateSession(st: RunState) {
        val seg = st.segment
        val durationMs = seg.seconds * 1000L
        val kind = if (st.paused) "Paused" else seg.kind.label
        val subtitle = listOf(kind, roundText(st)).filter { it.isNotEmpty() }.joinToString(" · ")
        session.setMetadata(
            MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, titleText(st))
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, subtitle)
                .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, st.timer.name.ifEmpty { "Thistle" })
                .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, durationMs)
                .putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, art(seg.kind))
                .build(),
        )
        session.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or PlaybackStateCompat.ACTION_SKIP_TO_NEXT,
                )
                .setState(
                    if (st.paused) PlaybackStateCompat.STATE_PAUSED else PlaybackStateCompat.STATE_PLAYING,
                    (durationMs - st.remainingMs).coerceIn(0L, durationMs),
                    if (st.paused) 0f else 1f,
                    SystemClock.elapsedRealtime(),
                )
                .build(),
        )
        session.isActive = true
    }

    // A plain square of the step's color, which the player uses for its background.
    private fun art(kind: Kind): Bitmap = artwork.getOrPut(kind) {
        Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(kindFill(kind)) }
    }

    private fun build(st: RunState): Notification {
        val seg = st.segment
        val next = st.next?.let { "Next: ${it.name} ${fmtClock(it.seconds)}" } ?: "Last one"
        val text = listOf(if (st.paused) "Paused" else "", roundText(st), next).filter { it.isNotEmpty() }.joinToString(" · ")

        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titleText(st))
            .setContentText(text)
            .setSubText(st.timer.name.ifEmpty { "Thistle" })
            .setLargeIcon(art(seg.kind))
            // The small icon and accents are always the brand green; the player's
            // background comes from the artwork, in the step's color.
            .setColor(getColor(R.color.brand))
            .setColorized(true)
            .setCategory(Notification.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setShowWhen(false)
            .setContentIntent(openApp())
            .addAction(
                if (st.paused) R.drawable.ic_play else R.drawable.ic_pause,
                if (st.paused) "Resume" else "Pause",
                action(ACTION_PAUSE, 1),
            )
            .addAction(R.drawable.ic_skip_next, "Skip", action(ACTION_SKIP, 2))
            .setStyle(MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0, 1))
            .build()
    }

    private fun placeholder(): Notification =
        NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Thistle")
            .setSilent(true)
            .build()

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun action(name: String, code: Int): PendingIntent = PendingIntent.getService(
        this,
        code,
        Intent(this, RunService::class.java).setAction(name),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        private const val CHANNEL = "run"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_PAUSE = "net.robynm.thistle.PAUSE"
        private const val ACTION_SKIP = "net.robynm.thistle.SKIP"

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RunService::class.java))
        }
    }
}
