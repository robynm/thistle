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

    // Blocks until every write made so far is on disk. For broadcast receivers, whose
    // process may be ended as soon as they return.
    fun flush() {
        writer.submit {}.get()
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

    // Id of the counter shown in a lock-screen notification, as a set of at most one.
    // (Earlier versions allowed several; CounterNotifier shows only the first.)
    private val _lockCounters = MutableStateFlow(prefs.getStringSet("lockCounters", emptySet())!!.toSet())
    val lockCounters: StateFlow<Set<String>> = _lockCounters.asStateFlow()

    // Turning one counter on takes any other off the lock screen.
    fun setLockCounter(id: String, on: Boolean) {
        val next = if (on) setOf(id) else _lockCounters.value - id
        if (next == _lockCounters.value) return
        _lockCounters.value = next
        // commit, not apply: this can run in a broadcast receiver whose process may end right after.
        prefs.edit().putStringSet("lockCounters", next).commit()
    }

    // How loud the beeps are, from 0 to 1, as a share of the phone's alarm volume.
    private val _beepVolume = MutableStateFlow(prefs.getFloat("beepVolume", 1f).coerceIn(0f, 1f))
    val beepVolume: StateFlow<Float> = _beepVolume.asStateFlow()

    fun setBeepVolume(v: Float) {
        _beepVolume.value = v.coerceIn(0f, 1f)
        prefs.edit().putFloat("beepVolume", _beepVolume.value).apply()
    }

    private val _theme = MutableStateFlow(ThemeChoice.of(prefs.getString("theme", null)))
    val theme: StateFlow<ThemeChoice> = _theme.asStateFlow()

    fun setTheme(choice: ThemeChoice) {
        _theme.value = choice
        prefs.edit().putString("theme", choice.id).apply()
    }

    // Ids of the lists that are open on the Timers and Counters tabs. Lists start closed.
    private val _openLists = MutableStateFlow(prefs.getStringSet("openLists", emptySet())!!.toSet())
    val openLists: StateFlow<Set<String>> = _openLists.asStateFlow()
    private val _openCounterLists = MutableStateFlow(prefs.getStringSet("openCounterLists", emptySet())!!.toSet())
    val openCounterLists: StateFlow<Set<String>> = _openCounterLists.asStateFlow()

    fun setListOpen(id: String, open: Boolean) = setOpen(_openLists, "openLists", id, open)
    fun setCounterListOpen(id: String, open: Boolean) = setOpen(_openCounterLists, "openCounterLists", id, open)

    private fun setOpen(flow: MutableStateFlow<Set<String>>, key: String, id: String, open: Boolean) {
        val next = if (open) flow.value + id else flow.value - id
        if (next == flow.value) return
        flow.value = next
        prefs.edit().putStringSet(key, next).apply()
    }
}

enum class ThemeChoice(val id: String, val label: String) {
    SYSTEM("system", "Match the phone"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun of(id: String?) = entries.firstOrNull { it.id == id } ?: SYSTEM
    }
}
