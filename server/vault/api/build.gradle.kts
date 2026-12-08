plugins {
    id("mnema.jvm.library")
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(projects.server.vault.domain)
    implementation(projects.shared.protocol)
    api(libs.ktor.server.core)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.rate.limit)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.ktor.client.content.negotiation)
    testImplementation(projects.server.vault.data)
    testImplementation(libs.h2)
}
