# AGENTS.md

These rules apply to anyone changing this repository, people and coding agents alike. Read [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) before making structural changes and [docs/SECURITY.md](docs/SECURITY.md) before touching anything secret.

## Project at a glance

- Mnema is a personal account manager: a password manager plus tools that understand how accounts depend on each other, and tracking of the virtual phone numbers Telegram accounts use and of their rental terms.
- It is built for one owner and published as open source. It is not a hosted product: there is no public registration, no multi-tenant server and no sharing between users.
- Kotlin Multiplatform client (`client/`). Targets: Android and desktop JVM (Windows first).
- One Ktor service (`server/vault`) that stores encrypted blobs and sends expiry reminders.
- A shared wire protocol (`shared/protocol`).
- Root package `dev.akkraizen.mnema`.
- Toolchain: JDK 25. Gradle 9 with the Kotlin DSL, a version catalog (`gradle/libs.versions.toml`) and convention plugins (`build-logic/`). Reuse the versions and the convention-plugin layout of the owner's Wavedot project where they apply.

## Hard rules

1. **No comments in code or configuration.** Do not add comments to source files, build scripts, SQL, YAML or XML. Make code self-explanatory through naming and small functions. Documentation belongs in `docs/` and the Markdown files at the root.
2. **All documentation is written in English.**
3. **No hand-written cryptography.** Every primitive comes from libsodium through `com.ionspin.kotlin:multiplatform-crypto-libsodium-bindings`, behind the `Crypto` port. Do not use `java.util.Random`, `kotlin.random.Random`, `javax.crypto` directly or any other library for secrets. The parameters in [docs/SECURITY.md](docs/SECURITY.md) are fixed; changing them is a format change. There are four exceptions, and none may be used for anything else: HMAC-SHA1 for TOTP, which libsodium lacks, comes from the JDK's `javax.crypto.Mac` inside `infra/crypto-sodium` behind `Crypto.hmac`; SHA-1 for the Have I Been Pwned range check comes from the JDK's `MessageDigest` in the same module behind `Crypto.sha1`; the biometric device key in `infra/keystore-android` uses `javax.crypto.Cipher` with an `AndroidKeyStore` key, because Keystore keys are usable no other way; and ECDSA P-256 (passkeys and SSH keys) and RSA signatures (SSH keys), which libsodium lacks, come from the JDK's `KeyPairGenerator` and `Signature` in `infra/crypto-sodium` behind `Crypto.p256Generate`, `Crypto.p256Sign` and `Crypto.rsaSign`, with every random value drawn from libsodium.
4. **The server never sees plaintext.** Nothing that leaves the client is unencrypted except the fields listed as public in [docs/SECURITY.md](docs/SECURITY.md). Item titles, URLs, usernames, phone numbers and the account graph are secret.
5. **Secrets never reach logs, crash reports, analytics, exceptions or `toString()`.** Secret-bearing types wrap `ByteArray`, override `toString()` to a constant and are wiped after use.
6. **Respect layer boundaries.**
   - `core/*` modules stay free of UI, storage, networking and platform APIs.
   - `presentation/*` modules depend on `core/*` and on ports they declare, not on infrastructure or Compose.
   - All composables live in `client/ui`. `ui` depends on `presentation/*`, never on `app/shell` or `infra/*`.
   - `infra/telegram` is the only module allowed to talk to Telegram. Nothing in `core` knows it exists beyond its ports.
   - Server `api` modules map DTOs and contain no business rules. Server `data` modules implement ports.
   - `./gradlew checkArchitecture` enforces these boundaries. When a new module or layer appears, add its rule there.
7. **Scope is the owner's own accounts.** Do not build bulk account creation, account farming, automated number purchasing loops, mass messaging or anything that works around Telegram's limits. Telegram tools act on accounts the owner already controls, one at a time, with the owner confirming each step.
8. **Every behavior change comes with tests.** Crypto code is tested against published test vectors and with tampering cases. Domain logic is tested with fakes from `core/testing`. Adapters are tested against a real or embedded dependency.
9. **Commits and pull requests carry no AI attribution:**
   - no `Co-Authored-By` lines for assistants;
   - no session links;
   - no "generated with" footers.
10. Add new dependency versions through the version catalog only.
11. The project is licensed under GPLv3. New dependencies must be GPLv3-compatible (for example Apache-2.0, MIT, BSD, ISC, Boost, LGPL, GPLv3). Do not add GPLv2-only, AGPL or proprietary code.
12. Never commit real secrets, real vault files, server addresses, tokens, phone numbers or TDLib databases. Test fixtures use generated data only.

## Commands

```bash
./gradlew checkArchitecture jvmTest test
./gradlew :client:app:desktop:run
./gradlew :client:app:desktop:runDemo
./gradlew :client:app:desktop:hotRunDemo
./gradlew :client:app:android:assembleDebug
./gradlew :client:app:desktop:packageWindowsInstaller
./gradlew -Pmnema.serverOnly=true :server:vault:app:installDist
./gradlew cyclonedxBom
scripts/release.sh
scripts/release.sh --verify
```

The Firefox extension in `client/browser-extension` is checked outside Gradle: run `npm ci` and `npm run check` there, and `npm run dev` to work on it with automatic rebuild and reload in Firefox ([docs/BROWSER.md](docs/BROWSER.md#development-mode)). `npm run sign` signs a release of it with Mozilla ([docs/RELEASE.md](docs/RELEASE.md#signing-the-browser-extension)); the AMO API key comes only from the environment and is never committed. Its dependencies are pinned in `package.json` and `package-lock.json`. The desktop build bundles the signed `.xpi` from `client/browser-extension/signed` when one exists for the app version, and otherwise builds an unsigned one through `npm ci` and `npm run build`, which needs Node.js 22; add `-Pmnema.withoutBrowserExtension=true` to build without it.

`packageWindowsInstaller` builds the per-user Windows installer with Inno Setup 6, and the installed app updates itself from GitHub Releases once `mnema.updateRepository` and an Ed25519 key in `release/allowed_signers` are set ([docs/RELEASE.md](docs/RELEASE.md#windows-installer)).

`cyclonedxBom` writes the SBOM to `build/reports/cyclonedx/bom.json`. `scripts/release.sh` builds the release artifacts into `build/release` with a `SHA256SUMS` file, and `--verify` builds them twice from separate copies of the sources and fails if any artifact differs. Signing and verification are described in [docs/RELEASE.md](docs/RELEASE.md).

`runDemo` starts the desktop app on a separate vault in `client/app/desktop/build/demo-vault`, filled on first start with generated demo items (`DemoVault` in `app/shell`); its master password is `demo-password` and is shown in the title bar. Delete that folder to start over. `hotRunDemo` starts the same demo vault under Compose Hot Reload: composable changes apply without a restart, while `main()`, including the demo seeding, runs only once. Both demo tasks leave the window capturable, so screenshots and screen recordings work. Use `-Pmnema.serverOnly=true` when the Android SDK is not available. `scripts/check.sh` and `scripts/check.ps1` run the full check and add that flag on their own when no Android SDK is configured.

## Conventions

- One public top-level concept per file; the file is named after it.
- Prefer `suspend` functions and `Flow`/`StateFlow`; do not block on the main thread. Key derivation runs on a background dispatcher.
- UI state lives in a `ViewModel` (in `presentation/*`) as `StateFlow<UiState>`. User actions arrive as a sealed `Intent`. Composables are stateless and receive `state` and `onIntent`.
- Errors that cross module boundaries are `MnemaException` (client) or `AppError` (server). Error messages never include secret values.
- Multi-step workflows (password change, key rotation) are explicit state machines whose state is persisted in the vault, so an interrupted workflow resumes where it stopped.
- Code that both JVM-based client targets need goes into `jvmSharedMain`, never `commonMain`.
- Keep `TODO.md` current when you add, finish or drop planned work.

## Where things go

| You are adding… | Put it in |
|---|---|
| A new item type (login, card, note, identity…) | `core/model` payload + `core/vault` handling + a `ui` editor |
| A new audit check | `core/graph/audit` as an `AuditRule` |
| A new link type between accounts | `core/graph` edge type + migration of the graph payload version |
| A platform secret store (Keystore, Windows Hello) | a port in `core/vault`, an implementation in `client/infra/keystore-<platform>` |
| A new screen | view model in `client/presentation/<name>`, composables in `client/ui`, wiring in `app/shell` |
| A new server endpoint | `shared/protocol` + `server/vault/{domain,data,api}` |
