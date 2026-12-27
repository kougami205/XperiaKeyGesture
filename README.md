# XperiaKeyGesture 0.3.2 — Camera Key Wheel

Prototype app for Sony Xperia XZ1 SOV36 / Android 9.

## Features
- Existing iPhone-style bottom home-indicator and edge Back gestures are retained.
- AccessibilityService requests physical key event filtering.
- Short press of `KEYCODE_CAMERA` (27) launches the still-camera intent.
- Holding `KEYCODE_CAMERA` for 650 ms opens a radial task wheel.
- Wheel actions: Back, Home, Recents, Screenshot, Camera, Music.
- `KEYCODE_FOCUS` (80), when reported by the device, is recorded for diagnostics but not consumed.
- Main screen includes a manual wheel test and a last-key-event diagnostic.

## Important hardware limitation
Sony firmware can route the shutter key directly to the camera/system instead of delivering `KEYCODE_CAMERA` to AccessibilityService. This app cannot bypass that firmware policy without privileged/system integration. The diagnostic on the main screen is provided to verify whether the XZ1 actually sends the key event to this service. If no `KEYCODE_CAMERA` event is recorded after enabling Accessibility and pressing the physical shutter button, this trigger will not work through the public Accessibility API on that firmware build.

## Permissions and setup
1. Install the debug APK.
2. Enable `Xperia Key & Gesture` in Android Accessibility settings.
3. Grant Display over other apps only if you use the existing bottom/edge gesture overlay. The camera wheel itself uses the Accessibility overlay window type.
4. Open the app and press **THỬ BÁNH XE TÁC VỤ** to test the wheel independently of the hardware key.
5. Press the physical camera key briefly (camera opens) or hold it for about 0.65 seconds (wheel should appear), then check **Làm mới trạng thái nút camera**.

## Build
The repository workflow runs `gradle assembleDebug` with JDK 17 and Gradle 8.7. Keep the repository's `.github/workflows/android.yml` at repository root. This ZIP contains the project folder contents only.

This is an unsigned debug APK for testing. It does not root the phone, unlock the bootloader, or modify Sony firmware. The source has not been compiled or tested on the handset by the author of this package; GitHub Actions and physical-device testing are still required.
