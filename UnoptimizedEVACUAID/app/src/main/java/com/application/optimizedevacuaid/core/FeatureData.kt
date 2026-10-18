package com.application.optimizedevacuaid.core

enum class FeatureTask(val id: String) { SOS("sos"), ALERTS("alerts"), CONTACTS("contacts") }
enum class SourceKind { LOCAL_FIXTURE, TEST_BACKEND }
data class SourceMetadata(val id: String, val version: String, val kind: SourceKind)
data class FeatureEntry(val id: String, val title: String, val detail: String)

/** No personal location or operational recipient is accepted by this test-only boundary. */
data class TestSosRequest(val idempotencyKey: String) {
    init { require(idempotencyKey.isNotBlank()) }
}
sealed interface SosResult {
    data object LocalCompleted : SosResult
    data object BackendUnavailable : SosResult
    // A future authenticated test adapter may return this; local fixtures never do.
    data class TestServerRecorded(val recordId: String) : SosResult
}
interface SosDataSource {
    val metadata: SourceMetadata
    suspend fun submit(request: TestSosRequest): SosResult
}
interface AlertsDataSource {
    val metadata: SourceMetadata
    suspend fun load(): List<FeatureEntry>
}
interface ContactsDataSource {
    val metadata: SourceMetadata
    suspend fun load(): List<FeatureEntry>
}
data class FeatureSources(val sos: SosDataSource, val alerts: AlertsDataSource,
                          val contacts: ContactsDataSource, val scenario: String) {
    fun metadata(task: FeatureTask): SourceMetadata = when (task) {
        FeatureTask.SOS -> sos.metadata
        FeatureTask.ALERTS -> alerts.metadata
        FeatureTask.CONTACTS -> contacts.metadata
    }
    fun context(task: FeatureTask, trigger: String, attemptId: String) = metadata(task).let {
        TaskContext(scenario = scenario, dataSource = it.id, dataVersion = it.version,
            inputBoundary = "activation_callback_elapsed_realtime_ns", trigger = trigger, attemptId = attemptId)
    }
}
