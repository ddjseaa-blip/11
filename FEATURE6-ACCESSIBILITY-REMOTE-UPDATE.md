# Feature 6 update

This source update adds a separate Firebase command path for Accessibility node preview and node actions. It does not invoke MediaProjection. Feature 6 has its own package target and ON/OFF flag. Supported commands: A11Y_TREE, A11Y_TAP, A11Y_LONG_PRESS, A11Y_SCROLL. The node tree is limited to 180 nodes and depth 18 to bound payload size.

The first-launch Accessibility guide is presented once when Accessibility is not enabled. The existing MainActivity MediaProjection transition logic is intentionally left unchanged. The original local HTTPS/PIN server and cloud MediaProjection/WebRTC classes are retained.

Important: this archive has not been built or tested on a physical Android device in this environment. Android may not expose all UI elements, and node paths can change when the screen changes; refresh before acting on a stale node. Firebase no-auth rules remain a security risk if publicly writable.
