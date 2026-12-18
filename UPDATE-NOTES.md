# vitRemote AppPilot update — 11 December 2026

See `DELIVERY-STATUS.txt` for exact implementation and verification boundaries and `USER-TEST-NOTES-2026-12-11.md` for the supplied test evidence.

## Main fixes

1. MediaProjection VirtualDisplay lifecycle: keep the display for the life of one user-approved capture session; resize and replace its Surface instead of creating another VirtualDisplay on the same projection token.
2. H.264 failure recovery: fall back to MediaProjection + ImageReader JPEG frames when encoder creation/start fails.
3. Device identity and heartbeat: deterministic Android ID-derived device key and strict recent-heartbeat online display.
4. New Admin remote input controls via Firebase with callback-based gesture results, including operation while Feature 4's shield is active.
5. Typed multi-command sequences with per-command result waiting.
6. Five feature target selectors and ON/OFF flags; Feature 5 accessible form detection and explicit reviewed bulk fill.
7. Admin Kiosk request/status, gated by Device Owner authorization.
8. Feature 1 WebView cookies and HTTP compatibility; immersive display remains in place.

## Important architecture boundary

AppPilot control commands are transported by Firebase. The live screen preview remains the original local HTTPS/PIN controller embedded in Admin. A separate view-only Connection B using WebRTC/TURN has not been implemented in this source package.

## Security

No Firebase Authentication is configured, as requested. Public unauthenticated read/write rules expose device records and command paths to anyone who can access the database. Do not use public rules for sensitive or unattended devices. A password embedded in the Admin HTML would not secure Firebase.


## Kiosk behaviour in this update

Kiosk now uses an independent package selector and ON/OFF switch in the Admin panel. It monitors Accessibility window changes and attempts to relaunch the selected app if another package becomes foreground. Home/Recents filtering is best-effort; Back is not intercepted. Android background-launch rules can block relaunch. Device Owner and Lock Task are not used for Kiosk. The ordinary Device Admin receiver remains only for the existing screen-lock action.

## 2026-12-12 update
- Rebuilt Feature 1's WebView as a full-screen immersive surface without browser address/navigation chrome, while retaining website-owned controls and page navigation.
- Added JavaScript/DOM storage/cookies, WebView progress and retry/error handling, HTTP/SSL failure handling, target-blank forwarding, JavaScript dialogs, and HTML fullscreen media support.
- Added an Accessibility onboarding disclosure screen before opening Android Accessibility Settings; its explanation can be edited in AppPilot Admin and synced through Firebase.
- Corrected the secondary GitHub Actions workflow to install Android SDK 36, matching the app's compileSdk.
- Bumped app version to 1.3 (versionCode 4).
- Build/device validation remains outstanding because the local environment could not download Gradle from services.gradle.org.
- Remote launcher-icon hiding is deliberately not included: any future implementation must require on-device confirmation and provide a reliable recovery route.


## 2026-12-14 — Build 6 transparent automatic launcher option
- Added an optional, explicit on-device consent setting to automatically hide only the launcher alias after Accessibility is enabled.
- Added recovery notification prerequisite, Restore icon action, Admin show request opt-out, and an in-app control to keep/restore the launcher icon.
- Hiding fails safe: if notification recovery is unavailable, the icon remains visible.
- This is a source update only; CI and physical-device regression testing are still required.
