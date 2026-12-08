plugins {
    id("mnema.jvm.library")
}

dependencies {
    api(projects.client.core.vault)
    implementation(libs.jna)
    implementation(libs.jna.platform)
    testImplementation(projects.client.infra.cryptoSodium)
}
