plugins {
    id("mnema.jvm.library")
}

dependencies {
    api(projects.client.core.ssh)
    implementation(libs.jna)
    implementation(libs.jna.platform)
    testImplementation(projects.client.core.testing)
    testImplementation(projects.client.infra.cryptoSodium)
}
