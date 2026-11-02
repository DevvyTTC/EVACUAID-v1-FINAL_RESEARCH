plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.application.optimizedevacuaid"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.application.optimizedevacuaid"
        minSdk = 29
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            manifestPlaceholders["researchCleartext"] = "true"
            buildConfigField("boolean", "BENCHMARK_EVENTS", "true")
        }
        release {
            manifestPlaceholders["researchCleartext"] = "false"
            buildConfigField("boolean", "BENCHMARK_EVENTS", "false")
            optimization {
                enable = false
            }
        }
        create("benchmark") {
            initWith(getByName("release"))
            manifestPlaceholders["researchCleartext"] = "true"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
            buildConfigField("boolean", "BENCHMARK_EVENTS", "true")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    bundle { language { enableSplit = false } }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    defaultConfig {
        // Optimized candidate forked from the shared unoptimized baseline; optimization effects unmeasured.
        buildConfigField("String", "VARIANT_LABEL", "\"optimized-candidate\"")
        val serverUrl = providers.gradleProperty("researchServerUrl").orElse("http://10.0.2.2:8000").get()
        require(serverUrl.matches(Regex("https?://[A-Za-z0-9._:-]+")))
        buildConfigField("String", "RESEARCH_SERVER_URL", "\"$serverUrl\"")
        val buildId = providers.gradleProperty("buildId").orElse("local-unversioned").get()
        require(buildId.matches(Regex("[A-Za-z0-9._-]+")))
        buildConfigField("String", "BUILD_ID", "\"$buildId\"")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.osmdroid.android)
    testImplementation(libs.junit)
    testImplementation(libs.json.test)
    testImplementation(libs.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
