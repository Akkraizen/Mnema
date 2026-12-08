plugins {
    id("mnema.android.library")
}

dependencies {
    api(projects.client.core.vault)
    api(libs.androidx.biometric)
}
