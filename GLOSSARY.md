# Glossary

**Intercept**: a server-configured rule set that decides when the SDK shows a survey to an app user.

**Notification intercept**: an intercept of type `NOTIFICATION`. The survey is shown when the client app reports, with an **event name**, that the user opened one of its push notifications. Rule groups and rules don't apply to it.

**Event name**: the string the client app reads from its notification payload (`event_name`) and passes to the SDK. It matches a notification intercept when it equals one of that intercept's `events[].name`.

**Pending notification event**: an event name the SDK received before intercepts finished loading (typically on a cold start). The SDK holds it and handles it once loading succeeds.
