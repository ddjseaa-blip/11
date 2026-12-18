# AppPilot Kiosk (Accessibility-based, no Device Owner)

- Kiosk is a separate AppPilot control with its own selected package, independent of Features 1–5.
- Admin writes `targets/kiosk` and `kioskEnabled` to the selected device Firebase record.
- The Accessibility Service monitors window changes. If another package becomes foreground, it attempts to relaunch the selected Kiosk package, with a cooldown to avoid launch loops.
- Home and Recents key filtering is best-effort only; Android system navigation and OEM builds may bypass or reject it. Back is deliberately not intercepted.
- Android 10+ and some OEM builds restrict background activity launches. In those cases the device reports that relaunch was blocked and the user may need to open the selected app manually.
- This implementation does not use Device Owner, Device Admin kiosk provisioning, QR enrollment, ADB provisioning, Lock Task packages, or `startLockTask()`.
- Kiosk is not a security boundary and must not be used to protect sensitive data or prevent a determined device owner from leaving an app. Feature 4 remains a separate physical touchscreen shield.
