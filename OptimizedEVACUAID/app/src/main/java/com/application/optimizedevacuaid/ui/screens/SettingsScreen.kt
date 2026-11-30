package com.application.optimizedevacuaid.ui.screens

import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.application.optimizedevacuaid.ui.theme.UnoptimizedEVACUAIDTheme
import com.application.optimizedevacuaid.util.CacheManager
import com.application.optimizedevacuaid.util.LanguageManager
import com.application.optimizedevacuaid.util.ThemeManager

enum class SettingsSubMenu {
    NONE, MANAGE_DATA
}

@Composable
fun SettingsScreen(modifier: Modifier = Modifier, selectedTheme: String = "System", onThemeSelected: (String) -> Unit = {}) {
    val context = LocalContext.current
    var selectedLanguage by rememberSaveable { mutableStateOf(LanguageManager.getSavedLanguage(context)) }

    var showLanguageDialog by remember { mutableStateOf(false) }
    var showThemeDialog by remember { mutableStateOf(false) }
    var currentSubMenu by rememberSaveable { mutableStateOf(SettingsSubMenu.NONE) }

    Crossfade(targetState = currentSubMenu, label = "SettingsNavigation") { screen ->
        when (screen) {
            SettingsSubMenu.NONE -> {
                Column(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(vertical = 8.dp)
                ) {
                    SettingItem(
                        title = "Theme color",
                        value = selectedTheme,
                        onClick = { showThemeDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingItem(
                        title = "Language",
                        value = selectedLanguage,
                        onClick = { showLanguageDialog = true }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingItem(
                        title = "Manage Data",
                        onClick = { currentSubMenu = SettingsSubMenu.MANAGE_DATA }
                    )
                }
            }

            SettingsSubMenu.MANAGE_DATA -> {
                ManageDataScreen(
                    modifier = modifier,
                    onBack = { currentSubMenu = SettingsSubMenu.NONE }
                )
            }
        }
    }

    if (showThemeDialog) {
        ThemePickerDialog(
            currentTheme = selectedTheme,
            onThemeSelected = { newTheme ->
                onThemeSelected(newTheme)
                showThemeDialog = false
            },
            onDismissRequest = { showThemeDialog = false }
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            currentLanguage = selectedLanguage,
            onLanguageSelected = { newLanguage ->
                selectedLanguage = newLanguage
                LanguageManager.saveLanguage(context, newLanguage)
                showLanguageDialog = false
            },
            onDismissRequest = { showLanguageDialog = false }
        )
    }
}

@Composable
fun ManageDataScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit
) {
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    var clearing by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    contentDescription = "Back"
                )
            }
            Text(
                text = "Manage Data",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        SettingItem(
            title = "Clear Cache",
            onClick = {
                if (!clearing) {
                    clearing = true
                    scope.launch {
                        try {
                            val result = withContext(Dispatchers.IO) { CacheManager.clearAppCache(context.applicationContext) }
                            Toast.makeText(context, "Deleted ${CacheManager.formatBytes(result.bytesFreed)}; ${result.failures} files could not be deleted. Map downloads retained.", Toast.LENGTH_LONG).show()
                        } finally { clearing = false }
                    }
                }
            }
        )

        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        Spacer(modifier = Modifier.height(32.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Button(
                onClick = { /* unresponsive */ },
                modifier = Modifier.fillMaxWidth(0.8f),
                enabled = false // Make it unresponsive
            ) {
                Text("Log-in")
            }
            Text(
                text = "Experimental Log-in Feature",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
fun SettingItem(
    title: String,
    value: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ThemePickerDialog(
    currentTheme: String,
    onThemeSelected: (String) -> Unit,
    onDismissRequest: () -> Unit
) {
    val themes = ThemeManager.THEMES

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = "Select Theme Color") },
        text = {
            Column(Modifier.selectableGroup()) {
                themes.forEach { theme ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .selectable(
                                selected = (theme == currentTheme),
                                onClick = { onThemeSelected(theme) },
                                role = Role.RadioButton
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (theme == currentTheme),
                            onClick = null
                        )
                        Text(
                            text = theme,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun LanguagePickerDialog(
    currentLanguage: String,
    onLanguageSelected: (String) -> Unit,
    onDismissRequest: () -> Unit
) {
    val languages = LanguageManager.LANGUAGES

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = "Select Language") },
        text = {
            Column(Modifier.selectableGroup()) {
                languages.forEach { language ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .selectable(
                                selected = (language == currentLanguage),
                                onClick = { onLanguageSelected(language) },
                                role = Role.RadioButton
                            )
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = (language == currentLanguage),
                            onClick = null // null recommended for accessibility with screen readers
                        )
                        Text(
                            text = language,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismissRequest) {
                Text("Cancel")
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
fun SettingsScreenPreview() {
    UnoptimizedEVACUAIDTheme {
        SettingsScreen()
    }
}

@Preview(showBackground = true)
@Composable
fun ManageDataScreenPreview() {
    UnoptimizedEVACUAIDTheme {
        ManageDataScreen(onBack = {})
    }
}
