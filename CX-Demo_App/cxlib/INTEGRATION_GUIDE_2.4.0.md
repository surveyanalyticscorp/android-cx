# Android SDK – Notification Intercepts & Integration Updates

Dec 7, 2026 · @Datta Kunde

## What's new

Version 2.4.0 adds **Notification intercepts**: your app hands the SDK a push event, and the SDK shows a survey invitation as a local notification. These sections slot into the existing Android guide (Getting started and Features).

| Change | Who needs to act |
| --- | --- |
| New intercept type: Notification | Apps that want push-triggered surveys |
| New permission: `POST_NOTIFICATIONS` (Android 13+) | Apps using Notification intercepts |
| Custom variables now persist until logout | All apps using `setDataMappings` |
| New method: `clearDataMappings()` | All apps using `setDataMappings`; call it on logout |
| Surveys wait for the app's screen to settle before opening | No action; a splash screen no longer hides the survey |
| Unavailable surveys (for example, quota full) are skipped without showing anything | No action; the survey window no longer opens and closes again |
| New survey status: Completed; Launched now counts only surveys that loaded | No action; launch counts in reports may be lower than before |

## Getting started — Step 2: Add permissions to your manifest (update)

If you use Notification intercepts, also add the notification permission. On Android 13 (API 33) and above it must be requested at runtime; your app owns this request, not the SDK.

`AndroidManifest.xml`

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<!-- Only needed for Notification intercepts -->
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
```

Request it at runtime, for example when the user opts in to notifications:

```java
if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
        Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
    ActivityCompat.requestPermissions(this,
            new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1001);
}
```

Without this permission the SDK posts nothing and logs `notifications are disabled`.

## Features — Notification intercepts

Turn your own push messages into survey invitations. Your app decides a push is for a survey and passes its event name to the SDK; the SDK shows a notification with the intercept's title and message, and tapping it opens your app with the survey on top.

**In the dashboard**

- Create an intercept with interaction type **Notification**.
- Enter the notification **title** and **message**.
- Add one or more **event names** (for example `notification_test`). Matching ignores case and surrounding spaces.
- Rules and the trigger delay are not used for this type: the event is the only trigger, and the notification shows immediately.

**In your app**

1. Make sure the SDK has been initialised in your `Application` class (Getting started, Step 3). The SDK uses the intercepts cached by `init()`, so it must have completed at least once on the device.
2. Send the push as an FCM **data-only** message. A message with a `notification` block is displayed by the system when the app is in the background or killed, and your handler never runs.
3. In your push handler, call `onNotificationEvent` with the event name carried by the push:

`MyFirebaseMessagingService.java`

```java
@Override
public void onMessageReceived(RemoteMessage message) {
    String event = message.getData().get("cx_event"); // your own key
    if (event != null) {
        // Optional: set custom variables first (see Custom variables)
        QuestionProCX.getInstance().onNotificationEvent(getApplicationContext(), event);
    }
}
```

**Optional: notification icon**

The SDK uses its own monochrome icon by default. To use yours, add a white-on-transparent drawable to `AndroidManifest.xml` inside `<application>`. Do not use your launcher icon; it shows as a white square.

```xml
<meta-data
    android:name="com.questionpro.cxlib.notification_icon"
    android:resource="@drawable/ic_survey_notification" />
```

**How it behaves**

- The notification shows only if the visitor has not already answered (unless multiple responses are allowed) and passes the sampling rate.
- Repeat pushes for the same intercept replace the notification rather than stacking.
- Tapping works whether the app is in the foreground, in the background or killed. The app opens normally and the survey appears once your main screen is showing (about half a second), so a splash screen never covers it.
- If the survey isn't available when the notification is tapped (for example, its response quota is full), the app opens normally and no survey window is shown. The notification can show again once the survey reopens.
- `onNotificationEvent` never throws. If nothing is shown, check Logcat for the `QuestionProCX` tag: it logs the reason (no matching event, notifications disabled, SDK never initialised).

**Testing tip:** to simulate a killed app, swipe it away from Recents. Do not use *Force stop*; Android then blocks pushes and clears the app's notifications.

## Features — Custom variables (data mapping) (update)

Values passed to `setDataMappings` are now saved on the device until you clear them. They survive the app going to the background and being killed, so surveys opened from a notification still receive them. Each call merges into the saved values; a key set again replaces its old value.

Set them once the user is known, for example after login:

```java
HashMap<String, String> customVars = new HashMap<>();
customVars.put("firstName", "Jane");
customVars.put("emailAddress", "jane@example.com");
QuestionProCX.getInstance().setDataMappings(customVars);
```

**Clear them when the user logs out.** Otherwise the previous user's values are sent with the next user's surveys.

```java
QuestionProCX.getInstance().clearDataMappings();
```

Do not call `cleanup()` on logout: it stops the SDK's rule tracking until `init()` runs again.

## React Native and Flutter

Both wrappers use this Android SDK, so the same features apply once the wrapper exposes them. Wrapper maintainers need to:

- Add bridge methods for `onNotificationEvent(eventName)` and `clearDataMappings()`.
- Pass the **application** context to `onNotificationEvent`, so it works from a background push handler with no screen open. Flutter: `binding.getApplicationContext()` from `onAttachedToEngine` (works in the `onBackgroundMessage` isolate). React Native: `getReactApplicationContext()` (works in headless JS via `setBackgroundMessageHandler`).
- Make the iOS side of both methods do nothing until the iOS SDK supports Notification intercepts.

App developers using a wrapper follow the same steps as above: data-only FCM pushes, the `POST_NOTIFICATIONS` permission, and `clearDataMappings` on logout.

## Android SDK 2.4.0 – Release Notes

**New**

- Notification intercepts: call `onNotificationEvent(context, eventName)` from your push handler to show a survey invitation as a local notification. Works when the app is in the background or killed.
- `clearDataMappings()`: removes all custom variables; call it on logout.
- Optional manifest meta-data `com.questionpro.cxlib.notification_icon` to set the notification icon.

**Changed**

- Custom variables set with `setDataMappings` now persist across sessions and app restarts until `clearDataMappings()` is called.
- Surveys open only once the app's screen has settled, so a splash screen that hands off to the home screen no longer hides the survey.
- The SDK now checks that a survey is available before opening the survey window. If it isn't (for example, its response quota is full), nothing is shown and no error is reported; the intercept can trigger again later once the survey reopens.
- A survey is now reported as Launched only once its page has loaded, so failed loads no longer count. Launch counts may be lower than in earlier versions.
- New Completed status is reported when the respondent finishes the survey.

**Requirements**

- Notification intercepts need `POST_NOTIFICATIONS` on Android 13+ and FCM data-only pushes.
