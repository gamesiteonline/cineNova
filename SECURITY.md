# Security policy

No production release has been verified. Keep vulnerabilities in private owner channels. Never post session URLs, identifying user reports, API keys, Firebase private keys or signing material in issues. Revoke any exposed credentials and review service audit records.

The backend denies unconfigured rights. Check admin authorization, Firestore rules, redirects, account isolation, SDK data collection, offline license expiry and provider terms against the real services before enabling them. Cloudflare Access and strict operator allowlists are both required. Sensitive service work belongs in server-side infrastructure.

The app uses Android sandbox storage for downloads. This does not supply DRM. Do not activate offline or streaming where contractual protections are missing.
