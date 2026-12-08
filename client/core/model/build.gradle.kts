plugins {
    id("mnema.kmp.library")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        all {
            languageSettings.optIn("kotlinx.serialization.ExperimentalSerializationApi")
        }
        commonMain.dependencies {
            api(projects.client.core.common)
            implementation(libs.kotlinx.serialization.cbor)
        }
    }
}
