# Kita — earnings repair pass (18 December 2026)

This is a source ZIP based on the user-uploaded `Kita-earnings-FULL-UPDATE-FIX-2026-12-17-1.zip`.
It is not a verified APK and must not be treated as a complete ten-feature release.

## Changes in this repair pass

1. **Removed automatic MediaProjection launch on Accessibility enable.**
   Enabling Accessibility no longer causes MainActivity to launch the screen-capture consent flow. Screen capture must be started through an explicit user action, and Android's consent dialog remains under the device owner's direct control.

2. **Restored Feature 7 tasks after process/service restart.**
   The versioned Firebase configuration listener now reloads the Feature 7 task list from the current snapshot even when the configuration revision is already marked as applied locally. This addresses the in-memory task-engine state being empty after restart while the persisted revision causes the listener's old early-return path to skip task restoration.

## Checks performed
- Admin inline ES module JavaScript syntax: PASS (`node --check`).
- `admin/admin-config.example.js` syntax: PASS (`node --check`).
- All 17 Android XML files: PASS (XML parse).
- ZIP integrity: checked after packaging.

## Not completed / not verified
- The uploaded source still contains the old native MainActivity settings screen visible in the supplied screenshot. It has **not** been replaced with an Admin-configurable WebView in this repair pass.
- Features 8, 9 and 10 are not implemented in this uploaded source.
- Full durable offline command outbox, atomic multi-admin command claiming and exactly-once delivery are not complete/proven.
- Feature 7 still has the limitations described in `FEATURE7-IMPLEMENTATION-STATUS.md`, including one trigger type per task.
- WebRTC/TURN, multi-admin contention, live video recovery and physical-device tests remain unverified.
- No Gradle build or APK is claimed. The prior build log records Gradle 9.5.0 download blocked by DNS/network failure in the build environment. Re-run debug and release builds in a network-enabled Android/CI environment.

## Important screenshot interpretation
The text `No network` in MainActivity is based on the app's local-IP list (`Prefs.localIps()`), not a definitive Firebase cloud-connection status. It can mean no usable local interface address was found; it does not by itself prove Firebase is disconnected. The Admin device presence status should be used for cloud connection state.

Do not uninstall a currently working installation until a replacement APK builds and passes device regression tests.
