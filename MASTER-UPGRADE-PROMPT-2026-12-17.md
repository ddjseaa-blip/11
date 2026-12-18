# KITA — EARNINGS | MASTER UPGRADE & REPAIR SPECIFICATION

Baseline: `Kita-Build6-nodepreview-cloud-controls-2026-12-16.zip`.

This specification is the required completion target. It is not proof that every item is implemented. Check `IMPLEMENTATION-AND-VERIFICATION-STATUS-2026-12-17.md` before treating the project as complete.

## Priority 1 — reliable Firebase presence and reconnection
- Monitor Android internet availability separately from Firebase Realtime Database `.info/connected`.
- Use server-side `onDisconnect` presence to mark devices OFFLINE if the Firebase socket drops.
- Publish ONLINE only after Firebase connection and presence registration succeed.
- Heartbeat only while Firebase is actually connected; never queue a false ONLINE heartbeat while disconnected.
- Retry/recover Firebase listeners automatically using the SDK's reconnect behavior; restore all listeners after reconnection.
- Show ONLINE / RECONNECTING / OFFLINE and last-seen accurately in Admin.
- Recover after network changes, process restart and reboot where Android permits; explain force-stop, Doze, battery restrictions and OEM limits.
- Synchronize pending configuration and commands after reconnection.

## Priority 2 — all seven features
1. Feature 1 App Detection: independent package selection, app detection, Admin website selection, immersive full-screen WebView, reliable reload and recovery.
2. Feature 2 Automation: typed command sequences, accessible FIND/TAP/TYPE/SCROLL/SWIPE/WAIT and supported scraping, command result reporting.
3. Feature 3 Remote App Control: independent package selection, OPEN and supported CLOSE/Home behavior.
4. Feature 4 Physical Control Block: independent target and ON/OFF, supported Accessibility restrictions, emergency recovery; no false kiosk guarantees.
5. Feature 5 Smart Form: accessible field labels and reviewed filling of supported non-sensitive fields; no credential/OTP collection or automatic submission.
6. Feature 6 Accessibility Remote Control: independent node preview and supported actions; protected MediaProjection consent Start/Cancel stays device-owner controlled.
7. Feature 7 Admin Website Tasks: independent device/package, URL, triggers, delays, ON/OFF, edit/delete/duplicate, task history, cancellation, Firebase synchronization. Feature 7 must use the same immersive full-screen WebView presentation as Feature 1, with no Kita top bar, no CLOSE button, no Kita menu and no Kita overlay surrounding the site.

## Priority 3 — MediaProjection cloud live video
- Preserve the native MediaProjection consent flow; owner approves on-device.
- Improve WebRTC offer/answer and ICE lifecycle, reconnection, ICE restart and signalling cleanup.
- Provide configurable STUN/TURN ICE servers. TURN requires a real relay service and secure credentials; do not invent credentials or claim TURN works without provisioning/testing.
- Support Admin panel refresh/reconnect and multiple Admin sessions through distinct session IDs rather than a shared peer path.
- Report connection state and actual decoded video frames separately.
- Test network switching, temporary Firebase loss, browser refresh, rotation, pointer mapping and actual capture Stop.
- Explain that Android may require fresh capture consent after capture ends or reboot.

## Offline configuration and command delivery — all features
- Save latest package selections and feature settings in Firebase.
- Queue commands with unique IDs, created/expiry timestamps, and status.
- Apply the latest valid configuration after reconnect; protect against stale updates.
- Acknowledge receipt and execution; prevent duplicate execution; expire stale/time-sensitive actions.
- Show PENDING, SENT, RECEIVED, SUCCESS, FAILED and EXPIRED accurately.
- Do not claim success before device acknowledgement.
- Live actions cannot execute while the device is disconnected; they remain pending or expire.

## Branding
- Use the exact supplied navy-blue and gold K / rising arrow / ₱ money bag / coins image as the official Kita launcher icon and branding. Preserve the artwork; only create Android density variants.
- App display name: `Kita — earnings`.
- Accessibility service label: `Libreng hanggang ₱30,000`.

## Preservation and safety
- Preserve local HTTPS/PIN pairing separately from Firebase cloud connection.
- Do not remove existing working features to make another feature appear fixed.
- Accessibility must be enabled by the device owner in Android Settings.
- Launcher hiding requires explicit on-device disclosure/confirmation and a recovery path.
- Never bypass Android MediaProjection consent or remotely actuate protected Start/Cancel actions.
- Respect Android background-launch and background-service limits.

## Required QA before release
- Run debug and release Gradle builds.
- Run static checks for Kotlin, XML and Admin JavaScript.
- Test each feature individually and in integrated workflows.
- Test Wi-Fi/mobile-data switching, Firebase outage, offline queued config, app restart, reboot and duplicate commands.
- Test cloud video interruption/reconnect on multiple networks and with TURN actually provisioned.
- Test on physical supported Android devices and real Admin browsers.
- Deliver build logs, test matrix, known limitations and APKs only after successful builds.
