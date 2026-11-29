// Logcat logging in the same event-name style as the PWA's log ("run.finished",
// "backup.imported"), with the details as key=value pairs.
package net.robynm.thistle.data

object Log {
    private const val TAG = "Thistle"

    private fun line(event: String, fields: Array<out Pair<String, Any?>>) =
        if (fields.isEmpty()) event else "$event " + fields.joinToString(" ") { (k, v) -> "$k=$v" }

    fun info(event: String, vararg fields: Pair<String, Any?>) {
        android.util.Log.i(TAG, line(event, fields))
    }

    fun warn(event: String, vararg fields: Pair<String, Any?>) {
        android.util.Log.w(TAG, line(event, fields))
    }

    fun error(event: String, vararg fields: Pair<String, Any?>) {
        android.util.Log.e(TAG, line(event, fields))
    }
}
