import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryExtension

plugins {
    id("mnema.kmp.compose")
}

kotlin {
    (this as ExtensionAware).extensions.configure<KotlinMultiplatformAndroidLibraryExtension> {
        androidResources.enable = true
    }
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
            implementation(libs.compose.components.resources)
            implementation(libs.material.kolor)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
        }
        jvmMain.dependencies {
            implementation(libs.filekit.dialogs)
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "dev.akkraizen.mnema.ui.resources"
    generateResClass = always
}
