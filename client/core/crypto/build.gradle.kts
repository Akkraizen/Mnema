plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.common)
            api(projects.client.core.model)
        }
        jvmTest.dependencies {
            implementation(projects.client.infra.cryptoSodium)
        }
    }
}
