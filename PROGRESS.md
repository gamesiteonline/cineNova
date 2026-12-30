# Release tracker • 1.0.0

Status reflects local source and test results. No production services or APK have been delivered.

| Phase | Evidence and remaining work |
| --- | --- |
| 1. Discovery | GitHub owner and supplied repository verified. Public README only. Visibility change refused by integration (HTTP 403). No original logo bytes, authorized API contract, provider secrets or license matrix found. The video could not be viewed. |
| 2. Structure | Local Git checkout tracks the owner's initial commit. Kotlin app and domain modules, Worker, admin, CI and docs. Hold pushes until private. |
| 3. Gateway | Implemented signed-session validation, region and content checks, rate limiting, reporting, D1 controls and operator checks. Real provider mapping, entitlement model, catalogue source and retention approval missing. |
| 4. Native UI | English and Kiswahili guest flow, five tabs, filters, artwork views, account/profile screens, six appearance choices. Still needs approved logo, branded launch animation, full translations, adaptive tablet, accessibility and performance testing. |
| 5. Services | Room, preferences, email account code, partial sync, Media3 streaming and clear MP4 offline path. Missing or incomplete items listed below. |
| 6. Admin | Worker-protected dashboard for configuration, catalogue checks, reports and audit. Needs deployment, live access verification, crash/notification integrations and operational monitoring. |
| 7. Deployment | Blocked on dedicated Firebase and Cloudflare permissions, production hostname, provider integration and licensing. No new production resources. |
| 8. QA | See docs/TESTS.md. Android 8 guest emulator, JVM, backend and local Firestore tests only. |
| 9. Remediation | Fixed Media3 opt-ins, Room import conflict, compact welcome layout, language selector, service warning and Guava advisory. Lint warnings and QA gaps remain. |
| 10. Signing | Encrypted key generated outside Git. Verify owner backup and any earlier certificate before first distribution. R8 and signing configured. Production packaging blocked. |
| 11. Delivery | Local source and screenshots only. No published release, signed APK, AAB, APK digest or live URLs. |

## Remaining engineering work before production

- Confirm content, artwork, search, session and takedown contracts. Add real client authentication if the provider requires user-specific grants. Validate all playback redirects, subresources and DRM. No extractor fallback. Validate every streaming and download quality on approved media.
- Finish full catalogue pagination, server-wide filters, trending searches, cache expiry and deletion policies, related/trailer metadata, episode continuity, season queues, per-title indicators and recommended results. Paging dependency is present but the current feeds paginate explicitly.
- Complete player gestures, orientation and lock, custom track and subtitle UI, PiP refinements, next/previous controls, adaptive performance, playback retries and session renewal. Test seeking and progress handling during lifecycle changes.
- Offline support currently targets verified clear MP4 with app-private storage. Implement licensed encrypted downloads if needed, Wi-Fi transport policy beyond unmetered networks, constrained network retries, speed/ETA, notifications, explicit audio and subtitle selection, revalidation after corruption and offline license security. Validate Media3 restart handling under recent Android background limits.
- Finish guest merge, profile changes, avatar, optional Google sign-in, account deletion/export, conflict handling, complete cross-device history deletion, profile-scoped preferences, Keystore controls, notifications, Remote Config, crash consent review and verified update download. Validate production Firebase and account isolation on actual devices.
- Confirm support, public takedown contact, privacy and legal copy, license inventory and provider credits. Finalize About links, message categories and help. Add monitoring, D1 retention and audit review, release verification, real signed upgrades and physical-device tests. No advertising or billing flows are included.

## 1.1 design development checkpoint — 2026-12-30

Implemented an original iOS-inspired glass-style Compose theme: lavender Midnight default, coordinated light/OLED/Crimson/Ocean/System palettes, rounded glass-style navigation, new brand mark for the internal build, revised typography, collection and catalogue empty states, profile card and settings. No service authorization gates were relaxed. The visual material uses gradients and translucent colors, not system-level backdrop blur. The old screenshots are historical and do not demonstrate the new UI.

Current environment lacks Android SDK and Gradle distribution access. Local compilation has not been verified. Internal preview CI uploads a debuggable APK only; it must not be distributed as a production release. Production dependencies above remain outstanding.
