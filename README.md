# Mnema

Mnema is a personal account manager built with Kotlin Multiplatform. It stores passwords and other secrets in an end-to-end encrypted vault, understands how accounts depend on each other through recovery emails, phone numbers and "sign in with" links, and keeps track of the virtual phone numbers Telegram accounts sit on and how long their rentals last.

It is built for its author and published as open source. It is not offered as a hosted service.

| Part | What it is |
|---|---|
| `client/` | The app for Android and desktop (Windows first), with a Compose Multiplatform UI |
| `server/` | `vault`: a single-owner service that stores encrypted records and sends expiry reminders |
| `shared/` | The wire protocol shared by client and server |

## Status

The Gradle scaffold (milestone M0) is in place; the modules are still empty. See [TODO.md](TODO.md) for the milestones and [docs/](docs) for the design:

- [ARCHITECTURE.md](docs/ARCHITECTURE.md): modules and layers
- [SECURITY.md](docs/SECURITY.md): threat model, key hierarchy, vault format
- [TELEGRAM.md](docs/TELEGRAM.md): Telegram number tracking
- [RELEASE.md](docs/RELEASE.md): reproducible release builds, the SBOM and signatures

## License

GPLv3. See [LICENSE](LICENSE).
