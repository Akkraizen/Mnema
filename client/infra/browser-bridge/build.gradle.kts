plugins {
    id("mnema.jvm.library")
}

dependencies {
    api(projects.client.core.browser)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(projects.client.core.testing)
    testImplementation(projects.client.infra.cryptoSodium)
}
