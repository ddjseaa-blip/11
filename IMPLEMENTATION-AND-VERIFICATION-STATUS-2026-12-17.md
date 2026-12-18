# Kita — earnings source update and verification status

Date: 17 December 2026

This ZIP contains source changes, not a verified APK. The original input ZIP was not modified.

## Source changes in this update

### Firebase / configuration
- Stable device identity is derived from Android ID and package name.
- Firebase `.info/connected` monitoring and a 20-second heartbeat are present.
- Device ONLINE presence is published only after Firebase connection and server-side `onDisconnect` registration; Admin uses last-seen age to distinguish ONLINE, RECONNECTING and OFFLINE.
- Heartbeat write failures no longer force the local SDK connection flag false; later heartbeat attempts can retry.
- Versioned configuration applies only newer revisions and persists the applied revision synchronously before acknowledging APPLIED.
- Admin configuration writes use a Firebase transaction and merge independent target/feature-flag/website maps.
- Command handling has expiry checks, RECEIVED/RUNNING/SUCCESS/FAILED/EXPIRED handling and cloud-result deduplication. A local marker with no durable cloud result is now reported as an unknown outcome and suppressed rather than falsely marked SUCCESS.

### Feature 7
- Admin task CRUD, one trigger per task, delay, enable/disable, task history and versioned persistence are present.
- Android has an accessibility-driven task engine and an immersive WebView activity.
- Website load and main-frame failure outcomes are now recorded in task history.
- Persistent duplicate-trigger cooldown is present.
- See `FEATURE7-IMPLEMENTATION-STATUS.md` for known gaps.

### WebRTC / ICE restart / TURN
- Android creates a fresh offer ID for each negotiation and tags candidates with session and offer IDs.
- Android now rejects candidates whose ICE ufrag does not match the active local generation, and filters Admin candidates against the remote answer's ICE ufrag.
- Android guards against applying the same answer more than once and resets the guard on each new offer.
- Admin serializes offer processing and uses an offer epoch to discard stale asynchronous negotiations; candidate processing is scoped to the active session, offer and ICE ufrag.
- TURN configuration accepts a single URL or multiple comma-separated URLs in Admin; Android accepts legacy string or array URL values. Username and credential remain operator-provided; no TURN server or credentials are bundled.
- Screen capture continues to use Android MediaProjection consent. No remote consent bypass is added.

## Known incomplete requirements
- Firebase offline synchronization is not fully proven: Firebase SDK listener reconnection and revisioned configuration are present, but there is no fully verified durable local outbox, complete atomic command claim protocol, or exactly-once guarantee for arbitrary non-idempotent actions.
- The full command state lifecycle is not fully implemented as a strict transactional PENDING → SENT → RECEIVED → RUNNING state machine across multiple Admin writers.
- Feature 7 supports one trigger type per task, not arbitrary multiple trigger-condition groups; physical-device/background-launch testing remains required.
- WebRTC reconnection, TURN relay connectivity, multi-network changes, Admin refresh, multi-panel contention and frame-stall recovery have not been tested against a live device/browser pair.
- TURN infrastructure and credentials must be supplied by the operator. STUN fallback alone will not traverse every carrier/Wi-Fi NAT.
- Seven-feature regression testing has not been completed.

## Verification performed
- Admin inline module JavaScript syntax check: passed with Node.js `--check`.
- `admin/admin-config.example.js` syntax check: passed with Node.js `--check`.
- Android XML parsing: passed for all 17 XML files under `app/src/main`.
- ZIP integrity: checked during packaging.

## Build result
Attempted:

`./gradlew clean assembleDebug --no-daemon --offline`

Result: blocked before Gradle could start because the wrapper distribution (Gradle 9.5.0) is not cached and this environment cannot resolve `services.gradle.org` (`java.net.UnknownHostException`). No Debug APK or Release APK was produced. `assembleRelease` and physical-device tests therefore remain unverified.

## Release decision
This is an incremental source update with concrete implementation changes and explicit known gaps. It is not certified release-ready. Run the build and full test matrix from the master handoff prompt in a network-enabled Android build environment before deployment.
