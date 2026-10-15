package com.application.optimizedevacuaid

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.PreviewScreenSizes
import com.application.optimizedevacuaid.ui.screens.MapScreen
import com.application.optimizedevacuaid.ui.screens.SettingsScreen
import com.application.optimizedevacuaid.ui.screens.HelpScreen
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import com.application.optimizedevacuaid.util.LanguageManager
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle

import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight


class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Apply saved language preference on launch
        val savedLanguage = LanguageManager.getSavedLanguage(applicationContext)
        LanguageManager.applyLocale(applicationContext, savedLanguage)

        // Optimized OSMDroid Configuration
        org.osmdroid.config.Configuration.getInstance().load(
            applicationContext,
            getSharedPreferences("${packageName}_preferences", Context.MODE_PRIVATE)
        )
        org.osmdroid.config.Configuration.getInstance().userAgentValue = packageName

        setContent {
            UnoptimizedEVACUAIDTheme {
                UnoptimizedEVACUAIDApp()
            }
        }
    }
}

// Green ribbon
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvacuaidTopBar(onSettingsClick: () -> Unit = {}) {
    CenterAlignedTopAppBar(
        title = {
            Text(
                text = "EVACUAID",
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = Color.White,
            )
        },
        actions = {
            IconButton(onClick = onSettingsClick) {
                Icon(
                    imageVector = Icons.Default.AccountCircle,
                    contentDescription = "More",
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color(0xFF00E676),
        )
    )
}

@PreviewScreenSizes
@Composable
fun UnoptimizedEVACUAIDApp() {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestinations.MAP) }

    // Request permissions on app start
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Handle permission results if needed
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(
            arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION,

            )
        )
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            AppDestinations.entries.forEach {
                item(
                    icon = {
                        Icon(
                            painter = painterResource(it.icon),
                            contentDescription = it.label,
                            modifier = Modifier.size(24.dp)
                        )
                    },
                    label = {
                        Text(
                            text = it.label,
                            fontSize = 12.sp
                        )
                    },
                    selected = it == currentDestination,
                    onClick = { currentDestination = it }
                )
            }
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                EvacuaidTopBar {
                    // Action when settings icon is tapped
                }
            }
        ) { innerPadding ->
            val modifier = Modifier.padding(innerPadding)
            when (currentDestination) {
                AppDestinations.SETTINGS -> SettingsScreen(modifier)
                AppDestinations.MAP -> MapScreen(modifier)
                AppDestinations.HELP -> HelpScreen(modifier)
            }
        }
    }
}


enum class AppDestinations(
    val label: String,
    val icon: Int,
) {
    HELP("Help", R.drawable.ic_help),
    MAP("Map", R.drawable.ic_map),
    SETTINGS("Settings", R.drawable.ic_settings),
}
