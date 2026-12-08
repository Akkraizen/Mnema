plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.model)
            api(projects.client.core.crypto)
        }
        jvmTest.dependencies {
            implementation(projects.client.infra.cryptoSodium)
        }
    }
}
