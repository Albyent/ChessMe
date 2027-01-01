# ChessMe 3.0

ChessMe is a native Android chess tutor. Lessons, puzzles, games, analysis and the journal work offline. The app has no Internet permission and requires no account. Opening a link to a source game hands a public Lichess URL to the device’s browser.

This is a private test build for Android 8 and later. Its package, `com.chessme.app.debug`, can coexist with `com.chessme.app`. It upgrades an older debug build signed with the same key. Production and test builds have separate storage. In **You**, use **Export JSON backup** on the original installation and **Restore JSON backup** on the test installation. Keep an export before restoring a different journal.

## Learning and practice

- **Learn** offers every topic without unlocking requirements. Start with placement, resume a lesson or choose any of the six levels. Placement recommends a starting point and leaves local playing and puzzle ratings alone.
- **Daily practice** mixes due concepts, weaknesses, eligible mistakes from reviewed games, tactics and a position from the next lesson. The queue and current move are stored locally. A hint or retry changes how that exercise is counted.
- **Academy** lessons combine demonstrations, predictions, explanations, drills, practice against an opponent and scheduled recall. The interface combines prediction and explanation into one of five stages.
- **Vision gym** covers coordinates and square colors, attacks and defenders, knight routes and mental calculation. In the bishop exercise, find the obstruction before trying the pin on a different board.
- **Openings** combines model games, alternatives, branch drills, sparring and a personal repertoire. Sampled results describe the games in the sample. They do not predict your chances of winning.
- **Play**, **Analyze** and **You** include offline opponents, pass-and-play, game review, PGN tools, board editing, appearance, audio and backup.

## Build a test APK

Use JDK 21, Android SDK 37.2, Android Build Tools 36.0.0 and Python 3. On Linux or macOS, install Android NDK r28c, GNU Make and curl to build Stockfish from the pinned 19 source and network. The script builds for ARM64 and ARMv7 NEON with 16 KB load-segment alignment. An offline Kotlin engine handles unavailable native binaries.

```sh
sdkmanager "platforms;android-37.2" "build-tools;36.0.0" "ndk;28.2.13676358"
./scripts/fetch_stockfish.sh
./gradlew :app:assembleDebug
python3 qa/check_stockfish_elf.py --apk app/build/outputs/apk/debug/app-debug.apk
```

Gradle checks the content receipt and both ARM executables before packaging. The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. No signing credentials are needed for a debug build. The package manager extracts the executable for the app's UCI child process.

## Run the checks

On Linux x86-64, fetch the host engine once. For the full audit use Python 3.14. The verifier uses the Gradle wrapper offline, so allow a first Gradle build and test run to populate the dependency cache.

```sh
./scripts/fetch_verifier.sh
python3.14 -m venv .assets-cache/audit-env
. .assets-cache/audit-env/bin/activate
python -m pip install -r scripts/requirements-verification.txt
./gradlew test lintDebug :app:assembleDebugAndroidTest
python scripts/verify_academy.py --packaged
./gradlew :app:connectedDebugAndroidTest
```

Run connected tests on a dedicated test device. The final command requires an attached emulator or Android device. Run `python scripts/verify_academy.py --publish` after content edits. It builds a candidate, checks the chess and Kotlin deserialization, then replaces the packaged database, fixtures and receipt. Stockfish results are cached by engine digest and position. A first full run without that cache can take considerably longer.

See [verification and coverage](VERIFICATION.md) for the sample, checks, limits and regression cases. [The content receipt](scripts/data/verified.json) records input digests, coverage and the review decisions.

## Sources

The Android project uses Kotlin, Jetpack Compose and SQLite. The chess engine is [Stockfish 19](https://github.com/official-stockfish/Stockfish/tree/sf_19) under GPLv3. Puzzles and sampled games come from the [Lichess open database](https://database.lichess.org/). The [opening names and lines](https://github.com/lichess-org/chess-openings) are also available under CC0. Exact endgame results use [Lichess tablebases](https://github.com/lichess-org/lila-tablebase). The existing piece sets, offline sounds, Newsreader, Instrument Sans and JetBrains Mono remain bundled.
