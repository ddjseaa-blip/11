# vitRemote + AppPilot — Feature inventory

This is a source-code inventory, not a claim that every feature has passed an APK build or device test.

The 2026-12-14 update uses the owner's successful build 6 archive as its source baseline. See MASTER-PROJECT-PROMPT-ALL-FEATURES.md for the complete preservation and feature requirements.

## Original vitRemote (kept separate)
- Local HTTPS remote-control server with the existing PIN/code-confirmation connection.
- Existing MediaProjection screen capture and local browser preview.
- Remote pointer/touch, tap, swipe, scroll, keyboard/text input, and navigation controls supported by the original controller.
- Existing Accessibility service and screen-lock Device Admin action. The Device Admin receiver is retained for that legacy screen-lock action only; it is not used by AppPilot Kiosk.

## AppPilot — Firebase channel
- Firebase Realtime Database device registration, heartbeat, command queue, results, and device status; no Firebase sign-in or anonymous authentication is used by this source. Commands are not blocked by a stale OFFLINE badge and remain queued for up to 24 hours for listener reconnection.
- Feature 1: per-device/per-package website URL setting and interactive Android WebView.
- Feature 2: typed commands and sequential command runner (OPEN, CLOSE, FIND, TAP, TYPE, WAIT, SCROLL, SWIPE, LONG PRESS, BACK, HOME, RECENTS, notifications, quick settings, and accessible-text SCRAPE where supported).
- Feature 3: independent package selection (including vitRemote in the installed-app list) with OPEN and CLOSE (CLOSE returns Home; it does not force-stop another app).
- Feature 4: independent physical touchscreen shield, remote gesture release/restore, and local Volume Up + Volume Down emergency release.
- Feature 5: accessible form-field detection and reviewed JSON bulk fill; no automatic form submission and sensitive password/OTP/payment fields are excluded.
- AppPilot Admin: device list, online/last-seen state, package selectors and feature switches, Feature 1 URL editor, command console and sequence runner, Feature 3 controls, Feature 4 controls, Feature 5 review/fill, Firebase keyboard, remote navigation/tap/swipe controls, results, and the separate cloud video panel.
- Cloud video source: Android ScreenCapturerAndroid WebRTC sender, Firebase offer/answer/ICE signalling, browser WebRTC receiver, full-panel fullscreen video with navigation controls, and pointer-mapped tap/drag commands. Current configuration uses STUN only; no TURN relay fallback is included.
- New Kiosk: independent package selector and ON/OFF switch in Admin. Accessibility window monitoring attempts to relaunch the selected app when another package becomes foreground. Home/Recents key filtering is best-effort; Back is not intercepted. Android may block background relaunch.

## Important limits / verification
- AppPilot Kiosk is not Device Owner, Device Admin kiosk, or Lock Task. It cannot guarantee system-wide Home/Recents lockout or prevent a determined user from leaving the selected app.
- Android/OEM background-launch restrictions may prevent automatic Kiosk relaunch.
- WebRTC direct connectivity may fail on restrictive mobile networks because this source has STUN only and no TURN fallback.
- Accessibility only sees and interacts with controls exposed by the target app. Some sites/apps use protected or inaccessible controls.
- No successful Gradle build or real-device regression test is claimed for this archive. Run GitHub Actions for debug/release APKs and test on the target phone before replacing the installed APK.
