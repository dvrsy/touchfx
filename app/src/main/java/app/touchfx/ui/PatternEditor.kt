package app.touchfx.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.touchfx.effects.Hit
import app.touchfx.effects.Pattern
import app.touchfx.effects.PatternParam
import app.touchfx.engine.LightEngine

/** Which light a pattern plays on and the names of its tracks (see VirtualLogic.patternTracks). */
data class PatternTarget(val lightId: String, val lightName: String, val effectName: String, val tracks: List<String>)

private fun hitColor(h: Hit): Color = when (h) {
    Hit.OFF -> TouchColors.ledOff
    Hit.SOFT -> TouchColors.orange.copy(alpha = 0.4f)
    Hit.LOUD -> TouchColors.orange
}

/** The pattern setting on a light's screen: a small picture of the grid; tap to edit it. */
@Composable
fun PatternRow(param: PatternParam, value: String, target: PatternTarget?, onChange: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val pattern = remember(value) { Pattern.parse(value) }
    val trackCount = target?.tracks?.size ?: pattern.tracks.size.coerceAtLeast(1)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(param.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            OutlinedButton(shape = TouchShapes.control, onClick = { open = true }) { Text("Edit pattern") }
        }
        Spacer(Modifier.height(6.dp))
        Canvas(
            Modifier.fillMaxWidth().height((trackCount * 8).coerceIn(16, 96).dp)
                .clip(RoundedCornerShape(4.dp)).background(TouchColors.well).clickable { open = true }
        ) {
            val cw = size.width / pattern.steps
            val ch = size.height / trackCount
            for (t in 0 until trackCount) for (s in 0 until pattern.steps) {
                drawRect(hitColor(pattern.hit(t, s)), Offset(s * cw + 1f, t * ch + 1f), Size(cw - 2f, ch - 2f))
            }
        }
    }
    if (open) PatternEditorScreen(value, target, onChange, onDismiss = { open = false })
}

/**
 * The drum-machine grid: one row per track (device or part), one column per step. A tap turns a
 * step loud, then soft, then off. Changes go to the light straight away, so it plays what you
 * edit; Preset and Scene save the look with the pattern.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PatternEditorScreen(initial: String, target: PatternTarget?, onChange: (String) -> Unit, onDismiss: () -> Unit) {
    var pattern by remember { mutableStateOf(Pattern.parse(initial)) }
    val tracks = target?.tracks ?: List(pattern.tracks.size.coerceAtLeast(1)) { "Track ${it + 1}" }
    var playing by remember { mutableIntStateOf(-1) }
    var showSaveScene by remember { mutableStateOf(false) }
    var showSavePreset by remember { mutableStateOf(false) }
    if (showSaveScene) SaveSceneDialog(onDismiss = { showSaveScene = false })
    if (showSavePreset && target != null) SavePresetDialog(target.effectName, onDismiss = { showSavePreset = false }) { name ->
        LightEngine.virtuals.value.firstOrNull { it.id == target.lightId }?.let { LightEngine.savePreset(name, it.settings) }
    }
    if (target != null) LaunchedEffect(target.lightId) {
        while (true) withFrameNanos { playing = LightEngine.patternStep(target.lightId) }
    }
    fun set(p: Pattern) { pattern = p; onChange(p.format()) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (target != null) "Pattern · ${target.lightName}" else "Pattern") },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close the pattern") } },
                )
            },
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Steps", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    IconButton(onClick = { set(pattern.withSteps(pattern.steps - 1)) }, enabled = pattern.steps > 1) {
                        Icon(Icons.Rounded.Remove, "Fewer steps")
                    }
                    Text("${pattern.steps}", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { set(pattern.withSteps(pattern.steps + 1)) }, enabled = pattern.steps < Pattern.MAX_STEPS) {
                        Icon(Icons.Rounded.Add, "More steps")
                    }
                }

                // Step numbers, with the beat groups of four marked.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.width(NAME_WIDTH))
                    for (s in 0 until pattern.steps) {
                        Text(
                            if (s % 4 == 0) "${s / 4 + 1}" else "·",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (s == playing) TouchColors.blue else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(start = 2.dp),
                        )
                    }
                }
                tracks.forEachIndexed { t, name ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(NAME_WIDTH).padding(end = 4.dp),
                        )
                        for (s in 0 until pattern.steps) {
                            val hit = pattern.hit(t, s)
                            val shade = if ((s / 4) % 2 == 0) TouchColors.well else Color(0xFF16161A)
                            Box(
                                Modifier.weight(1f).height(40.dp).padding(1.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(shade)
                                    .then(if (s == playing) Modifier.border(2.dp, TouchColors.blue, RoundedCornerShape(3.dp)) else Modifier)
                                    .clickable { set(pattern.with(t, s, hit.next())) }
                                    .padding(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(hitColor(hit)),
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(shape = TouchShapes.control, onClick = { set(Pattern.empty(pattern.steps, pattern.tracks.size)) }) { Text("Clear") }
                    OutlinedButton(shape = TouchShapes.control, onClick = { set(Pattern.parse(Pattern.DEFAULT).withSteps(pattern.steps)) }) { Text("Example") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (target != null) {
                        OutlinedButton(shape = TouchShapes.control, onClick = { showSavePreset = true }) { Text("Save as preset") }
                    }
                    OutlinedButton(shape = TouchShapes.control, onClick = { showSaveScene = true }) { Text("Save as scene") }
                }
                Text(
                    "Each row is a track: a device of the group, or a part of the strip. Tap a step to make it " +
                        "loud, tap again for soft, and once more to switch it off. The light plays the pattern " +
                        "while you edit; the blue frame shows the step it is on. Speed, Step on, Order and Trail " +
                        "in the effect's settings decide how the steps play, and the XY pad works as usual. " +
                        "A preset keeps this effect's settings with the pattern; a scene keeps the look of your lights.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val NAME_WIDTH = 64.dp
