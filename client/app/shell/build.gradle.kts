plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.presentation.unlock)
            api(projects.client.presentation.items)
            api(projects.client.presentation.editor)
            api(projects.client.presentation.graph)
            api(projects.client.presentation.audit)
            api(projects.client.presentation.rotation)
            api(projects.client.presentation.settings)
            api(projects.client.presentation.sync)
            api(projects.client.presentation.transfer)
            api(projects.client.presentation.browser)
            api(projects.client.infra.cryptoSodium)
            api(projects.client.infra.database)
            api(projects.client.infra.clipboard)
            implementation(projects.client.infra.syncClient)
            implementation(projects.client.infra.telegram)
            implementation(projects.client.infra.breachCheck)
            implementation(projects.client.infra.importers)
            implementation(projects.client.infra.emailAliases)
            api(libs.koin.core)
            api(libs.ktor.client.core)
            api(libs.koin.core.viewmodel)
        }
        jvmMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        jvmTest.dependencies {
            implementation(projects.client.core.testing)
            implementation(libs.koin.test)
        }
    }
}
