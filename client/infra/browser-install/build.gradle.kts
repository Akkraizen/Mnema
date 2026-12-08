plugins {
    id("mnema.jvm.library")
}

dependencies {
    api(projects.client.core.browser)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.jna)
    implementation(libs.jna.platform)
}
