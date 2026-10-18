package com.application.optimizedevacuaid.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.application.optimizedevacuaid.R
import com.application.optimizedevacuaid.core.*

@Composable
fun AlertsScreen(source: SourceMetadata, state: RequestState<List<FeatureEntry>>, onLoad: () -> Unit,
                 resultMarker: Modifier = Modifier, onBack: () -> Unit) =
    FeatureListScreen(R.string.alerts_title, R.string.alerts_empty, FeatureTask.ALERTS,
        source, state, onLoad, resultMarker, onBack)
