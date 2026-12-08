plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.vault)
            implementation(projects.client.core.graph)
        }
        jvmTest.dependencies {
            implementation(projects.client.core.testing)
            implementation(projects.client.infra.cryptoSodium)
        }
    }
}
