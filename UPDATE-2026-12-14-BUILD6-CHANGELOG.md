# Update changelog — 2026-12-14 (build 6 baseline)

Source archive: owner-supplied `6-main.zip` (successful build 6 baseline).

## Changes in this archive
- Installed-app inventory no longer filters out the app's own package. All feature package selectors populated from this shared inventory can now include vitRemote.
- Increased pending Firebase command expiry from 10 minutes to 24 hours. Commands stay in Firebase while the phone is offline and can be received when the Firebase listener reconnects.
- Admin command submission remains available even when the device badge is OFFLINE/stale. Admin feedback distinguishes recently seen devices from stale/offline devices and explains that execution waits for reconnection.
- Expanded cloud video fullscreen to the entire cloud panel, including status and remote Back/Home/Recents/Swipe Up controls.
- Added the complete project master prompt in Markdown and plain text.
- Updated the feature inventory.

## Verification
- Source inspection confirms the package-name exclusion was removed and all seven selectors (Features 1–6 and Kiosk) remain present.
- Admin JavaScript syntax and XML/ZIP integrity checks are run during packaging.
- This environment has not run a fresh Android Gradle build or physical-device regression test for these new edits. The owner reports the build 6 baseline was successful; that does not certify this modified archive. Run GitHub Actions on this archive before installing it.
- Offline delivery is conditional: a stale Admin badge does not block queuing, but the phone needs internet and a running Firebase listener to receive commands. If the phone is truly disconnected, execution waits until reconnection and is subject to the 24-hour expiry.
