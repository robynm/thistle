package net.robynm.thistle.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.robynm.thistle.ThistleApp
import net.robynm.thistle.data.Log
import net.robynm.thistle.model.BackupException
import net.robynm.thistle.model.ImportCounts
import net.robynm.thistle.model.ImportMode
import net.robynm.thistle.model.ParsedBackup
import net.robynm.thistle.model.Timer
import net.robynm.thistle.model.applyImport
import net.robynm.thistle.model.parseBackup
import net.robynm.thistle.model.plural
import net.robynm.thistle.model.quickTimer
import net.robynm.thistle.run.RunController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { ThistleTheme { AppRoot() } }
    }

    override fun onStart() {
        super.onStart()
        RunController.uiVisible = true
    }

    override fun onStop() {
        RunController.uiVisible = false
        super.onStop()
    }
}

@Composable
private fun AppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data by ThistleApp.store.data.collectAsStateWithLifecycle()
    val run by RunController.state.collectAsStateWithLifecycle()
    val soundOn by ThistleApp.settings.soundOn.collectAsStateWithLifecycle()
    var pendingImport by remember { mutableStateOf<ParsedBackup?>(null) }

    // Android 13+ hides the run notification without this permission. The run starts
    // either way; the answer only decides whether the lock-screen controls appear.
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Log.warn("notify.permission.denied")
    }
    fun startRun(timer: Timer, source: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (!RunController.start(timer, source)) {
            Toast.makeText(context, "This timer has no steps with a length.", Toast.LENGTH_SHORT).show()
        }
    }

    val pickBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                } ?: throw BackupException("That file couldn't be opened.")
                pendingImport = parseBackup(text)
            } catch (e: BackupException) {
                Toast.makeText(context, e.message, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Log.warn("backup.read.failed", "error" to e.toString())
                Toast.makeText(context, "That file couldn't be read.", Toast.LENGTH_LONG).show()
            }
        }
    }

    val current = run
    if (current != null) {
        RunScreen(
            run = current,
            soundOn = soundOn,
            onToggleSound = { ThistleApp.settings.setSoundOn(!soundOn) },
        )
    } else {
        TimersScreen(
            data = data,
            soundOn = soundOn,
            onToggleSound = { ThistleApp.settings.setSoundOn(!soundOn) },
            onImport = { pickBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            onRun = { startRun(it, "timer") },
            onQuickChange = { q -> ThistleApp.store.update { it.copy(quick = q) } },
            onQuickStart = { startRun(quickTimer(data.quick), "quick") },
        )
    }

    pendingImport?.let { p ->
        val doImport = { mode: ImportMode ->
            pendingImport = null
            var counts: ImportCounts? = null
            ThistleApp.store.update { d ->
                val (next, c) = applyImport(d, p, mode)
                counts = c
                next
            }
            counts?.let { c ->
                Log.info(
                    "backup.imported", "mode" to mode.name.lowercase(), "timers" to c.timers, "lists" to c.lists,
                    "history" to c.history, "counters" to c.counters, "skipped" to p.skipped,
                )
                val verb = if (mode == ImportMode.REPLACE) "Imported" else "Added"
                Toast.makeText(context, "$verb ${plural(c.timers, "timer")}, ${plural(c.history, "workout")} and ${plural(c.counters, "counter")}.", Toast.LENGTH_LONG).show()
            }
        }
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Import backup") },
            text = {
                val skipped = if (p.skipped > 0) " ${plural(p.skipped, "record")} couldn't be read and will be skipped." else ""
                Text(
                    "This backup has ${plural(p.timers.size, "timer")}, ${plural(p.lists.size, "list")}, " +
                        "${plural(p.history.size, "workout")} in History and ${plural(p.counters?.size ?: 0, "counter")}.$skipped\n\n" +
                        "Merge adds anything not already on this phone. Replace makes the backup everything on this phone, " +
                        "erasing timers and History that aren't in it.",
                )
            },
            confirmButton = { TextButton(onClick = { doImport(ImportMode.MERGE) }) { Text("Merge") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { pendingImport = null }) { Text("Cancel") }
                    TextButton(onClick = { doImport(ImportMode.REPLACE) }) { Text("Replace") }
                }
            },
        )
    }
}
