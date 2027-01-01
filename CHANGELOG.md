# Changelog

All notable changes to the Everybuy Android application are documented in this file.

When preparing a GitHub Release, move completed items from **Unreleased** into a new
version section that matches the release tag (for example `## [1.0.0]` for tag `v1.0.0`
or `1.0.0`). The workflow uses only that section when present; otherwise, it uses the
documented Git-history fallback and never includes unrelated **Unreleased** entries.

## [Unreleased]

### 2027-01-01 — User-defined stock units and pack sizes (M-12)
- Updated product DTOs and mutations for the backend `baseUnit`, optional `packName`, and positive `packSize` contract while retaining legacy compatibility fields.
- Replaced closed product pack choices with suggested-label selectors plus editable custom labels and a clear single-unit option.
- Updated receiving, adjustments, sales, stocktakes, inventory, product details, stock movements, receipts, and low-stock displays to use each product’s configured labels and conversions.
- Added unit conversion/formatting tests for custom labels and single-unit products.
- Validation: `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest` passed with 179 tests, zero errors, and no lint issues.

### 2027-01-01 — Password-reset deep-link vulnerability fix (M-02 follow-up)
- Replaced vulnerable `everybuy://reset-password` custom scheme with verified HTTPS Android App Link using authorized domain and strict host/path validation
- Removed `everybuy://reset-password` intent filter from `AndroidManifest.xml`; added `https://${inviteHost}/reset-password` app link with autoVerify
- Updated `AuthDeepLinks.parseAuthDeepLink()` to accept HTTPS `/reset-password?token=...` from authorized API host and reject untrusted hosts, paths, and schemes
- Changed `RESET_PASSWORD_REDIRECT` from `"everybuy://reset-password"` to `"https://${BuildConfig.API_BASE_URL_HOST}/reset-password"`
- Added regression tests accepting intended HTTPS reset link and rejecting untrusted hosts, paths, and schemes
- Validation: `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest` passed with zero errors and zero new warnings

### 2027-01-01 — Account/business settings, team roles and verification (M-09–M-11)
- Split Settings into global account profile/security and active-business settings. Account password changes, 2FA enable/disable, passkey listing/removal, session review/revocation and account deletion use global endpoints. Sole-owner account-deletion blocks show clear guidance to transfer ownership or close the business first. Passkey enrollment still requires native WebAuthn registration work.
- Added business profile updates and owner-only business close/archive with confirmation and role-aware visibility. Business closure returns the user to business selection. Removed hardcoded accent hex colors from Settings and used semantic theme tokens throughout.
- Added centralized `BusinessPermissions` rules for roles (`owner`, `admin`, `manager`, `staff`), owner caps and settings/team controls.
- Completed Team & Roles UI against Better Auth organization endpoints: invite send/resend/cancel with canonical lowercase roles, role changes, member removal, owner-only promotion of `admin` to `owner` with the two-owner cap, and ownership transfer. Unauthorized controls are hidden; ownership changes refresh `/me`.
- Added tests for permission visibility, role/cap error mapping, organization adapter payloads and settings validation; kept launch/deep-link/business-isolation tests. Validation: `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest` passed; 172 tests passed, lint clean and no compiler warnings. Live device checks across themes/fonts and two-business flows remain integration verification.

### 2026-12-29 — Business routing, selection and state isolation (M-06–M-08)
- Operational requests capture the selected business when created and attach `/api/v1/businesses/:businessId/`. Requests without a selected membership or with a changed account/business are rejected; account, auth, profile and passkey routes stay global.
- Replaced the production team API binding with Better Auth organization endpoints and explicit organization IDs. Full team role/ownership UI remains M-10.
- Added “Switch or create business” in Settings, reusing the existing business picker, creation form and server creation-cap handling. Picker connection failures preserve the signed-in account.
- Switching and sign-out cancel outstanding API calls. Authenticated navigation and screen ViewModels now have a business-session store that is cleared on disposal; repositories hold no persistent row caches. Late business responses are discarded after selection changes.
- API configuration rejects loopback hosts and non-HTTPS URLs. Header, screen transitions, skeletons and bag refresh implementations were not changed.
- Added route-isolation tests and updated the API configuration audit.
- Validation: `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest` passed; 161 tests passed, lint reported no issues, and the build emitted no compiler warnings. Live two-business device verification remains an integration check.

### 2026-12-29 — Account onboarding and business sessions (M-03–M-05)
- Added account registration, verification-pending and resend states using the shared auth layout and semantic theme tokens. Registration validates names, email addresses and 12–128 character passwords.
- Replaced legacy staff-based session restoration with the global `/me` profile and canonical business memberships. The encrypted local snapshot now stores the account marker, active business ID and membership for immediate local launch routing; session and membership checks run separately in the background.
- Added first-business creation, business selection and pending invitation review. Creation uses `/businesses`, honors the server's two-owned-business cap, and handles a cap conflict without losing the signed-in account. Invitation acceptance refreshes memberships through `/me`.
- Added launch and repository tests for missing/cached sessions, revoked membership, account isolation, updated roles, expired sessions, connection failures, sign-out cleanup and signup payloads.
- Validation: `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest` passed; 159 tests passed, lint reported no issues, and the final build emitted no compiler warnings.
- Operational endpoint scoping and full repository/cache isolation remain tracked under M-06–M-08. Live email delivery and device theme/font rendering require integration verification.

### 2026-12-28 — Android authentication and deep links (M-01, M-02)
- Verified the frozen S-23 contract and mapped Android requests in [the endpoint audit](docs/mobile-endpoint-audit.md).
- Added verification resend from sign-in. Android posts the trimmed email and app callback, checks the response status and gives recovery guidance for rejected requests.
- Routed app and password reset callbacks and configured HTTPS invitations. Invitation review and acceptance now use the signed-in Better Auth organization flow. Retired staff tokens cannot be redeemed.
- Added tests for link parsing, payloads, error copy and intercepted Retrofit requests.

### Added
- Native Everybuy Android client covering authentication (email/password, TOTP, session restore, password reset and invite deep links), inventory, stock movements and receiving, stocktakes, sales, customers, reports, expenses, audit and settings.
- GitHub Actions release pipeline that tests, signs and publishes APKs plus release notes when a GitHub Release is published for a commit on the repository default branch.

### Changed
- Debug and release builds now use the deployed production API over HTTPS.
- Unified authenticated navigation chrome in a stationary shell with Material 3 Shared Axis X forward/back content transitions, including Android predictive back and a reduced-motion opacity fallback.
- Replaced screen-level header refresh and theme controls with the persistent brand/profile bar; Settings remains the theme control.
- Settings uses slower, reduced-motion-aware transitions; AMOLED dark mode is a separate preference shown with the Dark theme.
- Simplified update, stock, sales, profit and account messages for shop owners.

### Fixed
- Removed the header refresh wave; background and post-mutation refreshes now pulse the brand bag mark, while the scalloped pull-to-refresh pill appears only during a physical pull gesture. Cold loads use layout-matched theme skeletons instead of centered loading blobs.

### Improved
- Release builds enable R8 code shrinking, resource shrinking and ABI splits with a universal APK for broad device support.
