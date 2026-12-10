package app.touchfx.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.touchfx.engine.LightEngine
import app.touchfx.model.DeviceKind

/**
 * Picks the WLEDs that get only the sound (WLED Audio Sync) and play their own sound-reactive
 * effects to it; the others keep getting TouchFx effects. Changes apply at once.
 */
@Composable
fun AudioSyncDialog(onDismiss: () -> Unit) {
    val devices by LightEngine.devices.collectAsStateWithLifecycle()
    val wled = devices.filter { it.kind == DeviceKind.WLED }
    val chosen = wled.filter { it.audioSync }.mapTo(HashSet()) { it.id }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sound Sync only") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "The WLEDs you tick get the phone's audio instead of TouchFx effects and play their own " +
                        "sound-reactive effects to it. In WLED, open Config › Usermods › AudioReactive and set " +
                        "Sync to \"Receive\" (port 11988).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (wled.isEmpty()) {
                    Text(
                        "No WLED devices yet. Add one on the Devices tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                    return@Column
                }
                Spacer(Modifier.padding(top = 8.dp))
                CheckRow(
                    title = "All WLED devices",
                    subtitle = null,
                    box = {
                        TriStateCheckbox(
                            state = when (chosen.size) {
                                0 -> ToggleableState.Off
                                wled.size -> ToggleableState.On
                                else -> ToggleableState.Indeterminate
                            },
                            onClick = null,
                        )
                    },
                    onClick = {
                        LightEngine.setAudioSync(if (chosen.size == wled.size) emptySet() else wled.mapTo(HashSet()) { it.id })
                    },
                )
                HorizontalDivider()
                for (d in wled) {
                    val on = d.id in chosen
                    CheckRow(
                        title = d.name,
                        subtitle = d.host,
                        box = { Checkbox(checked = on, onCheckedChange = null) },
                        onClick = { LightEngine.setAudioSync(if (on) chosen - d.id else chosen + d.id) },
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun CheckRow(title: String, subtitle: String?, box: @Composable () -> Unit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        box()
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
