# Latest source update — 11 December 2026

## Changes in this package

- Kept the original vitRemote local HTTPS/PIN controller and AppPilot Firebase bridge as separate systems.
- Kept the existing AppPilot feature selectors, independent feature flags, typed command runner, WebView configuration, form-field review flow, shield controls, and kiosk status implementation from the preceding source package.
- Corrected the secondary manually-triggered Android workflow so it installs Android SDK Platform 37 / Build Tools 37.0.0 and validates `compileSdk` 37, matching `app/build.gradle.kts`. It previously still requested SDK 36 and would reject the current project configuration.
- Kept the primary workflow building both debug and release APKs with Java 17 and the Android 37 platform.

## Checks performed in this workspace

- Admin page inline JavaScript syntax check: passed.
- Android XML parse: passed.
- Search for stale SDK 36 build settings: no remaining matches in project source/configuration.
- ZIP integrity: checked after packaging.

## Not verified / still outstanding

- Gradle could not download Gradle 9.5.0 because this workspace could not resolve `services.gradle.org` (`UnknownHostException`). Therefore neither APK was built here.
- The cloud MediaProjection-to-WebRTC viewer and video-linked pointer/touch mapping are still not implemented in this source. The current capture path is the existing local-controller encoder path; Firebase remote tap commands remain separate/manual-coordinate commands.
- Separate Connection B view-only cloud video is also not implemented.
- Physical device testing is still required for Android 10 and newer Android versions, especially MediaProjection, Accessibility gestures, WebView compatibility, kiosk/Device Owner, and Firebase rules.

Do not treat the cloud video, Connection B, or device testing as complete until implemented and tested end-to-end.

## Additional cloud capture update
The AppPilot cloud video path now uses `ScreenCapturerAndroid` with Firebase RTDB offer/answer/ICE signalling and an Admin browser receiver. See `WEBRTC-CLOUD-CAPTURE-UPDATE-2026-12-11.md` for setup and verification limits. Version advanced to 1.2 (versionCode 3).


## Kiosk behaviour in this update

Kiosk now uses an independent package selector and ON/OFF switch in the Admin panel. It monitors Accessibility window changes and attempts to relaunch the selected app if another package becomes foreground. Home/Recents filtering is best-effort; Back is not intercepted. Android background-launch rules can block relaunch. Device Owner and Lock Task are not used for Kiosk. The ordinary Device Admin receiver remains only for the existing screen-lock action.
