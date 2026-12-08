plugins {
    id("mnema.kmp.library")
}

val tdlightNatives = libs.tdlight.natives.get()

fun tdlightNatives(classifier: String): String = "${tdlightNatives.module}:${tdlightNatives.versionConstraint.requiredVersion}:$classifier"

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.core.rotation)
        }
        jvmMain.dependencies {
            implementation(project.dependencies.platform(libs.tdlight.bom))
            implementation(libs.tdlight.java)
            runtimeOnly(tdlightNatives("windows_amd64"))
        }
        jvmTest.dependencies {
            runtimeOnly(tdlightNatives("linux_amd64_gnu_ssl3"))
        }
    }
}
