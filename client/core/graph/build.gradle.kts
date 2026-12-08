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
            api(projects.client.core.model)
            api(projects.client.core.crypto)
            implementation(libs.kotlinx.serialization.cbor)
        }
        jvmTest.dependencies {
            implementation(projects.client.infra.cryptoSodium)
        }
    }
}
