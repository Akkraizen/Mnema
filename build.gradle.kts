import org.cyclonedx.gradle.CyclonedxAggregateTask
import org.cyclonedx.gradle.CyclonedxDirectTask
import org.cyclonedx.model.Component

plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.sqldelight) apply false
    alias(libs.plugins.cyclonedx)
    id("mnema.architecture")
}

allprojects {
    val parentGroup = parent?.path?.removePrefix(":")?.replace(':', '.')?.takeIf { it.isNotEmpty() }
    group = listOfNotNull("dev.akkraizen.mnema", parentGroup).joinToString(".")
    version = "1.0.0"

    tasks.withType<AbstractArchiveTask>().configureEach {
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }

    tasks.withType<CyclonedxDirectTask>().configureEach {
        includeConfigs = listOf("(?i).*runtimeClasspath")
        skipConfigs = listOf("(?i).*(test|debug|demo).*")
        includeBomSerialNumber = false
        includeBuildSystem = false
    }
}

tasks.named<CyclonedxAggregateTask>("cyclonedxBom") {
    projectType = Component.Type.APPLICATION
    componentName = "mnema"
    componentVersion = version.toString()
    includeBomSerialNumber = false
    includeBuildSystem = false
}

tasks.named("checkArchitecture") {
    dependsOn(gradle.includedBuild("build-logic").task(":convention:test"))
}
