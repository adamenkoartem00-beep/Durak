# Building Durak AI

The debug APK is built by the GitHub Actions workflow at `.github/workflows/build-apk.yml`.

To download it:
1. Open the repository's Actions tab.
2. Open the latest successful "Build Durak AI APK" run.
3. In Artifacts, download `DurakAI-debug-apk`.
4. Extract the ZIP and install the APK on the Android tablet.

## Current prototype capabilities

- Android MediaProjection screen capture at a one-second interval.
- Movable floating overlay.
- Manual game-state entry for 24- and 36-card decks: hand, trump, phase, up to two table pairs, and opponent hand size.
- Rule-based move recommendation for attack, defense, and throw-in.
- Estimated probability that an opponent can beat a suggested opening card, based on remaining unseen cards.
- The latest manually calculated recommendation is copied to the floating overlay while capture is running.
- Unit tests cover core move selection and probability behavior; the workflow runs tests before building the APK.

## Important limitations

- Automatic visual recognition of cards, trump, table state, and opponents' hand counts is not implemented. The user must enter the visible game state manually.
- The overlay does not tap or control the game.
- Recommendations are rule-based heuristics, not a guarantee of winning.
- Accurate automatic recognition needs representative screenshots of the live game interface at the tablet's actual resolution and orientation, followed by calibration and on-device validation.
