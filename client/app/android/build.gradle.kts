plugins {
    id("mnema.android.application")
}

android {
    namespace = "dev.akkraizen.mnema.app.android"
    defaultConfig {
        applicationId = "dev.akkraizen.mnema"
        versionCode = 1
        versionName = project.version.toString()
    }
    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}

dependencies {
    implementation(projects.client.app.shell)
    implementation(projects.client.ui)
    implementation(projects.client.infra.keystoreAndroid)
    implementation(projects.client.infra.autofillAndroid)
    implementation(libs.androidx.activity.compose)
    implementation(libs.koin.android)
    implementation(libs.kotlinx.coroutines.android)
}
