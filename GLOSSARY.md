# Glossary

**Intercept**: a server-configured rule set that decides when the SDK shows a survey to an app user.

**Notification intercept**: an intercept of type `NOTIFICATION`. The survey is shown when the user taps a survey notification whose **event name** matches the intercept. Rule groups and rules don't apply to it.

**Event name**: the string carried in a push's data as `event_name`. The SDK reads it, and it matches a notification intercept when it equals one of that intercept's `events[].name`.

**Survey push**: a push whose data contains a non-blank `event_name`. Any other push is not the SDK's business.

**Data-only push**: a push sent without a notification block, so the provider hands its data to the app's own code instead of displaying it. Survey pushes are sent this way.

**Notification tap activity**: the invisible SDK screen a tap on a survey notification opens. It hands the event name to the SDK, opens the app if it isn't running, and closes itself.

**Pending notification event**: an event name the SDK received before intercepts finished loading (typically on a cold start). The SDK holds it and handles it once loading succeeds.

**Provider-displayed notification**: a survey push that the push provider shows itself instead of handing it to the app as data. The SDK learns of the tap only when the app passes it on with `handleNotificationTap`, or through L2 on a cold start.
