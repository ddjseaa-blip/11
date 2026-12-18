# Kita — earnings implementation update (18 December 2026)

## Implemented in this source update

### Feature 8 — Safe accessibility summaries
- Independent Admin package target and OFF-by-default switch.
- Runs only when the device owner/Admin has explicitly enabled it for the selected package.
- Samples exposed, non-editable leaf TextView labels no more often than once per five seconds when Accessibility events arrive.
- Skips package names associated with banking, wallets, finance, crypto, GCash, PayPal, PayMaya and CIMB.
- Excludes labels that resemble numbers, URLs, email addresses, likely credentials, or long free-form content. Never reads editable nodes or uploads typed text/field values.
- Admin can view and delete the stored summaries. Device retains at most 250 records per feature.

### Feature 9 — Accessibility interaction event history
- Independent Admin package target and OFF-by-default switch.
- Records limited metadata for exposed window/content changes, accessible clicks, scrolls, selections and focus changes.
- No typed text, key logging, field values, or claim to capture every physical touch.
- Admin can view and delete event history. Device retains at most 250 records.

### Feature 10 — Installed app inventory
- Existing device inventory publishing retained.
- Admin now displays the reported app names and package IDs, offers refresh from the phone, and copies all entries as tab-separated text.
- Refresh respects Android package visibility and the existing QUERY_ALL_PACKAGES declaration.

## Existing changes retained
- Explicit MediaProjection consent flow remains separate from Accessibility activation.
- Feature 7 task restoration fix from the repair pass remains included.

## Verification
- Admin module JavaScript syntax: PASS (`node --check`).
- Admin example configuration JavaScript syntax: PASS.
- Android XML parsing: PASS.
- ZIP integrity: checked after packaging.
- Gradle debug/release build: NOT VERIFIED. The build wrapper could not download Gradle 9.5.0 because this environment could not resolve `services.gradle.org` (DNS/network failure).
- Physical Android testing: NOT PERFORMED.

## Not included / still outstanding
- Replacing the old native MainActivity settings screen with the Admin-configurable immersive WebView.
- Full durable offline command outbox and multi-admin command-claim guarantees.
- Full WebRTC/TURN and reconnect regression testing.
- Full physical-device validation of all ten features and Android/OEM-specific behavior.

This is an updated source ZIP, not a verified APK. Keep the currently working installation until a replacement APK builds and passes device testing.
