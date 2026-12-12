# Lumen VR, Phase 1
Status: source only. Not yet compiled or tested on a device.

Build: push this folder to a GitHub repository, open Actions, run "Build APK", download lumen-apks.
Or open in Android Studio (Gradle 8.7, JDK 17) and run `gradle assembleDebug assembleRelease`.

Permissions: none in Phase 1. Camera arrives in Phase 2.
Devices: Android 7.0+, OpenGL ES 2.0. Head tracking needs a rotation sensor (gyroscope recommended).
Limits: 3DoF only; no lens distortion correction yet; panels are empty; tap to recenter.
