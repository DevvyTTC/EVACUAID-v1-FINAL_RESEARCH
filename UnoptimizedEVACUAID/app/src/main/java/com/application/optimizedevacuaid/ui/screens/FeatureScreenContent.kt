package com.application.optimizedevacuaid.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.*
import com.application.optimizedevacuaid.R
import com.application.optimizedevacuaid.core.*

@Composable
internal fun FeatureLayout(@StringRes title: Int, source: SourceMetadata, onBack: () -> Unit,
                           scrollable: Boolean = false,
                           content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TextButton(onClick = onBack, modifier = Modifier.testTag("back_to_help")) {
            Text(stringResource(R.string.back_to_help))
        }
        Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
        Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.small) {
            Text(stringResource(if (source.kind == SourceKind.LOCAL_FIXTURE) R.string.local_fixture_indicator
                else R.string.test_backend_indicator), Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
        content()
    }
}

@Composable
internal fun FeatureLoading() {
    Row(Modifier.semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(24.dp))
        Text(stringResource(R.string.feature_processing))
    }
}

@Composable
internal fun FeatureListScreen(@StringRes title: Int, @StringRes empty: Int, task: FeatureTask,
                               source: SourceMetadata, state: RequestState<List<FeatureEntry>>,
                               onLoad: () -> Unit, resultMarker: Modifier, onBack: () -> Unit) {
    FeatureLayout(title, source, onBack) {
        when (state) {
            RequestState.Ready -> Text(stringResource(R.string.feature_ready))
            RequestState.Loading -> FeatureLoading()
            RequestState.Failure -> Text(stringResource(R.string.feature_load_error), resultMarker)
            RequestState.Cancelled -> Text(stringResource(R.string.feature_cancelled), resultMarker)
            is RequestState.Success -> {
                if (state.value.isEmpty()) Text(stringResource(empty), resultMarker.testTag("empty_${task.id}"))
                else LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(state.value, key = { _, entry -> entry.id }) { index, entry ->
                        // The first designated visible card owns the endpoint, not the list/spinner container.
                        Card(Modifier.fillMaxWidth().then(if (index == 0) resultMarker else Modifier)
                            .testTag("${task.id}_${entry.id}")) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(entry.title, style = MaterialTheme.typography.titleMedium)
                                Text(entry.detail, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
        }
        if (state !is RequestState.Success && state != RequestState.Loading) {
            Button(onClick = onLoad, modifier = Modifier.testTag("retry_${task.id}")) {
                Text(stringResource(R.string.feature_retry))
            }
        }
    }
}
