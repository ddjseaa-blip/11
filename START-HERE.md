# Start here — vitRemote full source update

1. Keep your currently working APK installed until a replacement has built and passed phone tests.
2. Use the updated source archive as the complete repository source. It keeps the original `vitRemote-main/` project folder.
3. Upload/replace the repository files in your GitHub repository, preserving the `.github/workflows/` folder.
4. In GitHub Mobile, open the repository's **Actions** tab.
5. Run **Build vitRemote APKs** with **Run workflow**. This workflow builds both debug and release APKs.
6. Wait for the workflow to finish. Download the APKs from its `vitRemote-apks` artifact.
7. Install the debug APK over the existing app only if Android accepts the signing key. If Android reports a signature conflict, stop and do not uninstall the working app until you have a backup and understand the signing difference.
8. Test the original local HTTPS/PIN controller first, then AppPilot Firebase status, each feature switch, remote Admin input, Feature 1, Feature 2, Feature 5, and Kiosk if the device is already Device Owner-authorized.

The source was statically checked, but this environment could not download Gradle 9.5.0 because `services.gradle.org` was unreachable. Therefore this archive is not a guaranteed APK build. Connection B cloud video using WebRTC/TURN is still a separate outstanding implementation.


## Kiosk behaviour in this update

Kiosk now uses an independent package selector and ON/OFF switch in the Admin panel. It monitors Accessibility window changes and attempts to relaunch the selected app if another package becomes foreground. Home/Recents filtering is best-effort; Back is not intercepted. Android background-launch rules can block relaunch. Device Owner and Lock Task are not used for Kiosk. The ordinary Device Admin receiver remains only for the existing screen-lock action.


## Test the two final additions

9. In Admin, select the device and add Feature 1 protected keywords (one per line), then save. Open the selected Feature 1 website and confirm that an exposed matching label closes the WebView and returns to MainActivity. Confirm editable text fields are not inspected. Websites that do not expose accessible text cannot be matched.
10. In Admin, select the device and request Hide Icon. On the phone, choose **Confirm and hide icon**. Verify the persistent notification appears; tap **Restore icon** and verify the launcher icon returns. Also test Admin **Request Show Icon**. If notification permission is denied or the recovery notification channel is disabled, the app must keep its launcher icon visible.
11. Confirm the original MediaProjection prompt still appears when Accessibility is enabled, and regression-test the original HTTPS/PIN controller and live preview before replacing the working APK.
