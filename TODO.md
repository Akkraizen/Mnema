# TODO

Milestones are done in order. Each one ends with green `./gradlew checkArchitecture jvmTest test`.

## M0. Scaffold

- [x] Gradle 9 build with the version catalog, convention plugins and `checkArchitecture`, following Wavedot's layout
- [x] Empty modules from [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) with their dependency rules
- [x] `.gitignore` covering build output, `local.properties`, vault files and TDLib directories
- [x] GPLv3 `LICENSE`
- [x] CI-free local check script: `scripts/check.sh` and `scripts/check.ps1` run `./gradlew checkArchitecture jvmTest test`

## M1. Crypto core

- [x] `Crypto` port and `infra/crypto-sodium`
- [x] `KeyHierarchy`, record envelope, AAD
- [x] Vault header with both wrapped keys, recovery key generation and display format
- [x] All tests listed in [docs/SECURITY.md](docs/SECURITY.md#required-tests) that belong to M1; the TOTP vectors come with the generator in M2

## M2. Local vault

- [x] `core/model` item types
- [x] `VaultSession`: create, unlock, lock, auto-lock, change master password, rotate vault key (rotation re-wraps the recovery slot too, so it issues a new recovery key)
- [x] Persist the highest seen record versions and header slot counters, and pass them to `RecordCipher.open` and `VaultKeyring`
- [x] Run `VaultKeyring` key derivation on a background dispatcher
- [x] SQLDelight store for encrypted records
- [x] Generator and TOTP
- [x] Bundle a passphrase word list: the EFF large list, see [docs/THIRD_PARTY.md](docs/THIRD_PARTY.md)
- [x] Import of `otpauth://` URIs for TOTP secrets (pasted into the secret field)

## M3. Desktop and Android UI

- [x] Unlock, item list with search, item editor, generator
- [x] Clipboard clearing, secure windows
- [x] Biometric unlock on Android Keystore (`DeviceKeyStore` port, enrollment, re-authentication)
- [x] Quick unlock on Windows Hello (`KeyCredentialManager` through WinRT and JNA, no DPAPI fallback)
- [ ] Try Windows Hello on a real Windows machine: settings show quick unlock as available, enabling asks for the master password and then Hello, unlocking asks for Hello, cancelling the prompt keeps the vault locked, the prompt appears in front of the Mnema window
- [ ] Try the Android build on a device: libsodium through JNA, Keystore with `BiometricPrompt`, clipboard, `FLAG_SECURE`
- [x] Persist settings such as the auto-lock timeouts, and show them in the settings screen
- [x] Appearance: light, dark or system theme, accent color (including the system color) and palette style, Material 3 Expressive
- [x] Desktop icon and installer details, Android launcher icon

## M4. Account graph and audit

- [x] Graph record and edge types
- [x] Blast radius, recovery cycles, single points of failure
- [x] Audit rules, breach check
- [x] Graph and audit screens
- [x] Interactive graph view, and links suggested from usernames, notes and recovery-code titles
- [x] Remember hidden link suggestions in the graph payload (version 2)
- [x] Several second-factor methods per login, recovery hints, and recovery links edited from the login editor
- [x] Sign-in through other services ("sign in with" Google, Apple ID, Telegram and the like) edited from the login editor as `SIGNS_IN_WITH` edges

## M5. Server and sync

- [x] `server/vault` auth, records, header
- [x] Device approval flow
- [x] `core/sync` with conflicts, tombstones and rollback detection
- [x] Deployment notes in `docs/DEPLOY.md`
- [x] Automatic server deployment from `main`: image on GHCR, update over SSH (`.github/workflows/deploy-server.yml`, `deploy/update.sh`)
- [x] Optional TOTP second factor for the server account

## M6. Expiry tracking and Telegram numbers

- [x] Generic expiry tracking and server reminders
- [x] `PhoneNumber` items linked into the graph
- [x] Rotation state machine with fakes (replaced: Mnema no longer changes numbers)
- [x] Number tracking: read the account's current number from Telegram, link it in the graph and count down its rental; the owner changes the number in Telegram
- [x] `infra/telegram` on TDLight Java
- [x] Telegram numbers screen: current number, rental countdown, previous number with an explicit release
- [ ] Telegram tools on Android (needs a TDLib build for Android)
- [x] Show number kind and status on the item detail screen

## M7. Integrations

- [x] Android autofill
- [x] Mailboxes keep the provider sites and the mailbox password, and the browser extension and Android autofill fill them like logins
- [x] The audit checks mailbox passwords for weakness, reuse, age and breaches
- [x] Importers: Bitwarden JSON, KeePass 2 XML export, CSV
- [x] Excel conversion scripts for logins, servers and mailboxes (`scripts/xlsx-to-bitwarden.py`, `scripts/xlsx-servers-to-bitwarden.py`, `scripts/xlsx-emails-to-bitwarden.py`); server and mailbox items use a Mnema extension of Bitwarden JSON; the mailbox script can also write mailboxes as logins (`--logins`)
- [x] Encrypted export
- [x] Autofill: return the filled dataset straight after unlocking instead of asking to retry
- [x] Autofill: verify app-to-site links through Digital Asset Links

## Later

- [x] Firefox extension for desktop autofill (Native Messaging), see [docs/BROWSER.md](docs/BROWSER.md)
- [x] The browser extension follows the accent color, palette and theme mode of the app
- [x] Desktop: system tray with open, lock and quit; closing the window hides it to the tray, with a setting to quit instead
- [x] Tray menu in the app's style that closes together with the Windows hidden-icons flyout
- [x] Side menu on the item list with a section per item type (counts follow the search), audit, links, expiry, Telegram numbers, generator, settings and lock; on wide windows it stays beside the list and the menu button collapses it to icons, on narrow ones it opens as a drawer
- [x] Logins are the main page; there is no section with every item
- [x] Server items (host, port, credentials, SSH private key and its passphrase, provider and its site, paid-until date) and license key items (product, licensee, key, seller, site address, expiry date), both tracked for expiry
- [x] Regular renewal period for numbers, servers and licenses, with a renew action on the expiry screen
- [x] Terms without expiry and yearly dates without a year for numbers, servers and licenses
- [x] Monthly dates given as a bare day of the month for numbers, servers and licenses
- [x] Editor: sections and required marks, suggestions from other items, title from URL or host, pasted server addresses split into fields, card number grouping with brand and Luhn check, one MM/YY card expiry field, date picker and month steps, password strength and reuse warning, Ctrl+S, confirmation before discarding changes
- [x] Editor: email fields suggest only addresses from the mailbox section, with the provider beside each; the password field of an item whose email or username is a known mailbox offers that mailbox's password without showing it
- [x] Shift+Backspace deletes like Backspace in password fields, including the master password
- [x] Keyboard: Esc goes back on the desktop, Ctrl+F search, Ctrl+N new item, Ctrl+E edit, Ctrl+L lock; text on the item detail screen is selectable as a whole
- [x] Chrome and Edge support for the browser extension (developer mode, unpacked)
- [ ] Signed Firefox build (AMO, unlisted) for release Firefox
- [x] Passkeys: Mnema as a WebAuthn platform authenticator (ES256) for the browser extension, with approval of every creation and sign-in
- [x] Email alias providers (SimpleLogin, addy.io)
- [x] Compromise playbook: mark an account as compromised and get an ordered checklist from the blast radius and recovery edges (recovery mailboxes first), confirmed step by step and persisted as a resumable workflow
- [x] Password change workflow: generate a pending password, confirm it was changed on the site, then commit it; an interrupted change keeps both the old and the pending password
- [x] Password history: earlier passwords of logins and mailboxes kept inside the encrypted payload, see [docs/SECURITY.md](docs/SECURITY.md#item-payloads)
- [x] Audit rule for sites that support second-factor methods the login does not use, from a bundled offline snapshot of 2fa.directory (MIT, see [docs/THIRD_PARTY.md](docs/THIRD_PARTY.md))
- [x] Audit rules for accounts without a recovery path and for recovery through released or expired numbers (mailboxes carry no expiry or status to check)
- [x] Scheduled local encrypted backups that keep the last 10 copies
- [x] Printable emergency kit generated locally: recovery key, server address and what to do after losing every device
- [ ] **Open:** a way back to the server account after losing every device (today a new device waits for approval from a connected one, so only a backup helps)
- [x] Trash: deleted items stay restorable for 30 days before the tombstone becomes final
- [x] Desktop SSH agent for server items: keys never touch the disk and every use asks for confirmation
- [x] Attachments: encrypted files such as document scans and key files, stored as separate blobs of at most 10 MiB and synced through the server
- [x] Attachments in backups: include the attachment blobs in encrypted and scheduled backups
- [x] Identity documents as their own item type: kind, number, holder, issuer, issue and expiry dates; expiry reminders and the expiry timeline include them
- [x] Favorites and tags on top of the per-type sections
- [x] Tags no longer add sections to the side menu; search finds them
- [x] Security chips above the list apply to the open section only
- [x] Logins have email and phone fields; the logins Excel script fills them from the «Почта/телефон» column by pattern
- [x] Item status (active, archived, closed) as its own field; tags and status edited in the item editor; importers and the Excel scripts move status and tag lines out of the notes
- [x] Telegram: list the active sessions of an owned account and offer to end unknown ones, each with confirmation

## Interface

- [x] Command palette on Ctrl+K that searches items and actions (lock, new item, generator, settings, copy a password)
- [x] Desktop quick-access window on a global hotkey (Ctrl+Shift+Space on Windows) and from the tray: search, copy, close, without opening the main window
- [x] Clipboard countdown: a snackbar with a progress bar after copying a secret and a button to clear it now
- [x] Deleting an item moves it to the trash at once with an undo snackbar instead of a confirmation dialog
- [x] Security summary above the login list: chips for weak, reused, missing 2FA and expiring items that filter the list
- [x] Interactive account graph view showing which accounts a mailbox or number recovers
- [x] Expiry timeline grouped by month for numbers, servers, licenses and identity documents
- [x] Site monograms generated locally from the domain, with no favicon requests
- [x] Multiple selection on lists: tap the badge or long-press a row, Ctrl+click and Shift+click for ranges on the desktop; add or remove favorites, add tags, remove a tag, move to the trash
- [x] Multiple selection in the trash to restore or purge several items at once, purging after confirmation
- [x] Desktop: drop a file onto an item to attach it
- [x] Desktop: native file dialogs of the system with a title, type filters, the app window as owner and the last used folder; cancelling changes nothing
- [x] Status chips on the login detail screen: 2FA, passkey, attachment count, password age
- [x] First-run checklist: print the emergency kit, enable backups, pair a browser, set up sync
- [x] Unlock screen: Caps Lock warning and a prominent Windows Hello button
- [x] Browser extension: Mnema icon inside login fields, TOTP fill on the next page after a password sign-in, arrow-key navigation in the panel
- [x] List density and text size settings, visible focus rings and screen reader labels throughout

## Next

### Account lifecycle

- [x] Last-used date on logins and mailboxes, set when Mnema fills or copies a credential and editable by hand, with an audit rule for accounts unused for over a year, weighted up when they recover other accounts
- [x] Account deletion workflow: an ordered checklist from the recovery and sign-in edges (detach the mailbox and number, delete on the site, mark the item closed), confirmed step by step and persisted as a resumable workflow
- [x] Price and currency for numbers, servers and licenses, with a monthly and yearly spending summary and upcoming payments on the expiry timeline
- [x] Password rotation policies per item or tag (for example every 6 months), with an audit rule for overdue items that starts the password change workflow

### Telegram (read-only)

- [x] Read each owned account's security settings: whether the cloud password is set, whether a recovery email is confirmed, and the account self-destruct period
- [x] Audit rules: no cloud password on an account with a rented number, and a rental that ends within 14 days while the account is still on the number

### Security

- [x] Breach check of the owner's own email addresses (`EmailAddress` items) through the Have I Been Pwned `breachedaccount` API, off until the owner enters an API key on the audit screen; the key is kept in a workflow document; the owner approved sending the addresses to Have I Been Pwned on 2026-12-07
- [x] Browser extension: warn about and refuse to fill on domains that look like a saved one (homoglyphs, punycode, typos)
- [x] Browser extension: the suggestion panel fits the window and scrolls, and narrows as the owner types a username
- [x] Browser extension: `npm run dev` rebuilds on change and reloads the extension in a kept Firefox development profile
- [x] Install the Firefox extension from Settings → Браузеры on Windows: bundled unsigned `.xpi`, Native Messaging host registered by the app (`Mnema.exe` runs as the host), outdated extensions marked by the version they report
- [x] Unlisted Mozilla signing of the extension (`npm run sign`), signed package bundled in the desktop app and the release; Zen and ordinary Firefox found and offered for a signed package
- [x] Verify on an MSI build that `Mnema.exe` works as the Native Messaging host: the GUI launcher relays framed messages both ways and exits when the browser closes its input; packaging takes a full JDK through `mnema.packagingJavaHome` when Gradle runs on a JetBrains runtime without jpackage
- [x] GitHub Actions workflow that checks the extension and signs it on demand (`.github/workflows/browser-extension.yml`)
- [x] Owner: create the `addons-mozilla-org` environment with the `WEB_EXT_API_KEY` and `WEB_EXT_API_SECRET` secrets
- [x] Sign the first version on addons.mozilla.org and check the install and the Native Messaging connection in Zen
- [x] Travel mode: remove items with chosen tags from the device while it is on, and bring them back from the server when it is turned off
- [x] Backup verification: periodically decrypt the latest backup as a test and show the date of the last verified backup
- [x] Server notifications through ntfy for device approval requests and failed sign-ins to the server account
- [ ] **Open:** authenticate deletions from the server. A pulled record with `deleted = true` carries no ciphertext, so a compromised server can make every device delete any record; it still cannot read them. Options: an encrypted tombstone record with a higher version, or at least a note in the threat model of SECURITY.md. Either way it changes the protocol or the documented guarantees

### Multiple vaults

- [ ] Several independent vaults on one device (for example personal and work), each with its own database file, master password, key hierarchy, recovery key, backups and attachments; no key or record is shared between them
- [ ] Vault picker on the unlock screen and in the side menu, with a name and accent color per vault kept in the unencrypted app settings; switching locks the open vault first
- [ ] Create, rename and remove a vault from Settings; removing deletes its local files after confirmation and leaves its backups in place
- [ ] Per-vault settings for auto-lock, device unlock (Windows Hello, biometrics), scheduled backups, sync and travel mode
- [ ] Desktop: the quick-access window, the SSH agent and the browser extension work with the unlocked vault and say which one it is
- [ ] Demo vault (`runDemo`) as one entry among the others instead of a separate data folder
- [ ] **Open:** sync of several vaults: one server account per vault, or several vaults under one account on the same server, which changes the protocol and the public fields in [docs/SECURITY.md](docs/SECURITY.md)
- [ ] **Open:** whether more than one vault may be unlocked at once, and whether search, the command palette and autofill may look across unlocked vaults
- [ ] **Open:** moving or copying items between vaults (re-encrypted under the target vault key), including their attachments and account graph edges

### Import and release

- [x] TOTP import from Google Authenticator export QR codes (`otpauth-migration`), Aegis and 2FAS
- [x] Reproducible builds, an SBOM and signed releases (`scripts/release.sh`, see [docs/RELEASE.md](docs/RELEASE.md))
- [x] Windows installer with Inno Setup (`packageWindowsInstaller`, per user, no admin rights) in place of the jpackage MSI/EXE; packaged runtime gains `java.sql` and the other modules the app needs
- [x] GitHub Actions release workflow: checks, builds the Linux and Windows artifacts with `SHA256SUMS` and signs the extension on AMO, the APK and `SHA256SUMS` in one run and creates a draft release (`.github/workflows/release.yml`)
- [ ] Owner: create the `release-signing` environment with a required reviewer and the `RELEASE_SIGNING_KEY` and Android keystore secrets, or sign drafts by hand
- [ ] Authenticode signing of the Windows installer, once the owner has a code signing certificate
- [x] Desktop updates from GitHub Releases: signed `SHA256SUMS` checked with the release key, background download, «Перезапустить и обновить» or silent install on exit
- [x] Desktop updates refuse an installer whose Authenticode certificate differs from that of a signed running app
- [ ] Owner: put the release signing public key in `release/allowed_signers` (Ed25519, the app verifies updates with it)
- [ ] Owner: set `mnema.updateRepository` to the public repository and publish the first release with `Mnema-windows-<version>.exe`, `SHA256SUMS` and `SHA256SUMS.sig`
- [ ] Check a real update end to end from GitHub once two signed releases exist
- [x] Fuzz tests for the vault format parser and the importers

## Decisions

- Passphrase word list: the EFF large list (CC BY 3.0 US) with attribution.
- TDLib build: TDLight Java (LGPL-3.0, prebuilt).
- Reminder notification channel: ntfy.
- Server deployment: Docker Compose with PostgreSQL behind a TLS reverse proxy, usable on its own host or next to other services.
- Breach check: SHA-1 from the JDK, behind `Crypto`, only for Have I Been Pwned.
- KeePass import: from the unencrypted KeePass 2 XML export, not from `.kdbx`.
- Windows device unlock: Windows Hello only, no DPAPI fallback.
