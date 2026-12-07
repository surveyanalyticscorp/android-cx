# NOTIFICATION Intercept Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Host app passes an event name from its push handler; the SDK posts a local notification for the matching NOTIFICATION intercept, and tapping it opens the app with the survey on top — including when the app was killed.

**Architecture:** New public `QuestionProCX.onNotificationEvent(Context, String)` reads cached intercepts, gates on sampling + already-answered, and hands off to a new package-private `CXNotification` that builds the channel, notification and a stacked `PendingIntent.getActivities(launchIntent, InteractionActivity)`. API key + payload are persisted so cold starts work without `init()` having run in this process.

**Tech Stack:** Java, Android SDK (minSdk 21, target 35), `androidx.core` (`NotificationCompat`, `NotificationManagerCompat` — transitively via appcompat 1.3.1), Robolectric 4.12.2 tests.

**Spec:** `docs/superpowers/specs/2026-12-07-notification-intercept-design.md`

## Global Constraints

- minSdk 21; no API 24+ calls without a version guard; no new dependencies.
- All code inside `cxlib`; new public API only on `QuestionProCX`.
- Errors: `Log.e(LOG_TAG, …)` + `new CXApiHandler(ctx).logError(...)`; never throw out of `onNotificationEvent`.
- Statuses via `new CXApiHandler(ctx).submitFeedback(intercept, VisitorStatus.X.name())`.
- Tests: `@RunWith(RobolectricTestRunner.class)` + `@Config(sdk = 33)`, singleton reset by reflection as in `QuestionProCXSamplingTest.setUp`, names `methodName_condition_expectedResult`.
- Channel id `questionpro_cx_surveys`, name `"Surveys"`, `IMPORTANCE_DEFAULT`.
- Notification id = request code = `intercept.id`. PendingIntent flags `FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT`.
- Intent extras: `"INTERCEPT"` (existing, `Serializable`), new `"FROM_NOTIFICATION"` (boolean).
- Do not commit unless the user asks; leave changes in the working tree.

## Review Focus

1. Event name with different case/whitespace (`" Notification_Test"`) → no match (exact, trimmed-free match; host owns its names). Test in Task 3.
2. `onNotificationEvent` called before `init()` in a fresh process (`appContext == null`) → still posts. Test in Task 3.
3. Notifications disabled by the user → nothing posted, no MATCHED sent, no crash. Test in Task 3.
4. Null/empty event name or null context → returns silently. Test in Task 3.
5. Host has no launcher activity (`getLaunchIntentForPackage` returns null) → PendingIntent contains only the survey intent. Test in Task 3.

---

### Task 1: Persist API key + payload for cold starts

**Files:**
- Modify: `cxlib/src/main/java/com/questionpro/cxlib/SharedPreferenceManager.java`
- Modify: `cxlib/src/main/java/com/questionpro/cxlib/CXGlobalInfo.java`
- Modify: `cxlib/src/main/java/com/questionpro/cxlib/QuestionProCX.java` (delayed block in `init`, ~line 83)
- Test: `cxlib/src/test/java/com/questionpro/cxlib/CXGlobalInfoTest.java`

**Interfaces:**
- Produces:
  - `void SharedPreferenceManager.saveSdkConfig(String apiKey, String payload)` — writes keys `"sdk_api_key"`, `"sdk_payload"` to the `Intercepts` prefs (`getPersistedPrefs()`, so `resetPreferences()` does not wipe them).
  - `String SharedPreferenceManager.getSdkApiKey()`, `String SharedPreferenceManager.getSdkPayload()` — null when absent.
  - `static void CXGlobalInfo.restoreIfNeeded(Context context)` — if in-memory `apiKey`/`payload` is null, load from prefs. Never overwrites a non-null in-memory value.
  - `static String CXGlobalInfo.getPayload()` — package-private accessor for the in-memory payload (used by Task 1 `init` write).

- [ ] **Step 1: Write failing tests** in `CXGlobalInfoTest` (reset `CXGlobalInfo.apiKey`/`payload` statics and the `SharedPreferenceManager.instance` via reflection in `@Before`):
  - `restoreIfNeeded_inMemoryEmpty_loadsPersistedValues`: `saveSdkConfig("key-1", "{\"dataCenter\":\"US\"}")`, null the statics, `restoreIfNeeded(ctx)` → `getApiKey()` == `"key-1"`, `getDataCenter()` == `"US"`.
  - `restoreIfNeeded_inMemorySet_keepsInMemoryValues`: persist `"old"`, set in-memory `"new"` → after restore `getApiKey()` == `"new"`.
  - `restoreIfNeeded_nothingPersisted_staysNull`: → `getApiKey()` null, `getDataCenter()` == `""`.
- [ ] **Step 2:** Run `cd CX-Demo_App && ./gradlew :cxlib:testDebugUnitTest --tests '*CXGlobalInfoTest*'` → FAIL (methods missing).
- [ ] **Step 3:** Implement the three prefs methods, `restoreIfNeeded`, `getPayload`; in `QuestionProCX.init` delayed block, right after `CXGlobalInfo.getInstance().savePayLoad(touchPoint)`, call `SharedPreferenceManager.getInstance(appContext).saveSdkConfig(CXGlobalInfo.getInstance().getApiKey(), CXGlobalInfo.getPayload())`.
- [ ] **Step 4:** Re-run → PASS.

---

### Task 2: Treat NOTIFICATION as event-only and as a pop-up survey

**Files:**
- Modify: `cxlib/src/main/java/com/questionpro/cxlib/QuestionProCX.java` (`setUpIntercept`, ~line 249; add counter hook)
- Modify: `cxlib/src/main/java/com/questionpro/cxlib/InteractionActivity.java` (lines ~75, ~161, ~182; `onCreate`)
- Test: `cxlib/src/test/java/com/questionpro/cxlib/NotificationInterceptActivityTest.java`

**Interfaces:**
- Consumes: `CXGlobalInfo.restoreIfNeeded(Context)` (Task 1).
- Produces: `void QuestionProCX.onNotificationSurveyOpened()` — package-private, `runningActivities.incrementAndGet()`.

- [ ] **Step 1: Write failing tests** (Robolectric `Robolectric.buildActivity(InteractionActivity.class, intent).create()`; read `runningActivities` via reflection):
  - `onCreate_fromNotification_incrementsRunningActivities`: intent with `INTERCEPT` (type `NOTIFICATION`) + `FROM_NOTIFICATION=true` → counter == 1.
  - `onCreate_notFromNotification_doesNotIncrement`: same intercept, no flag → counter == 0.
  - `onCreate_notificationIntercept_usesDialogLayout`: `activity.findViewById(R.id.closeButton)` non-null and content is `cx_webview_dialog` (assert a view id unique to that layout).
  - If the network call in `getInterceptSurveyDetails` makes Robolectric flaky, run with `ShadowLooper.idleMainLooper()` off and only assert after `create()`.
- [ ] **Step 2:** Run `--tests '*NotificationInterceptActivityTest*'` → FAIL.
- [ ] **Step 3:** Implement:
  - `InteractionActivity.onCreate`: call `CXGlobalInfo.restoreIfNeeded(this)` before `initIntercept()`; if `getIntent().getBooleanExtra("FROM_NOTIFICATION", false)` → `QuestionProCX.getInstance().onNotificationSurveyOpened()`.
  - The three `InterceptType.PROMPT` checks also accept `InterceptType.NOTIFICATION` (dialog layout + widget sizing/position).
  - `setUpIntercept`: `continue` for intercepts whose `type` is `NOTIFICATION`, before sampling/rule setup.
- [ ] **Step 4:** Re-run → PASS; run full `:cxlib:testDebugUnitTest` → PASS.

---

### Task 3: `onNotificationEvent` + posting the notification

**Files:**
- Create: `cxlib/src/main/java/com/questionpro/cxlib/CXNotification.java` (package-private, final, static methods)
- Modify: `cxlib/src/main/java/com/questionpro/cxlib/QuestionProCX.java`
- Modify: `cxlib/src/main/java/com/questionpro/cxlib/SharedPreferenceManager.java`
- Test: `cxlib/src/test/java/com/questionpro/cxlib/NotificationEventTest.java`

**Interfaces:**
- Consumes: `CXGlobalInfo.restoreIfNeeded` (Task 1); extras `"INTERCEPT"`, `"FROM_NOTIFICATION"` (Task 2); existing `checkShouldShowSampling(Intercept)`, `shouldSurveyLaunch(Intercept)`, `SharedPreferenceManager.getProject()`.
- Produces:
  - `public void QuestionProCX.onNotificationEvent(Context context, String eventName)`
  - `Intercept SharedPreferenceManager.getNotificationInterceptByEvent(String eventName)` — first intercept with `type == "NOTIFICATION"` and `events.contains(eventName)`; null otherwise (mirrors `getInterceptById` parsing).
  - `static boolean CXNotification.post(Context context, Intercept intercept)` — false if notifications disabled; otherwise creates channel (API 26+), builds and posts; true when posted.

- [ ] **Step 1: Write failing tests** (reset singletons as in `QuestionProCXSamplingTest`; seed project via `SharedPreferenceManager.saveProject(json)` with one NOTIFICATION intercept id `1916`, event `notification_test`, title `"This is notification title"`, message `"This is an SDK notification description."`, `triggerDelayInSeconds` 0, `visitorStatus` `"MATCHED"`; read posts via `shadowOf(NotificationManager)`; `ShadowLooper.idleMainLooper()` after the call):
  - `onNotificationEvent_matchingEvent_postsNotificationWithTitleAndMessage`: one notification, id 1916, `EXTRA_TITLE`/`EXTRA_TEXT` equal the strings above, channel `questionpro_cx_surveys`.
  - `onNotificationEvent_matchingEvent_pendingIntentEndsWithInteractionActivity`: `shadowOf(n.contentIntent).getSavedIntents()` last intent → component `InteractionActivity`, `INTERCEPT` id 1916, `FROM_NOTIFICATION` true.
  - `onNotificationEvent_noLauncherActivity_pendingIntentHasOnlySurveyIntent`: saved intents size 1 (Robolectric default has no launcher).
  - `onNotificationEvent_unknownEvent_postsNothing`; `onNotificationEvent_caseMismatch_postsNothing` (`"Notification_Test"`).
  - `onNotificationEvent_nonNotificationInterceptWithEvent_postsNothing` (same events, `type` `PROMPT`).
  - `onNotificationEvent_nullOrEmptyEvent_postsNothing`; `onNotificationEvent_nullContext_doesNotThrow`.
  - `onNotificationEvent_visitorExcluded_postsNothing` (`visitorStatus` `"EXCLUDED"`).
  - `onNotificationEvent_alreadyAnsweredAndNoMultiple_postsNothing` (`saveInterceptIdForLaunchedSurvey(1916, now)`); and `..._allowMultiple_posts`.
  - `onNotificationEvent_notificationsDisabled_postsNothing` (`shadowOf(nm).setNotificationsEnabled(false)`).
  - `onNotificationEvent_appContextNull_stillPosts` (set `appContext` to null by reflection first).
  - `onNotificationEvent_noCachedProject_postsNothing`.
  - `onNotificationEvent_triggerDelay_postsAfterDelay`: delay 5 → nothing after `idleMainLooper()`, posted after `idleFor(5, SECONDS)`.
- [ ] **Step 2:** Run `--tests '*NotificationEventTest*'` → FAIL.
- [ ] **Step 3:** Implement:
  - `onNotificationEvent`: wrap in try/catch (log + `logError(msg, 500, "/notificationEvent", e, "NotificationException")`); return on null context / empty event; `if (appContext == null) appContext = context.getApplicationContext()`; `CXGlobalInfo.restoreIfNeeded(appContext)`; look up intercept; return if null or `!checkShouldShowSampling` or `!shouldSurveyLaunch`; `postDelayed` on main looper by `triggerDelayInSeconds * 1000`, then `if (CXNotification.post(appContext, intercept)) new CXApiHandler(appContext).submitFeedback(intercept, VisitorStatus.MATCHED.name())`.
  - `CXNotification.post`: `NotificationManagerCompat.from(ctx).areNotificationsEnabled()` guard; channel on `Build.VERSION.SDK_INT >= 26`; small icon `ctx.getApplicationInfo().icon`, fallback `android.R.drawable.ic_dialog_info` when 0; `setAutoCancel(true)`; `PendingIntent.getActivities(ctx, intercept.id, intents, FLAG_IMMUTABLE | FLAG_UPDATE_CURRENT)` where `intents` = [launch intent (`getLaunchIntentForPackage`, if non-null), survey intent with `FLAG_ACTIVITY_NEW_TASK` on the first intent]; `FLAG_IMMUTABLE` needs `Build.VERSION.SDK_INT >= 23` guard (use 0 below 23).
- [ ] **Step 4:** Re-run → PASS; full `:cxlib:testDebugUnitTest` → PASS.

---

### Task 4: Docs

**Files:**
- Modify: `cxlib/CXLIB_MODULE.md`

- [ ] **Step 1:** Public API Surface: add `onNotificationEvent(Context, String)` with one-paragraph host usage (call from push handler; host must hold `POST_NOTIFICATIONS` on API 33+; requires `init()` to have completed once on the device).
- [ ] **Step 2:** Survey Launch Flow: add a NOTIFICATION branch (event → gate → post → tap → launcher + InteractionActivity). SharedPreferenceManager table: add `sdk_api_key`, `sdk_payload`.
- [ ] **Step 3:** Add a "Wrapper integration (React Native / Flutter)" note: bridge method must pass the application context (Flutter: `binding.getApplicationContext()` from `onAttachedToEngine`, so it works in the `onBackgroundMessage` isolate; RN: `getReactApplicationContext()`, works in headless JS); pushes must be FCM data-only or the host handler never runs in background/killed state; iOS side should no-op until the iOS SDK supports it.
- [ ] **Step 4:** Run full `cd CX-Demo_App && ./gradlew :cxlib:testDebugUnitTest` → BUILD SUCCESSFUL, and `./gradlew :app:assembleDebug` → BUILD SUCCESSFUL.
