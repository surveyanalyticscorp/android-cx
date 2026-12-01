# Plan: Notification-based intercept survey
Status: Complete
Host: claude · Planner: claude · Providers: claude+codex
Allowed providers: claude+codex

## Goal / Done when / Non-goals
Goal: client app passes a notification payload's `event_name` to the SDK; SDK finds a NOTIFICATION-type intercept whose events contain that name and launches its survey (no rule groups/rule settings). Demo app can exercise it with app foreground / background / killed.
Git: new branch off `master` (repo has no `main`), merge `survey-feedback-launched-completed` into it; one `/git-commit` per task.

## Open questions
- [x] Q1 Branch: `notification-intercept` from `master`, merge `survey-feedback-launched-completed`
- [x] Q2 Demo notification: local notification from a demo test screen (no FCM). Killed state = post, Home, `adb shell am kill com.questionpro.retailshop`, tap.
- [x] Q3 API: `QuestionProCX.getInstance().triggerNotificationEvent(String eventName)`
- [x] Q4 Gating: keep sampling + launch-once (allowMultipleResponse) + triggerDelayInSeconds; skip rules/rule groups only
- [x] Q5 Cold start: hold the last pending event name in memory, handle it after the intercept fetch succeeds
- [x] Q6 Staging: implement ADR 0001 (`cx.env` flag) now, per docs/plans/2026-11-30-staging-production-switch.md; demo app picks staging key `3463a18c-9a88-4892-8623-81ca14522b87` when staging, else `2042d5c1-5a1b-4fc0-80c2-6b4c4e87bd1c`
- [x] Q7 Staging event name: `employee_index` (pre-filled in the demo)

## Contracts
Paths relative to `CX-Demo_App/`; cxlib pkg `cxlib/src/main/java/com/questionpro/cxlib` (= P).
- Gradle flag `cx.env` (`-Pcx.env` > `local.properties` > `production`). cxlib: `BuildConfig.CX_STAGING` (boolean). app: `BuildConfig.CX_API_KEY` (String) = `3463a18c-9a88-4892-8623-81ca14522b87` when staging else `2042d5c1-5a1b-4fc0-80c2-6b4c4e87bd1c`. Design: docs/plans/2026-11-30-staging-production-switch.md §1–4.
- `P/model/InterceptEvent.java`: `public class InterceptEvent implements Serializable { public String name; static InterceptEvent fromJSON(JSONObject) }`.
- `Intercept.events`: `public ArrayList<InterceptEvent> events` (never null; empty when `"events"` absent, via optJSONArray).
- Type string `"NOTIFICATION"` (add `NOTIFICATION` to the InterceptType enum wherever it really lives).
- `public void QuestionProCX.triggerNotificationEvent(String eventName)`: null/blank → no-op. Not initialised / project empty → store as pending (last one wins), handle on next fetch success. Else iterate project `"intercepts"`, first with `type == NOTIFICATION` and any `events[].name.equals(eventName)` → same sampling + `shouldSurveyLaunch` checks as rule path → `launchFeedbackSurvey(intercept)`. No rule evaluation.
- Demo: notification extra key `"event_name"`; tap target `ECartHomeActivity` (PendingIntent FLAG_IMMUTABLE, intent flags CLEAR_TOP|SINGLE_TOP), reads extra in onCreate + onNewIntent, calls `triggerNotificationEvent`.

## Waves
| # | Task | Tier | Provider | Needs | Files owned | Depends on | Acceptance |
|---|------|------|----------|-------|-------------|------------|------------|
| 0 | Branch `notification-intercept` off master, merge `survey-feedback-launched-completed` | host bookkeeping | claude (host) | none | git | — | branch checked out, merge clean, unit tests compile |
| 1.1 | Implement ADR 0001 staging switch + demo key by flag | standard → gpt-6.2-sol | codex | none | cxlib/build.gradle, P/CXConstants.java, cxlib test DataCenterInitializationTest.java, app/build.gradle, app/.../AppController.java, cxlib/CXLIB_MODULE.md | 0 | tests pass with -Pcx.env=production and staging; publish guard fails on staging; key from BuildConfig |
| 1.2 | `events` on Intercept + InterceptEvent model + parsing tests | light → gpt-6-luna | codex | none | P/model/Intercept.java, P/model/InterceptEvent.java, cxlib test model/InterceptParsingTest.java | 0 | events parsed, missing key → empty list; tests pass |
| 2.1 | `triggerNotificationEvent` + pending event + launch in fg/bg/killed | standard → gpt-6.2-sol | codex | none | P/QuestionProCX.java, InterceptType enum file, new cxlib test QuestionProCXNotificationTest.java | 1.2 | match/no-match/pending/gating tests pass; launch path not blocked by runningActivities/isSessionAlive in any of 3 states |
| 2.2 | Demo notification test screen + tap handoff | standard → gpt-6.2-sol | codex | none | app AndroidManifest.xml, SettingsFragment.java, res/layout/frag_settings.xml, ECartHomeActivity.java, res/values/strings.xml | 1.1 (app/build.gradle), contract of 2.1 | POST_NOTIFICATIONS runtime ask (33+), channel (26+), notification with event_name (default employee_index), tap → triggerNotificationEvent; :app:assembleDebug ok |
| 3.1 | Docs: API + 3-state manual test steps | light → gpt-6-luna | codex | none | CX_SDK_DOCUMENTATION.md, cxlib/CXLIB_MODULE.md | 2.1, 2.2 | API documented; steps for open/background/killed (`adb shell am kill`) |

Commits (host, `/git-commit`, after each task verifies): 1.1, 1.2, 2.1, 2.2, 3.1, then plan/glossary/ADR docs.

## Log
- MAP: none
- probe codex: net ok · write ok · skills unknown · mcp ok
- budget: claude 5h 29% · codex 5h 2% · route default
- adb: no device attached at grill time
- GLOSSARY.md created: Intercept, Notification intercept, Event name, Pending notification event
- wave 0: branch notification-intercept from master; merge survey-feedback-launched-completed = fast-forward to b47cbb8 (no merge commit)
- baseline porcelain: `?? GLOSSARY.md` `?? docs/`
- contract fix: InterceptType enum lives in P/InterceptCondition.java:9 (enums/InterceptType.java is commented out) → 2.1 owns InterceptCondition.java
- 1.1/1.2 retagged Needs net (gradle may fetch deps); codex net ok → network_access=true + --add-dir ~/.gradle ~/.android
- launch 1.1 standard codex gpt-6.2-sol bg b5ndhq58n
- launch 1.2 light codex gpt-6-luna bg bjymmp3jj
- 1.1 done (codex sol); 1.2 done (codex luna). Builders' Robolectric runs failed in codex sandbox (~/.robolectric-download-lock); Gradle daemon inherited sandbox → verifier also failed. Host: `./gradlew --stop` + rerun → production 138 tests/1 skipped/0 fail; staging 138/20 skipped/0 fail. assembleDebug ok; publish guard fails on staging as expected; OUTSIDE-OWN none.
- review r1 (codex sol): 1.1 local.properties missing cx.env → host setup (bookkeeping, gitignored): added cx.env=staging. Dismissed: empty -Pcx.env edge; rules:{} tolerated; serialization of old Intercept (in-process only).
- user: commits pre-approved ('yes to all') for this plan; no push
- commits: 8c7023d (1.1), 9297c1e (1.2)
- launch 2.1 standard codex gpt-6.2-sol bg b27w5gkhd → done (compile ok; Robolectric blocked in sandbox)
- launch 2.2 standard codex gpt-6.2-sol bg bmybuufcz → done (assembleDebug ok)
- wave 2 verify: claude haiku verifier + codex sol reviewer r2 launched
- wave 2 verifier: OUTSIDE-OWN none; prod 145 tests/1 skip/0 fail (Notification test 7/7); staging 145/20/0; assembleDebug ok; lint no errors
- review r2: kept → VERIFY fix 2.1 (1 line) MonitorAppEvents skips NOTIFICATION intercepts in screen-tracking (outside 2.1 Own, host fix); VERIFY fix 2.2 (1 line) ECartHomeActivity handles launch intent only when savedInstanceState == null. Deferred (follow-ups): pending tap cleared before delayed launch (competing rule survey / session stop during delay drops it); Home within 500ms of tap; worker-thread callers. Dismissed: notification id counter nit.
- post-fix: 145 tests 0 fail, assembleDebug ok
- commits: 407c8a5 (2.1), 83daaac (2.2) (reordered after a too-long header made 2.2 land first; soft reset of own unpushed commit)
- 3.1 done codex luna → d1e9a4e (host spot-checked docs diff against code)
- final verify (claude haiku): prod 145/1 skip/0 fail; staging 145/20 skip/0 fail; assembleDebug(staging) + assembleRelease(prod) ok; publish guard blocks staging; tree clean except bookkeeping
- ADR 0001 copied into this branch, status → implemented
- Mix actual: 2 light (codex luna) · 3 standard (codex sol) · 0 deep · builders 5/5 codex; verifiers claude haiku ×3, reviewers codex sol ×2; 2 VERIFY fixes (1 line each); 0 escalations
- Follow-ups: device test of 3 states (no device attached); pending tap is dropped if another survey shows or the app backgrounds during trigger delay; push branch / PR not done
- scope add (user, post-close): 4.1 light codex luna — gated match falls through to next matching NOTIFICATION intercept; malformed intercept skipped. Verifier: 147 tests/1 skip/0 fail (9 notification tests), assembleDebug ok.
