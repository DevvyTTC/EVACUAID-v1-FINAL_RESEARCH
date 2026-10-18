package com.application.optimizedevacuaid.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.application.optimizedevacuaid.R
import com.application.optimizedevacuaid.core.*

@Composable
fun ContactsScreen(source: SourceMetadata, state: RequestState<List<FeatureEntry>>, onLoad: () -> Unit,
                   resultMarker: Modifier = Modifier, onBack: () -> Unit) =
    FeatureListScreen(R.string.contacts_title, R.string.contacts_empty, FeatureTask.CONTACTS,
        source, state, onLoad, resultMarker, onBack)
