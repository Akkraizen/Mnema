plugins {
    id("mnema.jvm.library")
}

dependencies {
    api(projects.client.core.update)
    api(libs.ktor.client.core)
    testImplementation(libs.ktor.client.mock)
}
