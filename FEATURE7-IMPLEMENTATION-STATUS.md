# Feature 7 implementation status — 17 December 2026

## Implemented in source
- Admin editor supports per-device task name, package, HTTP(S) URL, ON/OFF, one trigger type (`APP_ACTIVE` or `ACCESSIBILITY_TEXT`), match text, delay, edit, duplicate, delete, and recent execution history.
- Admin saves Feature 7 tasks and the Feature 7 target package through the versioned per-device configuration transaction.
- Android listens to the versioned configuration and updates the Feature 7 task engine.
- The task engine matches the configured foreground package or accessible non-editable text, applies a delay, cancels scheduled tasks when their configuration is disabled/changed, and persists a short duplicate-trigger cooldown across process restarts.
- `AppPilotActivity` presents the website in an immersive, chrome-free WebView surface with loading/error recovery and reports page load/failure results to Feature 7 history.

## Still incomplete / not verified
- Multiple simultaneous trigger conditions and richer condition groups are not implemented; each task has one trigger type.
- Android background-activity launch restrictions can prevent a task from opening its website while another app is foregrounded. This must be tested on target Android versions and cannot be bypassed reliably by the app.
- Package-install validation and conflict resolution for multiple tasks triggering at once need further hardening.
- The Feature 7 flow has not been validated on a physical phone. No successful Gradle build is available in this environment.

Do not describe Feature 7 as fully tested or production-complete until those gaps are addressed and physical-device tests pass.
