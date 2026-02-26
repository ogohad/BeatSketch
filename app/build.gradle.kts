import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use(::load)
    }
}
val claudeProxyBaseUrl = (
    localProperties.getProperty("CLAUDE_PROXY_BASE_URL")
        ?: (project.findProperty("CLAUDE_PROXY_BASE_URL") as String?)
        ?: System.getenv("CLAUDE_PROXY_BASE_URL")
        ?: "http://10.0.2.2:8787"
).replace("\"", "\\\"")
val claudeProxyToken = (
    localProperties.getProperty("CLAUDE_PROXY_TOKEN")
        ?: (project.findProperty("CLAUDE_PROXY_TOKEN") as String?)
        ?: System.getenv("CLAUDE_PROXY_TOKEN")
        ?: ""
).replace("\"", "\\\"")

android {
    namespace = "com.ohadgev.beatsketch"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ohadgev.beatsketch"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "CLAUDE_PROXY_BASE_URL", "\"$claudeProxyBaseUrl\"")
        buildConfigField("String", "CLAUDE_PROXY_TOKEN", "\"$claudeProxyToken\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.1")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
