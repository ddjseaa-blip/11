# AppPilot Admin update — 2026-12-11

- Added a dedicated live-screen and keyboard section inside the NEW `admin/index.html` panel.
- The live-screen embed connects to the existing local HTTPS controller (Connection A); it is not Firebase/WebRTC cloud video. Remote viewing across networks requires reachable controller networking or a separately implemented WebRTC transport.
- Touch mapping and pointer behavior remain those of the embedded controller; a Firebase-native cursor/video transport is not implemented here.
- The QWERTY keys and text box queue existing Firebase `TYPE` commands. Dedicated Backspace, Shift, system keys and secure-field input need additional Android Accessibility command handlers.
- Android `compileSdk` and CI SDK installation are raised to API 37.
- This archive has not been Gradle-built or tested on a physical device. GitHub Actions and phone testing are still required.
- Legacy `app/src/main/assets/index.html` is unchanged.
- Unauthenticated public Firebase rules expose device data and remote commands; do not use this setup for sensitive data or production exposure.


## Kiosk behaviour in this update

Kiosk now uses an independent package selector and ON/OFF switch in the Admin panel. It monitors Accessibility window changes and attempts to relaunch the selected app if another package becomes foreground. Home/Recents filtering is best-effort; Back is not intercepted. Android background-launch rules can block relaunch. Device Owner and Lock Task are not used for Kiosk. The ordinary Device Admin receiver remains only for the existing screen-lock action.
