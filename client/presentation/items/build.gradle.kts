plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.vault)
            api(projects.client.core.generator)
            api(libs.lifecycle.viewmodel)
        }
        jvmTest.dependencies {
            implementation(projects.client.core.testing)
            implementation(projects.client.infra.cryptoSodium)
        }
    }
}
