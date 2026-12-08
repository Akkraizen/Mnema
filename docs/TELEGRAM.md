# Telegram number tracking

## Why it exists

The owner keeps Telegram accounts on rented virtual numbers. When a rental ends, the number goes to someone else, who can then request login codes for the account, so the account has to be on another number by then. The owner changes the number in Telegram; Mnema never does. Mnema reads which number each account is on, shows how many days its rental has left and warns ahead of expiry.

## Scope

- One account at a time, owned by the owner, with the owner confirming each connection with the master password.
- Mnema does not change, request or confirm phone numbers through the Telegram API. It reads the account's own number (`getMe`), the cloud password and recovery email status (`getPasswordState`), the account self-destruct period (`getAccountTtl`) and the list of active sessions, and ends a session only when the owner asks.
- No account creation and no bulk operations.
- A permanent alternative is an anonymous `+888` number from Fragment. Mnema records these as numbers without an expiry.

## Data

`PhoneNumber` items carry `number`, `provider`, `expiresAtMillis`, `kind` (`RENTED`, `OWNED_SIM`, `FRAGMENT`) and `status` (`ACTIVE`, `ROTATING`, `RELEASED`). The kind is chosen in the editor. `RELEASED` is set from the Telegram numbers screen when the owner releases a previous number; `ROTATING` is only kept so that items written by the former rotation workflow still open, and counts as active. Only rented, unreleased numbers count as expiring.

Phone numbers are vault items, encrypted like everything else. Linked accounts are edges in the account graph, so the blast-radius view shows every service that still depends on a number before it is released.

## Tracking

`TelegramNumbers` in `core/rotation` keeps one `telegram_number` `workflow` document per tracked account, encrypted with `workflowKey`: the account's item id, its current number as digits, the matching `PhoneNumber` item if there is one, the previous number item, when the number was last checked and last changed, and the account security read at the last check: whether the cloud password is set, whether its recovery email is confirmed or still waiting for confirmation, and after how many days without activity the account deletes itself.

A check runs each time the connection becomes ready and again when the owner asks:

1. The current number is read from Telegram and compared, digit by digit, with every unreleased `PhoneNumber` item.
2. The number the account was linked to is the one in the tracking record, or else the single `USES_NUMBER` target of the account in the graph.
3. If the current number matches an item and the account was linked to another one, every edge from the account to the old item moves to the new one. If the account had no number, `USES_NUMBER` is added. Edges of other accounts to the old number stay, so the graph and the audit keep showing what still depends on it.
4. If the current number is not in the vault, the graph is left alone and the screen asks the owner to add it as a `PhoneNumber` item; the next check links it.
5. A number different from the recorded one sets the change date, and the old item becomes the previous number. The owner can mark it `RELEASED` with a confirmation; Mnema never releases it on its own.

The screen shows the current number with the rental end date and the days left, computed by `ExpiryTracker` from the matching item, or says that the number has no expiry or is not in the vault. Expiry reminders on the server work as for every other expiring item.

The screen shows that security from the last check, also while disconnected. While connected, it lists the account's active sessions (`GetActiveSessions`) on request. The owner can end any session other than Mnema's own, one at a time and after a confirmation dialog (`TerminateSession`). The list is shown only and never stored, since it holds IP addresses and locations.

## Audit

The audit reads the tracking records. For an active account whose current number is a rented, unreleased `PhoneNumber` item:

- `TELEGRAM_NO_CLOUD_PASSWORD` (high) fires when the last check found no cloud password: whoever holds the number after the rental can sign in with an SMS code alone.
- `TELEGRAM_RENTAL_ENDING` (high) fires when the number's fixed end date is less than 14 days away or has passed while the account is still on it. Numbers without expiry and numbers with a yearly or monthly renewal date are not counted.

Both findings name the account and the number. They clear after the owner fixes the account in Telegram and checks it again.

Documents written by the former rotation workflow (`rotation`) are no longer read and are ignored.

## Ports

| Port | Purpose |
|---|---|
| `TelegramGateway` | Open a session for one account, sign in, read the current number and the account security, list the active sessions and end one of them, close the session |
| `ReminderScheduler` | Register an expiry reminder on the server with a timestamp and a random id only. `ReminderSync` keeps the mapping from items to reminder ids in an encrypted `workflow` document and schedules reminders 7 days and 1 day before each expiry, at 09:00 UTC |

## TDLib

- `infra/telegram` implements `TelegramGateway` with TDLight Java (`it.tdlight:tdlight-java`, LGPL-3.0, TDLib under the Boost license), from the `https://mvn.mchv.eu/repository/mchv/` repository, which Gradle uses only for the `it.tdlight` group. The desktop app ships the `windows_amd64` native library; tests use the Linux one.
- TDLight has no Android build. On Android the gateway is `UnsupportedTelegramGateway` and the Telegram numbers screen says so. Expiry tracking and reminders work everywhere.
- The TDLib session is the most sensitive data in the app: it is full access to the account. For one connection, TDLib gets a private temporary directory (`rwx------` where the file system supports it) with only its auth database enabled; files, chats and messages are not stored. The database is encrypted with TDLib's `database_encryption_key`, a random 32-byte key made with `randombytes_buf` when the account is first connected. On disconnect the database directory is zipped into a `workflow` document together with that key, and the temporary directory is overwritten and deleted. Between connections the session exists only inside the vault.
- `api_id` and `api_hash` belong to the owner, are entered on the Telegram numbers screen and stored in a `workflow` document. They are never committed.
- Opening a Telegram connection requires the master password again. The connection is closed and saved when the owner leaves the screen or selects another account.
- The cloud password typed during sign-in is passed to TDLib as a string, because TDLib accepts nothing else, and is not stored.
