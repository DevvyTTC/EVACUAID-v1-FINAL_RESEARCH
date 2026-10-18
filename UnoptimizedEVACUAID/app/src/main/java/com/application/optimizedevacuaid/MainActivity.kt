package com.application.optimizedevacuaid

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.application.optimizedevacuaid.benchmark.TaskEvents
import com.application.optimizedevacuaid.core.LocationPermission
import com.application.optimizedevacuaid.core.TaskContext
import com.application.optimizedevacuaid.core.FeatureSources
import com.application.optimizedevacuaid.data.DrawingFixture
import com.application.optimizedevacuaid.location.readLocationPermission
import com.application.optimizedevacuaid.ui.screens.*
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import com.application.optimizedevacuaid.util.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
        enableEdgeToEdge()
        permission = readLocationPermission(this)
        setContent {
            var theme by rememberSaveable { mutableStateOf("System") }
            var ready by remember { mutableStateOf(false) }
            val events = remember { TaskEvents(TaskContext(scenario = "online-map-demo-v1",
                dataSource = "osrm-mapnik-device-location", dataVersion = "live-unversioned",
                inputBoundary = "activation_callback_elapsed_realtime_ns", trigger = "map_tab_activation")) }
            DisposableEffect(events) { onDispose { events.close() } }
            LaunchedEffect(Unit) {
                theme = withContext(Dispatchers.IO) {
                    configureMap(applicationContext)
                    ThemeManager.getSavedTheme(applicationContext)
                }
                ready = true
            }
            UnoptimizedEVACUAIDTheme(themeMode = theme) {
                if (ready) EvacuaidApp(permission, {
                    permissionLauncher.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION,
                        android.Manifest.permission.ACCESS_COARSE_LOCATION))
                }, theme, { value ->
                    theme = value
                    lifecycleScope.launch(Dispatchers.IO) { ThemeManager.saveTheme(applicationContext, value) }
                }, events)
                else Surface(Modifier.fillMaxSize()) { Text("Loading EVACUAID…", Modifier.padding(24.dp)) }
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
                initialDestination: AppDestinations = AppDestinations.MAP,
                featureSources: FeatureSources? = null, controlledMap: Boolean = false,
                diagnosticAttemptId: String = "manual") {
    var destination by rememberSaveable { mutableStateOf(initialDestination) }
    val tabState = rememberSaveableStateHolder()
    var facilityRequest by rememberSaveable { mutableStateOf<String?>(null) }
    var returnToFacilities by rememberSaveable { mutableStateOf(false) }
    val backToFacilities: () -> Unit = { destination = AppDestinations.HELP; returnToFacilities = false }
    BackHandler(enabled = destination == AppDestinations.MAP && returnToFacilities, onBack = backToFacilities)
    var mapToken by remember { mutableIntStateOf(0) }
    NavigationSuiteScaffold(navigationSuiteItems = {
        AppDestinations.entries.forEach { item -> item(
            icon = { Icon(painterResource(item.icon), stringResource(item.label), Modifier.size(24.dp)) },
            label = { Text(stringResource(item.label)) }, selected = item == destination,
            onClick = {
                if (!controlledMap && item == AppDestinations.MAP && destination != item)
                    mapToken = events.begin("map_readiness_activation")
                returnToFacilities = false
                destination = item
            }) }
    }) {
        Scaffold(topBar = { CenterAlignedTopAppBar(title = { Text("EVACUAID") }) }) { padding ->
            val modifier = Modifier.padding(padding)
            tabState.SaveableStateProvider(destination.name) { when (destination) {
                AppDestinations.MAP -> if (controlledMap)
                    MapScreen(modifier, fixture = true, fixtureToken = 1, diagnosticRoute = DrawingFixture.route)
                    else MapScreen(modifier, permission, requestPermission, events, mapToken,
                        requestedCenterId = facilityRequest, onCenterRequestConsumed = { facilityRequest = null },
                        onBackToFacilities = if (returnToFacilities) backToFacilities else null)
                AppDestinations.HELP -> ServicesNavigation(modifier, featureSources, events, diagnosticAttemptId,
                    onOpenFacility = { id ->
                        facilityRequest = id; returnToFacilities = true; mapToken = 0
                        destination = AppDestinations.MAP
                    }, allowExternalActions = !controlledMap)
                AppDestinations.SETTINGS -> SettingsScreen(modifier, theme, onTheme)
            } }
        }
    }
}

enum class AppDestinations(val label: Int, val icon: Int) {
    HELP(R.string.nav_help, R.drawable.ic_help), MAP(R.string.nav_map, R.drawable.ic_map),
    SETTINGS(R.string.nav_settings, R.drawable.ic_settings)
}
