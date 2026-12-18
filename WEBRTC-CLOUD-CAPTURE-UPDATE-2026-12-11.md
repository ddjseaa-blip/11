# AppPilot WebRTC cloud capture update — 2026-12-11

## What changed
- Added `CloudWebRtcCaptureService`, using WebRTC `ScreenCapturerAndroid` and a WebRTC video track.
- Added Firebase Realtime Database signalling at `/apppilot/webrtc/{stableDeviceId}`: phone offer, browser answer, and trickled ICE candidates.
- Added a cloud-video viewer to `admin/index.html`; the browser creates the answer and displays the incoming MediaStream.
- Added pointer mapping over the decoded video: tap sends normalized `REMOTE_TAP`; drag sends `REMOTE_SWIPE` through the existing AppPilot command channel.
- The cloud capture path stops the legacy `CaptureService` before requesting the new Android screen-capture approval. Choosing the legacy capture path stops the cloud service first.
- Accessibility and the original local HTTPS/PIN controller are not replaced.
- Accessibility enablement now prompts for the AppPilot cloud capture path by default. The original capture switch remains the legacy/local capture control.

## How to test
1. Build and install the APK from GitHub Actions.
2. Enable the vitRemote Accessibility Service. Approve Android's screen-sharing prompt for AppPilot cloud video.
3. Open AppPilot Admin, select the device, then tap **Connect / Reconnect cloud video**.
4. Confirm the video appears and test a tap or drag on a harmless screen/app.
5. To return to legacy capture, use the original capture switch; Android may ask for a fresh screen-capture approval.

## Network and permission notes
- This implementation attempts direct WebRTC connectivity using Google STUN. It does not configure a TURN relay. Some carrier/Wi-Fi NATs may prevent direct peer connectivity; in that case the ICE state can remain checking/failed until a TURN service is configured.
- Android screen capture always requires the system consent UI. On Android 14+, a projection token/session must not be reused to create a second VirtualDisplay. The cloud and legacy capture modes are exclusive and obtain their own user-approved sessions.
- Public unauthenticated Firebase rules allow anyone with database access to read signalling data or inject signalling/commands. Do not use this configuration for sensitive data or public deployments.

## Verification status
- Source-level static checks are performed when packaging this ZIP.
- A successful Gradle/APK build and a real Android + browser WebRTC session have **not** been verified in this environment. Treat this as an implementation update awaiting GitHub Actions and on-device testing, not as a proven working APK.
