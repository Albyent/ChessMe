# ChessMe

**ChessMe** is a 100% offline native Android chess mastery app built with Kotlin, Jetpack Compose (Material 3), and an embedded Stockfish 19 engine. It declares **zero `INTERNET` permission** — every lesson, opening line, puzzle, bot match, and game review runs completely on-device.

## Download

Grab the signed Android APK from the [Latest Release](https://github.com/Albyent/ChessMe/releases/latest) (`Android 8.0+ / API 26+`, `arm64-v8a` & `armeabi-v7a`).

## Features

- **5-Pillar Structured Curriculum**: 50 interactive 4-step lessons (Watch → Guided Practice → Coach Play-Out → Summary) spanning Fundamentals, Opening Principles, Tactics, Strategy, and Endgames, plus 5,500 offline CC0 Lichess puzzles with spaced-repetition review.
- **Openings Encyclopedia & Repertoire Trainer**: 3,865 bundled ECO openings, 30 curated opening courses with Win/Draw/Loss bars, an offline Blind Spot Finder, and SM-2 spaced-repetition memory drills.
- **Offline Bots & Pass-and-Play**: Play against calibrated Stockfish 19 bot personalities across Elo tiers (with Pure, Assisted, and Coach modes) or play locally with 180° Tabletop and Auto-Flip Pass-and-Play modes.
- **Offline Game Review & Analysis**: Full Stockfish 19 post-game accuracy report, move classifications (`Brilliant`, `Great`, `Best`, `Book`, `Good`, `Inaccuracy`, `Mistake`, `Blunder`), plain-English tactical explanations with TTS narration, Mistake Retry mode, live Analysis Board, PGN import/export, and a visual Board Editor.
- **Appearance & Piece Studio**: 5 cohesive themes (*Paper Sage*, *Obsidian Amber*, *Forest Champagne*, *Pop Duotone* with 4 accent swatches, and *Midnight Glacier*), 8 board palettes, and 5 distinct vector piece sets (*CBurnett*, *Pop Sticker*, *Kosal*, *Merida*, *Alpha*).

## Architecture

Multi-module Gradle project (`compileSdk 35`, `minSdk 26`, JDK 21):

- `:app` — Application shell, navigation, and dependency wiring
- `:core:chess` — Pure Kotlin chess rules, move generator, FEN/SAN/PGN codecs, Zobrist hashing
- `:core:engine` — Stockfish 19 UCI process engine (`arm64-v8a`, `armeabi-v7a`) + fallback engine & bot catalog
- `:core:coach` — Game review analyzer, tactical motif detector, win-probability model, plain-English explanations
- `:core:database` — Pre-populated offline SQLite content database, user journal, DataStore preferences, SM-2 scheduler
- `:core:designsystem` — Theme tokens, bundled variable fonts, 60 vector piece drawables, interactive board & shared UI components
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
