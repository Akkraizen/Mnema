plugins {
    id("mnema.android.library")
}

dependencies {
    api(projects.client.core.vault)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit")
}
