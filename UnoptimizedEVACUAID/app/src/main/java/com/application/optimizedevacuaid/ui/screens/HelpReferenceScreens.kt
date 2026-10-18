package com.application.optimizedevacuaid.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.application.optimizedevacuaid.R
import com.application.optimizedevacuaid.data.*

enum class HelpSection(val title: Int, val route: String) {
    HOTLINES(R.string.hotlines_title, "hotlines"),
    SAFETY(R.string.safety_title, "safety"),
    FACILITIES(R.string.facilities_title, "facilities")
}

/** Only explicit user actions launch external apps. No CALL_PHONE permission or automatic calls. */
internal fun openHelpIntent(context: Context, intent: Intent): Boolean = try {
    context.startActivity(intent)
    true
} catch (_: ActivityNotFoundException) { false
} catch (_: SecurityException) { false }

internal fun hotlineDialIntent(number: String) =
    Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number.replace("-", ""), null))

@Composable
private fun ReferencePage(@StringRes title: Int, onBack: () -> Unit,
                          content: LazyListScope.() -> Unit) {
    LazyColumn(Modifier.fillMaxSize().testTag("reference_list"), contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            TextButton(onClick = onBack, modifier = Modifier.testTag("back_to_help")) {
                Text(stringResource(R.string.back_to_help))
            }
            Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        }
        content()
    }
}

@Composable
private fun SourceLink(source: ReferenceSource, onSource: (String) -> Unit) {
    Text(stringResource(R.string.reference_checked, source.checkedOn), style = MaterialTheme.typography.bodySmall)
    TextButton(onClick = { onSource(source.url) }) {
        Text(stringResource(R.string.reference_source, source.label))
    }
}

@Composable
fun HotlinesScreen(onBack: () -> Unit, onDial: (String) -> Boolean, onSource: (String) -> Unit) {
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var failed by rememberSaveable { mutableStateOf(false) }
    ReferencePage(R.string.hotlines_title, onBack) {
        item { Text(stringResource(R.string.hotlines_scope)) }
        if (failed) item { Text(stringResource(R.string.dialer_unavailable), Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        items(HelpResources.hotlines, key = { it.id }) { hotline ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(hotline.name, style = MaterialTheme.typography.titleMedium)
                    SelectionContainer { Text(hotline.number, style = MaterialTheme.typography.headlineSmall) }
                    OutlinedButton(onClick = { selected = hotline.id }, modifier = Modifier.testTag("dial_${hotline.id}")) {
                        Text(stringResource(R.string.open_number, hotline.number))
                    }
                    SourceLink(hotline.source, onSource)
                }
            }
        }
    }
    HelpResources.hotlines.firstOrNull { it.id == selected }?.let { hotline ->
        AlertDialog(onDismissRequest = { selected = null },
            title = { Text(stringResource(R.string.open_number, hotline.number)) },
            text = { Text(stringResource(R.string.hotline_confirmation)) },
            confirmButton = { TextButton(onClick = {
                selected = null; failed = !onDial(hotline.number)
            }, modifier = Modifier.testTag("confirm_dialer")) { Text(stringResource(R.string.open_dialer)) } },
            dismissButton = { TextButton(onClick = { selected = null }) { Text(stringResource(R.string.cancel_action)) } })
    }
}

@Composable
fun SafetyScreen(onBack: () -> Unit, onSource: (String) -> Unit) {
    ReferencePage(R.string.safety_title, onBack) {
        item { Text(stringResource(R.string.safety_scope)) }
        items(HelpResources.guidelines, key = { it.id }) { guideline ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(guideline.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Text(guideline.detail)
                    SourceLink(guideline.source, onSource)
                }
            }
        }
    }
}

@Composable
fun FacilitiesScreen(onBack: () -> Unit, onOpenMap: (String) -> Unit, onSource: (String) -> Unit) {
    ReferencePage(R.string.facilities_title, onBack) {
        item {
            Text(stringResource(R.string.facilities_scope))
            SourceLink(HelpResources.facilityDirectory, onSource)
        }
        items(MUNTINLUPA_EVACUATION_CENTERS, key = { it.id }) { center ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(center.name, style = MaterialTheme.typography.titleMedium)
                    Text(center.address)
                    Text(stringResource(if (center.identityPending) R.string.facility_conflict else R.string.facility_unverified))
                    OutlinedButton(onClick = { onOpenMap(center.id) }, enabled = !center.identityPending,
                        modifier = Modifier.testTag("facility_map_${center.id}")) {
                        Text(stringResource(R.string.facility_map, center.name))
                    }
                }
            }
        }
    }
}
