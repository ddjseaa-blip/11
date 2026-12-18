# vitRemote / AppPilot update notes — 2026-12-13

This source update is based on the uploaded `5-main.zip`.

## Changes made
- Accessibility onboarding now has an explicit `EXIT APP` action instead of `Not now`. Back also exits the app. Returning from Android Settings finishes onboarding only after the Accessibility service is enabled.
- The existing automatic MediaProjection prompt after Accessibility is enabled has been preserved.
- Feature 1 protected-keyword closure now attempts to reopen the selected Feature 1 package after closing the WebView, falling back to MainActivity if that package cannot be launched.
- Feature 1 retries a main-frame HTTP 503 once after a short delay. A persistent 503 is reported as a website-server response; the app cannot repair an unavailable remote website server.
- Cloud video's browser preview disconnect control now hides the preview while keeping the established WebRTC peer and listeners alive. Reconnect restores the existing stream without forcing a new screen-capture prompt while that peer remains connected.
- Cloud video help text now accurately states that Android ScreenCapturerAndroid still requires MediaProjection user consent for continuous video. Feature 6 accessibility-node control remains independent of screen capture.
- Added a best-effort Admin action to dismiss the selected Feature 3 app from Android Recents, plus Admin remote command mappings BACK → HOME and RECENTS → BACK.
- Added Admin deletion for a selected OFFLINE device record and its queued commands/results/WebRTC signalling data. Active records are protected from accidental deletion.
- Launcher-icon hiding now verifies that the persistent recovery notification is active before disabling the launcher alias, verifies the component state, and restores the alias if hiding fails.
- The RemoteService nullable AccessibilityNodeInfo path traversal fix is retained.

## Important platform limits / verification
- Android does not provide a universal API to silently capture continuous screen video without MediaProjection consent. WebRTC transport does not remove that Android permission requirement.
- Android/OEM Recents layouts differ. Dismissing a selected app from Recents is best-effort and reports when the app card is not exposed to Accessibility.
- The remote BACK → HOME and RECENTS → BACK mappings apply to the Admin remote commands. Intercepting physical gesture-navigation Home/Recents controls is not consistently supported by Android Accessibility.
- Android ID plus package name is stable across normal reinstall/update when the app signing identity remains the same. Test APKs signed with different keys may receive different Android IDs. Old duplicate records can be deleted manually from Admin while OFFLINE; a record deleted while the device is active may be recreated by that device.
- The existing Accessibility service label is `vitRemote remote control`. It can be renamed safely by changing `@string/service_label`; no new label was guessed because the user has not chosen one.
- XML files parsed successfully and the Admin JavaScript passed `node --check`.
- Android Gradle compilation could not be run in this environment because the Gradle 9.5.0 distribution download failed. A successful GitHub Actions build is still required before claiming the APK is error-free.
