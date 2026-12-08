plugins {
    id("mnema.server.service")
}

application {
    mainClass.set("dev.akkraizen.mnema.server.vault.app.VaultApplicationKt")
    applicationName = "mnema-vault"
    applicationDefaultJvmArgs = listOf("--enable-native-access=ALL-UNNAMED")
}

dependencies {
    implementation(projects.server.vault.api)
    implementation(projects.server.vault.data)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.server.forwarded.header)
    implementation(libs.ktor.server.body.limit)
    implementation(projects.shared.protocol)
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.h2)
    implementation(libs.logback)
}
