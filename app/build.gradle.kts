plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
val buildNumber = providers.gradleProperty("bookGoblinBuildNumber").map(String::toInt).orElse(1)
val updateKey = providers.environmentVariable("BOOKGOBLIN_UPDATE_KEYSTORE")
val releaseName = providers.gradleProperty("bookGoblinVersionName").orElse("0.1")
val releaseStore = providers.environmentVariable("BOOKGOBLIN_RELEASE_KEYSTORE")
val releaseStorePassword = providers.environmentVariable("BOOKGOBLIN_RELEASE_STORE_PASSWORD")
val releaseAlias = providers.environmentVariable("BOOKGOBLIN_RELEASE_KEY_ALIAS")
val releaseKeyPassword = providers.environmentVariable("BOOKGOBLIN_RELEASE_KEY_PASSWORD")
android {
    namespace = "com.bookgoblin"
    compileSdk = 35
    defaultConfig { applicationId = "com.bookgoblin"; minSdk = 26; targetSdk = 35; versionCode = buildNumber.get(); versionName = releaseName.get() }
    signingConfigs {
        create("production") {
            releaseStore.orNull?.let { storeFile = file(it) }
            storePassword = releaseStorePassword.orNull
            keyAlias = releaseAlias.orNull
            keyPassword = releaseKeyPassword.orNull
        }
    }
    buildTypes { getByName("release") { signingConfig = signingConfigs.getByName("production"); isDebuggable = false } }
    updateKey.orNull?.let { signingConfigs.getByName("debug").storeFile = file(it) }
    buildFeatures { compose = true }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("io.coil-kt:coil-compose:2.7.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
