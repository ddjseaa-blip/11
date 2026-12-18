# Command delivery performance repair — 2026-12-18

## Change
- Replaced the per-command `results/{deviceId}/{commandId}` read-before-execute with an atomic Firebase transaction on the command record.
- The transaction changes only `PENDING`/`QUEUED` commands to `RUNNING`, recording `receivedAt`, `startedAt`, and `executionOwner` together.
- Only the client that successfully commits that transition executes the command. Replayed or concurrent listeners cannot execute the same command twice.
- Existing terminal states are left alone. An already `RECEIVED`/`RUNNING` command is not replayed after a process restart because its prior outcome may be unknown.
- Command claim errors are surfaced as FAILED with a reason rather than leaving the command silently pending.
- Existing heartbeat, Firebase presence, local HTTPS/PIN controller, command result records, expiry checks, and feature implementations are retained.

## Verification
- ZIP structure and archive integrity checked after packaging.
- Gradle Kotlin compilation was attempted but could not run: the Gradle 9.5.0 wrapper distribution could not be downloaded because this environment has no network access (`UnknownHostException: services.gradle.org`), and no system Gradle is installed.
- No physical Android device test was performed. Verify on the phone with a simple HOME/BACK command and inspect `receivedAt`, `startedAt`, and `completedAt` in Firebase/Admin.

## Important compatibility note
The transaction expects new commands to be written with `state: PENDING` (as the current Admin does). Existing stale records in `RECEIVED` or `RUNNING` are deliberately not replayed automatically to avoid duplicate remote actions.
