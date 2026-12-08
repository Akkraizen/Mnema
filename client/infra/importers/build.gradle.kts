plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.vault)
            implementation(projects.client.core.generator)
            implementation(libs.kotlinx.serialization.json)
        }
    }
}
