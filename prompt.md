# prompt.md — Everybuy Mobile (Android) Migration Session Prompts

> **HARD GATE:** Do **NOT** run any session below until `EverybuyServer` Task `S-23` is marked `completed` and the backend `docs/API_CONTRACT.md` is finalized.

Copy `mobile/AGENTS.md` and `mobile/progress.md` into the root of `Everybuy-mobile` before starting Session 1. Never create automated git commits or AI co-author trailers.

---

### Session 1 — Contract Gate, Inspection & Auth / Deep-Link Audit (`M-01`, `M-02`)
```markdown
STOP FIRST: Confirm the user states `EverybuyServer` Task `S-23` is `completed` and provides/points to the finalized backend `docs/API_CONTRACT.md`. If backend is NOT done, stop immediately and report the gate.

Read `AGENTS.md`, `progress.md`, and the top 3 entries of `CHANGELOG.md`.
Execute Tasks `M-01` and `M-02`:
1. Mark `M-01` and `M-02` as `working` in `progress.md`.
2. Inspect `MainActivity.kt`, `AuthViewModel`, `AuthScreen.kt`, `AndroidManifest.xml`, API client/DTOs, repositories, ViewModels, Settings/profile sheet, and theme tokens.
3. Verify `everybuy://app`, `everybuy://reset-password`, email-verification, and invitation deep-link intent filters and request payloads match the finalized backend `trustedOrigins` and contract. Confirm email-verification resend fires the real backend POST and maps raw errors to user-friendly copy.
4. Add unit tests for deep-link handling, request payloads, and error mapping. Run `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest` (zero errors / zero new warnings). Update `progress.md` and `CHANGELOG.md`. No automated git commits or AI attribution.
```

---

### Session 2 — Sign-Up, Cold-Launch State & Onboarding (`M-03`, `M-04`, `M-05`)
```markdown
Read `AGENTS.md`, `progress.md`, and the top 3 entries of `CHANGELOG.md`. Confirm `M-02` is `completed`.
Execute Tasks `M-03`, `M-04`, and `M-05`:
1. Mark `M-03`–`M-05` as `working` in `progress.md`.
2. Add sign-up and email-verification states reusing `AuthScreen`'s shared layout and strictly semantic `MaterialTheme` tokens (no hardcoded hex values; supports `Light`, `Dark`, `AMOLED`, `System`, `System`/`Poppins` fonts).
3. Update `AuthViewModel` and local storage to persist active `businessId` alongside cached session marker. Keep `installSplashScreen()` strictly local (zero network block, zero empty `AuthScreen` flash), verifying session + active membership in the background and falling back cleanly if revoked/expired.
4. Build 'Create your first business', business picker, and invite acceptance screens (handling the **2-owned-business cap** cleanly).
5. Run `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest`. Update `progress.md` and `CHANGELOG.md`. No automated git commits or AI attribution.
```

---

### Session 3 — API Scoping, Switcher & Cache Isolation (`M-06`, `M-07`, `M-08`)
```markdown
Read `AGENTS.md`, `progress.md`, and the top 3 entries of `CHANGELOG.md`. Confirm `M-05` is `completed`.
Execute Tasks `M-06`, `M-07`, and `M-08`:
1. Mark `M-06`–`M-08` as `working` in `progress.md`.
2. Update API client and repositories to attach `/api/v1/businesses/:businessId/...` on all business-scoped calls while keeping account/auth/me/passkey calls global and release builds free of `localhost`.
3. Add a business switcher + 'Create business' action inside the profile sheet or **Settings** — do **not** clutter the minimal persistent `Everybuy` header (keep bag icon + wordmark + profile avatar, no green indicator, no refresh/theme icons).
4. Cancel in-flight requests and clear/re-key all ViewModel & repository caches on business switch and sign-out. Leave screen transition animations, skeleton loaders, and bag-icon refresh animation completely untouched.
5. Run `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest`. Update `progress.md` and `CHANGELOG.md`. No automated git commits or AI attribution.
```

---

### Session 4 — Settings Split, Team/Roles UI & Final Verification (`M-09`, `M-10`, `M-11`)
```markdown
Read `AGENTS.md`, `progress.md`, and the top 3 entries of `CHANGELOG.md`. Confirm `M-08` is `completed`.
Execute Tasks `M-09`, `M-10`, and `M-11`:
1. Mark `M-09`–`M-11` as `working` in `progress.md`.
2. Keep account security strictly global and surface clear guidance when account deletion is blocked for a sole remaining `owner`. Scope business settings (and owner-only close/archive) to active business & role.
3. Implement Team & Roles management (`owner`, `admin`, `manager`, `staff`, invite send/resend/cancel, owner-only promote `admin` -> `owner` capped at 2 owners, ownership transfer) per finalized `docs/API_CONTRACT.md`.
4. Add unit tests covering cold-launch routing, business switching cache resets, role visibility, and cap/error mapping. Verify `Light`, `Dark`, `AMOLED`, and `System` themes (`System` & `Poppins` fonts) without altering transitions, skeletons, bag-icon refresh, or signing/updater configs.
5. Run final `./gradlew --no-daemon assembleDebug lintDebug testDebugUnitTest`. Update `progress.md` and `CHANGELOG.md`. No automated git commits or AI attribution.
```
