# ChessMe

**ChessMe** is a 100% offline native Android chess mastery app built with Kotlin, Jetpack Compose (Material 3), and an embedded Stockfish 19 engine. It declares **zero `INTERNET` permission** — every lesson, opening line, puzzle, bot match, and game review runs completely on-device.

## Download

Grab the signed Android APK from the [Latest Release](https://github.com/Albyent/ChessMe/releases/latest) (`Android 8.0+ / API 26+`, `arm64-v8a` & `armeabi-v7a`).

## Features

- **Zero-to-Hero Grandmaster Academy (`0 → 2200+ Elo`)**: 60 deep 5-stage interactive GM Masterclasses across 6 Elo Tiers (Model Game + *"What if?"* refutations + colored strategic square highlights → Common Mistake Contrast + Socratic *"Why?"* → 180 escalating multi-move drills with live Stockfish refutations → Objective-Verified Sparring → GM Mental Trigger Checklist), plus 5,500 offline CC0 Lichess puzzles.
- **GM Opening Masterclasses & Repertoire Trainer**: 11 multi-chapter GM Opening Masterclasses (52 deep interactive chapters, led by the 6-chapter Complete London System), 3,865 bundled ECO openings, 30 curated courses with Win/Draw/Loss bars, an offline Blind Spot Finder, and SM-2 spaced-repetition drills.
- **Board Vision Gym & Anti-"One-and-Done" Retention**: 4-drill Vision Gym (Coordinate & Color Blitz, Threat Scanner, Knight Pathfinding, Mental Calculation), 8-position Placement Diagnostic, 6 Blind Mixed Tier Promotion Exams (48 hidden-motif items), Fresh-Position SM-2 Concept Recall, 3 Woodpecker Speed-Cycle sets, and a 1-tap 15-minute Daily GM Workout.
- **Offline Bots, Blunder Guard & Pass-and-Play**: 16 calibrated Stockfish 19 bot personalities (300–3000 Elo) with Pure, Assisted, and Coach modes — including **Coach Mode Blunder Guard** (pauses before `>= 250 cp` blunders with a crimson Stockfish refutation arrow) — plus 180° Tabletop and Auto-Flip Pass-and-Play.
- **Offline Game Review & Analysis**: Full Stockfish 19 post-game accuracy report, move classifications (`Brilliant` → `Blunder`), plain-English tactical explanations with offline TTS narration, Mistake Retry mode, **Game Review → GM Academy prescriptions**, live Analysis Board, PGN import/export, and a visual Board Editor.
- **Appearance, Audio & Piece Studio**: 6 WCAG AAA/AA+ low-glare reading themes (*Paper & Sage*, *Warm Sepia*, *Obsidian*, *Forest*, *Pop Duotone* with 4 swatches, and *Midnight Glacier*), 8 board palettes, 5 distinct vector piece sets (*CBurnett*, *Pop Sticker*, *Kosal*, *Merida*, *Alpha*), and 4 offline acoustic board sound packs (*Classic Wood*, *Stone & Marble*, *Modern Crisp*, *Soft Felt*).

## Architecture

Multi-module Gradle project (`compileSdk 35`, `minSdk 26`, JDK 21):

- `:app` — Application shell, navigation, and dependency wiring
- `:core:chess` — Pure Kotlin chess rules, move generator, FEN/SAN/PGN codecs, Zobrist hashing
- `:core:engine` — Stockfish 19 UCI process engine (`arm64-v8a`, `armeabi-v7a`) + fallback engine & bot catalog
- `:core:coach` — Game review analyzer, tactical motif detector, win-probability model, plain-English explanations
- `:core:database` — Pre-populated offline SQLite content database, user journal, DataStore preferences, SM-2 scheduler
- `:core:designsystem` — Eye-comfort theme tokens, bundled variable fonts, 60 vector piece drawables, 24 acoustic WAV board sounds (`SoundPool`), interactive board & shared UI components
- `:feature:{learn,openings,play,analyze,you}` — Feature screens

## Building from Source

```bash
# 1. Fetch official Stockfish 19 Android binaries into core/engine/src/main/jniLibs/
./scripts/fetch_stockfish.sh

# 2. Run unit tests and Android Lint
./gradlew :core:chess:test :core:coach:test testDebugUnitTest lintDebug

# 3. Build debug APK
./gradlew assembleDebug

# 4. Build signed release APK (copy keystore.properties.example -> keystore.properties first)
./gradlew assembleRelease
```

## Third-Party Assets & Credits

- **Stockfish 19** — Embedded UCI chess engine (GPL-3.0)
- **Lichess Open Puzzles & ECO Openings** — Bundled offline training datasets (CC0)
- **CBurnett, Kosal, Merida, Alpha** — Open-source vector chess piece sets, alongside bespoke **Pop Sticker** vector shapes
- **Newsreader, Instrument Sans, JetBrains Mono** — Bundled variable fonts (OFL)
