# Cloud video / ICE restart update — 17 December 2026

## Current signalling design
- A device capture session has a session ID; each offer/renegotiation has a fresh offer ID.
- Phone and Admin ICE candidates are tagged with the session and offer IDs.
- Admin offer processing is serialized and guarded by a monotonically increasing offer epoch so stale asynchronous work cannot publish an answer for a superseded offer.
- Both sides validate ICE username fragments where available; Android drops phone candidates without a matching active local ICE generation rather than labelling a stale candidate with a new offer ID.
- Android ignores duplicate answers and applies candidates only for the current session/offer and remote ICE generation.
- Admin requests an ICE restart when its ICE state becomes failed/disconnected; the device calls `restartIce()` and publishes a fresh offer.

## TURN configuration
In Admin, enter one or more `turn:` or `turns:` URLs separated by commas, plus the TURN username and credential. The Admin stores a single URL as a string for backward compatibility, or multiple URLs as an array. Android accepts either representation. The same Firebase configuration is consumed by the device and browser.

No TURN server, username, password, or short-lived credential issuer is supplied by this source package. Configure a real TURN service and secure Firebase rules before relying on relay connectivity. STUN remains the fallback when TURN is not configured.

## Consent and lifecycle
Android's official MediaProjection consent flow remains required. The Admin can request capture but cannot approve the system prompt. Ending the capture session or Android invalidating the projection may require the device owner to approve a new session.

## Verification status
Admin JavaScript syntax checks passed. Android XML parsing passed. No successful Android build or live ICE restart/TURN/video-frame test was possible in this environment because the Gradle 9.5.0 distribution could not be downloaded (`services.gradle.org` DNS resolution failed). These changes require a network-enabled Gradle build and physical phone/browser testing before production use.
