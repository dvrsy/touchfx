package app.touchfx.ui

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.touchfx.effects.Effects
import app.touchfx.effects.ParamValues
import app.touchfx.effects.Touch
import app.touchfx.engine.LightEngine
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import app.touchfx.effects.PathParam
import app.touchfx.effects.CanvasParam
import app.touchfx.effects.PathRecorder
import app.touchfx.effects.PlasmaPath
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Play an effect live by touch (Touch Plasma): a picture of the light as it looks now; every
 * finger on it goes to the effect while it moves, several at once. Below it, the effect's
 * settings, to change while playing. Nothing about the fingers is saved.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TouchScreen(lightId: String, onDismiss: () -> Unit) {
    val virtuals by LightEngine.virtuals.collectAsStateWithLifecycle()
    val previews by LightEngine.previews.collectAsStateWithLifecycle()
    val light = virtuals.firstOrNull { it.id == lightId } ?: return
    val info = Effects.info(light.settings.effectId)
    val config = light.settings.config(info.id)
    val values = remember(info.id, config) { ParamValues(info.params, config) }
    /** Fingers now down, 0..1 of the picture, for drawing them. */
    var fingers by remember { mutableStateOf<List<Touch>>(emptyList()) }
    DisposableEffect(lightId) { onDispose { LightEngine.setTouches(lightId, emptyList()) } }
    fun setPath(text: String) = LightEngine.updateSettings(lightId) { it.withValue("path", text) }

    // ---- recording a loop: the fingers at every beat position, for a whole loop
    val hasPath = info.params.any { it is PathParam }
    val saved = remember(values) { PlasmaPath.parse(values.s("path")) }
    var bars by remember { mutableIntStateOf(saved?.bars ?: 4) }
    var recorder by remember { mutableStateOf<PathRecorder?>(null) }
    /** The loop before recording started, brought back if the recording is stopped. */
    var before by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }
    /** Count-in shown before recording: 3, 2, 1; 0 while recording or idle. */
    var count by remember { mutableIntStateOf(0) }
    /** Beat position now (count + phase), to show where the loop is. */
    var beat by remember { mutableDoubleStateOf(0.0) }
    LaunchedEffect(Unit) {
        while (true) withFrameNanos { beat = LightEngine.loopBeat }
    }
    // ---- a painting is kept with the settings after each stroke (so presets and scenes keep it)
    val paints = info.params.any { it is CanvasParam }
    if (paints) LaunchedEffect(lightId) {
        while (true) {
            withFrameNanos { }
            val painting = LightEngine.painting(lightId) ?: continue
            val saved = LightEngine.virtuals.value.firstOrNull { it.id == lightId }?.settings?.config(info.id)?.get("canvas")
            if (painting != saved) LightEngine.updateSettings(lightId) { it.withValue("canvas", painting) }
        }
    }

    LaunchedEffect(recorder) {
        val r = recorder ?: return@LaunchedEffect
        // Start once the beat moves: without a tempo (silence, no tap tempo) it waits.
        val still = LightEngine.loopBeat
        var started = false
        while (!r.done) {
            withFrameNanos { }
            val now = LightEngine.loopBeat
            if (!started && now == still) continue
            started = true
            r.add(now, fingers)
            count = r.countIn.takeIf { it <= COUNT_IN } ?: 0 // nothing until the count's first beat
            progress = r.progress
        }
        count = 0
        setPath(r.result().format())
        recorder = null
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("${info.name} · ${light.name}") },
                    navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close") } },
                )
            },
        ) { padding ->
            val pixels = previews[lightId]
            // Portrait: the touch area above its controls. Wide: the touch area on the left.
            val padArea: @Composable (Modifier) -> Unit = { area ->
                BoxWithConstraints(area, contentAlignment = Alignment.Center) {
                    val n = max(1, pixels?.size ?: 1)
                    val h = light.rows.coerceIn(1, n)
                    val w = max(1, n / h)
                    // The light's shape, within limits so it stays easy to touch.
                    val aspect = (w.toFloat() / h).coerceIn(0.5f, 4f)
                    // Wide: it also has to fit the height beside the controls.
                    val fitH = if (constraints.hasBoundedHeight) maxHeight.value * aspect else Float.MAX_VALUE
                    val padW = minOf(maxWidth.value, 420f * aspect, fitH).dp
                    Canvas(
                        Modifier.size(padW, padW / aspect)
                            .clip(RoundedCornerShape(6.dp))
                            .background(TouchColors.well)
                            .pointerInput(lightId) {
                                fun send(list: List<Touch>) { fingers = list; LightEngine.setTouches(lightId, list) }
                                awaitEachGesture {
                                    // The finger counts as soon as it touches, so a tap is enough.
                                    val first = awaitFirstDown(requireUnconsumed = false)
                                    send(listOf(Touch((first.position.x / size.width).coerceIn(0f, 1f), (first.position.y / size.height).coerceIn(0f, 1f), first.id.value)))
                                    first.consume()
                                    do {
                                        val event = awaitPointerEvent()
                                        // Fingers in the order they came down, so each keeps its centre.
                                        val down = event.changes.filter { it.pressed }.sortedBy { it.id.value }
                                        send(down.map {
                                            Touch((it.position.x / size.width).coerceIn(0f, 1f), (it.position.y / size.height).coerceIn(0f, 1f), it.id.value)
                                        })
                                        event.changes.forEach { it.consume() }
                                    } while (down.isNotEmpty())
                                    send(emptyList())
                                }
                            },
                    ) {
                        if (pixels != null) {
                            val cw = size.width / w; val ch = size.height / h
                            for (y in 0 until h) for (x in 0 until w) {
                                val px = pixels.getOrNull(y * w + x) ?: 0
                                if (px != 0) drawRect(rgbColor(px), Offset(x * cw, y * ch), Size(cw + 0.5f, ch + 0.5f))
                            }
                        }
                        for (f in fingers) {
                            drawCircle(TouchColors.blue, radius = 40f, center = Offset(f.x * size.width, f.y * size.height), style = Stroke(width = 4f))
                        }
                    }
                    // The count-in, big over the picture (it doesn't catch touches).
                    if (count > 0) {
                        Text("$count", style = MaterialTheme.typography.displayLarge, color = TouchColors.orange)
                    }
                }
            }
            val controls: @Composable ColumnScope.() -> Unit = {
                if (hasPath) {
                    Text("Loop", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Bars", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        SingleChoiceSegmentedButtonRow {
                            PlasmaPath.BARS.forEachIndexed { k, b ->
                                SegmentedButton(
                                    selected = bars == b, enabled = recorder == null, onClick = { bars = b },
                                    shape = segmentShape(k, PlasmaPath.BARS.size), icon = {},
                                ) { Text("$b") }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val r = recorder
                        if (r == null) {
                            Button(shape = TouchShapes.control, onClick = {
                                before = values.s("path")
                                setPath("") // the old loop mustn't play while you record
                                progress = 0f
                                count = 0
                                recorder = PathRecorder(bars, countInBeats = COUNT_IN)
                            }) { Text("Record") }
                            OutlinedButton(shape = TouchShapes.control, enabled = saved != null, onClick = { setPath("") }) { Text("Clear") }
                        } else {
                            OutlinedButton(shape = TouchShapes.control, onClick = { recorder = null; count = 0; setPath(before) }) { Text("Stop") }
                        }
                        Text(
                            when {
                                r != null && !r.armed -> "Waiting for the beat…"
                                r != null && progress == 0f -> if (count > 0) "Get ready: $count" else "Get ready…"
                                r != null -> "Recording: bar ${(progress * r.bars).toInt().coerceAtMost(r.bars - 1) + 1} of ${r.bars}"
                                saved != null -> "Playing: bar ${(Math.floorMod(floor(beat).toLong(), saved.beats.toLong()) / 4) + 1} of ${saved.bars}"
                                else -> "No loop recorded"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (r != null) TouchColors.orange else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (recorder != null) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
                if (paints) {
                    OutlinedButton(shape = TouchShapes.control, onClick = {
                        LightEngine.updateSettings(lightId) { it.withValue("canvas", "") }
                    }) { Text("Clear painting") }
                }
                Text(
                    (info.touchHint ?: "") + (if (hasPath) "\n\nRecord keeps what your fingers do for the chosen " +
                        "number of bars, in time with the music, then plays it as a loop that follows the tempo; it " +
                        "stops by itself. Touching takes over while your finger is down. Presets and scenes keep " +
                        "the loop." else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                info.params.filter { it !is PathParam && it !is CanvasParam && it.key !in setOf("gradient_roll", "rotate", "flip_horizontal", "flip_vertical", "blur", "mirror", "flip") }.forEach { param ->
                    ParamControl(param, values) { v -> LightEngine.updateSettings(lightId) { it.withValue(param.key, v) } }
                }
            }
            if (isWide()) {
                Row(
                    Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp).padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    padArea(Modifier.weight(0.62f).fillMaxHeight())
                    Column(
                        Modifier.weight(0.38f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        content = controls,
                    )
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp).padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    padArea(Modifier.fillMaxWidth())
                    controls()
                }
            }
        }
    }
}

/** Beats counted in (3, 2, 1) after Record before recording starts. */
private const val COUNT_IN = 3
