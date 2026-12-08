plugins {
    id("mnema.kmp.library")
    alias(libs.plugins.sqldelight)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.vault)
            api(projects.client.core.sync)
            api(libs.sqldelight.runtime)
        }
        jvmMain.dependencies {
            api(libs.sqldelight.sqlite.driver)
        }
        androidMain.dependencies {
            api(libs.sqldelight.android.driver)
        }
        jvmTest.dependencies {
            implementation(projects.client.core.testing)
            implementation(projects.client.infra.cryptoSodium)
        }
    }
}

sqldelight {
    databases {
        create("MnemaDatabase") {
            packageName.set("dev.akkraizen.mnema.infra.database")
        }
    }
}
