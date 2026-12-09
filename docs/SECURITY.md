# Security design

This document is the specification of Mnema's cryptography and vault format. Code must match it exactly. Any change to it is a format change: bump `formatVersion`, keep a reader for the previous version and add a migration test.

## Threat model

| Threat | Expected outcome |
|---|---|
| The server, its database or its backups leak | The attacker gets ciphertext and the public fields below. Nothing else. |
| A copy of the local vault file leaks | Offline guessing of the master password costs one Argon2id evaluation per guess. |
| An unlocked device is taken | Auto-lock limits the window. Exporting, changing the master password and every Telegram action require re-authentication. Showing and copying secrets do not: someone holding the unlocked app could copy a password and paste it anywhere, so a prompt only for showing would protect nothing. |
| The server tampers with or replays data | Authentication fails, or the client detects a version rollback and refuses the item. |
| Malware on an unlocked device | Out of scope. Mitigated only by short-lived keys in memory and clipboard clearing. |
| The master password is forgotten | Data is recoverable only with the recovery key. There is no other recovery path by design. |

## Primitives

All primitives come from libsodium, with four exceptions: HMAC-SHA1 for TOTP, SHA-1 for the breach check, the Android Keystore cipher for biometric unlock (see [Device unlock](#device-unlock)), and ECDSA P-256 and RSA signatures for passkeys and the SSH agent.

| Purpose | Primitive | Parameters |
|---|---|---|
| Password hashing | `crypto_pwhash` Argon2id13 | `opslimit = 3`, `memlimit = 64 MiB`, 16-byte random salt. Stored in the vault header so they can be raised later |
| Subkey derivation | `crypto_kdf_derive_from_key` (BLAKE2b) | 8-byte contexts listed below |
| Hashing | `crypto_generichash` (BLAKE2b) | Used to turn a Windows Hello signature into a wrapping key |
| Authenticated encryption | `crypto_aead_xchacha20poly1305_ietf` | 24-byte random nonce per encryption |
| Random bytes | `randombytes_buf` | |
| Password generator | `randombytes_uniform` | Never modulo of a random byte |
| Recovery key | 32 random bytes | Shown once, encoded as Base32 in groups of four |
| TOTP with SHA-256 or SHA-512 | `crypto_auth_hmacsha256` / `crypto_auth_hmacsha512` init, update, final | Keys of any length |
| TOTP with SHA-1 | `javax.crypto.Mac` `HmacSHA1` from the JDK | Keys of any length |
| Breach check | `java.security.MessageDigest` `SHA-1` from the JDK | Only the first five hex characters of the digest leave the device |
| SSH signatures with Ed25519 | `crypto_sign_seed_keypair`, `crypto_sign_detached` | The 32-byte seed from the OpenSSH key |
| ECDSA P-256 (passkeys, SSH keys) | `java.security.KeyPairGenerator` `EC` on `secp256r1` and `Signature` `SHA256withECDSA` from the JDK | Randomness from `randombytes_buf` through a `SecureRandom` that only forwards to libsodium; signatures are returned as `r || s` |
| RSA (SSH keys) | `java.security.Signature` `SHA256withRSA` or `SHA512withRSA` from the JDK | PKCS #1 v1.5, as `rsa-sha2-256` and `rsa-sha2-512` require; SHA-1 `ssh-rsa` signatures are refused |

- libsodium has no SHA-1. Almost every service issues SHA-1 TOTP secrets, so HMAC-SHA1 comes from the JDK on both JVM and Android. It is used for TOTP only and lives in `infra/crypto-sodium` behind `Crypto.hmac`. `SecretKeySpec` keeps its own copy of the TOTP key, which cannot be wiped.
- libsodium has neither P-256 nor RSA. Passkeys need ECDSA P-256 (WebAuthn algorithm -7) and many SSH servers still use ECDSA or RSA keys, so `Crypto.p256Generate`, `Crypto.p256Sign` and `Crypto.rsaSign` use the JDK's providers in `infra/crypto-sodium` (`jvmSharedMain`). The JDK never draws its own randomness for them: key generation and ECDSA nonces come from a `SecureRandom` whose only source is `randombytes_buf`. `BigInteger` and JDK key objects hold copies of private values that cannot be wiped; they live only for one signature.
- Have I Been Pwned indexes passwords by SHA-1, so `Crypto.sha1` uses the JDK `MessageDigest` in `infra/crypto-sodium`. It is used only by `BreachCheck` in `core/graph/audit`. The range API receives the first five hex characters of the digest with the `Add-Padding` header; the rest of the digest is compared on the device. The check runs only when the owner presses the button on the audit screen.
- The address check is the one place where a secret field leaves the device in plain form, by the owner's choice. It is off until the owner enters a Have I Been Pwned API key on the audit screen. When the owner presses «Проверить адреса», `AccountBreachMonitor` sends each distinct address of an `EmailAddress` item outside the trash, lowercased, to the `breachedaccount` API over HTTPS with the key in the `hibp-api-key` header; Have I Been Pwned learns the addresses and that they belong to one key holder. Nothing else about the items is sent. The answers (breach names, titles and dates) are kept in memory only and dropped when the vault locks. A 429 answer is waited out for at most a minute per request, as its `Retry-After` header asks.
- The bindings expose `crypto_pwhash` only with a `String` password, and HMAC only with a fixed 32-byte key. On JVM and Android the adapter therefore calls `crypto_pwhash` and `crypto_auth_hmacsha256/512_init`, `_update` and `_final` of the libsodium library that the bindings have loaded, through JNA, passing `byte[]` arguments. Nothing is implemented outside libsodium and the JDK.

## Key hierarchy

```
master password + salt ──Argon2id──► masterKey (32 B)
masterKey ──kdf(1, "mnemaenc")──► wrapKey
masterKey ──kdf(2, "mnemaaut")──► authKey

vaultKey (32 random bytes)
  wrapped by wrapKey        → header.wrappedByPassword
  wrapped by recoveryKey    → header.wrappedByRecovery
  wrapped by deviceKey      → local only, for biometric unlock

vaultKey ──kdf(1, "mnemaitm")──► itemKey
vaultKey ──kdf(2, "mnemagrp")──► graphKey
vaultKey ──kdf(3, "mnemaflw")──► workflowKey
```

- The master password and `masterKey` are never stored. `masterKey` is wiped as soon as `wrapKey` and `authKey` are derived.
- Changing the master password re-wraps `vaultKey` only. Items are not re-encrypted.
- Rotating `vaultKey` is a separate, explicit operation that re-encrypts everything. It requires the master password, keeps the salt (one Argon2id evaluation), draws a new `vaultKey` and a new recovery key, increments both slot counters, and re-seals every record under the new subkeys with its `recordVersion` incremented. Locally the new header and all records are written in one transaction. The old recovery key stops working.
- The master password enters Argon2id as the UTF-8 bytes of its Unicode NFC form, so that the same password typed on keyboards that produce composed or decomposed characters gives the same key. NFKC is not used: it would merge distinct characters such as ligatures and full-width forms. An unpaired surrogate is encoded as U+FFFD. `KeyHierarchy` and `VaultKeyring` take the password as `SecretChars` and normalize it themselves, so no caller can skip the step.
- The password is held in a `CharArray`. Text that is already in NFC, which covers most typed passwords, is checked in place and encoded without a `String`. Only text that needs normalizing passes once through a `String` inside `java.text.Normalizer`, which cannot be wiped; the normalized copy is wiped after encoding.
- `wrapKey` wraps `vaultKey` with XChaCha20-Poly1305 and the header AAD below. `recoveryKey` is used directly as the AEAD key of the recovery slot.
- `deviceKey` lives in Android Keystore (StrongBox when available, `setUserAuthenticationRequired(true)`) or behind Windows Hello (`KeyCredentialManager`). It never leaves the device. There is no DPAPI fallback: DPAPI would let anything running in the owner's Windows session open the vault without a prompt, so without Windows Hello device unlock is simply unavailable.

## Device unlock

- Enabling biometric unlock requires the master password. The `vaultKey` is then sealed by the platform's `DeviceKeyStore` and the sealed blob is stored locally next to the vault (`device_unlock` table). It is never synchronised.
- On Android the device key is a 256-bit AES-GCM key generated inside Android Keystore under the alias `mnema-device-unlock`: StrongBox when available, `setUserAuthenticationRequired(true)`, a strong biometric for every use (`setUserAuthenticationParameters(0, AUTH_BIOMETRIC_STRONG)`, or a validity of `-1` before Android 11), `setInvalidatedByBiometricEnrollment(true)`. Each seal and open goes through `BiometricPrompt` with a `CryptoObject`. The blob is `ivLength (1 B) || iv || ciphertext || tag`.
- This is the second exception to the libsodium-only rule: Android Keystore keys are usable only through `javax.crypto.Cipher` with the `AndroidKeyStore` provider. The cipher is used for nothing else.
- A device key that the system invalidated (new fingerprint, removed lock screen) or a blob that no longer opens removes the enrollment, and the owner has to unlock with the master password and enable it again. Rotating `vaultKey` removes the enrollment as well.
- On Windows the device key is a Windows Hello key credential named `Mnema`, created with `KeyCredentialManager.RequestCreateAsync` (replacing an existing one). Its private key stays in the TPM or the Hello container. Enrolling draws a random 32-byte challenge; the wrapping key is `BLAKE2b-256("mnema-windows-hello-v1" || signature)`, where `signature` is the credential's signature over the challenge, obtained through `RequestSignAsync` behind the Hello prompt (PIN, face or fingerprint). `vaultKey` is sealed with XChaCha20-Poly1305 under that key with associated data `mnema-device-unlock-v1`. The blob is `version (1) || challenge (32 B) || nonce || ciphertext || tag`. Every unlock signs the challenge again, so every unlock goes through Hello.
- This relies on Hello signatures being deterministic (RSASSA-PKCS1-v1_5). If a signature ever differs, the blob no longer opens and the enrollment is removed as invalidated; the master password still works.
- The WinRT calls go through JNA on a dedicated MTA thread (`RoGetActivationFactory`, then the interface vtables). No cryptography happens there: Windows only signs, everything else is libsodium.

## Encrypted records

Every encrypted record is:

```
nonce (24 B) || ciphertext || tag (16 B)
```

The associated data binds the ciphertext to its identity:

```
AAD = "mnema" || formatVersion || recordKind || recordId || recordVersion
```

- `recordKind`: `item`, `graph`, `workflow`, `header`.
- `recordVersion` is a counter the client increments on every edit. The client remembers the highest version it has seen for each record and refuses an older one from the server. The same version is accepted again, so a repeated pull is not an error.

The AAD is exactly 32 bytes, integers big-endian:

| Bytes | Field | Encoding |
|---|---|---|
| 0–4 | prefix | ASCII `mnema` |
| 5–6 | `formatVersion` | u16 |
| 7 | `recordKind` | u8: `item` = 1, `graph` = 2, `workflow` = 3, `header` = 4 |
| 8–23 | `recordId` | the 16 bytes of the UUID |
| 24–31 | `recordVersion` | u64 |

Records use the `formatVersion` of the vault header they belong to; it is not stored per record. Items are encrypted with `itemKey`, the graph with `graphKey`, workflows with `workflowKey`.

## Vault header

Format version 1 is 215 bytes, integers big-endian:

| Bytes | Field |
|---|---|
| 0–3 | magic, ASCII `MNVH` |
| 4–5 | `formatVersion` = 1, u16 |
| 6–21 | `vaultId`, a random UUID |
| 22–29 | `passwordVersion`, u64, starts at 1 |
| 30–37 | `recoveryVersion`, u64, starts at 1 |
| 38 | password hash algorithm, u8: 2 = Argon2id13 |
| 39–46 | `opslimit`, u64 |
| 47–54 | `memlimit` in bytes, u64 |
| 55–70 | salt |
| 71–142 | `wrappedByPassword`: nonce, wrapped `vaultKey`, tag |
| 143–214 | `wrappedByRecovery`: nonce, wrapped `vaultKey`, tag |

- Each slot has its own counter so that one slot can change without the secret of the other. The password slot is sealed with AAD (`header`, `vaultId`, `passwordVersion`), the recovery slot with AAD (`header`, `vaultId`, `recoveryVersion`).
- Changing the master password draws a new salt, increments `passwordVersion` and re-wraps the password slot. Replacing the recovery key increments `recoveryVersion` and re-wraps the recovery slot.
- The header's record version is `passwordVersion + recoveryVersion`. The client remembers the highest value of each counter and refuses a header whose slot counter went down.
- A header is rejected unless `opslimit` is between 3 and 16 and `memlimit` between 64 MiB and 1 GiB. The lower bound stops a downgrade to weaker hashing; the upper bound stops a tampered header from exhausting the device.

## Recovery key format

The 32 bytes are encoded as RFC 4648 Base32 without padding: 52 symbols, the last one carrying 4 zero bits, shown as 13 groups of four joined by `-`. When parsing, case, spaces and `-` are ignored, `0`, `1` and `8` are read as `O`, `I` and `B`, and anything else, a wrong length or non-zero trailing bits is rejected before any decryption.

## Public fields

Only these fields are visible to the server: `recordId` (random UUID), `recordKind`, `recordVersion`, server revision, deletion flag, ciphertext length, the encoded vault header (salt, Argon2id parameters and the wrapped vault keys), device names chosen by the owner, for reminders, an expiry timestamp with a random reminder id, and, for attachments, a random attachment id with the length of its ciphertext. Titles, file names, URLs, usernames, phone numbers, providers and graph edges are always inside ciphertext.

## Item payloads

The plaintext of an `item` record is a CBOR (RFC 8949) document written by kotlinx-serialization:

- A map with `version` (currently 1), `payload`, `createdAtMillis`, `updatedAtMillis` and, when set, `deletedAtMillis` for an item in the trash, `favorite`, `tags` (a list of at most 20 short strings) and `status` (`active`, `archived` or `closed`; omitted while `active`, so active items encode exactly as before and the item `version` stays 1, while an older Mnema refuses an item with another status). A reader refuses any other `version`. Trash, favorites, tags and status are therefore secret too: the server sees an ordinary item update. Thirty days after `deletedAtMillis` the next unlock deletes the record, which becomes a sync tombstone.
- `payload` is a two-element array: the item type (`login`, `card`, `note`, `identity`, `document`, `phone`, `email`, `recovery`, `server`, `license`) and a map of its fields, named as in `core/model`. Fields that hold their default value are omitted.
- Every `Secret` field (passwords, TOTP secrets, card numbers and codes, notes, recovery codes, SSH private keys and their passphrases, license keys, document numbers) is a CBOR byte string holding UTF-8. It is decoded straight into a `CharArray` and never becomes a `String`. The only exception is link detection, which scans notes in memory for email addresses and phone numbers and keeps just the matches it compares; nothing it reads leaves the device or is stored. Plain fields such as titles, usernames and URLs are ordinary text strings.
- `ItemCodecTest` freezes the encoding of a version 1 login; changing the encoding means a new item `version` with a reader for the old one.
- An item may carry `attachments`: a list of maps with `id` (32 lowercase hex characters, random), `name` (at most 255 characters, no path), `size` in bytes and `key`, the file key as a `Secret` holding 64 hex characters. At most 20 per item, each at most 10 MiB. The field is optional, so items without attachments encode exactly as before and the item `version` stays 1.
- A login may carry `passkeys`: a list of maps with `credentialId` (16 random bytes, unpadded Base64url), `rpId`, `userHandle` (unpadded Base64url, as the site gave it), `userName`, `privateKey` (the P-256 private scalar as a `Secret` of 64 hex characters) and `createdAtMillis`. The field is optional, so the item `version` stays 1. See [Passkeys](#passkeys).

## Attachments

- Each file gets its own random 32-byte key (`randombytes_buf`) and a random 16-byte id. The key lives only inside the item payload, so it is sealed with `itemKey` like every other item field and is re-sealed by vault key rotation; the file itself is not re-encrypted then.
- An attachment blob is `"MNAB" (4 B) || version (1) || nonce (24 B) || ciphertext || tag (16 B)`, sealed with `crypto_aead_xchacha20poly1305_ietf` under the file key with associated data `"MNAB" || version || id (16 B)`, so a blob cannot be moved to another id or another key. `AttachmentCipher` in `core/crypto` builds and opens it; any other magic or version is refused before decryption.
- Blobs are stored on the device in the `attachments` folder next to the vault database (the app's private files on Android), one file per id, written to a temporary name and moved into place. Removing an attachment, or a local blob that no item references any more, deletes the file and queues the id; after the next complete sync the device deletes the queued ids from the server and uploads blobs the server lacks. A device never deletes a server blob only because its own copy of the vault does not mention it, so a device that has not synced for a while cannot remove another device's new files.
- A blob that is not on the device is downloaded from the sync server when the owner opens it. Opened files are handed to the system save dialog and the decrypted copy in memory is wiped afterwards; the saved file is outside Mnema's protection.
- Encrypted and scheduled backups carry the attachment blobs this device holds (see [Backup and import](#backup-and-import)). The emergency kit holds no attachments.

## Graph payload

The plaintext of the `graph` record is a CBOR map with `version` (currently 2), `edges` and `dismissed`. Both lists hold maps with `from` and `to` (item ids as text) and `type` (`RECOVERS_WITH`, `SIGNS_IN_WITH`, `USES_NUMBER`, `USES_EMAIL`, `FORWARDS_TO`). `edges` are the links; `dismissed` are suggested links the owner hid, so link detection does not offer them again. Both lists are sorted so that the same graph always encodes to the same bytes. Version 1 had only `edges`; it is still read, with no hidden suggestions, and the next save writes version 2. A reader refuses any other `version`. The graph payload carries its own version, so this change leaves the vault `formatVersion` and the record encryption unchanged. Sync merges both lists from the two sides. A device running an older Mnema refuses a version 2 graph and shows no links until it is updated. The graph record id is the vault id; there is one per vault. Deleting an item does not rewrite the graph: edges to missing items are ignored when the graph is read and dropped on the next save.

Logins may carry `email` and `phone` as plain text fields inside the payload; both are optional, so the item `version` stays 1, while an older Mnema refuses a login that has them. Logins carry fields used by the audit: `twoFactor`, `smsTwoFactor` and `passwordChangedAtMillis` (set when the password is entered or changed in the editor). `twoFactor` is a list of second-factor methods: `authenticator`, `sms`, `email_code`, `phone_call`, `security_key`, `passkey`, `app_prompt`, `backup_codes`. A stored TOTP secret counts as `authenticator` without being listed. `smsTwoFactor` is the older way to say `sms`: it is still read and counted, and the editor folds it into `twoFactor` and clears it on the next save.

Logins and mailboxes may carry `lastUsedAtMillis`, the last time Mnema filled or copied one of their credentials (recorded at most once a UTC day and editable by hand), and `rotationDays` (1 to 3650), how often their password should change. Phone numbers, servers and licenses may carry `price`, a map of `amount` in hundredths of the currency unit (0 to 99 999 999 999) and `currency`, a three-letter uppercase code. All three are optional and omitted when unset, so the item `version` stays 1; an older Mnema reports such an item as malformed.

Logins also carry `recoveryHints`, a list of maps with `kind` (`security_question`, `trusted_contact`, `other`) and `text`, a `Secret` byte string. They describe recovery methods that are not items in the vault. Recovery methods that are items (a mailbox, a number, recovery codes) are not stored in the login: they are graph edges, which the login editor shows and edits.

All three lists are optional and omitted when empty, so they stay within item version 1 and older documents decode unchanged. A device running an older Mnema reports a login that uses `twoFactor` or `recoveryHints` as malformed until it is updated.

Logins and mailboxes carry an optional `passwordHistory`: a list of maps with `password` (a `Secret` byte string) and `replacedAtMillis`, newest first, at most 10 entries. When the editor or the browser extension replaces a non-empty password with a different one, the old password moves to the front; a password that is already listed is not repeated, and the oldest entries beyond ten are wiped. The list lives inside the item ciphertext like every other secret, is omitted when empty and stays within item version 1. A device running an older Mnema reports a login or mailbox that has a history as malformed until it is updated.

The `server` and `license` types were added inside item version 1: older documents decode unchanged, and the vault `formatVersion` stays the same. A device running an older Mnema reports items of these types as malformed until it is updated. Server hosts, ports, usernames, providers and provider sites, and license products, licensees, emails, sellers and site addresses, are plain fields inside the ciphertext; they are searchable on the device and never visible to the server. Their payment and expiry dates reach the server only as reminder timestamps.

The `document` type (`IdentityDocument` in `core/model`) holds an identity document: `kind` (`PASSPORT`, `INTERNATIONAL_PASSPORT`, `DRIVER_LICENSE`, `ID_CARD`, `VISA`, `RESIDENCE_PERMIT`, `INSURANCE`, `OTHER`), `number` as a `Secret` byte string, `holder` and `issuer` as plain fields, `issuedAtMillis`, `expiresAtMillis` and `noExpiry`, and `notes`. Expiry is a full date only, with no yearly, monthly or renewal term, and a document never expires before it was issued. Scans travel as ordinary attachments. The type was added inside item version 1: older documents decode unchanged and the vault `formatVersion` stays the same, while a device running an older Mnema reports a `document` item as malformed until it is updated. The holder and issuer are searchable on the device; the number is not. The expiry date reaches the server only as a reminder timestamp, like every other expiry.

A server may carry `passphrase`, the passphrase of its SSH private key, as a `Secret` byte string. It is stored for the owner to view and copy; the SSH agent still reads only keys without a passphrase. The field is optional and omitted when unset, so it stays within item version 1. A device running an older Mnema reports a server that has a passphrase as malformed until it is updated.

A server may also carry `providerUrl`, the address of the hosting provider's site, and a license may carry `url`, the address of the product or store site. Both are plain text fields inside the ciphertext, searchable on the device. They are omitted when empty, so they stay within item version 1. A device running an older Mnema reports a server or license that has a site address as malformed until it is updated.

`PhoneNumber`, `Server` and `License` carry an optional `renewalDays` (1 to 3650): how long a paid period lasts. It is a plain field inside the ciphertext, omitted when unset, so it also stays within item version 1. Renewing an item moves its date forward by that period, from the current date or from today when the date has passed.

The same three types also carry an optional `noExpiry` flag and an optional `yearly` date (a map with `month` and `day`) and an optional `monthly` date (a map with `day`). `noExpiry` means the item never expires: it has no date, no yearly or monthly date and no renewal period, and expiry tracking skips it. `yearly` replaces the full date for something that recurs on the same day every year; expiry tracking and reminders use its next occurrence, and February 29 falls on February 28 in common years. `monthly` replaces the full date for something that recurs on the same day every month; a day a month lacks (29 to 31) falls on that month's last day. A term has at most one of the full, yearly and monthly dates, and a renewal period does not move a yearly or monthly date. All of these are omitted when unset, so they stay within item version 1.

## Rollback ledger

The client keeps, next to the encrypted data, the highest `recordVersion` it has written or accepted for each record id, and the highest `passwordVersion` and `recoveryVersion` of the header. The values only ever go up and stay after a record is deleted. Unlocking refuses a header slot or an item whose version is below the ledger.

## Server authentication

- The client sends `authKey` over TLS. The server stores `crypto_pwhash_str` of it (Argon2id13, `opslimit = 3`, `memlimit = 64 MiB`, its own random salt) and checks it with `crypto_pwhash_str_verify`.
- The server has exactly one account. It is created once through `POST /v1/setup` with the setup token from `MNEMA_SETUP_TOKEN`; without that variable setup is closed. The owner should remove the variable after the first device is connected.
- Additional devices sign in with `authKey`, are stored unapproved and get no token until an already signed-in device approves them.
- Sessions are 32 random bytes from `randombytes_buf`, given to the client once. The server stores only their BLAKE2b digest. A session is bound to a device and ends when the device is removed or signs out.
- `GET /v1/prelogin` is public and returns only the salt and the Argon2id parameters. Wrapped keys and records need a session.
- Replacing the header with a new `authKey` requires the current `authKey`, so a stolen session token alone cannot take the account over.
- Sign-in and setup are rate limited per client address, and so are enrolling, confirming and removing the second factor.
- The server account can require a TOTP code as a second factor. A signed-in device starts enrollment; the server draws a 32-byte secret with `randombytes_buf` and shows it once. Codes are RFC 6238 with HMAC-SHA-256 from libsodium (`crypto_auth_hmacsha256`), 6 digits and a 30-second period, so the server needs no SHA-1. The factor is enabled only after a valid code is confirmed. Once enabled, `POST /v1/sessions` checks the code after `authKey` and before a device is created, and answers `401 second_factor_required` or `401 second_factor_invalid`. One step back and one step ahead are accepted, and each step is used at most once: the server stores the last used step and refuses older and equal ones. Removing the factor needs a fresh code. The secret is stored in plain form on the server, since the server must compute codes; it protects only the server account, never vault data. Existing sessions stay valid when the factor is enabled; a device that has to sign in again asks the owner for a code.
- The client accepts only `https://` server addresses, except `http://` to `localhost`, `127.0.0.1` and the Android emulator host.

## Local hygiene

- Secret-bearing values are `ByteArray` or `CharArray` wrapped in types with a constant `toString()` and a `wipe()` that zeroes them: `SecretBytes` and `SecretChars` in `core/common`, `SymmetricKey` and `RecoveryKey` in `core/crypto`, `Secret` in `core/model`.
- Auto-lock after a configurable idle time and when the app goes to the background for longer than a configurable delay. Defaults: 5 minutes idle, 30 seconds in the background. Locking wipes `vaultKey`, all derived keys and every `Secret` of the decrypted items.
- While the vault is unlocked, non-secret item fields (titles, usernames, URLs, phone numbers, addresses) live in memory as `String`s so that they can be searched and shown.
- Copied secrets are cleared from the clipboard after 45 seconds, and at once when the vault locks, but only if the clipboard still holds what Mnema put there. When the clipboard cannot be read (Android blocks background reads), it is cleared anyway. On Android the clip is marked with `ClipDescription.EXTRA_IS_SENSITIVE`.
- The whole Android app sets `FLAG_SECURE`. On Windows the window is excluded from capture with `SetWindowDisplayAffinity(WDA_EXCLUDEFROMCAPTURE)`, falling back to `WDA_MONITOR` on Windows versions without it. The desktop demo mode (`MNEMA_DEMO=true`, used by `runDemo` and `hotRunDemo`) skips this exclusion so that its windows can be captured: it runs on a separate vault that holds only generated demo data.
- Secrets stay masked until the owner presses «Показать», which guards against someone looking over the shoulder. Showing, copying and TOTP codes need no master password; auto-lock (with its shorter timeout once the window is minimised or hidden to the tray) and the clipboard clearing after 45 seconds are what protect an unlocked app.
- A new master password must be at least 8 characters.
- Text fields hand their content to the UI layer as `String`, so a typed password exists as a `String` until it is converted to `SecretChars` on submit; the field is cleared right after.
- Telegram API credentials, TDLib sessions with their database keys, Telegram number tracking records (the account's current number in digits and its security status at the last check), pending password changes (the generated password, a UTF-8 byte string), compromise checklists, account deletion checklists, password rotation periods per tag, the tags travel mode removes, the Have I Been Pwned API key (`BreachMonitorKey`, checked against the `subscription/status` endpoint before it is saved and never shown again) and the reminder index are `workflow` documents, encrypted with `workflowKey` and synced like other records. See [TELEGRAM.md](TELEGRAM.md).
- Expiry reminders on the server hold a random 128-bit id and a time. The ntfy message is a fixed text that names no item.
- When `MNEMA_NTFY_URL` is set, the server also sends a fixed-text ntfy message when a device it has not seen signs in with the right `authKey` and waits for approval, and when a sign-in fails because of a wrong `authKey` or a wrong second-factor code. Each kind is sent at most once in ten minutes, in the background, so a slow or failing ntfy server neither delays nor breaks a sign-in. The messages name no device, address or account.
- App settings such as the auto-lock timeouts, the appearance (theme mode, accent color and palette), whether closing the window hides it to the tray, the sync server address, the device id and the device name are stored unencrypted in the `app_setting` table of the local database. They hold no secrets and are never synced. A paired browser extension may read the theme colors derived from the appearance, also while the vault is locked.
- Sync credentials (`authKey` and the session token) are kept in the `local_secret` table as one record sealed with `workflowKey` under the vault id. It is never synced, is unreadable while the vault is locked, and becomes unreadable after a vault key rotation, after which the client signs in again with the new `authKey`.
- While the vault is unlocked with the master password or the recovery key, `authKey` stays in memory next to the vault key and is wiped on lock.
- Desktop: the vault file is `vault.db` in `%APPDATA%\Mnema` on Windows (`MNEMA_DATA_DIR` overrides it). Minimising the window or closing it to the tray counts as going to the background, so the background auto-lock timeout applies. «Заблокировать» in the tray menu locks at once, and «Выход» locks the vault and quits. Without a system tray, or with «Сворачивать в трей при закрытии» turned off in Settings, closing the window locks the vault and quits.

## Travel mode

- Travel mode removes from one device every item, live or in the trash, that carries one of the chosen tags, while the server keeps it. The chosen tags are a `workflow` document and sync; whether travel mode is on is a setting of the device and does not.
- Turning it on needs a sync connection: Mnema syncs first and refuses to continue if the sync fails or a matching item still has a change the server has not received. It then deletes the attachment blobs of those items from the device, deletes their records with a remote change, which marks nothing for upload, so the server copies stay, deletes every scheduled backup in the local folder, and stops making new ones.
- The ids of the removed items are kept in the app settings, unencrypted like the rest of them; the server already knows every record id. The server revision of each removed record stays known, so ordinary pulls do not fetch it again. A matching item that arrives later, because another device changed or tagged it, is removed after the sync that brought it, once it has nothing waiting for upload.
- Turning it off forgets the server revisions of the removed records and pulls every record from revision 0. The removed items come back through the usual checks, including the rollback ledger, which still holds their versions. Only after that pull succeeds is travel mode switched off and scheduled backups resumed.
- Travel mode does not erase data from the storage medium. Deleted rows and files may remain on the disk until the file system reuses them.

## Backup and import

- An encrypted backup is a CBOR map with `magic = "mnema-backup"`, `version`, the encoded vault header, every encrypted record (`k` kind, `i` id, `v` version, `p` payload), as stored on the device, and `attachments`, a list of maps with `i` (the attachment id, 32 lowercase hex characters) and `b` (the attachment blob exactly as stored, see [Attachments](#attachments)), sorted by id. It adds no cryptography: opening it needs the master password, which unwraps the vault key from the header, and each blob opens only with the file key inside its item. The local secret, the device key and the rollback ledger are not included.
- `version` is 2 when the backup carries attachments and 1 when it carries none; a version 1 backup omits `attachments` and is byte for byte the format written before attachments were added, so older Mnema versions still open it. A reader accepts versions 1 and 2, refuses `attachments` in a version 1 backup, and refuses ids that are not 32 lowercase hex characters or appear twice.
- A backup includes the blob of every attachment referenced by an item or by an item in the trash that is present on the device. A blob that was never downloaded to the device is left out; after a restore it is fetched from the sync server when opened, if the server still has it.
- Scheduled backups are the same file, written once a day while the vault is unlocked to a local folder (`mnema-auto-<millis>.mnemabackup`), with the newest ten kept. Each file is written to a temporary name and moved into place, so an interrupted write never replaces a good copy.
- Once a week, and when the owner asks, the newest scheduled backup is read back from the folder and checked like a restore without writing anything: the header must name this vault and carry the same recovery slot as the current header, which shows it wraps the current vault key, and then every record is authenticated with that key and every blob opened with its file key. A backup made under an earlier vault key is replaced by a fresh one and that one is checked. The date of the last successful check is kept in the app settings; a failed check is shown on the backups card.
- Restoring is allowed only on a device without a vault. Every record is authenticated, and every blob in the backup is opened with the file key of the item that references it under the associated data that binds it to its id, before anything is written. A tampered blob, a blob moved to another id or a blob that no item references makes the whole backup refused. Blobs are written to the device's attachment store after the records.
- Imports read unencrypted exports of other managers. The file content is wiped from memory after parsing; the owner is told to delete the export file. Bitwarden exports protected with a password are refused, as are XML documents with a DTD.
- Authenticator exports are read the same way. Google Authenticator export links (`otpauth-migration://offline?data=…`, the text behind its transfer QR codes) are decoded on the device; their raw secrets are wiped once they are turned into Base32 TOTP secrets. Aegis exports protected with a password (a header with key slots) and 2FAS backups protected with a password (`servicesEncrypted`) are refused: Mnema does not reimplement their key derivation. HOTP, Steam and other non-TOTP entries are skipped and counted.
- The parsers of the backup, the vault header, the recovery key, item, graph and workflow documents and every importer are fuzzed with deterministic mutations of valid inputs: every truncation, bit flip, byte overwrite, deletion and insertion. Each must either accept the input or fail with its documented error (`VaultException.Corrupted`, `CryptoException`, `MalformedItemException`, `MalformedGraphException`, `ImportException`; a workflow document that cannot be read is ignored), never with an unexpected exception.

## Emergency kit

- The screen that shows a new recovery key can save an emergency kit: one self-contained HTML page with the recovery key, the sync server address when one is connected, a blank line for the master password and the steps to take after losing every device. `EmergencyKit` in `core/vault` builds it on the device; nothing is sent anywhere.
- The page escapes every value, loads nothing from outside and forbids scripts through its own `Content-Security-Policy`. The owner is told to print it and delete the file, since it holds the recovery key in plain form.

## Email aliases

- The SimpleLogin or addy.io API key is kept in an encrypted `EmailAliasAccount` workflow document, like every other workflow state, and is checked against the service before it is saved. It never appears in the UI after saving.
- Creating an alias sends only the API key and, for addy.io, the alias domain the owner chose. The alias request carries no site name, URL or note, so the service cannot tell which account the alias is for. The answer is accepted only when it looks like one email address.
- Calls go to the fixed public endpoints `https://app.simplelogin.io` and `https://app.addy.io` over HTTPS; a failed call never shows the key in an error.

## SSH agent

- The desktop app can act as an SSH agent for the private keys of server items. It is off by default and listens only while the owner has switched it on: on Windows on the named pipe `\\.\pipe\mnema-ssh-agent`, created with `FILE_FLAG_FIRST_PIPE_INSTANCE` so that no other process can hold the name first, and with `PIPE_REJECT_REMOTE_CLIENTS`; elsewhere on the Unix socket `ssh-agent.sock` in the data directory with owner-only permissions.
- The agent answers only `SSH_AGENTC_REQUEST_IDENTITIES` and `SSH_AGENTC_SIGN_REQUEST`; adding, removing and locking keys, and extensions, are refused. While the vault is locked it lists no keys.
- Keys are read from the item's `Secret` for each request and wiped right after; nothing is written to disk. Only OpenSSH private keys without a passphrase are accepted (Ed25519, ECDSA P-256 and RSA); a key protected with a passphrase is skipped, because its KDF (bcrypt) and cipher are not in libsodium.
- Every signature waits for the owner to approve it in a dialog that shows the item title, the key fingerprint (`SHA256:` and unpadded Base64 of the SHA-256 of the public key blob) and the user name from the SSH request. An unanswered request is refused after 60 seconds. Requests are approved one at a time.

## Autofill

- Android autofill fills only while the vault is unlocked, and only logins whose URL host matches the page's web domain (the domain itself or a subdomain in either direction) or whose URL is `androidapp://<package>` for the requesting app. Mnema never fills itself.
- For an app, autofill also offers a login with a web URL when that site delegates logins to the app through Digital Asset Links: `https://<host>/.well-known/assetlinks.json`, fetched without following redirects, must list the app's package name with the relation `delegate_permission/common.get_login_creds` and the SHA-256 fingerprint of one of its signing certificates (computed with libsodium `crypto_hash_sha256`). Only hosts of saved logins that share a label with the package name are checked, at most eight per request, so the request reveals to each site only that the device has a login there. Results are cached in memory for a day. `include` statements are not followed.
- When autofill finds the vault locked, the entry it offers opens an unlock screen; after unlocking, the matching datasets go straight back to the requesting app, so the owner does not have to ask again.
- Filled passwords become Android `AutofillValue` strings, which the platform requires.

## Desktop updates

- The installed Windows app downloads updates only from the GitHub release named at build time and installs only what the owner's release key signed. `SHA256SUMS.sig` is an OpenSSH `SSHSIG` signature in the namespace `mnema-release`; the app parses it and verifies it with libsodium (`crypto_sign_verify_detached` over the SHA-512 or SHA-256 digest, `Crypto.ed25519Verify`) against the Ed25519 key from `release/allowed_signers` built into the app. Any other key, namespace or hash is refused.
- The installer must be listed in the signed `SHA256SUMS` under the name `Mnema-windows-<version>.exe` with a version newer than the running one, so an old signed release cannot be replayed as an update. Its SHA-256 is computed while staging and again right before the installer starts; a mismatch deletes the file.
- When the running `Mnema.exe` carries a valid Authenticode signature, the downloaded installer must carry a valid one from a certificate with the same thumbprint, checked after the download and again right before the installer starts; otherwise the file is deleted and the update is refused. The signatures are read with `Get-AuthenticodeSignature` in Windows PowerShell, with the path passed through an environment variable. An unsigned app, or one whose signature cannot be read, pins nothing and relies on the signed `SHA256SUMS` alone. This check is defense in depth: it keeps a leaked release key from replacing a signed app with an installer from another publisher, but it adds nothing until releases are signed with Authenticode.
- Release files are read with size limits (64 KiB for `SHA256SUMS`, 16 KiB for the signature, 1 GiB for the installer) and file names are restricted to letters, digits, `.`, `_` and `-`, so nothing is written outside `%LOCALAPPDATA%\Mnema\updates`.
- Whoever holds the release key can ship an update to every installed app. When the owner turns on automatic signing in `.github/workflows/release.yml`, the key is also a secret of the GitHub environment `release-signing`, so the GitHub account, the environment's reviewers and the workflow on the approved branches and tags join what must stay trusted. The same environment may hold the Android signing keystore, so the same trust covers Android updates. Only the signing job receives these keys; it has no write access to the repository, writes each key to a temporary owner-only file and deletes it after signing. Without that secret, signing stays on the owner's machine.
- The installer runs per user without elevation. Nothing from the vault is sent: the only requests are plain downloads from GitHub, which sees the address and the time of each check.

## Browser extension

- The Firefox extension reaches the desktop app through Native Messaging and a Unix socket in the app's data directory (owner-only permissions where the file system has them). No network port is opened.
- Installing from Settings → Браузеры writes only per-user state: the host manifest in `%LOCALAPPDATA%\Mnema\browser-host`, the key `HKCU\Software\Mozilla\NativeMessagingHosts\dev.akkraizen.mnema` and a copy of the bundled `.xpi` in `%LOCALAPPDATA%\Mnema\browser-extension`. The manifest allows only the extension id `mnema@akkraizen.dev`. Mnema opens the `.xpi` only in a browser it found itself and never changes browser settings.
- Releases bundle the extension signed by Mozilla as an unlisted add-on, so the browser checks that the files are the ones uploaded from this repository. Signing sends Mozilla the extension and its sources, never vault data; the API key lives only in the owner's environment. A build without a signed package bundles an unsigned extension, which installs only where the owner turns off `xpinstall.signatures.required`, a setting Mnema leaves to the owner because it applies to every add-on in that browser. The extension's version is the app version, and the extension reports it with `status` so that Mnema can show a paired browser with an older extension.
- Pairing: the extension asks, Mnema shows the browser name and a six-digit code from `randombytes_uniform`, and the owner approves. The extension then gets a 32-byte token from `randombytes_buf`; Mnema stores only its BLAKE2b-256 digest (`crypto_generichash`). Removing the browser in Settings revokes it.
- Credentials and TOTP codes are given only to a paired token, only while the vault is unlocked, and only for logins that match the host of the frame Firefox reports for the request. See [BROWSER.md](BROWSER.md).
- Passkeys: on `navigator.credentials.create` and `get` the extension asks Mnema first, see [Passkeys](#passkeys).
- Lookalike sites: when no saved login or mailbox matches the page host, Mnema compares the host with the hosts of the saved URLs. Hosts are compared after decoding Punycode (RFC 3492) and dropping `www.`. A page counts as a lookalike when its registrable label maps to the same skeleton as a saved one (confusable Cyrillic, Greek, accented and digit characters, `rn`, `vv` and `cl`, and hyphens are folded), differs from a saved label of five or more characters by one edit, adds a hyphenated word to a saved label of four or more characters, or starts with a saved registrable domain followed by another label. The reply then names the saved host, the extension shows a warning in the popup and in the field panel, offers nothing to fill, and Mnema refuses to save a password for that page.

## Passkeys

- Mnema acts as a WebAuthn platform authenticator for pages in the paired browser. Only ES256 (ECDSA P-256 with SHA-256, COSE algorithm -7) is offered; a site that does not accept it, asks for a roaming authenticator or uses conditional mediation goes to the browser's own authenticator.
- The origin comes from the URL the browser reports for the frame, never from the page. Only `https` pages and `http` on `localhost` qualify. The relying party id must be the page host or one of its parent domains and must contain a dot (or be `localhost`); there is no public suffix list, so a site could claim a public suffix such as `co.uk` as its id, which only affects the passkeys it creates itself.
- Every creation and every sign-in waits for the owner to approve it in the Mnema window, which shows the relying party id and, for a sign-in, the accounts to choose from. An unanswered request is declined after 60 seconds, and a declined request goes to the browser's own authenticator. Approvals happen outside the lock of the browser service, so other browser requests keep working meanwhile.
- Key pairs come from `Crypto.p256Generate`; the private scalar is stored only inside the encrypted item and read into wiped `SecretBytes` for each signature. Attestation is `none` with an all-zero AAGUID. The authenticator data sets user presence, user verification (the approval happens in an unlocked vault), backup eligibility and backup state, because passkeys sync with the vault. The signature counter is always 0, so a sign-in does not write to the vault.
- The client data JSON is built by Mnema from the checked origin and the challenge (16 to 1024 bytes); `crossOrigin` is always false.
- A creation whose `excludeCredentials` names a passkey Mnema already holds for that relying party is refused with `InvalidStateError`.

## Required tests

- Argon2id, BLAKE2b KDF and XChaCha20-Poly1305 against libsodium's published test vectors.
- Every flipped bit in nonce, ciphertext, tag or AAD makes decryption fail.
- A wrong master password produces an authentication failure, never garbage.
- A record replayed with a lower `recordVersion` is rejected.
- Vault files of every past `formatVersion` open correctly. `VaultFormatCompatibilityTest` keeps a frozen header and record for each supported version and fails if a version has no fixture.
- TOTP against the RFC 6238 test vectors, for SHA-1, SHA-256 and SHA-512.
- HMAC against RFC 2202 (SHA-1) and RFC 4231 test case 6 (SHA-256 and SHA-512 with a key longer than the block).
