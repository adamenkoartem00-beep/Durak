# DURAK AI 2.0 — product and implementation specification

## Target
- Android 12+ tablet/phone, installable APK.
- Durak Online companion, **throw-in (podkidnoy) Durak**, 36-card deck, 2 players.
- Floating, movable, compact overlay showing only the best legal move and a short reason.
- User-authorized Android MediaProjection screen capture; no game automation or simulated taps.

## Capture and storage
- Analyze the full game screen, not only a fixed bottom strip.
- Target one fresh frame per second while capture is active.
- Use ImageReader.acquireLatestImage() and a bounded queue (at most one frame being analyzed); drop stale frames.
- Keep frames in memory only. Do not write screenshots to disk by default.
- Recycle/close every Image, Bitmap, and ML task input on success, failure, cancellation, and service shutdown.
- Handle rotation, display-size changes, projection revocation, app backgrounding, and Android 12 foreground-service/overlay permissions.
- Show a clear capture status and stop control.

## Vision pipeline
1. Detect card-shaped regions across the full frame, including rotated/overlapping cards.
2. Normalize each detected card crop using its quadrilateral/perspective transform.
3. Classify rank (6,7,8,9,10,J,Q,K,A) and suit (spades, hearts, diamonds, clubs).
4. Detect zones and roles: player's hand, table attack/defence cards, opponent hand count, trump indicator/deck.
5. Track detections between frames; distinguish newly played cards from unchanged cards.
6. Maintain per-detection confidence and provenance. Do not silently convert uncertain detections into known cards.
7. OCR is supplementary for labels/counters only; it is not the card classifier.
8. Build a labelled screenshot test set covering different layouts, scales, rotations, card backs, partial occlusion, animation, and visual effects. No claim of robust recognition until measured against it.

## Game state and strategy
- Validate a 36-card deck: each of 9 ranks × 4 suits appears at most once.
- Track player's hand, visible table pairs, trump suit/card, opponent card count, stock count, turn/attacker/defender, and played cards.
- Rules: throw-in Durak for two players; defend with higher same-suit card or trump; any player may throw in ranks already on table subject to hand/attack limits; defender takes if unable or chooses to take; discard successful defence; account for draw order and endgame.
- Separate deterministic legal-move generation from strategy scoring.
- Use known played cards and unseen-card probabilities to estimate opponent holdings; explicitly represent uncertainty.
- Never recommend an illegal move. If game state is ambiguous or inconsistent, show “Не удалось уверенно распознать стол” rather than inventing advice.
- Optimise for winning probability, not simply lowest card; consider trump preservation, hand shape, opponent count, stock/endgame and known cards.

## Overlay
- Small movable overlay, configurable opacity/position.
- Display one best move, e.g. “Отбиться: 9♣” / “Подкинуть: 7♦” / “Взять карты”, plus brief reason and confidence/status.
- Refresh on new frame (nominal 1 s), but avoid flicker by requiring stable state across frames.
- Do not cover the player's hand where possible. Include pause/stop and capture indicator.

## Privacy and resource limits
- Local processing by default; no screenshot upload.
- No persistent screenshot storage by default; optional user-triggered diagnostic export only.
- Bounded memory and processing queue; release resources on stop.
- Respect Android permission prompts and game/app terms.

## Build and verification gates
- Compile debug APK with reproducible Gradle/Android SDK setup.
- Unit tests: card encoding, deck uniqueness, legal moves, throw-in rules, trump rules, take/defend outcomes, stock/endgame.
- Vision tests: labelled screenshot dataset with per-card precision/recall and confusion matrix.
- Integration tests: MediaProjection frame lifecycle, one-second sampling, rotation, memory cleanup, overlay lifecycle.
- Manual Android 12 tablet test before calling the APK device-verified.
- CI success alone means build/tests passed; it does not prove real-screen recognition or winning performance.

## Current known limitations
- Earlier prototype used ML Kit text OCR and token parsing; that is not visual card recognition.
- A parser matching rank text plus suit glyph is not sufficient to detect graphical cards.
- Do not claim automatic hand/table recognition, opponent-card inference, or optimal move advice until the vision-to-state-to-advisor pipeline is implemented and tested.
