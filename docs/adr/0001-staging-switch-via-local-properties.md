# 0001 — Switch cxlib between staging and production with a local `cx.env` flag

Status: Accepted (2026-11-30) — implemented 2026-12-01 on branch notification-intercept (8c7023d); the demo app key follows the same flag

## Context
The intercept API has a staging/dev/testing host, `https://cx-intercept-staging-api.questionpro.com`. To test against it we have been editing `CXConstants.java` and commenting the staging and production lines in and out. Git history shows the URLs flipping back and forth at least four times (dc774f7, 83cf9c7, d76c1b0, …).

Problems with doing it by hand:
- Production code gets committed pointing at staging (d76c1b0). That breaks 12 `DataCenterInitializationTest` tests and can slip into a release.
- The switch was partial. Only intercepts, intercept-survey and survey-feedback moved to staging, while excluded-feedback and error-logs stayed on production.

## Decision
- The environment comes from a Gradle property, `cx.env`. It is read from `-Pcx.env=…` first, then from `CX-Demo_App/local.properties` (gitignored). The default is `production`.
- cxlib exposes it as `BuildConfig.CX_STAGING`.
- When it is true, `CXConstants.getInterceptBaseUrl()` returns the staging host. Every intercept-host call follows it: intercepts, intercept-survey, survey-feedback, excluded-feedback and error-logs. `getSurveyUrl` (api.questionpro.*) does not change.
- Any `publish*` task fails when `cx.env=staging`.

## Options considered
- **`DataCenter.STAGING` enum value**: switches at runtime, but every SDK customer would see a staging option in the public API. Rejected.
- **Demo app build type (debug = staging)**: there would be no way to test production in a debug build, and it is tied to the demo app's build type rather than the developer's choice. Rejected.
- **Keep commenting lines in and out**: this is what keeps causing the problems above. Rejected.

## Consequences
- Switching becomes a one-line local change, and the code never changes for it.
- Published SDKs can never point at staging.
- The URL-resolution tests skip themselves (`assumeFalse(BuildConfig.CX_STAGING)`) when the developer's local flag is staging. A separate test checks the staging routing.
- `BuildConfig` is fixed at build time, so switching needs a rebuild.
