package com.application.optimizedevacuaid.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.application.optimizedevacuaid.R
import com.application.optimizedevacuaid.core.FeatureTask

/** Navigation only. Sources are read by the selected feature, never by this menu. */
@Composable
fun HelpScreen(onOpen: (FeatureTask) -> Unit, modifier: Modifier = Modifier,
               onReference: (HelpSection) -> Unit = {}) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.services_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.services_scope))
        FeatureTask.entries.forEach { task ->
            val title = when (task) {
                FeatureTask.SOS -> R.string.sos_title
                FeatureTask.ALERTS -> R.string.alerts_title
                FeatureTask.CONTACTS -> R.string.contacts_title
            }
            Button(onClick = { onOpen(task) }, modifier = Modifier.fillMaxWidth()
                .testTag(if (task == FeatureTask.SOS) "open_sos" else "task_${task.id}")) { Text(stringResource(title)) }
        }
        HorizontalDivider()
        Text(stringResource(R.string.reference_title), style = MaterialTheme.typography.titleLarge)
        HelpSection.entries.forEach { section ->
            OutlinedButton(onClick = { onReference(section) }, modifier = Modifier.fillMaxWidth().testTag("open_${section.route}")) {
                Text(stringResource(section.title))
            }
        }
    }
}
