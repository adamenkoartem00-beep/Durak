# Building Durak AI

The debug APK is built by the GitHub Actions workflow at `.github/workflows/build-apk.yml`.

To download it:
1. Open the repository's Actions tab.
2. Open the latest successful "Build Durak AI APK" run.
3. In Artifacts, download `DurakAI-debug-apk`.
4. Extract the ZIP and install the APK on the Android tablet.

Current prototype capabilities:
- Android MediaProjection screen capture at a one-second interval.
- A movable overlay showing capture status.

Card recognition and move recommendations are not implemented yet; the current overlay does not analyze the game state.
