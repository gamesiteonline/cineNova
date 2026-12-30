# Local validation record

These results apply to development builds only. None is a production readiness certificate.

| Check | Result |
| --- | --- |
| Android compilation | Gradle 8.13, AGP 8.13.2, JDK 21. Debug app and instrumentation packages built. |
| Android identity | Android build tools read gamesiteonline.cineNova, version 1.0.0, code 1, minimum SDK 26 and target 36. The internal package is debuggable. It was not distributed. |
| JVM domain | 5 passed, 0 failed, 0 skipped. Search, default rights, progress, ranking and handles. |
| Lint | Debug build passed with 0 errors, 14 warnings. Review outstanding SDK, storage, PiP, context and style warnings. |
| API 26, x86-64 AOSP | Installed with adb. On the first run the launch command timed out. ActivityManager later recorded a displayed activity after 17.954 s. System UI briefly became unresponsive on this software-only emulator. It recovered. No performance conclusion is warranted. |
| Compose instrumentation | Guest test passed after fixing an ambiguous language selector. It checks the skip path, guest library, profile and English–Kiswahili switch. See screenshots. |
| Worker | 27 Node tests passed, including authorization fixtures, local JWT verification, rate limiting, maintenance mode and report storage with SQLite. |
| Firestore | 5 tests passed against local Firestore emulator 1.19.8. Owner-only access, guest denial, field checks, unique handle transaction and admin denial. |
| Cloudflare packaging | Wrangler dry run succeeded with three static assets, D1 and rate limiter bindings. No deployment. |
| Dependency checks | npm audit reported zero vulnerabilities in the Worker package. OSV flagged GHSA-xxph-c9ww-hj94 in Guava 33.3.1-android. After pinning 33.7.2-android, OSV reported no issues across 269 Android and 103 Worker lockfile entries. This is not a license or security certification. |
| Secrets | Gitleaks staged source scan found no leaks. The production key was kept outside the repository. |

## Reproduction

Use the commands in BUILD.md. For gateway tests, run `node --test --test-isolation=none backend/access.test.js backend/worker.test.js backend/integration.test.js` from the repository root under Node 24. Test inputs are isolated fixtures. The provider never receives them.

For local rules tests, install with `npm ci --prefix scripts/firestore --ignore-scripts`, run a dedicated Firestore emulator on 127.0.0.1 port 9199 with project demo-cinenova, and run `node --test --test-isolation=none scripts/firestore/rules.test.mjs`. The suite clears the dedicated emulator test database.

## Not verified

No physical device, newer Android device, live provider or production Firebase account was available. No launch or update of a production-signed app, real title browsing, authorized media, offline integrity under interruption, playback gestures, quality or track switching, login or synchronization, messaging, live admin access, deployed security rules, remote service monitoring, network throttling, or release upgrade test was performed. Screenshots demonstrate the guest build only. See PROGRESS.md for outstanding implementation work.
