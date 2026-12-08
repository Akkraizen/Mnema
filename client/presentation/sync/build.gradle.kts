plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.sync)
            implementation(projects.client.core.generator)
            api(libs.lifecycle.viewmodel)
        }
        jvmTest.dependencies {
            implementation(projects.client.core.testing)
            implementation(projects.client.infra.cryptoSodium)
        }
    }
}
