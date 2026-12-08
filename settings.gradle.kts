enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://mvn.mchv.eu/repository/mchv/") {
            content {
                includeGroup("it.tdlight")
            }
        }
    }
}

rootProject.name = "mnema"

include(
    ":shared:protocol",
)

val serverOnly = providers.gradleProperty("mnema.serverOnly").orNull == "true"

if (!serverOnly) include(
    ":client:core:common",
    ":client:core:model",
    ":client:core:crypto",
    ":client:core:vault",
    ":client:core:graph",
    ":client:core:generator",
    ":client:core:rotation",
    ":client:core:sync",
    ":client:core:browser",
    ":client:core:ssh",
    ":client:core:update",
    ":client:core:testing",
)

if (!serverOnly) include(
    ":client:infra:crypto-sodium",
    ":client:infra:database",
    ":client:infra:keystore-android",
    ":client:infra:keystore-windows",
    ":client:infra:clipboard",
    ":client:infra:sync-client",
    ":client:infra:autofill-android",
    ":client:infra:telegram",
    ":client:infra:breach-check",
    ":client:infra:email-aliases",
    ":client:infra:browser-bridge",
    ":client:infra:ssh-agent",
    ":client:infra:browser-install",
    ":client:infra:desktop-update",
    ":client:infra:importers",
)

if (!serverOnly) include(
    ":client:presentation:unlock",
    ":client:presentation:items",
    ":client:presentation:editor",
    ":client:presentation:graph",
    ":client:presentation:audit",
    ":client:presentation:rotation",
    ":client:presentation:settings",
    ":client:presentation:sync",
    ":client:presentation:transfer",
    ":client:presentation:browser",
    ":client:ui",
    ":client:app:shell",
    ":client:app:android",
    ":client:app:desktop",
    ":client:app:browser-host",
)

include(
    ":server:vault:domain",
    ":server:vault:data",
    ":server:vault:api",
    ":server:vault:app",
)
