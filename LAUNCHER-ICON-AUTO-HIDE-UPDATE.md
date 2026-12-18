# Launcher Icon Auto-Hide — Build 6 Update (2026-12-14)

## Intended behavior
The launcher icon is hidden automatically after Accessibility is enabled only if the device owner previously opted in through the on-device disclosure. Consent is OFF by default.

## Device-owner disclosure
The Accessibility guide explains:
- only the launcher entry is hidden;
- the app remains listed in Android Settings > Apps and Accessibility settings;
- a persistent Restore icon notification is required;
- Admin can request that the icon be shown again;
- denied/disabled notifications prevent hiding.

The owner must tap **I understand — enable**. This is a one-time explicit local choice, not an Admin-controlled consent.

## Recovery and opt-out
- Persistent notification: **Restore icon** restores the launcher entry and disables auto-hide consent.
- Admin `ICON_SHOW_REQUEST`: restores the launcher entry and disables auto-hide consent.
- Main screen: **Launcher icon / automatic hiding settings** allows the owner to keep the icon visible or enable auto-hide.
- Admin `ICON_HIDE_REQUEST` continues to open the on-device confirmation; it does not silently hide the icon.

## Technical scope
Only the manifest activity-alias `LauncherAlias` is disabled. The application, Accessibility service, Firebase bridge, capture services, and other app components are not disabled.

## Verification status
Source changes are included in this archive. A successful Gradle build and physical-device regression test have not yet been completed. In particular, verify notification recovery, launcher cache behavior, Android 10 Infinix behavior, Admin restore, and that the existing MediaProjection permission prompt still appears unchanged.
