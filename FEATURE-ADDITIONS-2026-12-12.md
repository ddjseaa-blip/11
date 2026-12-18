# Feature additions — 2026-12-12

## Feature 1 protected website keywords
Admin can save a per-device list at `apppilot/devices/{deviceId}/feature1ProtectedKeywords`. The Android service checks exposed non-editable leaf labels only while `AppPilotActivity` (Feature 1 WebView) is visible. It does not inspect editable nodes or send page text/form values to Firebase. A match closes Feature 1 and reports only a generic status. Coverage depends on the website exposing accessible text to Android.

## Launcher icon Hide/Show
Admin can request `ICON_HIDE_REQUEST` or `ICON_SHOW_REQUEST`. Hiding opens an on-device confirmation. The launcher alias is disabled only after confirmation and after notification permission is granted on Android 13+. A persistent notification provides a Restore icon action handled by an explicit receiver. If notification permission is denied, the icon remains visible. Accessibility can still be disabled in Android Settings.

## Build/test status
Source changes are implemented, but this archive has not yet been built with Android Gradle or tested on a physical device. Confirm compilation and verify both flows on the target Android phone before release. The original MediaProjection prompt logic and existing HTTPS/PIN controller source were not modified by these additions.
