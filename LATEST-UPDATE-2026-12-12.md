# Latest update — 2026-12-12

## Added in this source update

### Feature 1 — configurable protected website keywords
- Admin can add, edit, and remove a per-device list of protected keywords.
- Keywords sync through the existing Firebase bridge to local Android preferences.
- While the Feature 1 AppPilot WebView Activity is visible, Accessibility checks exposed, non-editable leaf labels against the configured list.
- A match closes Feature 1 and returns to MainActivity.
- Editable controls and entered values are excluded; no page text or form values are sent to Firebase.
- Coverage depends on the website exposing accessible labels to Android WebView.

### Final feature — launcher icon Hide / Show
- Admin can request Hide Icon or Show Icon.
- Hide opens an on-device confirmation; the launcher alias is not disabled until the owner confirms.
- On Android 13+, notification permission is requested before hiding. Hiding is refused if notification permission/channel is unavailable.
- A persistent notification provides a Restore icon action. Admin Show can also restore the launcher alias while the Accessibility service remains connected.
- Accessibility can still be disabled in Android Settings; this feature does not block owner control.

### Preserved
- Existing original vitRemote local HTTPS/PIN controller.
- Existing MediaProjection prompt transition code in MainActivity.
- Existing MediaProjection capture, cloud WebRTC source, Accessibility service, five AppPilot feature sources, and Feature 6 code.

## Validation status
- AndroidManifest.xml and notification drawable XML parse successfully.
- Admin JavaScript passes `node --check`.
- Full Android Gradle build could not start because Gradle 9.5.0 could not be downloaded from services.gradle.org in this environment.
- No APK or physical-device test is claimed. Run GitHub Actions and test the keyword-close and icon-recovery flows on the phone before release.
