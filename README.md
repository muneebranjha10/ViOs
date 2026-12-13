# ViOS
Rootless edge-morphing media volume panel, Android 8+. Enable Accessibility in the app. Hardware volume key interception depends on device. Media only, excludes lock screen and calls. No network permission. Debug APK is built by GitHub Actions.

## 0.1.5 — Rootless motion port
The portrait exact-iOS spring equations and speaker glyph geometry are Java adaptations of [Rootless](https://github.com/muneebranjha10/Rootless), by s23_hype (CapsuleView.kt, SpeakerGlyph.kt), GPL-3.0. ViOS retains its own edge contour and animation triggers; optical rendering and other Rootless features are not imported. This adaptation is distributed under GPL-3.0; see LICENSE. Hardware and visual fidelity still require physical testing.

## 0.1.6 — Video-traced motion
The edge width, opening overshoot, secondary stretch, wide morph and closing progress are reconstructed from the supplied 30 fps clip. Samples are interpolated on the display frame clock; the Rootless volume-fill spring and speaker geometry remain. Pixel proportions are normalized because source device density is unknown. This is a visual reconstruction, not the original source animation.

## 0.1.7 — Display recovery
Restores the V0.1.5 Rootless spring renderer after the V0.1.6 runtime smoke test failed. Adds an opening watchdog, fresh overlay test and retains native volume detection. No claim that the failed test establishes a specific renderer defect or that every device is fixed. Exact video geometry remains a future validation task.
