import java.io.File
import java.util.zip.ZipFile
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.compose.reload.gradle.ComposeHotRun

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
}

kotlin {
    jvmToolchain(libs.versions.jvm.toolchain.get().toInt())
}

dependencies {
    implementation(projects.client.app.shell)
    implementation(projects.client.ui)
    implementation(projects.client.infra.keystoreWindows)
    implementation(projects.client.infra.browserBridge)
    implementation(projects.client.infra.browserInstall)
    implementation(projects.client.infra.desktopUpdate)
    implementation(projects.client.app.browserHost)
    implementation(projects.client.infra.sshAgent)
    implementation(libs.compose.material3)
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.jna)
    implementation(libs.jna.platform)
}

compose.desktop {
    application {
        mainClass = "dev.akkraizen.mnema.app.desktop.MainKt"
        jvmArgs += listOf("--enable-native-access=ALL-UNNAMED")
        providers.gradleProperty("mnema.packagingJavaHome").orNull?.let { javaHome = it }
        nativeDistributions {
            targetFormats(TargetFormat.AppImage)
            packageName = "Mnema"
            packageVersion = project.version.toString().substringBefore('-')
            vendor = "Mnema"
            description = "Personal account manager"
            modules("java.instrument", "java.management", "java.sql", "jdk.security.auth", "jdk.unsupported")
            windows {
                iconFile.set(project.file("icons/mnema.ico"))
            }
            linux {
                iconFile.set(project.file("icons/mnema.png"))
            }
        }
    }
}

val browserExtensionSources = rootProject.layout.projectDirectory.dir("client/browser-extension")
val bundledBrowserExtension = providers.gradleProperty("mnema.withoutBrowserExtension").orNull != "true"
val npmCommand = if (System.getProperty("os.name").lowercase().startsWith("windows")) "npm.cmd" else "npm"
val browserExtensionVersion = project.version.toString().substringBefore('-')
val generatedBrowserExtension = layout.buildDirectory.dir("generated/browser-extension")

val installBrowserExtensionDependencies = tasks.register<Exec>("installBrowserExtensionDependencies") {
    group = "build"
    description = "Installs the pinned npm dependencies of the browser extension."
    workingDir(browserExtensionSources)
    commandLine(npmCommand, "ci", "--no-audit", "--no-fund")
    inputs.files(browserExtensionSources.file("package.json"), browserExtensionSources.file("package-lock.json"))
    outputs.dir(browserExtensionSources.dir("node_modules"))
}

val buildBrowserExtension = tasks.register<Exec>("buildBrowserExtension") {
    group = "build"
    description = "Builds the Firefox and Chromium browser extensions."
    dependsOn(installBrowserExtensionDependencies)
    workingDir(browserExtensionSources)
    commandLine(npmCommand, "run", "build")
    environment("MNEMA_EXTENSION_VERSION", browserExtensionVersion)
    inputs.dir(browserExtensionSources.dir("src"))
    inputs.files(browserExtensionSources.file("build.mjs"), browserExtensionSources.file("bundle.mjs"), browserExtensionSources.file("package-lock.json"))
    inputs.property("version", browserExtensionVersion)
    outputs.dirs(browserExtensionSources.dir("dist"), browserExtensionSources.dir("dist-chromium"))
}

val signedBrowserExtension = browserExtensionSources.file("signed/mnema-$browserExtensionVersion.xpi").asFile
val bundledExtensionDirectory = generatedBrowserExtension.map { it.dir("browser-extension") }

val packageBrowserExtension = if (signedBrowserExtension.isFile) {
    tasks.register<Copy>("packageBrowserExtension") {
        group = "build"
        description = "Bundles the Mozilla-signed .xpi of this app version that the desktop app installs."
        val signed = signedBrowserExtension
        val expectedVersion = browserExtensionVersion
        from(signed) { rename { "mnema.xpi" } }
        into(bundledExtensionDirectory)
        doFirst {
            val manifest = ZipFile(signed).use { zip ->
                zip.getEntry("manifest.json")?.let { entry -> zip.getInputStream(entry).use { it.readBytes().decodeToString() } }
            } ?: throw GradleException("$signed has no manifest.json")
            val version = Regex(""""version"\s*:\s*"([^"]+)"""").find(manifest)?.groupValues?.get(1)
            if (version != expectedVersion) throw GradleException("$signed carries version $version, the app is $expectedVersion")
        }
    }
} else {
    tasks.register<Zip>("packageBrowserExtension") {
        group = "build"
        description = "Packs the unsigned Firefox extension into the .xpi that the desktop app installs."
        dependsOn(buildBrowserExtension)
        from(browserExtensionSources.dir("dist"))
        archiveFileName.set("mnema.xpi")
        destinationDirectory.set(bundledExtensionDirectory)
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true
    }
}

if (bundledBrowserExtension) {
    sourceSets.main { resources.srcDir(generatedBrowserExtension) }
    tasks.named("processResources") { dependsOn(packageBrowserExtension) }
}

val updateRepository = providers.gradleProperty("mnema.updateRepository").orElse("")
val releaseSigners = providers.fileContents(rootProject.layout.projectDirectory.file("release/allowed_signers")).asText.orElse("")
val generatedUpdateConfiguration = layout.buildDirectory.dir("generated/update-configuration")

val writeUpdateConfiguration = tasks.register("writeUpdateConfiguration") {
    group = "build"
    description = "Writes the GitHub repository and the release signing key that the desktop app checks updates against."
    val output = generatedUpdateConfiguration.map { it.file("update/release.properties") }
    val repository = updateRepository
    val signers = releaseSigners
    inputs.property("repository", repository)
    inputs.property("signers", signers)
    outputs.file(output)
    doLast {
        val signer = signers.get().lineSequence().map(String::trim).firstOrNull { it.isNotEmpty() && !it.startsWith("#") }.orEmpty()
        output.get().asFile.apply {
            parentFile.mkdirs()
            writeText("repository=${repository.get().trim()}\nsigner=$signer\n")
        }
    }
}

sourceSets.main { resources.srcDir(generatedUpdateConfiguration) }
tasks.named("processResources") { dependsOn(writeUpdateConfiguration) }

val installerVersion = project.version.toString().substringBefore('-')
val innoSetupCompilerCandidates = listOfNotNull(
    providers.gradleProperty("mnema.innoSetupCompiler").orNull,
    System.getenv("ProgramFiles(x86)")?.let { "$it\\Inno Setup 6\\ISCC.exe" },
    System.getenv("ProgramFiles")?.let { "$it\\Inno Setup 6\\ISCC.exe" },
    System.getenv("LOCALAPPDATA")?.let { "$it\\Programs\\Inno Setup 6\\ISCC.exe" },
)

tasks.register<Exec>("packageWindowsInstaller") {
    group = "distribution"
    description = "Builds the per-user Windows installer Mnema-windows-<version>.exe with Inno Setup."
    dependsOn("createDistributable")
    val image = layout.buildDirectory.dir("compose/binaries/main/app/Mnema")
    val output = layout.buildDirectory.dir("compose/binaries/main/installer")
    val script = layout.projectDirectory.file("installer/mnema.iss")
    val icon = layout.projectDirectory.file("icons/mnema.ico")
    val candidates = innoSetupCompilerCandidates
    val version = installerVersion
    inputs.dir(image)
    inputs.files(script, icon)
    inputs.property("version", version)
    outputs.dir(output)
    argumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "/Q",
                "/DAppVersion=$version",
                "/DSourceDir=${image.get().asFile.absolutePath}",
                "/DOutputDir=${output.get().asFile.absolutePath}",
                "/DIconFile=${icon.asFile.absolutePath}",
                script.asFile.absolutePath,
            )
        },
    )
    doFirst {
        executable = candidates.firstOrNull { File(it).isFile }
            ?: throw GradleException("Inno Setup 6 was not found. Install it (winget install JRSoftware.InnoSetup) or set mnema.innoSetupCompiler to the path of ISCC.exe.")
    }
}

val desktopMainClass = "dev.akkraizen.mnema.app.desktop.MainKt"
val demoVaultDirectory = layout.buildDirectory.dir("demo-vault").get().asFile.absolutePath

fun JavaExec.useDemoVault() {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
    environment("MNEMA_DEMO", "true")
    environment("MNEMA_DATA_DIR", demoVaultDirectory)
}

tasks.register<JavaExec>("runDemo") {
    group = "application"
    description = "Runs the desktop app on a separate vault filled with demo data."
    mainClass.set(desktopMainClass)
    classpath = sourceSets.main.get().runtimeClasspath
    useDemoVault()
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(libs.versions.jvm.toolchain.get().toInt())) })
}

tasks.register<ComposeHotRun>("hotRunDemo") {
    group = "application"
    description = "Runs the desktop app with Compose Hot Reload on the demo vault."
    mainClass.set(desktopMainClass)
    useDemoVault()
}
