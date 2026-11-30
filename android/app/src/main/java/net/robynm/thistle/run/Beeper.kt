// The run's beeps, generated as sine tones (the same pitches as the PWA), so there are
// no sound files. They play on the alarm stream, so their loudness follows the phone's
// alarm volume rather than the music volume, scaled by the app's beep volume setting.
// They take no audio focus, so they mix over music instead of pausing or ducking it.
// Android plays the alarm stream on the phone's speaker as well as on headphones.
package net.robynm.thistle.run

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import net.robynm.thistle.data.Log
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

class Beeper {
    private val rate = 44_100

    private val tracks: Map<Cue, AudioTrack?> = mapOf(
        Cue.COUNT to build(listOf(Tone(660.0, 120))),
        Cue.GO to build(listOf(Tone(990.0, 380))),
        Cue.FINISH to build(listOf(Tone(660.0, 160), Tone(880.0, 160, atMs = 180), Tone(1320.0, 420, atMs = 360))),
    )

    private data class Tone(val freq: Double, val ms: Int, val atMs: Int = 0)

    // volume is 0 to 1, a share of the alarm volume.
    fun play(cue: Cue, volume: Float) {
        val track = tracks[cue] ?: return
        try {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.setVolume(volume)
            track.play()
        } catch (e: Exception) {
            Log.warn("audio.play.failed", "cue" to cue, "error" to e.toString())
        }
    }

    fun release() {
        tracks.values.forEach { it?.release() }
    }

    // One static track per cue, rendered once. Short attack and release so beeps don't click.
    private fun build(tones: List<Tone>): AudioTrack? = try {
        val totalMs = tones.maxOf { it.atMs + it.ms } + 20
        val pcm = ShortArray(totalMs * rate / 1000)
        val gain = 0.35
        for (t in tones) {
            val start = t.atMs * rate / 1000
            val n = t.ms * rate / 1000
            val attack = rate / 100
            val release = rate * 3 / 100
            for (i in 0 until n) {
                val env = min(1.0, min(i.toDouble() / attack, (n - i).toDouble() / release))
                val v = sin(2 * PI * t.freq * i / rate) * gain * env
                val at = start + i
                pcm[at] = (pcm[at] + v * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(rate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
            .also { it.write(pcm, 0, pcm.size) }
    } catch (e: Exception) {
        Log.warn("audio.build.failed", "error" to e.toString())
        null
    }
}
