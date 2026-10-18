package com.application.optimizedevacuaid.data

import com.application.optimizedevacuaid.core.*
import kotlinx.coroutines.*
import java.io.IOException

enum class FixtureScenario(val argument: String, val id: String) {
    POPULATED("populated", "feature-fixtures-v2"),
    EMPTY("empty", "feature-fixtures-empty-v2"),
    ERROR("error", "feature-fixtures-error-v2");
    companion object { fun from(argument: String) = entries.firstOrNull { it.argument == argument } }
}

/** Construction does not read/preload any feature. Each suspend call constructs and maps
 * the small, unchanged v1 inputs after activation. No file parsing, delay or network. */
fun fixtureFeatureSources(scenario: FixtureScenario = FixtureScenario.POPULATED,
                          dispatcher: CoroutineDispatcher = Dispatchers.Default): FeatureSources {
    val metadata = SourceMetadata("local-fixtures", TaskFixtures.VERSION, SourceKind.LOCAL_FIXTURE)
    fun checkScenario() { if (scenario == FixtureScenario.ERROR) throw IOException("Test source failure") }
    return FeatureSources(
        object : SosDataSource {
            override val metadata = metadata
            override suspend fun submit(request: TestSosRequest): SosResult = withContext(dispatcher) {
                ensureActive(); checkScenario()
                SosResult.LocalCompleted
            }
        },
        object : AlertsDataSource {
            override val metadata = metadata
            override suspend fun load(): List<FeatureEntry> = withContext(dispatcher) {
                ensureActive(); checkScenario()
                if (scenario == FixtureScenario.EMPTY) emptyList()
                else TaskFixtures.alerts().map { FeatureEntry(it.id, it.title, it.detail) }
            }
        },
        object : ContactsDataSource {
            override val metadata = metadata
            override suspend fun load(): List<FeatureEntry> = withContext(dispatcher) {
                ensureActive(); checkScenario()
                if (scenario == FixtureScenario.EMPTY) emptyList()
                else TaskFixtures.contacts().map { FeatureEntry(it.id, it.title, it.detail) }
            }
        }, scenario.id)
}

/** Existing synthetic map inputs kept behind data access, never used for normal routes. */
object DrawingFixture {
    const val VERSION = TaskFixtures.VERSION
    val route: RouteResult.Success get() = TaskFixtures.route
}
