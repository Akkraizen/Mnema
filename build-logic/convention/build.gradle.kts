plugins {
    `kotlin-dsl`
}

kotlin {
    jvmToolchain(25)
}

dependencies {
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.compose.gradle.plugin)
    compileOnly(libs.compose.compiler.gradle.plugin)
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = "mnema.kmp.library"
            implementationClass = "KmpLibraryConventionPlugin"
        }
        register("kmpCompose") {
            id = "mnema.kmp.compose"
            implementationClass = "KmpComposeConventionPlugin"
        }
        register("jvmLibrary") {
            id = "mnema.jvm.library"
            implementationClass = "JvmLibraryConventionPlugin"
        }
        register("androidLibrary") {
            id = "mnema.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidApplication") {
            id = "mnema.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("architectureCheck") {
            id = "mnema.architecture"
            implementationClass = "ArchitectureCheckPlugin"
        }
        register("serverService") {
            id = "mnema.server.service"
            implementationClass = "ServerServiceConventionPlugin"
        }
    }
}
