package app.touchfx.ui

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Workspaces
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.touchfx.engine.LightEngine
import app.touchfx.service.CaptureConsentActivity
import app.touchfx.service.EngineService

class MainActivity : ComponentActivity() {

    private val permissions =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            EngineService.start(this)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TouchTheme {
                // Keep every screen clear of the system bars and camera cutout at the sides
                // (in landscape they sit left or right); top and bottom are left to each screen.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                ) {
                    AppRoot(
                        onStart = { EngineService.start(this@MainActivity) },
                        onStop = { EngineService.stop(this@MainActivity) },
                        onRequestPhoneAudio = {
                            startActivity(Intent(this@MainActivity, CaptureConsentActivity::class.java))
                        },
                    )
                }
            }
        }
        if (savedInstanceState == null) startWithPermissions()
    }

    private fun startWithPermissions() {
        val needed = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (needed.isEmpty()) EngineService.start(this) else permissions.launch(needed.toTypedArray())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot(onStart: () -> Unit, onStop: () -> Unit, onRequestPhoneAudio: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    // Held here, above the screens a tab opens, so coming back finds each list where it was.
    val lightsList = rememberLazyGridState()
    val scenesList = rememberLazyGridState()
    var openDeviceId by rememberSaveable { mutableStateOf<String?>(null) }
    var openWledId by rememberSaveable { mutableStateOf<String?>(null) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var showSaveScene by rememberSaveable { mutableStateOf(false) }
    // Group editor: null = closed, "" = new group, otherwise the group's id.
    var editGroup by rememberSaveable { mutableStateOf<String?>(null) }
    val running by LightEngine.running.collectAsStateWithLifecycle()

    val wledId = openWledId
    if (wledId != null) {
        WledWebScreen(deviceId = wledId, onBack = { openWledId = null })
        return
    }
    val group = editGroup
    if (group != null) {
        GroupEditScreen(
            virtualId = group.ifEmpty { null },
            onBack = { editGroup = null },
            onSaved = { id -> editGroup = null; openDeviceId = id },
        )
        return
    }
    val deviceId = openDeviceId
    if (deviceId != null) {
        BackHandler { openDeviceId = null }
        LightScreen(
            virtualId = deviceId,
            onBack = { openDeviceId = null },
            onOpenWled = { openWledId = it },
            onEditGroup = { editGroup = it },
        )
        return
    }

    // The tab bar sits at the bottom, or down the left side when the screen is wide; there its
    // action button goes to the top of the rail so it doesn't cover the content.
    val wide = isWide()
    val tabs = listOf(
        Icons.Rounded.Lightbulb to "Lights", Icons.Rounded.AutoAwesome to "Scenes",
        Icons.Rounded.GraphicEq to "Audio", Icons.Rounded.Router to "Devices",
    )
    val action: Triple<ImageVector, String, () -> Unit>? = when (tab) {
        0 -> Triple(Icons.Rounded.Workspaces, "New group") { editGroup = "" }
        1 -> Triple(Icons.Rounded.Save, "Save scene") { showSaveScene = true }
        3 -> Triple(Icons.Rounded.Add, "Add device") { showAdd = true }
        else -> null
    }
    Row(Modifier.fillMaxSize()) {
    if (wide) {
        NavigationRail(
            header = {
                action?.let { (icon, label, onClick) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 8.dp)) {
                        FloatingActionButton(onClick = onClick) { Icon(icon, label) }
                        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            },
        ) {
            Spacer(Modifier.weight(1f))
            tabs.forEachIndexed { i, (icon, label) ->
                NavigationRailItem(
                    selected = tab == i, onClick = { tab = i },
                    icon = { Icon(icon, null) }, label = { Text(label) },
                )
            }
            Spacer(Modifier.weight(1f))
        }
    }
    Scaffold(
        modifier = Modifier.weight(1f),
        topBar = {
            TopAppBar(
                title = { Text("TouchFx", fontWeight = FontWeight.Bold) },
                actions = {
                    FilledTonalButton(shape = TouchShapes.control, 
                        onClick = if (running) onStop else onStart,
                        modifier = Modifier.padding(end = 8.dp),
                    ) {
                        Icon(
                            if (running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                        )
                        Text(if (running) " Stop" else " Start")
                    }
                    AppMenu()
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
            )
        },
        bottomBar = {
            if (!wide) NavigationBar {
                tabs.forEachIndexed { i, (icon, label) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, null) }, label = { Text(label) },
                    )
                }
            }
        },
        floatingActionButton = {
            if (!wide) action?.let { (icon, label, onClick) ->
                ExtendedFloatingActionButton(onClick = onClick, icon = { Icon(icon, null) }, text = { Text(label) })
            }
        },
    ) { padding ->
        when (tab) {
            0 -> LightsScreen(
                padding = padding,
                listState = lightsList,
                running = running,
                onStart = onStart,
                onOpen = { openDeviceId = it },
                onOpenWled = { openWledId = it },
            )
            1 -> ScenesScreen(padding = padding, listState = scenesList)
            3 -> DevicesScreen(padding = padding, onOpenWled = { openWledId = it })
            else -> AudioScreen(padding = padding, onRequestPhoneAudio = onRequestPhoneAudio)
        }
    }
    }

    if (showAdd) AddDeviceSheet(onDismiss = { showAdd = false })
    if (showSaveScene) SaveSceneDialog(onDismiss = { showSaveScene = false })
}
