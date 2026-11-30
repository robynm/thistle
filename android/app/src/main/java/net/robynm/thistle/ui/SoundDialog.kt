// ⋯ → Sound…: beeps on or off, and how loud they are as a share of the phone's alarm
// volume. Letting go of the slider plays a beep at the new level.
package net.robynm.thistle.ui

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.robynm.thistle.ThistleApp
import net.robynm.thistle.model.Kind
import net.robynm.thistle.run.RunController
import kotlin.math.roundToInt

@Composable
fun SoundDialog(onClose: () -> Unit) {
    val c = Thistle.colors
    val context = LocalContext.current
    val settings = ThistleApp.settings
    val soundOn by settings.soundOn.collectAsStateWithLifecycle()
    val volume by settings.beepVolume.collectAsStateWithLifecycle()
    val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val alarmOff = audio.getStreamVolume(AudioManager.STREAM_ALARM) == 0

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Sound") },
        text = {
            Column {
                Row(
                    Modifier.fillMaxWidth().clickable { settings.setSoundOn(!soundOn) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Beeps", fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = soundOn,
                        onCheckedChange = { settings.setSoundOn(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = c.brand, checkedThumbColor = c.onBrand),
                    )
                }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Volume", modifier = Modifier.weight(1f))
                    Text("${(volume * 100).roundToInt()}%", color = c.muted)
                }
                Slider(
                    value = volume,
                    onValueChange = { settings.setBeepVolume(it) },
                    onValueChangeFinished = { RunController.testBeep(settings.beepVolume.value) },
                    enabled = soundOn,
                    valueRange = 0.05f..1f,
                    colors = SliderDefaults.colors(thumbColor = c.brand, activeTrackColor = c.brand),
                )
                Text(
                    "A share of your phone's alarm volume, which is separate from music. " +
                        "Beeps also come out of the phone's speaker when headphones are connected.",
                    color = c.muted,
                    fontSize = 12.sp,
                )
                if (alarmOff) {
                    Text(
                        "Your phone's alarm volume is at zero, so beeps will be silent. Turn it up in Settings → Sound.",
                        color = c.kindInk(Kind.WORK),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
        dismissButton = {
            TextButton(onClick = { RunController.testBeep(volume) }, enabled = soundOn) { Text("Test") }
        },
    )
}
