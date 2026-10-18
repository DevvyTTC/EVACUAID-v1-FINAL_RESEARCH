package com.application.optimizedevacuaid.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.testTag
import com.application.optimizedevacuaid.R
import com.application.optimizedevacuaid.core.*

@Composable
fun SosScreen(source: SourceMetadata, state: RequestState<SosResult>, onSubmit: () -> Unit,
              resultMarker: Modifier = Modifier, onBack: () -> Unit) {
    FeatureLayout(R.string.sos_title, source, onBack, scrollable = true) {
        Text(stringResource(R.string.sos_instructions))
        when (state) {
            RequestState.Ready -> Text(stringResource(R.string.feature_ready))
            RequestState.Loading -> FeatureLoading()
            RequestState.Failure -> Text(stringResource(R.string.sos_error), resultMarker)
            RequestState.Cancelled -> Text(stringResource(R.string.feature_cancelled), resultMarker)
            is RequestState.Success -> Text(stringResource(when (state.value) {
                SosResult.LocalCompleted -> R.string.sos_local_result
                SosResult.BackendUnavailable -> R.string.sos_backend_unavailable
                is SosResult.TestServerRecorded -> R.string.sos_test_server_recorded
            }), resultMarker.testTag("result_sos"))
        }
        Button(onClick = onSubmit, enabled = state != RequestState.Loading,
            modifier = Modifier.fillMaxWidth().testTag("task_sos")) {
            Text(stringResource(R.string.sos_submit))
        }
    }
}
