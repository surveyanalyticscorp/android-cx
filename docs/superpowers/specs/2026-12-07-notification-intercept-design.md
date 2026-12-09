# NOTIFICATION intercept — design

## Intent
Let a host app turn its own push messages into survey invitations. The host decides a push is "for a survey" (host logic), hands the SDK an event name, and the SDK does the rest: posts a local notification with the intercept's title/message, and on tap opens the app with the assigned survey on top.

Parsing is done (`Intercept.notification`, `Intercept.events`, `InterceptType.NOTIFICATION`).

## Goals
- One public call from the host's push handler.
- SDK posts the notification itself; works when the app is killed, backgrounded, or foregrounded.
- Tap opens the app and shows the survey the same way other intercepts do.

## Non-goals
- Receiving/parsing pushes (FCM etc.) — host's job.
- Requesting `POST_NOTIFICATIONS` — host already needs it for its own pushes.
- Rule evaluation for NOTIFICATION intercepts.
- Fetching intercepts from the network at push time.

## Anti-goals
- Showing a notification whose tap leads to no survey (excluded by sampling / already answered).
- Crashing or throwing in the host's push handler.

## Decided behaviour (agreed)
- **Gate at event time:** sampling (`checkShouldShowSampling`) and already-answered (`shouldSurveyLaunch`) must pass, otherwise nothing is posted.
- **Rules ignored** for NOTIFICATION; the event alone triggers. `setUpIntercept()` skips NOTIFICATION intercepts.
- **Status:** `MATCHED` submitted when the notification is posted; `LAUNCHED` when the survey loads (already done in `InteractionActivity`).
- **Trigger delay:** `triggerDelayInSeconds` delays posting the notification.
- **Tap (approach A, chosen):** `PendingIntent.getActivities(host launch intent, InteractionActivity with INTERCEPT extra)`. Back from survey lands in the app.

## Approaches considered
- **A. Stacked PendingIntent (chosen)** — least code, standard Android back-stack pattern, works cold/warm. Survey may appear before host's first screen finishes (splash/login).
- B. Invisible SDK trampoline activity — re-checks "already answered" at tap time; extra class for a rare case.
- C. Open app only, SDK detects marker via lifecycle callbacks — respects host startup but fragile (2s init delay, varying entry activities).

## Public API
`QuestionProCX.getInstance().onNotificationEvent(Context context, String eventName)`
- Uses cached project from `SharedPreferenceManager`; no network.
- First NOTIFICATION intercept whose `events` contains `eventName` wins.
- No match / no cache / notifications disabled / gate fails → logs and returns. Never throws.
- Must work before `init()` has finished (cold start from push): uses `context.getApplicationContext()` directly.

## Killed-app support (agreed: fix 1)
`CXGlobalInfo.apiKey` and `payload` are in memory only and set by `init()` after a 2 s `postDelayed`. A cold tap creates only `InteractionActivity` (the host launch screen under it is created on back), and a push that wakes a killed app calls `onNotificationEvent` before that delay. So:
- `savePayLoad()` / `setApiKey()` also persist to `SharedPreferenceManager`.
- `getApiKey()` and the payload getters fall back to the persisted value when the in-memory one is null.
- Result: tap and MATCHED submit work regardless of where/when the host calls `init()`, once `init()` has completed at least once on the device (before that there is no cached intercept either, so nothing is posted).
- Known limit: if a host app update changes API key / data center, the old persisted values are used until the new `init()` runs (≤ 2 s into that launch).

## Survey-window counter
Normal launches increment `runningActivities` in `launchFeedbackSurvey`; the tap path bypasses that. Without a fix, a rule-based intercept that fires after `init()` could open a second survey over the notification survey, and `onStop` would drive the counter negative. `InteractionActivity` increments the counter itself when opened from a notification (extra flag set in the PendingIntent).

## Builder's calls (proposed, correct if wrong)
- **Channel:** SDK creates `questionpro_cx_surveys` channel ("Surveys", default importance) on API 26+.
- **Small icon:** host app's `applicationInfo.icon`. Optional override via manifest meta-data `com.questionpro.cxlib.notification_icon` — only if cheap; otherwise later.
- **Notification id:** intercept id (re-posting the same intercept replaces, not stacks).
- **PendingIntent flags:** `FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT`; request code = intercept id.
- **Survey window:** NOTIFICATION renders like PROMPT (dialog layout + `widgetSettings` size/position) — change the three `PROMPT` checks in `InteractionActivity` to include NOTIFICATION.
- **Delay mechanism:** `Handler.postDelayed`. Delay is lost if the process dies within the window — acceptable for small delays; `AlarmManager` only if long delays become common.
- **Enabled check:** `NotificationManagerCompat.areNotificationsEnabled()`.
- `runningActivities`/`isSessionAlive` gate is not applied on tap.

## Constraints
- minSdk 21, target 35. No new dependencies (androidx core via appcompat already present).
- Follow `cxlib` patterns: errors via `Log.e` + `CXApiHandler.logError`, statuses via `CXApiHandler.submitFeedback`.

## Tests
Robolectric: event matching (hit / miss / wrong type / empty name), gate failures post nothing, notification posted with title/message, PendingIntent targets launch intent + InteractionActivity with intercept extra.

## Revision (2026-12-07): survey hidden by splash hand-off
Device test: with approach A the survey opened over the host's splash (the translucent survey window forces the splash to run), then the splash started Home on top and the survey went behind it.

Agreed fix (user): approach C-style settle gate, applied to all intercept launches; keep the 2 s `init()` delay.
- Tap → invisible `NotificationTapActivity` (Theme.NoDisplay, own empty task affinity): queues the intercept in `SurveyLaunchGate`, opens the host launcher intent, finishes. An activity trampoline, because Android 12+ blocks activity starts from receiver/service trampolines.
- `SurveyLaunchGate` (own `ActivityLifecycleCallbacks`, registered from `init()` and the trampoline) launches a pending survey from the foreground activity once it has stayed resumed 500 ms, or 4 s when it is the launcher activity (alias-aware). A pause cancels; the next resume restarts the wait.
- `launchFeedbackSurvey` (PROMPT/EMBED) goes through the same gate after `triggerDelayInSeconds`. The survey is started from the host activity (same task), no longer from the app context with NEW_TASK.
- Notification launches skip the `isSessionAlive` check; `runningActivities` is incremented at launch for all types. The `FROM_NOTIFICATION` extra and `onNotificationSurveyOpened()` are removed.
- Known limit: a launcher splash longer than 4 s still covers the survey (constant, not configurable yet).

## Revision (2026-12-07): trigger delay ignored
User decision: `triggerDelayInSeconds` is ignored (silently) for NOTIFICATION intercepts. The notification posts immediately inside `onNotificationEvent`, and the tap path never applied the delay. This also removes the lost-delay risk in a push-started process.
