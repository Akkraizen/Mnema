# Releases

A release is a set of build artifacts, an SBOM, a `SHA256SUMS` file that lists them, and the owner's signature over that file. Anyone can rebuild the artifacts from the tagged sources, check that the checksums match, and check that the owner signed them.

## Building

Release builds run in the same container as every other build:

```bash
docker run --rm -v "$PWD:/src" -w /src -e ANDROID_HOME=/opt/android-sdk -e SOURCE_DATE_EPOCH=<release time> eclipse-temurin:25-jdk sh scripts/release.sh
```

`scripts/release.sh` builds:

| Artifact | Gradle task |
|---|---|
| `mnema-vault-<version>.tar`, the server distribution | `:server:vault:app:distTar` |
| `Mnema-<os>-<arch>-<version>.jar`, the desktop app as one JAR for the build platform | `:client:app:desktop:packageUberJarForCurrentOS` |
| `android-release-unsigned.apk` | `:client:app:android:assembleRelease` |
| `mnema-browser-extension-<version>.xpi`, the Mozilla-signed Firefox extension, when `client/browser-extension/signed` holds it | copied as it is |
| `mnema-sbom.json`, a CycloneDX 1.6 SBOM of every runtime dependency | `cyclonedxBom` |

Without an Android SDK it builds the server and its SBOM only. The artifacts and `SHA256SUMS` land in `build/release`.

## Reproducibility

- Every archive task (JAR, ZIP, TAR, APK contents) is built with file timestamps dropped and a fixed file order, set for all projects in the root `build.gradle.kts`.
- The SBOM has no serial number and no build-system reference. The CycloneDX plugin always stamps the current time, so `scripts/release.sh` replaces the document timestamp with `SOURCE_DATE_EPOCH` (the Unix time of the release commit or tag; 1970-01-01 when unset). Set the same value when rebuilding a release to compare it.
- Dependency versions are fixed in `gradle/libs.versions.toml`, the Gradle version in the wrapper, and the JDK by the container image and the toolchain.
- `scripts/release.sh --verify` copies the sources twice, builds each copy in a different directory with the build cache off, and fails if the two `SHA256SUMS` files differ.

The Windows installer `Mnema-windows-<version>.exe` comes from Inno Setup over the jpackage app image and writes timestamps, so it is not reproducible. They are built on Windows by the owner, listed in `SHA256SUMS` and covered by the signature, but cannot be rebuilt byte for byte. Packaging needs a full JDK 25 with `jpackage`; the JetBrains runtime bundled with Android Studio and IntelliJ IDEA has none, and `checkRuntime` then fails with "'jpackage.exe' is missing". When Gradle runs on such a runtime, point packaging at a full JDK with `mnema.packagingJavaHome` in `~/.gradle/gradle.properties` (for example `mnema.packagingJavaHome=C:/Users/<you>/.jdks/jbr-25.0.3`) or on the command line as `-Pmnema.packagingJavaHome=<path>`. The APK is released unsigned for comparison; the installable APK is signed with the owner's key using `apksigner`, and its contents without the signature block match the unsigned one.

## Release workflow

The workflow `.github/workflows/release.yml` builds a complete release on GitHub and leaves it as a draft release. It runs on every pushed tag `v*` and by hand (Actions → Release → Run workflow). Start a release by pushing the tag: `git tag v<version>` and `git push origin v<version>`. The workflow token cannot create a tag on a commit whose history changes `.github/workflows`, so the draft release is always made for a tag the owner pushed; a run by hand needs that tag to exist and to point to the commit it builds, so run it on the tag to repeat a release.

One run signs everything that has a key configured: the browser extension through Mozilla, the APK with the owner's Android key, and `SHA256SUMS` with the release key. Authenticode signing of the Windows installer is not part of it; the installer and the desktop update rely on the signed `SHA256SUMS`, and Windows SmartScreen warns about the unsigned installer on first download.

1. `version` reads `version` from the root `build.gradle.kts`, fails when a pushed tag is not `v<version>` or, in a run by hand, when the tag `v<version>` is missing or points to another commit, notes whether `client/browser-extension/signed/mnema-<version>.xpi` is committed, and warns when `release/allowed_signers` has no Ed25519 key or `gradle.properties` has no `mnema.updateRepository`, because the desktop app of such a release never checks for updates. `SOURCE_DATE_EPOCH` is the time of the built commit.
2. `check` runs `scripts/check.sh`. No artifact is built when it fails.
3. `extension` runs only when no signed extension for the version is committed. It signs the extension on addons.mozilla.org with `npm run sign`, using the `WEB_EXT_API_KEY` and `WEB_EXT_API_SECRET` secrets of the `addons-mozilla-org` environment, and keeps the `.xpi` as the `signed-extension` artifact for 90 days. Both build jobs put it at `client/browser-extension/signed`, so the desktop app bundles the signed package and the release carries it as `mnema-browser-extension-<version>.xpi`. Mozilla signs each version once, so when addons.mozilla.org already has the version, `npm run sign` downloads its signed package instead of uploading it again; a new run for the same version therefore works without any manual step.
4. `commit-extension` runs after a successful `extension` and commits `client/browser-extension/signed/mnema-<version>.xpi` to the default branch with the run's token, so later runs for the version skip `extension`. It is the only job besides `draft` with write access, and it never sees a key. When branch protection rejects the push, the job fails without stopping the release; commit the `signed-extension` artifact by hand.
5. `release-linux` runs `scripts/release.sh` on an Ubuntu runner with JDK 25, Node.js 22 and the runner's Android SDK, and fails when the server distribution, the Linux desktop JAR, the unsigned APK, the SBOM or the signed extension is missing.
6. `release-windows` installs Inno Setup when the runner lacks it and builds `Mnema-windows-<version>.exe` and the Windows desktop JAR.
7. `sign` runs in the `release-signing` environment. With an Android keystore it aligns `android-release-unsigned.apk` with `zipalign`, signs it with `apksigner` (schemes v1 to v3) into `mnema-android-<version>.apk` and prints the certificate; the unsigned APK stays in the release for comparison. It then writes `SHA256SUMS` over all files and, with the release key, signs it into `SHA256SUMS.sig` and checks the signature and every checksum with `scripts/verify-release.sh` against `release/allowed_signers`, so a key that does not match the one built into the app fails the run. Keys are written to owner-only temporary files and deleted when the step ends.
8. `draft` creates the draft release `v<version>` on the built commit with every file, `SHA256SUMS` and, when signed, `SHA256SUMS.sig`. When a draft for that tag already exists, it replaces its files and notes and removes a stale `SHA256SUMS.sig`; when the release is already published, it fails. It has write access to the repository but never sees a key, and the jobs that see keys cannot write to the repository.

Secrets of the GitHub environment `release-signing` (Settings → Environments → New environment):

| Secret | Value |
|---|---|
| `RELEASE_SIGNING_KEY` | The whole OpenSSH private key file, from `-----BEGIN OPENSSH PRIVATE KEY-----` to the end line. It must be the Ed25519 key whose public half is in `release/allowed_signers`. |
| `RELEASE_SIGNING_KEY_PASSPHRASE` | Its passphrase, when it has one. The job removes the passphrase from a temporary copy of the key. |
| `ANDROID_KEYSTORE` | The Android signing keystore (JKS or PKCS12) in Base64, for example from `[Convert]::ToBase64String([IO.File]::ReadAllBytes("mnema-release.jks"))`. |
| `ANDROID_KEYSTORE_PASSWORD` | The keystore password. |
| `ANDROID_KEY_ALIAS` | The alias of the key in the keystore. |
| `ANDROID_KEY_PASSWORD` | The key password, when it differs from the keystore password. |

Android accepts an update only when it is signed with the same key as the installed app, so keep the keystore and its passwords; a lost key means uninstalling and reinstalling the app. A keystore is created with `keytool -genkeypair -v -keystore mnema-release.jks -keyalg EC -groupname secp256r1 -validity 10000 -alias mnema`.

Add a required reviewer to both environments and restrict their deployment branches and tags to `main` and `v*`, so that nothing is signed until the owner approves it; a run then asks for approval twice, before `extension` and before `sign`. Without a secret the matching step warns and skips: without the Android keystore the release has only the unsigned APK, and without `RELEASE_SIGNING_KEY` the draft is unsigned; then download `SHA256SUMS` from the draft, sign it with `scripts/sign-release.ps1 -Key <path to the private key> -Release <folder with SHA256SUMS>`, upload `SHA256SUMS.sig` and publish. Either way, installed apps ignore the draft until it is published; `scripts/verify-release.ps1` on the downloaded files checks it first.

A desktop JAR built with an extension signed in the run is reproducible only with that `.xpi`: to rebuild the release from the tagged sources, put `mnema-browser-extension-<version>.xpi` from the release at `client/browser-extension/signed/mnema-<version>.xpi` first, or commit it after the release.

The runners build outside the release container, so a rebuild in the container can differ; the Linux artifacts are still checked against their sources by rebuilding with the same `SOURCE_DATE_EPOCH`.

## Signing the browser extension

The Firefox extension is signed by Mozilla as an unlisted add-on: addons.mozilla.org signs it after an automatic review and does not list or publish it. A signed extension installs in every Firefox-based browser, including ordinary Firefox and Zen, which refuse unsigned add-ons.

1. Create an account on addons.mozilla.org and an API key at https://addons.mozilla.org/developers/addon/api/key/. Keep the JWT issuer and secret outside the repository.
2. Raise `version` in the root `build.gradle.kts`. Mozilla signs each version once, and the extension carries the app version.
3. In `client/browser-extension` run `npm ci`, then `npm run sign` with `WEB_EXT_API_KEY` and `WEB_EXT_API_SECRET` set to the issuer and the secret. The script builds the extension with the app version, packs its sources with `docs/EXTENSION-SOURCE.md` as their README for Mozilla's reviewers, uploads both with `web-ext sign --channel=unlisted` and waits up to 15 minutes for the signed package (`--approval-timeout <milliseconds>` changes that). It writes `client/browser-extension/signed/mnema-<version>.xpi`. When the version is already signed on addons.mozilla.org, it skips the upload, asks the AMO API for that version with the same credentials, downloads its signed package and checks it against the SHA-256 hash the API gives; it stops while Mozilla's review of the version is still pending.
4. Commit that file with the version change. Desktop builds of that version bundle it as it is, without Node.js, and `scripts/release.sh` copies it into the release as `mnema-browser-extension-<version>.xpi`, so a rebuild from the tagged sources produces the same desktop app.

The workflow `.github/workflows/browser-extension.yml` does the same on GitHub. On every push to `main` and every pull request that changes the extension it runs `npm ci` and `npm run check` and keeps the unsigned build as an artifact for 14 days. Started by hand (Actions → Browser extension → Run workflow) with `sign` ticked, it then runs `npm run sign` for the app version, keeps the signed package as an artifact and, with `commit` ticked, commits `signed/mnema-<version>.xpi` to the branch it ran on. The issuer and the secret are the `WEB_EXT_API_KEY` and `WEB_EXT_API_SECRET` secrets of the `addons-mozilla-org` environment (Settings → Environments); requiring a reviewer there makes every signing run wait for the owner's approval. When branch protection forbids pushes from the workflow, untick `commit` and commit the artifact by hand.

If the review takes longer than the script waits, download the signed file from the Developer Hub later and put it at the same path. Without a signed file for the current version the desktop build bundles an unsigned build of the extension, which needs Node.js and installs only in Firefox Developer Edition, Nightly and ESR. To check a signed package against the sources, build the extension as `docs/EXTENSION-SOURCE.md` describes and compare its files with the package's files outside `META-INF`.

## Windows installer

`./gradlew :client:app:desktop:packageWindowsInstaller` builds the jpackage app image (`createDistributable`) and compiles `client/app/desktop/installer/mnema.iss` with Inno Setup 6 into `client/app/desktop/build/compose/binaries/main/installer/Mnema-windows-<version>.exe`. Install Inno Setup with `winget install JRSoftware.InnoSetup`; the task looks for `ISCC.exe` in the Program Files folders and in `%LOCALAPPDATA%\Programs\Inno Setup 6`, or takes its path from `mnema.innoSetupCompiler`. Packaging also needs a full JDK, see `mnema.packagingJavaHome` above.

The installer puts Mnema in `%LOCALAPPDATA%\Programs\Mnema` for the current user without asking for administrator rights, adds a Start menu shortcut and, if chosen, a desktop one. Installing a newer version over an older one closes the running app (`CloseApplications=force`), replaces `app` and `runtime` completely and keeps the install folder. Uninstalling removes the program, the Native Messaging host files and key, the copied browser extension and downloaded updates; the vault in `%APPDATA%\Mnema` stays.

The jpackage runtime is cut down to the modules the app needs, listed in `nativeDistributions.modules` in `client/app/desktop/build.gradle.kts`. After adding a library, run `./gradlew :client:app:desktop:suggestRuntimeModules` and add what it reports; a missing module such as `java.sql` stops the packaged app at start while `run` still works.

## Updates

The installed desktop app updates itself from GitHub Releases. About a minute after it starts and then every six hours it downloads `SHA256SUMS` and `SHA256SUMS.sig` from `https://github.com/<repository>/releases/latest/download/`, checks the signature against the release key built into the app, and, if the newest `Mnema-windows-<version>.exe` listed there is newer than the running version, downloads it into `%LOCALAPPDATA%\Mnema\updates` and checks its SHA-256 against the signed list. Settings → Обновления then shows «Перезапустить и обновить», which runs the installer silently and starts Mnema again; otherwise the installer runs silently when the owner quits Mnema. The checksum is checked again right before the installer starts. If the running `Mnema.exe` has a valid Authenticode signature, the installer must be signed with a certificate of the same thumbprint, otherwise the update is refused with «Установщик подписан не тем сертификатом, что Mnema»; once releases are signed, sign both `Mnema.exe` inside the app image and `Mnema-windows-<version>.exe` with the same certificate, and keep that certificate, or every installed app stops accepting updates.

Two build inputs turn updates on; without either the app never checks:

- `mnema.updateRepository`, the repository as `owner/name`, in `gradle.properties` or on the command line;
- `release/allowed_signers` with an Ed25519 key (`ssh-ed25519`). The app verifies the signature itself through libsodium and accepts no other key type.

Updates are offered only to an app installed by `Mnema-windows-<version>.exe` (the uninstaller lies next to `Mnema.exe`), never to `run`, `runDemo` or the uber JAR.

To publish an update:

1. Raise `version` in the root `build.gradle.kts`, sign the browser extension for it if needed, and build the release and the installer as described above.
2. Sign `SHA256SUMS` with `scripts/sign-release.ps1`.
3. Create a GitHub release with the tag `v<version>` and attach every file from `build/release`, including `SHA256SUMS` and `SHA256SUMS.sig`, for example `gh release create v<version> build/release/*`. Drafts and pre-releases are not `latest`, so installed apps ignore them until the release is published.

## Signing

Releases are signed with an SSH key using `ssh-keygen -Y sign` under the namespace `mnema-release`. OpenSSH ships with Windows, Linux and macOS, so no other tool is needed. The private key never enters the build container. It stays on the owner's machine, or, when the owner chooses automatic signing, it is also kept as a secret of the `release-signing` environment on GitHub, which then can sign updates for every installed app (see [Release workflow](#release-workflow)).

1. Put the public key in `release/allowed_signers` as one line: `release@mnema ssh-ed25519 <public key>`. The desktop app checks updates against this key, so it must be Ed25519.
2. Build with `scripts/release.sh`. On Windows, build the installer with `./gradlew :client:app:desktop:packageWindowsInstaller` and run `scripts/add-windows-installer.ps1`, which copies `Mnema-windows-<version>.exe` into `build/release` and rewrites `SHA256SUMS` with it.
3. Sign: `scripts/sign-release.ps1 -Key <path to the private key>`. It writes `SHA256SUMS.sig` next to `SHA256SUMS`.
4. Publish the artifacts, `SHA256SUMS` and `SHA256SUMS.sig` together.

## Verifying

```bash
scripts/verify-release.sh <folder with the release files>
```

```powershell
scripts/verify-release.ps1 -Release <folder with the release files>
```

Both check the signature against `release/allowed_signers` and then every checksum. To check that a release matches its sources, run `scripts/release.sh` on the tagged sources and compare the new `SHA256SUMS` with the published one.
