# QuestionPro CX Android SDK

An Android SDK for embedding QuestionPro Customer Experience (CX) surveys into your app. The SDK fetches intercept configurations from the QuestionPro backend, evaluates trigger rules, and launches surveys automatically when conditions are met.

---

## Requirements

| | Minimum |
|---|---|
| Android API | 21 (Android 5.0) |
| Java | 8+ (default methods on interfaces) |
| Kotlin | Compatible |

---

## Installation

### Maven (JitPack)

In your root `settings.gradle`:
```groovy
dependencyResolutionManagement {
    repositories {
        maven { url 'https://jitpack.io' }
    }
}
```

In your app's `build.gradle`:
```groovy
dependencies {
    implementation 'com.github.surveyanalyticscorp:android-cx:1.2.8'
}
```

---

## Manifest Setup

Add internet permission:
```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

Optionally, set your API key in the manifest (can be overridden via `TouchPoint.Builder`):
```xml
<application ...>
    <meta-data
        android:name="cx_manifest_api_key"
        android:value="YOUR_API_KEY" />
</application>
```


---

## Initialization

Initialize once in your `Application.onCreate()`:

```java
TouchPoint touchPoint = new TouchPoint.Builder(DataCenter.US)
        .setApiKey("YOUR_API_KEY")   // optional if set in manifest
        .setPlatform(Platform.ANDROID)
        .build();

QuestionProCX.getInstance().init(
        this,
        touchPoint,
        new IQuestionProInitCallback() {

            @Override
            public void onInitializationSuccess(String message) {
                // SDK is ready — start tracking screens
            }

            @Override
            public void onInitializationFailure(String error) {
                Log.e("CX", "Init failed: " + error);
            }

            @Override
            public void onError(int interceptId, String errorMessage) {
                // Runtime SDK error (e.g. survey failed to load).
                // Forward to your crash reporting tool here.
                // Default is a no-op — override only if you need visibility.
                FirebaseCrashlytics.getInstance()
                        .log("CX SDK error [intercept=" + interceptId + "]: " + errorMessage);
            }
        }
);
```

---

## Tracking Screens (VIEW_COUNT rules)

Call `setScreenVisited()` when the user navigates to a screen. The tag name must match the rule key configured in the QuestionPro dashboard:

```java
@Override
protected void onResume() {
    super.onResume();
    QuestionProCX.getInstance().setScreenVisited("tag_name");
}
```

---

## Custom Data Mappings

Pass app-specific data to be merged into the survey response:

```java
HashMap<String, String> data = new HashMap<>();
data.put("user_id_key", "user_12345");
data.put("plan_key", "premium");
QuestionProCX.getInstance().setDataMappings(data);
```

Key names must match the `displayName` of the data mappings configured for the intercept in the dashboard.

---

## Notification Intercepts

Show a survey when the user taps a notification from your app. The SDK launches the matching survey after the configured delay if sampling and show-once checks pass.

Your own backend sends the push with your own push setup. QuestionPro holds no push credentials. The SDK works with any provider (FCM, OneSignal, Braze, HMS or your own transport).

Declare `POST_NOTIFICATIONS` in `AndroidManifest.xml`.

```xml
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
```

On Android 13+, request permission from your activity if needed. If the user grants permission, resume posting from the permission result callback.

```java
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
        != PackageManager.PERMISSION_GRANTED) {
    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    return;
}
```

### Handle the push

The SDK reads the event name from your push payload, posts the notification and handles the tap for you. The permission and the push token stay with your app.

Send a data-only push with these keys in its `data` payload:

| Key | Required | Meaning |
|---|---|---|
| `event_name` | Yes | The event name. Must match the dashboard event name |
| `title` | No | Default notification title |
| `body` | No | Default notification text |

**Warning:** If your app already uses a key named `event_name` in its push payload or tap `Intent` for something else, it conflicts with the SDK. Rename your own key (for example `app_event_name`) so the SDK reads only its own.

In your own push receiver (for example FCM `onMessageReceived`), add one line:

```java
void onPushReceived(Map<String, String> data) {
    if (QuestionProCX.getInstance().handlePush(this, data)) return;
    // your own handling
}
```

`handlePush()` returns `true` for any survey push with a non-blank `event_name`. If notifications are disabled, it still returns `true`, logs the skip and posts nothing. It returns `false` for other pushes. Your app requests notification permission.

The default channel ID is `qp_cx_surveys`. The small icon defaults to your app icon, with `android.R.drawable.ic_dialog_info` as the fallback if your app has no icon resource. If you pass your own channel ID to `notificationBuilder()`, your app creates and manages that channel.

**Custom styling.** Use `parsePush()` and `notificationBuilder()` to style and post the notification yourself. The builder sets the tap intent to the SDK's translucent `NotificationTapActivity`, which hands the event to the SDK and starts the app launcher if it is the task root. You can change the icon, color and channel.

```java
CXPush push = QuestionProCX.getInstance().parsePush(data);
if (push != null) {
    NotificationCompat.Builder builder = QuestionProCX.getInstance()
            .notificationBuilder(this, push)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(color);
    notificationManager.notify(myNotificationId, builder.build());
}
```

`parsePush()` returns `null` when the push is not a survey push. It needs no `init()` call and uses no Firebase classes.

### Provider shows its own notification

Prefer suppressing the provider's display for survey pushes and passing their data to `handlePush()`. Send data-only pushes or use your provider's display interception hook. Check your provider's docs for delivery and suppression hooks.

If the provider displays the notification, use `public boolean handleNotificationTap(Map<String, String> data)` in its notification-click callback.

```java
void onNotificationClicked(Map<String, String> data) {
    QuestionProCX.getInstance().handleNotificationTap(data);
}
```

If the provider opens your activity with a String `event_name` extra (`CXPush.EXTRA_EVENT_NAME`), use `public boolean handleNotificationTap(Intent intent)`. Pass the launch intent in `onCreate()` and the incoming intent in `onNewIntent()`.

```java
@Override
protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    QuestionProCX.getInstance().handleNotificationTap(getIntent());
}

@Override
protected void onNewIntent(Intent intent) {
    super.onNewIntent(intent);
    QuestionProCX.getInstance().handleNotificationTap(intent);
}
```

| App state | Tap handling |
|---|---|
| Foreground | Pass the callback map or the incoming activity intent to `handleNotificationTap()`. |
| Background | Pass the callback map or the incoming activity intent as the app returns. Use `onNewIntent()` when Android reuses the activity. |
| Killed | The SDK's cold-start fallback (L2) needs no tap code when a fresh activity receives a launch intent with a String `event_name` extra and no saved instance state. If the provider delivers the event only to its click callback, pass the map to `handleNotificationTap()`. |

L2 removes `event_name` before handing the event to the SDK. The intent overload also removes it before handoff. It returns `false` if L2 already consumed it. A reused activity receives its tap through `onNewIntent()` and needs the explicit handoff.

Both overloads return `true` when the SDK accepts the event for processing. Survey launch depends on the intercept checks. They return `false` for null input or a missing or blank event name. The intent overload also rejects non-String extras. You can call either overload from any thread, even before `init()`. The SDK can hold the event pending until the session and intercept settings are ready.

The SDK trims surrounding whitespace and rejects blank event names. The trimmed name must match an `events[].name` of a `NOTIFICATION` intercept configured in the dashboard (case-sensitive).

In the demo app, `NotificationTestDialog` defaults to SDK-built mode, which calls `handlePush()`. In provider-style mode, the app posts its own notification. Its tap opens `ECartHomeActivity` with `event_name` and the activity calls `handleNotificationTap(intent)` from both lifecycle methods above. The application ID is `com.questionpro.retailshop`.

| Logcat (`QuestionProCX`) | Meaning |
|---|---|
| `Notification event pending: <name>` | The SDK holds the event until it can check for a match |
| `Launching survey for notification event: <name>` | A match passes the checks and the SDK schedules the launch |
| `Survey gated for notification event: <name> (intercept <id>)` | Sampling excludes the visitor, or the intercept has already launched and disallows multiple responses |
| `All matching intercepts gated for notification event: <name>` | Every matching intercept fails the checks |
| `No intercept matched notification event: <name>` | No `NOTIFICATION` intercept has a matching event name |

- The SDK holds one pending event until it is ready. A new event replaces the pending event.
- When the delay ends, the SDK checks that the session is active and no other survey is showing.
- The SDK skips an intercept that already launched on the device unless the intercept allows multiple responses.

**Limits**

- A survey needs a tap or a visible app. A silent data push cannot open a survey by itself.
- Your app owns the notification permission and the push token.
- The SDK does not run a service or receiver to open the survey on Android 12+.

---

## Survey URL Type (SURVEY_URL intercepts)

For intercepts of type `SURVEY_URL`, the SDK returns the resolved URL to your app instead of launching its own UI:

```java
QuestionProCX.getInstance().getSurveyUrl(new IQuestionProCallback() {
    @Override
    public void getSurveyUrl(String surveyUrl) {
        // Open in your own WebView, browser, or custom UI
    }
});
```

---

## Intercept Types

| Type | Behaviour |
|---|---|
| `PROMPT` | Survey displayed as a dialog overlay (configurable size and position) |
| `EMBED` | Survey displayed fullscreen |
| `SURVEY_URL` | SDK resolves the URL and returns it to the host app via `IQuestionProCallback` |
| `NOTIFICATION` | A tap can launch a survey for a matching event. Use `handlePush()` for SDK-built notifications or `handleNotificationTap()` for provider-displayed taps. |

---

## Trigger Rules

Rules are configured in the QuestionPro dashboard and evaluated automatically by the SDK.

| Rule | When it fires |
|---|---|
| `TIME_SPENT` | App has been in the foreground for N seconds |
| `VIEW_COUNT` | A tracked screen tag has been visited N times |
| `DAY` | Current day of the week matches (e.g. `Monday,Friday`) |
| `DATE` | Current day of the month matches (e.g. `1,15`) |

**Conditions:**
- `AND` — all rules must be satisfied before the survey launches
- `OR` — any single rule fires the survey immediately

The SDK skips these rules for `NOTIFICATION` intercepts.

---

## Sampling

The SDK respects the `samplingRate` (0–100%) configured per intercept:

- `100` — show to every eligible visitor
- `50` — show to approximately 50% of visitors

The sampling decision is computed once per session using server-provided `matchedCount` / `excludedCount` and cached locally. Excluded visitors are reported to the backend automatically.

---

## Closing the Survey Programmatically

```java
QuestionProCX.getInstance().closeSurveyWindow();
```

---

## Error Handling

The SDK fails silently toward the end user — no error dialogs are shown to the user. All errors are:

1. **Logged to Logcat** (tags: `CXApiHandler`, `InteractionActivity`) — visible during development
2. **Reported via `onError`** in `IQuestionProInitCallback` — forward to your crash reporting tool in production

| Scenario | Behaviour |
|---|---|
| No internet connection | `onError` called, survey skipped silently |
| API returns 4xx | `onError` called with server error message |
| API returns non-JSON error body | `onError` called with generic message |
| Network timeout / SSL error | `onError` called with exception type |
| Survey URL missing in response | `onError` called, activity finishes silently |

---

## Testing Error Handling

**Option 1 — Turn off network**
After init (settings are cached), disable Wi-Fi and mobile data, then navigate to the screen that triggers the rules. `onError` is called with `"No internet connection."`.

**Option 2 — Wrong API key**
Pass an invalid key via `TouchPoint.Builder`. The server returns 4xx → `onError` fires during the survey URL fetch.

**Option 3 — Direct call (debug builds only)**
```java
QuestionProCX.getInstance().getInitCallback().onError(999, "Manual test error");
```

---

## Data Centers

| `DataCenter` | Region |
|---|---|
| `US` | United States |
| `EU` | Europe |
| `CA` | Canada |
| `SG` | Singapore |
| `AU` | Australia |
| `AE` | UAE |
| `SA` | Saudi Arabia (SurveyAnalytics) |
| `KSA` | Saudi Arabia (QuestionPro) |

---

## Callback Reference

### `IQuestionProInitCallback`

```java
void onInitializationSuccess(String message);

void onInitializationFailure(String error);

// No-op default — override to receive runtime errors
default void onError(int interceptId, String errorMessage) {}
```

### `IQuestionProCallback` (SURVEY_URL type only)

```java
void getSurveyUrl(String surveyUrl);
```

---

## Cross-Platform Support

Set the `Platform` in `TouchPoint` to match your host app framework:

```java
TouchPoint touchPoint = new TouchPoint.Builder(DataCenter.US)
        .setPlatform(Platform.FLUTTER)      // or REACT_NATIVE, ANDROID
        .build();
```

Flutter and React Native hosts automatically get the correct `runningActivities` offset.

---

## ProGuard / R8

```
-keep class com.questionpro.cxlib.** { *; }
-keep interface com.questionpro.cxlib.** { *; }
-keepclassmembers class com.questionpro.cxlib.model.** { *; }
```
