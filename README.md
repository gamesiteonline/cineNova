# CineNova

**Your Cinema. Anywhere.**

Native Android entertainment app from Fahad Mohamed • GameSite Online • © 2026

Version 1.0.0 (1) · gamesiteonline.cineNova · Android 8+ · English and Kiswahili

## Release status

In development. No production release, store listing or download link is available. This checkout contains Android source, a Cloudflare Worker with an adapter contract, a private operations UI, Firestore rules and tests. Production integration and verification are incomplete. See [current status](PROGRESS.md) before deployment.

## Appearance checkpoint
The native UI now uses an original glass-style theme with six coordinated color modes, floating navigation and a redesigned profile. The previous emulator captures are historical; new screenshots require a successful build and emulator run.

## Inside the repository

- [Android](android/) contains the Kotlin domain module and Compose application, guest and account libraries, search, playback and app-managed downloads.
- [Worker](backend/) contains the gateway, validation, rate limits, access checks and D1 schema. [Administration](admin/) ships with the Worker.
- [Build guide](docs/BUILD.md) covers installation for testing, configuration, production checks and deployment. [API contract](docs/API.md) describes permission checks and external requirements.
- [Test report](docs/TESTS.md) records what was run. [Security](SECURITY.md) and [key recovery](docs/RECOVERY.md) cover release custody.
- [Privacy](docs/PRIVACY.md) and [terms](docs/TERMS.md) are review drafts.

[Developer profile](https://github.com/gamesiteonline) · [GameSite Online](https://gamesite-store.web.app) · [Release notes](CHANGELOG.md)
