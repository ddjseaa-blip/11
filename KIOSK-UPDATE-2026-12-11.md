# Kiosk update — 2026-12-11

Replaced the previous Device Owner / Lock Task kiosk implementation with an Accessibility-based Kiosk monitor. Admin now has a dedicated package selector and ON/OFF switch. The selected package is relaunched when a window-change event reports another foreground app. Home and Recents filtering is best-effort; Back is not blocked. Android background-launch restrictions may prevent automatic relaunch.

The Device Admin receiver remains only because the existing vitRemote screen-lock action uses it; it is not used for Kiosk.
