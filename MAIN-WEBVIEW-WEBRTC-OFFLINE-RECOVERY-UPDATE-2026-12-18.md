# Kita — earnings: launcher WebView and recovery update (2026-12-18)

## Implemented in this source update

- Replaced the launcher `MainActivity` native control/settings UI with a hand-off to the immersive `AppPilotActivity` WebView.
- Launcher WebView URL comes from the Admin-managed Feature 1 website override for the currently selected Feature 1 package; the existing configured default remains the fallback.
- Preserved the separate legacy local HTTPS/PIN service implementation and Accessibility service. This change does not merge the local PIN transport with Firebase/AppPilot.
- Added a distinct launcher-home intent flag so the launcher website is not incorrectly reported as an active Feature 1 app-detection session. Feature 7 remains a separate WebView task context.
- Added bounded automatic WebRTC ICE recovery attempts when the ICE path becomes DISCONNECTED/FAILED and when Firebase signaling reconnects. Recovery uses fresh offers and the existing Admin answer/candidate flow; attempts stop after five until the path reconnects or the session is restarted.
- Added Firebase signaling connection listener cleanup on service destruction.

## Existing recovery behavior retained

- Firebase `.info/connected` listener and server-side `onDisconnect()` OFFLINE transition.
- Acknowledged ONLINE presence and periodic heartbeat; Admin should classify stale lastSeen as RECONNECTING/OFFLINE rather than treating a queued client write as proof of online status.
- Commands are delivered from Firebase after reconnect, checked for expiry, deduplicated, and report RECEIVED/RUNNING/SUCCESS/FAILED states. Short-lived touch/gesture commands expire sooner than durable commands.
- Feature 7 configuration is restored into memory after service restart even if its revision was already applied.
- TURN servers remain Admin-configurable at `apppilot/config/webrtcIceServers`.

## Important Android and network limits

- MediaProjection consent is session-scoped and owner-approved. Android may require a new consent after a process/session ends or reboot; this update does not bypass the system dialog or auto-approve it.
- A force-stopped app, disabled Accessibility service, unavailable Firebase, disabled internet, or Android background execution restrictions can prevent delivery until the device is available again.
- ICE recovery cannot guarantee video across every NAT/firewall. TURN must be configured with working credentials and reachable relay endpoints for restrictive networks.
- The five-attempt recovery loop is bounded; it does not falsely report a live video stream. Admin should confirm actual received video frames before showing LIVE.

## Verification

- ZIP integrity is checked after packaging.
- Android XML parsing and Admin JavaScript syntax checks are run where tools are available.
- Gradle build could not be completed in this environment because the Gradle wrapper distribution download failed with `UnknownHostException: services.gradle.org`. No APK build or physical-device test is claimed.
