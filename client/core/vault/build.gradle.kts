plugins {
    id("mnema.kmp.library")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.model)
            api(projects.client.core.crypto)
            implementation(libs.kotlinx.serialization.cbor)
            implementation(libs.kotlinx.serialization.json)
        }
        jvmTest.dependencies {
            implementation(projects.client.core.testing)
            implementation(projects.client.infra.cryptoSodium)
        }
    }
}
