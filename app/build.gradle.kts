plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val buildNumber = providers.gradleProperty("bookGoblinBuildNumber").map(String::toInt).orElse(1)
val updateKey = providers.environmentVariable("BOOKGOBLIN_UPDATE_KEYSTORE")
val releaseName = providers.gradleProperty("bookGoblinVersionName").orElse("0.1")
val releaseStore = providers.environmentVariable("BOOKGOBLIN_RELEASE_KEYSTORE")
val unsignedCandidate = providers.gradleProperty("bookGoblinUnsignedCandidate").orNull == "true"
require(!unsignedCandidate || !releaseStore.isPresent) { "Unsigned CI candidate must not receive the production signing key" }
val syncEnabled = providers.gradleProperty("goblinSyncEnabled").orNull == "true" || providers.gradleProperty("goblinEnginePilot").orNull == "true"
val isolatedPilot = providers.gradleProperty("goblinIsolatedPilot").orNull == "true"
require(!isolatedPilot || providers.gradleProperty("goblinEnginePilot").orNull == "true")
android {
    namespace = "com.bookgoblin"
    compileSdk = 37
    defaultConfig { applicationId = "com.bookgoblin"; minSdk = 26; targetSdk = 37; versionCode = buildNumber.get(); versionName = releaseName.get() }
    defaultConfig {
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["bookGoblinLabel"] = if (isolatedPilot) "BookGoblin Engine Pilot" else "BookGoblin"
        if (isolatedPilot) applicationId = "com.bookgoblin.enginepilot"
    }
    signingConfigs {
        create("production") {
            releaseStore.orNull?.let { storeFile = file(it) }
            // The existing unique BookGoblin key was created with Android's debug signing defaults.
            // Reuse those defaults for certificate continuity, not the default debug keystore.
            storePassword = signingConfigs.getByName("debug").storePassword
            keyAlias = signingConfigs.getByName("debug").keyAlias
            keyPassword = signingConfigs.getByName("debug").keyPassword
        }
    }
    buildTypes { getByName("release") { signingConfig = if (unsignedCandidate) null else signingConfigs.getByName("production"); isDebuggable = false } }
    updateKey.orNull?.let { signingConfigs.getByName("debug").storeFile = file(it) }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    if (syncEnabled) implementation("com.goblinengine:goblinengine-android:0.4.0-alpha.14")
    else implementation("com.fasterxml.jackson.core:jackson-core:2.18.11")
    if (providers.gradleProperty("goblinEnginePilot").orNull == "true") {
        androidTestImplementation("androidx.test:runner:1.6.2")
        androidTestImplementation("androidx.test.ext:junit:1.2.1")
        androidTestImplementation("androidx.test:core:1.6.1")
    }
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation("org.commonmark:commonmark:0.24.0")
    implementation("org.commonmark:commonmark-ext-gfm-tables:0.24.0")
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

if (providers.gradleProperty("goblinEnginePilot").orNull == "true") {
    android.sourceSets.getByName("test").java.srcDir("src/enginePilotTest/kotlin")
    android.sourceSets.getByName("androidTest").java.srcDir("src/engineRuntimeTest/kotlin")
}

android.sourceSets.getByName("main").java.srcDir(
    if (providers.gradleProperty("goblinEnginePilot").orNull == "true") "src/engineDatabase/java" else "src/legacyDatabase/java"
)

android.sourceSets.getByName("main").java.srcDir(if (syncEnabled) "src/engineSync/java" else "src/legacySync/java")
if (syncEnabled) android.sourceSets.getByName("test").java.srcDir("src/engineSyncTest/kotlin")
