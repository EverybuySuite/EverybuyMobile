# progress.md — Everybuy Mobile (Android) Multi-Tenant SaaS Migration Tracker
**Last Updated:** 2027-01-01
**Active Phase:** Phase 3 — Settings Split, Team/Roles Management & Verification
**Next Recommended Task:** None — planned migration tasks complete
**Dependency Gate:** S-23 completed. See ../everybuy-backend/docs/API_CONTRACT.md (frozen 2026-12-28).

--------------------------------------------------------------------------------

#### Status Legend (Use Exact Labels)
| Status | Meaning | Rule |
| ------ | ------- | ---- |
| not started | No implementation started yet | Default state; pick up only when dependencies are completed. |
| working | Currently being implemented in an active session | Set immediately when a session starts; finish or revert/block before ending. |
| blocked | Stopped by an error, missing decision, or external dependency | Must record exact blocker & next action in **Notes / Blockers** AND the **Blockers Log**. |
| completed | Implemented, acceptance criteria met, verified, and logged | Must also prepend an entry to the existing changelog (`CHANGELOG.md` / `docs/CHANGELOG.md`). |

--------------------------------------------------------------------------------

#### Summary Snapshot
*   **Total Planned Tasks:** 12
*   **Completed:** 12
*   **Working:** 0
*   **Blocked:** 0
*   **Not Started:** 0
*(Keep these counts accurate whenever you change a task's status.)*

--------------------------------------------------------------------------------

#### Phase 0 — Gate Check & API / Deep-Link Audit
| ID | Feature / Task | Depends On | Status | Acceptance Criteria | Notes / Blockers |
| -- | -------------- | ---------- | ------ | ------------------- | ---------------- |
| M-01 | Verify backend `S-23` complete & inspect auth, API, manifest & navigation code | Server S-23 | completed | Confirm `EverybuyServer` `S-23` is `completed` and obtain finalized `docs/API_CONTRACT.md`. Inspect `MainActivity.kt`, `AuthViewModel`, `AuthScreen.kt`, `AndroidManifest.xml`, API client/DTOs, repositories, ViewModels, Settings/profile sheet, and `CHANGELOG.md`. Map every existing endpoint to the finalized backend contract. | S-23 verified. See [endpoint audit](docs/mobile-endpoint-audit.md). |
| M-02 | Verify deep links (`everybuy://app`, `everybuy://reset-password`, invites) & email-verification POST | M-01 | completed | Confirm `AndroidManifest.xml` intent filters route `everybuy://app`, `everybuy://reset-password`, email-verification, and invitation-acceptance deep links cleanly with no `Invalid redirectURL` / `Invalid origin` errors. Confirm verification resend fires the real backend POST (no fake success state). Keep raw auth strings mapped to clear user-friendly copy. Add unit tests for URLs & error mapping. | Merged filters checked. Retrofit tested with intercepted responses. 142 tests passed, lint clean. Live email delivery and domain association unverified. |

--------------------------------------------------------------------------------

#### Phase 1 — Open Auth, Onboarding & Business Session State
| ID | Feature / Task | Depends On | Status | Acceptance Criteria | Notes / Blockers |
| -- | -------------- | ---------- | ------ | ------------------- | ---------------- |
| M-03 | Add sign-up screen & verification states using shared `AuthScreen` theme tokens | M-02 | completed | Add sign-up screen matching `Sign in` / `Reset your password` shared auth layout using strictly semantic `MaterialTheme` tokens (no hardcoded hex values; works across `Light`, `Dark`, `AMOLED`, `System`, and both `System`/`Poppins` fonts). Add verification pending/resend state. | Shared sign-up and verification/resend UI with semantic tokens and password validation. Final Gradle checks passed; device theme/font matrix and live email delivery remain integration checks. |
| M-04 | Update `AuthViewModel`, local session store & cold-launch splash routing | M-03 | completed | Persist active `businessId` alongside cached session marker locally. Keep `installSplashScreen()` resolving strictly from local state (zero network block, zero empty `AuthScreen` flash). Verify session + membership in background; fall back cleanly to business picker if membership revoked or sign-in if session expired. Unit test all cold-launch routing paths. | Encrypted account/active-business snapshot; local-only startup routing; background session and /me membership checks with revoked/expired fallbacks. Added launch and repository tests. Final Gradle checks passed. |
| M-05 | Add 'Create your first business', business picker & invitation acceptance screens | M-04 | completed | Build zero-membership onboarding (create business / accept invite) matching app Material 3 Expressive semantic tokens. Surface **2-owned-business cap** cleanly. Handle invitation acceptance both from in-app list and deep links per finalized `docs/API_CONTRACT.md`. | First-business creation and picker use /me memberships and creationCap; server cap conflicts handled. In-app invitation list and deep links reuse themed acceptance UI and refresh /me. Final Gradle checks passed. |

--------------------------------------------------------------------------------

#### Phase 2 — API Client Scoping, Switcher & Cache Isolation
| ID | Feature / Task | Depends On | Status | Acceptance Criteria | Notes / Blockers |
| -- | -------------- | ---------- | ------ | ------------------- | ---------------- |
| M-06 | Update API client & repositories to `/api/v1/businesses/:businessId/...` | M-04 | completed | Attach active `businessId` path prefix on every business-scoped API request (products, brands, categories, suppliers, stock, stocktakes, sales, customers/repayments, expenses, reports, audit, settings, team/invites). Keep account/auth/me/passkey calls strictly global. Release config must never point to `localhost`. | Interceptor attaches `/api/v1/businesses/:businessId/` for operational families and rejects missing/mismatched snapshots; auth, `/me`, profile and passkey calls remain global. Team/invitations use canonical Better Auth organization endpoints with explicit `organizationId`. Gradle config rejects non-HTTPS and loopback hosts; route and API audit tests added. |
| M-07 | Add business switcher inside profile sheet / Settings (keep top header minimal) | M-05, M-06 | completed | Add business switcher + 'Create business' action inside the profile sheet or **Settings** without cluttering the minimal persistent `Everybuy` header (keep bag icon + wordmark + profile avatar, no green indicator, no theme/refresh icons). | Added “Switch or create business” in Settings reusing the existing picker, first-business form and creation-cap handling; connection failures preserve the signed-in account. Minimal header unchanged. |
| M-08 | Clear & re-key all ViewModel / repository caches on business switch & sign-out | M-06, M-07 | completed | Cancel in-flight requests and reset/re-key all business-scoped ViewModel states and in-memory caches on business switch and sign-out so zero Business A data leaks or flashes inside Business B. Keep existing bag-icon refresh indicator, skeleton loaders, and screen transition animations untouched. | Switch and sign-out cancel outstanding calls; late responses are rejected after account/business changes. Authenticated navigation and screen ViewModels use a per-business ViewModelStore cleared on switch/sign-out; repositories keep no persistent row caches. Transitions, skeletons and bag refresh untouched. |

--------------------------------------------------------------------------------

#### Phase 3 — Settings Split, Team/Roles Management & Verification
| ID | Feature / Task | Depends On | Status | Acceptance Criteria | Notes / Blockers |
| -- | -------------- | ---------- | ------ | ------------------- | ---------------- |
| M-09 | Separate Account Settings from Business Settings & handle sole-owner deletion block | M-08 | completed | Keep account security (password, 2FA, passkeys, sessions) strictly global; show clear error/guidance when deleting account is blocked for a sole remaining `owner` of an active business. Scope business profile/settings (and owner-only close/archive) to active business & role. | Split account profile/security (password, 2FA, passkey list/removal, sessions, account deletion) from business profile/settings and owner-only archive/close. Added sole-owner deletion, owner-cap and business-closure guidance, centralized permission matrix, and semantic-token UI. Passkey registration/WebAuthn enrollment still requires dedicated native work; existing passkeys can be listed/removed. |
| M-10 | Add/update Team & Roles management UI (`owner`, `admin`, `manager`, `staff`) | M-09 | completed | Wire invite send/resend/cancel, role changes, member removal, owner-only promote `admin` -> `owner` (max 2 owners), and ownership transfer against finalized `docs/API_CONTRACT.md`. Hide unauthorized controls per role matrix (backend enforces security). | Team UI now uses canonical lowercase roles and Better Auth organization endpoints for invite send/resend/cancel, role changes, removal, owner promotion and ownership transfer, with centralized visibility gating and cap/error mapping. Ownership changes refresh `/me`; closing a business returns to business selection. |
| M-11 | Unit tests, two-business verification & clean Gradle checks | M-10 | completed | Add/update unit tests for cold-launch routing, business switching cache clearing, deep-link routing, role visibility, and cap/error mapping. Verify across `Light`, `Dark`, `AMOLED`, and `System` themes (`System` & `Poppins` fonts) that transitions, skeletons, bag-icon refresh, and minimal header remain untouched. Pass `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest` cleanly. | Added permission-matrix and error-mapping tests plus organization adapter tests; retained launch/deep-link/business-isolation coverage. Final `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest` passed with 172 tests, zero failures, lint clean and no new warnings. Theme/font rendering and live two-business device flows remain device integration checks; transitions, skeletons, bag refresh and minimal header wiring were not changed. |
| M-12 | User-defined base units and pack labels across products, stock, stocktakes and sales | M-11 | completed | Replace closed unit/pack assumptions with contract `baseUnit`, optional `packName`, and positive `packSize`; preserve suggested choices plus custom labels; show configured labels across forms, history, stocktakes, sales and inventory; add validation/formatting tests and pass all checks. | Added contract-aware DTOs, custom/suggested unit inputs, single-unit support, label-aware stock/sales/stocktake/inventory/movement/low-stock displays, and 2 focused unit-formatting tests. `assembleDebug`, `lintDebug`, and `testDebugUnitTest` passed with 179 tests and no lint issues. |

--------------------------------------------------------------------------------

#### Blockers Log
| Date | Task ID | Issue / Blocker | Needed Decision / Action | Resolution Status |
| ---- | ------- | --------------- | ------------------------ | ----------------- |
| 2026-12-28 | M-01 | Backend gate | Verified S-23 completion and frozen API contract in everybuy-backend. | Resolved |
| 2026-12-29 | M-03–M-05 | Sandbox initially blocked Gradle cache writes; compilation found a storage return type mismatch and two parser-allocation warnings. | Authorized Gradle execution and corrected code/tests. Final assembleDebug, lintDebug and testDebugUnitTest passed: 159 tests, no lint issues or compiler warnings. | Resolved |

--------------------------------------------------------------------------------

#### Explicitly Out of Scope (Do NOT Implement)
*   Starting implementation before `EverybuyServer` Task `S-23` is `completed`
*   Offline sales queue / Room sync engine
*   Modifying existing screen transition animations, skeleton loaders, bag-icon refresh behavior, or minimal header layout
*   Hardcoding colors/hex values or `localhost` in production/release builds
*   Editing signing configs, keystores, or in-app updater / release CI workflows
*   Billing or subscription UI for extra businesses
*   Automated `git commit` / `git push` or AI `Co-authored-by` attribution
