plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.vault)
            api(projects.client.core.graph)
            api(projects.client.core.generator)
            api(projects.client.core.rotation)
            api(projects.client.core.sync)
        }
    }
}
