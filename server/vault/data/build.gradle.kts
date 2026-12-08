plugins {
    id("mnema.jvm.library")
}

dependencies {
    api(projects.server.vault.domain)
    api(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.flyway.core)
    implementation(libs.flyway.postgresql)
    implementation(libs.hikari)
    implementation(libs.libsodium.bindings)
    runtimeOnly(libs.postgresql)
    testImplementation(libs.h2)
}
