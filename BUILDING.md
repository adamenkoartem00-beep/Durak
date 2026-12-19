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
- A first-pass Java rules engine for 24- and 36-card throw-in Durak.
- Legal move selection for attack, defense, and throw-in phases.
- A probability helper that estimates whether an opponent can beat an attack from the remaining unseen cards.
- Unit tests for core move rules and probability boundaries; the build workflow runs these tests before packaging.

Important limitations:
- The rules engine is not yet connected to the overlay or a game-state input screen.
- Automatic recognition of cards, trump, table state, and opponents' hand counts is not implemented.
- Recommendations are rule-based first-pass heuristics, not a guarantee of winning.
- The app does not tap or control the game.
