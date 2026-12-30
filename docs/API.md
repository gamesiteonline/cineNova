# Gateway contract v1

All responses use HTTPS with Cache-Control no-store. Public routes are currently for a guest-access agreement only. The Worker takes country from Cloudflare and rate limits by the connecting address. Invalid requests return a bounded JSON error code. No SDK secrets or arbitrary upstream headers are forwarded to the device. Reports can contain personal information. Apply retention controls before launch.

| Method and route | Input | Output |
| --- | --- | --- |
| GET /health | None | gateway status and providerConfigured flag, without probing streaming rights |
| GET /v1/config | None | maintenance, announcement, version |
| GET /v1/home, /v1/movies, /v1/series, /v1/trending, /v1/search | page from 1 through 10000, optional q up to 120 characters | items and more |
| GET /v1/series/{id}/episodes | page | items and more |
| POST /v1/playback/session | id | short-lived playback grant |
| POST /v1/download/session | id and positive integer quality | clear MP4 grant with digest, size, resolution and offline deadline |
| POST /v1/reports | kind, optional title ID, message of 3–1200 characters | ok |
| GET /admin, /admin/data | Valid Cloudflare Access assertion and explicit role | Private page or data |
| POST /admin/data | Same-origin admin, full configuration or resolve with report UUID | Audited change |

The JSON contract is defined in backend/provider.js. Title IDs are opaque, unique ASCII identifiers. Times are Unix milliseconds. Runtime is minutes. A normalization adapter must supply authorized URLs on an allowlist. It must omit unsupported rights and titles and return only assets licensed for the destination country. Do not persist signed media URLs in title metadata. Catalogue dates and display text are provider fields.

## Provider boundary

The upstream routes in provider.js and worker.js are an internal adapter contract designed here. They have not been confirmed as MovieBox routes. A contracted implementation must implement GET /home, /movies, /series, /trending, /search, /series/{id}/episodes and /titles/{id}, plus POST /playback/session and /download/session. It receives an HTTPS bearer token and X-Region set by the gateway. If the owner receives a different contract, implement translation there. Before enabling access, verify regional and per-account requirements, redirect and manifest hosts, URL lifetimes, license renewal, content takedowns and metadata retention. If account-specific rights are required, implement verified user tokens and entitlement binding first.

Only set STREAM_RIGHTS or DOWNLOAD_RIGHTS to confirmed after reviewing the corresponding grant. Both capabilities default off. The second check is the title record. The third is the fresh session grant. Protected content and unidentified protection schemes are rejected. No offline grant may be enabled if the provider requires encryption, secure time, revocation, hardware key storage or DRM. Current offline storage uses app-private Media3 cache files and a local expiry check. No permanent file export.

## References inspected

- [Archived MovieBox reference](https://github.com/walterwhite-69/Moviebox-API) was marked archived with an MIT code license. Its README reports operational failure. No code or extraction behavior was reused.
- [PyPI metadata](https://pypi.org/project/moviebox-api/) returned 0.6.0, Python 3.14 or later, with no clear license or project description in the metadata reviewed. Excluded.
- [TMDB FAQ](https://developer.themoviedb.org/docs/faq) requires attribution and distinguishes noncommercial and commercial use. No TMDB data is integrated. If licensed later, include the approved logo and “This product uses the TMDB API but is not endorsed or certified by TMDB.”
- [Video reference](https://youtu.be/XjliXH0wvLQ) was inaccessible through available web tools. No visual claims were derived from it.
- The developer GitHub profile and GameSite store returned public pages. The requested YouTube profile and further contact details could not be independently verified.
