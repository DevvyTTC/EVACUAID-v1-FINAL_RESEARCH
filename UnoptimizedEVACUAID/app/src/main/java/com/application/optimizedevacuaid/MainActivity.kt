package com.application.optimizedevacuaid

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.application.optimizedevacuaid.benchmark.TaskEvents
import com.application.optimizedevacuaid.core.LocationPermission
import com.application.optimizedevacuaid.location.readLocationPermission
import com.application.optimizedevacuaid.ui.screens.*
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import com.application.optimizedevacuaid.util.*
import org.osmdroid.config.Configuration

class MainActivity : ComponentActivity() {
    private var permission by mutableStateOf(LocationPermission.DENIED)
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        permission = readLocationPermission(this)
    }
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LanguageManager.localizedContext(newBase))
    }
    override fun onResume() { super.onResume(); permission = readLocationPermission(this) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The runner force-stops and verifies process absence before starting this launcher.
        val measuredMap = BuildConfig.BUILD_TYPE == "benchmark" &&
            intent.getStringExtra("task") == "map_readiness" && intent.hasExtra("session_id")
        val cacheOnly = measuredMap && intent.getBooleanExtra("benchmark_cache_only", false)
        val events = TaskEvents(intent.getStringExtra("session_id") ?: "manual", measuredMap, cacheOnly)
        val mapStart = if (measuredMap && savedInstanceState == null) {
            events.begin("map_readiness", "process_start_elapsed_realtime",
                android.os.Process.getStartElapsedRealtime() * 1_000_000L)
        } else 0
        val timeout = intent.getLongExtra("timeout_ms", 25_000L).coerceIn(1_000L, 120_000L)
        enableEdgeToEdge()
        permission = readLocationPermission(this)
        configureMap(applicationContext)
        setContent {
            var theme by rememberSaveable { mutableStateOf(ThemeManager.getSavedTheme(applicationContext)) }
            DisposableEffect(events) { onDispose { events.close() } }
            UnoptimizedEVACUAIDTheme(themeMode = theme) {
                EvacuaidApp(permission, {
                    permissionLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION))
                }, theme, { value ->
                    theme = value
                    ThemeManager.saveTheme(applicationContext, value)
                }, events, mapStart, measuredMap, cacheOnly, timeout)
            }
        }
    }
}

/** Disk/configuration work only. MapView construction remains on the main thread. */
fun configureMap(context: Context) {
    Configuration.getInstance().load(context, context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE))
    Configuration.getInstance().userAgentValue = "EVACUAID/1.0 (${context.packageName})"
    Configuration.getInstance().osmdroidBasePath = java.io.File(context.cacheDir, "osmdroid")
    Configuration.getInstance().osmdroidTileCache = java.io.File(context.cacheDir, "osmdroid/tiles")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvacuaidApp(permission: LocationPermission, requestPermission: () -> Unit,
                theme: String, onTheme: (String) -> Unit, events: TaskEvents,
                launchToken: Int = 0, fixedViewport: Boolean = false, cacheOnly: Boolean = false,
                timeoutMillis: Long = 25_000L) {
    var destination by rememberSaveable { mutableStateOf(AppDestinations.MAP) }
    var mapToken by remember { mutableIntStateOf(launchToken) }
    NavigationSuiteScaffold(navigationSuiteItems = {
        AppDestinations.entries.forEach { item -> item(
            icon = { Icon(painterResource(item.icon), stringResource(item.label), Modifier.size(24.dp)) },
            label = { Text(stringResource(item.label)) }, selected = item == destination,
            onClick = {
                if (item == AppDestinations.MAP && destination != item) mapToken = events.begin("map_readiness_activation")
                destination = item
            }) }
    }) {
        Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("EVACUAID") }) }) { padding ->
            val modifier = Modifier.padding(padding)
            when (destination) {
                AppDestinations.MAP -> MapScreen(modifier, permission, requestPermission, events, mapToken,
                    fixedViewport = fixedViewport, cacheOnly = cacheOnly, timeoutMillis = timeoutMillis)
                AppDestinations.HELP -> HelpScreen(modifier, events, openRoute = { destination = AppDestinations.MAP })
                AppDestinations.SETTINGS -> SettingsScreen(modifier, theme, onTheme)
            }
        }
    }
}

enum class AppDestinations(val label: Int, val icon: Int) {
    HELP(R.string.nav_help, R.drawable.ic_help), MAP(R.string.nav_map, R.drawable.ic_map),
    SETTINGS(R.string.nav_settings, R.drawable.ic_settings)
}
