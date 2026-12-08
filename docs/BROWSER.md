# Browser integration

Mnema fills logins and one-time codes in Firefox, Chrome and Edge through one browser extension, built twice: `dist` for Firefox and `dist-chromium` for Chrome and Edge.

## How it fits together

```
Firefox extension ──Native Messaging──► mnema-browser-host ──Unix socket──► Mnema desktop app
(client/browser-extension)              (client/app/browser-host)           (BrowserBridgeServer, BrowserService)
```

- The **extension** (`client/browser-extension`, TypeScript, Manifest V3) finds login, password and one-time-code fields, shows a suggestion panel under the focused field, fills the chosen login, offers to save or update a password after a login form is sent, and has a popup with the logins of the current tab. `Ctrl+Shift+L` fills the first matching login. Each detected field carries a small Mnema mark at its right end that opens the same panel; the marks appear only while the extension is paired and Mnema is running. The panel is a listbox: the arrow keys move through its entries and `Enter` picks one without leaving the field.
- **Native Messaging**: the browser starts `mnema-browser-host` itself and talks to it over standard input and output. Firefox lets only the extension with the id `mnema@akkraizen.dev` start it; Chrome and Edge only the extension whose id is registered in the host manifest's `allowed_origins`.
- **Two builds.** The sources are shared; `src/platform.ts` picks the `browser` namespace of Firefox or the `chrome` namespace of Chrome and Edge, and message listeners answer through `sendResponse`, which both support. The Firefox manifest has a background script and the Gecko id; the Chromium manifest, written by `build.mjs`, has a background service worker and no Gecko settings. Chrome may stop the service worker when it is idle, which drops a pending save offer; the pairing token and theme live in `storage.local` and survive.
- The **host** (`client/app/browser-host`) only copies bytes between Firefox and the socket. It does not parse, store or log anything.
- The **desktop app** listens on `browser.sock` in its data directory (`%APPDATA%\Mnema` on Windows). `infra/browser-bridge` reads length-prefixed JSON messages and hands them to `BrowserService` in `core/browser`, which holds all the rules.
- No network port is opened.

## Messages

Every message is a JSON object with an `id`, which the reply repeats, and a `type`. Frames are a 4-byte little-endian length followed by UTF-8 JSON, at most 1 MiB, as Native Messaging defines them.

| Request | Reply |
|---|---|
| `pair {name}` | `pairPending {requestId, code}`, or `error LOCKED` / `BUSY` |
| `pairStatus {requestId}` | `pairPending`, `pairApproved {clientId, token}` once, then `pairDenied` |
| `status {token?, version?}` | `status {paired, locked}`; with a paired token and a version of up to four dotted numbers, Mnema stores the version for that browser |
| `logins {token, url}` | `logins [{id, title, username, hasTotp}]` |
| `credentials {token, url, itemId}` | `credentials {username, password}` |
| `totp {token, url, itemId}` | `totp {code, secondsRemaining}` |
| `save {token, url, username, password}` | `saved {created, updated}` |
| `showApp {token}` | `done`, and the Mnema window comes to the front |
| `theme {token}` | `theme {mode, light, dark}`: the theme mode (`system`, `light` or `dark`) and two palettes of Material color roles as `#rrggbb` |
| `passkeyCreate {token, url, rpId?, userHandle, userName, challenge, algorithms, excludeIds}` | `passkeyCreated {credentialId, clientDataJSON, attestationObject, authenticatorData, publicKey, algorithm}`, or `error NOT_FOUND` / `DECLINED` / `EXCLUDED` |
| `passkeyGet {token, url, rpId?, challenge, allowIds}` | `passkeyAssertion {credentialId, clientDataJSON, authenticatorData, signature, userHandle}`, or `error NOT_FOUND` / `DECLINED` |

Errors are `error {error}` with `NOT_PAIRED`, `LOCKED`, `NOT_FOUND`, `INVALID`, `BUSY`, `DECLINED` or `EXCLUDED`. Binary values in passkey messages are unpadded Base64url. The bridge answers each message as soon as it is ready, so a passkey request waiting for approval does not hold up the others.

## Rules

- **Pairing.** The extension sends `pair`; Mnema shows a dialog with the browser name and a six-digit code, which the extension shows too. Only after the owner presses «Разрешить» does the extension receive a random 256-bit token. It keeps the token in `browser.storage.local`; Mnema keeps only its BLAKE2b digest, in the app settings. Pairing needs an unlocked vault, allows one pending request at a time and expires after two minutes. Settings → Браузеры lists paired browsers and removes them.
- **Locked vault.** Every request except `pair`, `pairStatus` and `status` needs a paired token and an unlocked vault. A locked vault answers `LOCKED`; the extension then offers to bring the Mnema window up.
- **Domains.** The URL in a request is the one Firefox reports for the frame that asked, never one the page supplies. Mnema returns only logins and mailboxes whose URL host equals the page host or one of its parent or child domains (`LoginMatcher`), and gives out credentials and codes only for those. A mailbox is offered with its address as the username and its mailbox password; it has no one-time code. Only `http` and `https` pages are served.
- **Lookalike sites.** When nothing matches, the `logins` reply may carry `lookalike`, the saved host the page appears to imitate (a homoglyph, Punycode or one-letter variant of a saved name, a saved name with a word added, or a saved domain placed in front of another one). The popup and the field panel then show a warning instead of logins, the extension offers no save after a form is sent, and a `save` request for that page fails with `LOOKALIKE`. See [SECURITY.md](SECURITY.md#browser-extension).
- **Saving.** After a form with a password is sent, the extension asks Mnema whether the login is new or the password changed. Then it asks the owner in the page or in the popup. Mnema creates a login titled with the host, or replaces the password of the login with the same username, or of the mailbox with the same address (compared without case). The pending save lives only in the extension's memory, for five minutes.
- **One-time code after sign-in.** When the extension fills a login with a password, the background script remembers the item for that tab for three minutes. If a one-time-code field on the same site (the same registrable domain) gets focus in that time, the extension asks Mnema for the code with the usual `totp` request and fills it once; the memory is dropped after use, after the time runs out or when the tab closes. Mnema still checks that the item matches the page, so this adds no new access.
- **Suggestion panel.** The panel opens below the focused field, or above it when there is more room above, and is never taller than the space left in the window; a longer list scrolls inside the panel, and the popup list scrolls the same way. In a username field the list narrows as the owner types: a login stays when every word typed appears in its title or username, ignoring case, and logins whose title or username starts with the text come first. The panel hides when nothing matches and returns when the text is erased. Text typed in password and one-time-code fields never filters the list.
- **Theme.** The popup and the suggestion panel use the accent color, palette style and theme mode chosen in Mnema. A paired extension asks for them with `theme`, which works while the vault is locked, and keeps the last answer in `browser.storage.local` for when Mnema is not running. The extension accepts only known roles with `#rrggbb` values, so a reply cannot inject CSS. Before pairing, or after the pairing is removed, it uses the default violet theme. A change in Mnema shows the next time the popup or the panel opens.
- **Passkeys.** `webauthn.js` runs in the page's own world at `document_start` on `https` pages and `localhost` and wraps `navigator.credentials.create` and `get`. It passes WebAuthn options as plain data through `window.postMessage` to `relay.js`, an isolated content script, which sends them to the background script; the background script adds the frame URL and the token and allows the request up to two minutes for the approval. If the relay does not answer within 1.5 seconds, or Mnema is locked, unpaired, not running, has no matching passkey or the owner declines, the original browser function runs instead, so security keys and the browser's own passkeys keep working. Conditional mediation (passkeys in the autofill list) is always left to the browser. See [SECURITY.md](SECURITY.md#passkeys).
- Requests from the browser count as activity for auto-lock.

## Installing from Mnema (Windows)

The desktop app carries the Firefox extension and installs it from Settings → Браузеры into Zen or Firefox:

1. In Mnema open Settings → Браузеры. The list shows the Firefox-based browsers Mnema found: Zen (including Twilight), Firefox Developer Edition, Nightly, ESR and ordinary Firefox.
2. Press «Установить» next to the browser. Mnema registers itself as the Native Messaging host if needed, copies the extension to `%LOCALAPPDATA%\Mnema\browser-extension` and opens it in that browser, which asks to add it.
3. Open the extension's popup, press «Подключить» and confirm the code in Mnema.

- **Signed and unsigned builds.** A release carries the extension signed by Mozilla as an unlisted add-on (see [RELEASE.md](RELEASE.md#signing-the-browser-extension)); it installs into every browser in the list. A build without a signed package for its version carries an unsigned extension, which only Firefox Developer Edition, Nightly and ESR accept, after `xpinstall.signatures.required` is set to `false` in `about:config`; Zen and ordinary Firefox are then not offered. The screen says which one the build carries.
- **Finding browsers.** Mnema reads the `PathToExe` values Firefox's installer writes under `SOFTWARE\Mozilla` (and the `WOW6432Node` view), Zen's keys under `SOFTWARE\Zen OSS Team` and `SOFTWARE\zen`, the `App Paths\zen.exe` key, and checks the usual folders (`Zen Browser`, `Zen Twilight`, `Mozilla Firefox`, `Firefox Developer Edition` and `Firefox Nightly` in Program Files and `%LOCALAPPDATA%`). Zen's registry layout is not documented, so a Zen installed elsewhere may be missed; then open the `.xpi` from `%LOCALAPPDATA%\Mnema\browser-extension` in Zen by hand.
- **Host.** The row «Связь браузера с Mnema» shows whether the host is registered by this build. «Настроить» and «Обновить» write the manifest to `%LOCALAPPDATA%\Mnema\browser-host` and the key `HKCU\Software\Mozilla\NativeMessagingHosts\dev.akkraizen.mnema`; «Отключить» removes both. Zen reads Native Messaging hosts from the same key as Firefox. The installed app points the manifest at its own `Mnema.exe`, which runs as the host when the browser starts it; a build run from Gradle points it at a batch file that starts the host with the current JDK. A registration written by `scripts/install-browser-host.ps1` or by another build shows as outdated.
- **Updates.** The extension's version is the app version. After Mnema is updated, a paired browser whose extension reports an older version is marked in the list; press «Установить» again to replace the extension. The extension has no update URL, so the browser does not update it by itself.
- **Builds without the extension.** Bundling an unsigned extension needs Node.js 22. `-Pmnema.withoutBrowserExtension=true` builds without it, and `scripts/check.ps1`, `scripts/check.sh` and `scripts/release.sh` add that flag when `npm` is missing and no signed package exists; such a build shows that the extension is not included, and the manual steps below still work.
- Chrome and Edge are not installed from the app; use the manual steps.

## Installing by hand (developer mode)

Requirements: the desktop app built from this repository, JDK 25, Node.js 22 and Firefox 140 or newer.

1. Build the extension: in `client/browser-extension` run `npm ci` and then `npm run build`. The result is in `client/browser-extension/dist`.
2. Build the host: `.\gradlew :client:app:browser-host:installDist`.
3. Register the host for Firefox: `.\scripts\install-browser-host.ps1`. For Chrome and Edge, load the extension first (step 4) and add `-ChromiumExtensionId <id>` with the id the extensions page shows; the same id works in both browsers when they load the same folder. With `-Demo`, the host talks to the demo vault of `runDemo` instead. `-Uninstall` removes the host again.
4. Load the extension in one of two ways:
   - **Temporary:** open `about:debugging#/runtime/this-firefox`, press «Загрузить временное дополнение…» and pick `dist/manifest.json`. Firefox forgets it when it closes.
   - **Permanent:** use Firefox Developer Edition or Nightly. Set `xpinstall.signatures.required` to `false` in `about:config`. Run `npx web-ext build --source-dir dist` and install the resulting `.zip` from `about:addons` → «Установить дополнение из файла».
   - **Chrome or Edge:** open `chrome://extensions` or `edge://extensions`, turn on developer mode, press «Загрузить распакованное расширение» and pick `dist-chromium`. Copy its id for step 3.
5. Make sure the extension may access all sites: `about:addons` → Mnema → Permissions.
6. Start Mnema and unlock it, open the extension's popup, press «Подключить» and confirm the code in Mnema.

`npm run check` in `client/browser-extension` type-checks, runs the tests, builds and runs `web-ext lint`.

## Development mode

`npm run dev` in `client/browser-extension` builds the Firefox extension into `dist`, rebuilds it whenever a file in `src` changes and starts Firefox through `web-ext run` with the extension loaded; `web-ext` reloads the extension after every rebuild. Closing Firefox or pressing `Ctrl+C` stops both.

- Firefox runs in its own profile in `client/browser-extension/.dev-profile`, created on the first start and kept between runs, so the pairing with Mnema and the sites you sign in to stay. The folder is ignored by Git; delete it to start over. It is separate from your everyday Firefox profile.
- The Native Messaging host must be registered once (step 3 above); the registration applies to every Firefox profile.
- `--firefox <path or alias>` picks the browser (`deved`, `nightly` or a path to `firefox.exe`); `MNEMA_FIREFOX` sets the same default. `--url <address>` opens a page at start. `--no-browser` only rebuilds, for an extension loaded by hand.
- A build error is printed and the last good build stays in `dist`; the next save rebuilds.
- Development mode covers Firefox only. For Chrome and Edge run `npm run build` and reload `dist-chromium` on the extensions page.

## Limits

- Chrome and Edge load the extension unpacked in developer mode; it is not in the Chrome Web Store or Edge Add-ons. An unpacked extension gets its id from its folder path, so moving the folder needs the host registered again with the new id.
- Android has system autofill (see `infra/autofill-android`) and no extension.
- Passwords travel from Mnema to the page as plain strings inside the user's own session: Native Messaging, the socket and the page all need them that way. Any program running as the same Windows user can connect to the socket, but without a paired token it gets nothing but `status`, and a pairing request it sends still has to be approved in the Mnema window.
