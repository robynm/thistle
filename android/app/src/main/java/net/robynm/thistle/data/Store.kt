// Holds the app's data in memory and keeps a JSON copy in the app's files directory.
//
// The file is the backup format's `data` object, so it can be read with the backup
// code. Writes go to a single background thread in the order they were made, through
// AtomicFile, so a crash mid-write leaves the previous copy intact.
package net.robynm.thistle.data

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import net.robynm.thistle.model.AppData
import net.robynm.thistle.model.ThistleJson
import net.robynm.thistle.model.parseAppData
import java.io.File
import java.util.concurrent.Executors

class Store(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "thistle.json"))
    private val writer = Executors.newSingleThreadExecutor()
    private val _data = MutableStateFlow(load())
    val data: StateFlow<AppData> = _data.asStateFlow()

    fun update(change: (AppData) -> AppData) {
        val next = _data.updateAndGet(change)
        val text = ThistleJson.encodeToString(AppData.serializer(), next)
        writer.execute { write(text) }
    }

    // An unreadable file is moved aside rather than overwritten, so nothing is lost.
    private fun load(): AppData {
        if (!file.baseFile.exists()) return AppData()
        return try {
            parseAppData(String(file.readFully(), Charsets.UTF_8))
        } catch (e: Exception) {
            val aside = File(file.baseFile.parentFile, "thistle.json.unreadable-${System.currentTimeMillis()}")
            val moved = file.baseFile.renameTo(aside)
            Log.error("store.load.failed", "error" to e.toString(), "movedTo" to if (moved) aside.name else "not moved")
            AppData()
        }
    }

    private fun write(text: String) {
        val out = try {
            file.startWrite()
        } catch (e: Exception) {
            Log.error("store.save.failed", "error" to e.toString())
            return
        }
        try {
            out.write(text.toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
            Log.error("store.save.failed", "error" to e.toString())
        }
    }
}

// Per-device settings, which backups don't include.
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val _soundOn = MutableStateFlow(prefs.getBoolean("soundOn", true))
    val soundOn: StateFlow<Boolean> = _soundOn.asStateFlow()

    fun setSoundOn(on: Boolean) {
        _soundOn.value = on
        prefs.edit().putBoolean("soundOn", on).apply()
    }
}
