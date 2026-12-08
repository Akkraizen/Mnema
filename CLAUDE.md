# CLAUDE.md

@AGENTS.md

## Notes for Claude

- Follow AGENTS.md first. Of its rules, these are the easiest to break: no comments in code or configuration, documentation in English, no AI attribution in commits or pull requests, no hand-written cryptography.
- Do not run builds or tests on the owner's machine. Build and test in an isolated environment, then apply the changes to the working tree directly.
- The repository starts as documentation only. Begin with milestone M0 in [TODO.md](TODO.md) and work through the milestones in order. Do not start a later milestone while an earlier one has failing tests.
- Before writing code that touches keys, encryption, the vault format or authentication, read [docs/SECURITY.md](docs/SECURITY.md). If a task would change the vault format or the key hierarchy, update that document in the same change and bump the format version.
- Before working on the Telegram tools, read [docs/TELEGRAM.md](docs/TELEGRAM.md).
- Before editing a module, read its `build.gradle.kts` and the matching section of [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) to confirm which layer it belongs to.
- When a task touches the client–server contract, update `shared/protocol`, both sides, and the protocol section of `docs/ARCHITECTURE.md` together.
- Finish each change by running the narrowest Gradle test tasks that cover it, for example `./gradlew :client:core:crypto:jvmTest` or `./gradlew :server:vault:api:test`.
- When a design decision in the docs is marked **Open**, ask the owner before settling it in code.
