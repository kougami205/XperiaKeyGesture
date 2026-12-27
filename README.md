# Xperia Key & Gesture — SOV36 prototype 0.3.0

Target: Sony Xperia XZ1 SOV36, Android 9 (API 28). No root or bootloader unlock required.

## New in 0.3.0
- Adds a visible iPhone-style horizontal home indicator near the bottom edge.
- Quick upward swipe on the indicator performs Home.
- Swipe upward and hold briefly opens Android Recents.
- Horizontal swipe on the indicator attempts to switch to an app seen recently by the Accessibility Service, with a directional slide animation.
- Keeps left/right edge swipe for Back.

## Important limitations
- The app does not replace Sony's system navigation bar or Android's Recents UI. The long upward hold opens the native Android Recents screen.
- Horizontal app switching uses package names observed through Accessibility window-state events and launches the app's main activity. It may not restore every app's exact previous screen/state, and some apps may not be launchable this way.
- App switching requires the Accessibility Service to be enabled. The overlay requires "Display over other apps" permission.
- The physical camera shutter key is still not mapped to a wheel in this build.
- This is a prototype debug APK, not a signed Play Store release. Test on-device; behavior may differ with Sony firmware.

## Build
Use JDK 17 and Gradle 8.7; run `gradle assembleDebug`. The repository workflow uploads `app-debug.apk` as a GitHub Actions artifact.
