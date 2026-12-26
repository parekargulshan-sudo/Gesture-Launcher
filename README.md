# Gesture Launcher v2

An Android app that uses the front camera and on-device MediaPipe hand landmarks to detect a hand gesture (0–5 extended fingers) and launch the app assigned to that gesture.

## Use
1. Open Gesture Launcher and grant camera permission.
2. Tap **Configure gesture → app mappings**.
3. Assign each finger count (fist/0 through five fingers) to an installed app.
4. Show your hand to the front camera. Keep the gesture steady briefly to launch the mapped app.

Camera analysis runs only while this Activity is in the foreground. It stops when the app is paused or closed. Hand detection runs on-device; no camera frames are uploaded.

## Build
GitHub Actions downloads the MediaPipe hand-landmarker model and builds a debug APK. Open the Actions tab and download the `Gesture-Launcher-v2-debug` artifact from a successful workflow run.
