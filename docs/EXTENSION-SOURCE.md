# Mnema browser extension: building from source

This archive holds the sources of the Mnema Firefox extension as uploaded for signing. Mnema is an open-source password manager (GPLv3) for one owner; the extension talks only to the Mnema desktop app through Native Messaging and sends nothing over the network.

## Tools

- Node.js 22 and npm 10.
- Every dependency is pinned in `package-lock.json`. The build uses esbuild, which bundles the TypeScript sources without minifying them.

## Steps

1. Install the dependencies: `npm ci`.
2. Build with the version of the signed package, for example 0.2.0:
   - Linux and macOS: `MNEMA_EXTENSION_VERSION=0.2.0 npm run build`
   - Windows PowerShell: `$env:MNEMA_EXTENSION_VERSION = "0.2.0"; npm run build`
3. The Firefox build is in `dist`. Its files match the files of the signed package, apart from the signature in `META-INF`.

`build.mjs` and `bundle.mjs` hold the whole build: each entry point in `src` (`background.ts`, `content.ts`, `popup.ts`, `relay.ts`, `webauthn.ts`) becomes one script, and `popup.html`, `popup.css`, the icons and `manifest.json` are copied as they are, with the version set from `MNEMA_EXTENSION_VERSION`.

`npm run check` type-checks the sources, runs the tests, builds and runs `web-ext lint`.
