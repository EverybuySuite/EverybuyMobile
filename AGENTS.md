# AGENTS.md — Everybuy Mobile (Android Multi-Tenant SaaS Migration)

> **Repository:** `Everybuy-mobile` (Native Android + Kotlin + Jetpack Compose + Material 3 / Material 3 Expressive)
> **HARD GATE — DO NOT START UNTIL BACKEND IS DONE:** Do **not** begin implementing multi-tenant Android changes until `EverybuyServer` Task `S-23` is `completed` and the backend `docs/API_CONTRACT.md` is finalized.

---

## 1. Tech Stack & Boundaries

- **Stack:** Kotlin, Jetpack Compose, Material 3 / Material 3 Expressive, Gradle (`assembleDebug`, `lintDebug`, `testDebugUnitTest`).
- **Freeze Dependencies:** Do **not** upgrade Kotlin, Compose, AGP, Gradle, or unrelated libraries during this migration unless strictly required for a blocker (record any exception in `CHANGELOG.md`).
- **Environment & API Configuration:**
  - Never hardcode `localhost` in release APKs or shared production build configs.
  - Read the API base URL strictly from existing build configuration (`BuildConfig` / Gradle env config). Do not assume or hardcode deployment hosting vendors.
- **No Offline Sales Queue:** Keep existing online-first architecture (do not invent Room offline sync queues or background WorkManager sales replays).

---

## 2. Multi-Tenant & Better Auth Organization Rules

- **Canonical Contract:** Follow the finalized backend `docs/API_CONTRACT.md` strictly (Better Auth `1.7.x` `organization` endpoints + `/api/v1/businesses/:businessId/...` business-scoped APIs). Do **not** invent endpoints or maintain a competing local role system.
- **Account vs. Business Separation:**
  - **Global (account-scoped):** sign up, sign in, sign out, email verification, password reset (`everybuy://reset-password`), account profile, password/2FA/passkeys, account deletion (display clear error if blocked because user is the sole remaining `owner` of an active business).
  - **Business-scoped:** products, brands, categories, suppliers, stock, stocktakes, sales, customers/repayments, expenses, reports, audit, business settings, team/invitations.
- **Explicit `businessId` on Every Request:** Attach the active `businessId` to every business-scoped route path (`/api/v1/businesses/:businessId/...`) — never rely purely on session `activeOrganizationId`.
- **Cold-Launch Behavior (Non-Negotiable):**
  - Keep `installSplashScreen()` (`MainActivity.kt`) holding only until local theme preference + cached session/active-`businessId` marker resolve — **never** block splash on a remote network call.
  - On signed-in launch: render the authenticated app immediately (using existing skeleton loaders for uncached content) with zero flash of the empty `AuthScreen` shell, then verify session & active membership in the background (falling back cleanly to business picker if membership was revoked, or sign-in if session expired).
  - On signed-out launch: render the fully populated sign-in form immediately on frame 1 after splash.
- **State & Cache Isolation:**
  - Re-key or clear **all** business-scoped ViewModel state, repositories, and in-memory caches immediately on **business switch** and **sign-out** so Business A rows can never appear inside Business B.
- **Roles & Caps (`owner`, `admin`, `manager`, `staff`):**
  - Enforce UI visibility against the centralized permissions matrix from `docs/API_CONTRACT.md` (backend enforces real security).
  - Handle **max 2 owned businesses per user**, **max 2 owners per business**, and **sole-owner account-deletion block** with clear, user-friendly messaging.
- **Deep Links & Auth Fixes:**
  - Verify `AndroidManifest.xml` intent filters and request handling for `everybuy://app`, `everybuy://reset-password`, email verification, and invitation acceptance deep links (matching backend `trustedOrigins`).
  - Verify email-verification resend actually triggers the backend verification POST and handles errors cleanly.

---

## 3. UI & Existing Behavior Preservation Rules

- **Minimal Top Header:** Keep the persistent `Everybuy` header minimal (bag icon + wordmark on the left, profile avatar on the right — no theme moon icon, no refresh button, no green avatar indicator, no drag-down pill, no wavy progress line). Put the business switcher inside the **profile sheet or Settings** so the top bar stays uncluttered.
- **Leave Untouched:**
  - Existing screen transition animations.
  - Existing skeleton loaders on cold/uncached loads.
  - Existing `Everybuy` bag-icon refresh indicator and auto-refresh on screen visit / after mutations.
  - Existing theme system (**strictly semantic `MaterialTheme` tokens — zero hardcoded hex colors**) adapting cleanly across `Light`, `Dark`, `AMOLED`, and `System` themes and `System` / `Poppins` fonts.
  - Existing in-app updater, signing configs, and release workflows.
  - Do not expose signing secrets, keystores, or tokens in logs or code.

---

## 4. Hygiene, Verification, Changelog & Git Rules

- **Zero Problems / Warnings:** Every touched file must pass `./gradlew assembleDebug lintDebug testDebugUnitTest` (or repo-configured JDK/flags) cleanly with **zero errors and zero new warnings**.
- **Changelog:** Update existing `CHANGELOG.md` (or create one if missing). Never delete past entries.
- **Git & Attribution:** **Do NOT run automated `git commit` or `git push` commands**, and **do NOT add AI tool names, `Co-authored-by` trailers, or AI contributor attribution** anywhere.

---

## 5. Mandatory Session Workflow

1. Read `AGENTS.md`, `progress.md`, and the top 3 entries of `CHANGELOG.md` (confirm backend `S-23` is complete before starting `M-01`).
2. Mark target Task ID(s) in `progress.md` as `working` before editing code.
3. Inspect the actual Kotlin/Compose files before making changes — do not assume file paths beyond those present in the repo.
4. Run `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest` and verify zero errors / zero new warnings.
5. Update `progress.md` (`completed` or `blocked` + `Summary Snapshot` counts + `Blockers Log`) and prepend to `CHANGELOG.md`.
