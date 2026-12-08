plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.sync)
            implementation(projects.shared.protocol)
            api(libs.ktor.client.core)
            implementation(libs.ktor.client.content.negotiation)
            implementation(libs.ktor.serialization.json)
        }
        jvmTest.dependencies {
            implementation(libs.ktor.client.mock)
        }
    }
}
