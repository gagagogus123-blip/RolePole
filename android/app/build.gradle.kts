// android/app/build.gradle.kts
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}
val openCodeApiKey = localProps.getProperty("opencode.api.key", "")

android {
    namespace = "com.rolepole.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.rolepole.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 16
        versionName = "0.5.1"

        buildConfigField("String", "OPENCODE_API_KEY", "\"$openCodeApiKey\"")
        buildConfigField("String", "GITHUB_REPO", "\"gagagogus123-blip/RolePole\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Подпись debug-ключом: релизы RolePole исторически ставятся поверх
            // APK с сертификатом "Android Debug" (CN=Android, O=Android).
            // Другой ключ сломает автообновление у уже установленных сборок.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    testImplementation("junit:junit:4.13.2")
}
