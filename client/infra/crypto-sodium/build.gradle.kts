plugins {
    id("mnema.kmp.library")
}

kotlin {
    sourceSets {
        all {
            languageSettings.optIn("kotlin.ExperimentalUnsignedTypes")
        }
        commonMain.dependencies {
            api(projects.client.core.crypto)
            implementation(libs.libsodium.bindings)
        }
        jvmMain.dependencies {
            implementation(libs.jna)
        }
        androidMain.dependencies {
            compileOnly(libs.jna)
        }
    }
}
