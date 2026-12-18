# AppPilot cloud video status — 11 December 2026

The source includes an AppPilot WebRTC cloud video path: Android `CloudWebRtcCaptureService` uses `ScreenCapturerAndroid`, Firebase Realtime Database carries offer/answer and ICE signalling, and the Admin page creates a browser `RTCPeerConnection`, displays the received video track, and maps taps/drags to normalized Accessibility commands. The cloud capture service stops the legacy capture service before starting its own capture path. The original vitRemote local HTTPS/PIN preview remains separate.

Important limitations and verification status:
- The current peer configuration uses a public STUN server only. No TURN relay fallback is configured in this source. Networks that block direct peer connectivity may fail to establish video.
- The code has not been verified by a successful Gradle build or real-device/browser session in this environment. Do not treat source presence as proof that live video works.
- The browser status and actual decoded frames must be tested after build. Verify refresh/reconnect, network changes, screen rotation, pointer mapping, and capture stop/restart.
- A separate view-only Connection B is not implemented as a distinct mode in this source.

The Admin video panel is now described as WebRTC cloud video, not as the legacy local preview. The local HTTPS/PIN controller remains available in its own section.
