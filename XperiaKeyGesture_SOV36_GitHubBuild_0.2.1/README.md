# XperiaKeyGesture — SOV36 experimental scaffold 0.2.1

Target: Sony Xperia XZ1 SOV36, Android 9 (API 28). No root or bootloader unlock required.

## Build with GitHub Actions

1. Push this project to the `main` branch of your GitHub repository.
2. Open the **Actions** tab and select **Build Android APK**.
3. When the run completes successfully, open the run and download the artifact named `XperiaKeyGesture-debug-apk`.

The workflow uses Java 17 and Gradle 8.7 and runs `gradle assembleDebug`.

## Important limitations

This is an experimental scaffold, not a finished or device-validated app. It includes an AccessibilityService with Back/Home/Recents global actions, setup UI, and experimental overlay touch zones. The physical camera key is diagnostic only and is not remapped. Android 9 has no public global action for direct previous-app switching.

Enable the Accessibility service and grant overlay permission manually. Test with care: overlay touch zones may conflict with app/system gestures. Stop the overlay from the app if it interferes with normal operation.
