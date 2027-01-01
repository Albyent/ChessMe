# ChessMe 3.0 verification record

28 December 2026 · private Android test build · content edition 5

## What changed in the reported puzzle

On the original board Black’s pawn on d7 stops the bishop on c8. Tapping g4 on that board is now rejected. The third threat question asks for the obstruction and leaves the pawn on d7 while explaining it. **Show …d6** demonstrates how to clear the diagonal. The next question starts after …d6 and c3. Only then is …Bg4 legal. The bishop attacks the f3 knight with the queen on d1 behind it. Moving the knight is legal, which makes this a relative pin.

The regression checks reconstruct both positions from moves, compare legal move sets, check what lies behind the knight, and interact with the actual board. They also check the defenders of f7 and e4. Changing a string can no longer make a broken position pass the Gym audit.

## Coverage of the shipped database

| Material | Count | Checks |
|---|---:|---|
| Academy lessons | 60 | 276 frames, 35 variations, 60 prediction contrasts, explanation keys, sparring objectives and recall |
| Academy drills | 180 | Three per lesson, legal moves, goals, feedback, model sequences and transfer examples |
| Opening chapters | 52 | All starting diagrams replayed from the initial board, 222 frames, 16 variations |
| Opening chapter drills | 59 | Exact starting position and full solution on a demonstrated main line or branch. Sparring starts on the final board of the model line |
| Opening courses | 30 | Main lines, 50 repertoire lines, strategic prompts and provenance of result percentages |
| ECO lines | 3,865 | SAN replay, position legality and statistical sample matching |
| Placement and tier tests | 16 + 48 | 64 prompts, legal answers and alternatives, related lessons and reveal text |
| Lichess tactical puzzles | 5,500 | Original records, setup move, every continuation, mate outcomes and alternative decisions |
| Vision Gym | 4 modes | Coordinate and color training, 8 threat tasks, 5 knight routes and 4 mental calculation tasks |
| Speed practice | 3 sets | Android checks on the actual selection queries, themes, counts and rating bounds |

The content verifier traversed **10,619 lines and 40,091 unique positions**. It compares the complete legal move set using python-chess 1.11.2, Stockfish 19 perft at depth one and ChessMe’s Kotlin move generator. A line can be a model step, a demonstration, a branch, a solution, a setup or a diagnostic. Identical positions are counted once.

### Tactical and endgame analysis

Stockfish 19 scored 13,240 distinct solver or model decisions. Of those, 13,000 were searched to depth 12 and 240 to depth 17. The audit searches the top three moves and separately evaluates a required move if missing. It deepens close tactical alternatives, competing wins and large scoring differences. The [receipt](scripts/data/verified.json) records the engine binary digest and 33 review decisions. These include deliberate opponent errors, demonstrations of a technique, other winning moves and exact tablebase results. New unexplained discrepancies block publication.

Cached results from the [Lichess Syzygy service](https://github.com/lichess-org/lila-tablebase) cover 1,894 distinct eligible positions. For required solver moves the child outcome must preserve the exact result with sides reversed. A forced opponent mistake shown for teaching can change the outcome. The tactical set now accepts 14 additional moves in 11 puzzles, as well as legal immediate mates. Alternative finishes replay the player’s actual move. Finite-depth analysis cannot certify that every possible equivalent move has been found.

### Other corrected examples

- The Lucena drills now include both rooks. Tablebase checks cover the winning technique, Philidor and Vančura defenses, opposite-colored bishops and rook-pawn exceptions.
- A checkmate objective requires checkmate by the learner. Holding a position uses a fresh evaluation from the learner’s side, after the reply. A move counter alone cannot complete a mate exercise.
- The opening walkthroughs now have explicit legal lead-ins. These restored missing material in the French, King’s Indian and Sicilian, removed an extra move in the Spanish, and fixed wrong-side sparring positions. The Elephant Trap continues through the forced interposition and recapture. The Caro-Kann explanation no longer says that a pawn capture opens an already open diagonal.
- Claims under the [FIDE Laws of Chess](https://handbook.fide.com/chapter/E012023) distinguish three repetitions and 50 moves from automatic fivefold repetition and 75 moves. Tests include intended moves, mate priority, an en passant capture prevented by a pin, castling rights, promotion, SAN, PGN and standard perft positions. Timeout handling considers the opponent’s mating material. Unusual dead positions that require a proof of impossibility beyond material and legal-move tests remain outside this general rules check.

### Opening data

The offline sample uses the first 250,000 completed rated standard games with moves in the [November 2025 Lichess export](https://database.lichess.org/standard/lichess_db_standard_rated_2025-11.pgn.zst). It mixes time controls and playing levels. It counts exact move orders for at most 20 half-moves and suppresses lines with fewer than 100 games. There are 1,682 qualifying continuations, 474 ECO records and 28 courses with supported percentages. The sample has selection bias and describes no particular player’s expected result. No account or player data is needed by the app. See `scripts/sample_games.py` and `scripts/data/opening_sample.json`.

## How learning and storage work

The demonstration, prediction, explanation, practice, application and retention sequence uses five visible stages. Prediction and explanation share a stage. The training design draws on [Lichess Practice](https://lichess.org/en/practice), [Chess.com Game Review](https://support.chess.com/en/articles/8584089-how-does-game-review-work), the [Steps Method](https://www.stappenmethode.nl/en/info/workbooks) and [practice and retrieval research](https://ies.ed.gov/ncee/wwc/PracticeGuide/1). The visual cleanup used [Unslop](https://github.com/heydamir/unslop) as a reference. No third-party app screens or proprietary lesson collections are bundled.

A daily queue selects due lesson reviews, recurring difficulties, an eligible mistake in a reviewed personal game, a mixed puzzle and the next suitable lesson. Availability depends on the journal. A game must have a review and identify the learner’s side by profile name. The current card, moves, revealed hints, assisted attempts and score survive exit. Puzzle themes are hidden until the solution. Placement only recommends a starting level. Every topic remains accessible.

Content edition 5 is separate from journal schema 3. A bad installed content copy is replaced from the verified asset without dropping the journal. Backup format 2 includes preferences, games, repertoire, lesson progress, opening chapters, exams, Gym scores, speed sets, attempts and active sessions. Version 1 imports remain supported. Restoring merges games and updates matching records. Export your current journal before restoring an older backup. Files are unencrypted JSON and should be kept private.

## Reproduction and checks

Follow [the build instructions](README.md) for the host and Android engines. The slow audit can use an existing position cache keyed by the Stockfish binary digest. A fresh checkout recalculates engine results locally. The supplied Syzygy responses and game aggregates let the normal verification run without external probes.

```sh
python scripts/verify_academy.py --packaged
python qa/check_opening_claims.py
python qa/replay_catalog.py
PYTHONPATH=scripts python qa/reject_corrupt_content.py
./gradlew test lintDebug :app:assembleDebug :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest
```

For edits use `python scripts/build_content_db.py` to stage `.assets-cache/candidate.db`. New eligible positions can be probed with `python scripts/endgames.py --db .assets-cache/candidate.db`. Review any new alternatives from `python scripts/engine_audit.py --db .assets-cache/candidate.db` against the intended objective. Run `python scripts/verify_academy.py --publish` to validate and replace the edition. The app’s Gradle pre-build task checks the database, edition marker, content inputs and fixtures against the receipt. The gate checks consistency. It does not authenticate the author. Do not edit the receipt by hand.

The negative tests use disposable copies. They rejected an altered database, an illegal pin, a defended pawn called loose, a non-mating solution, a rookless Lucena drill, a wrong sparring board, a drill detached from its model and unsupported opening percentages.

## Android build and interaction checks for 3.0.0

| Check | Result |
|---|---|
| Private APK | ChessMe 3.0.0 (4), `com.chessme.app.debug`, Android 8 or later, target API 35 |
| APK SHA-256 | `5d1a4a139568426f333071ef38ae63aa4d981495a1359012cd32b7c6d429d1f0` |
| Content SHA-256 | `01e49bd308ab8439369970a0cba2325a372aa7a41246597381882c6966e9e595` |
| Package inspection | Signature verified with Android apksigner. The database inside the APK matches the repository and the installed copy byte for byte. No INTERNET permission |
| JVM tests | 34 passed, no failures, errors or skips |
| Android instrumentation | 6 passed on an Android 15 x86-64 emulator in airplane mode with no active network |
| Android Lint | No errors, 35 warning entries and two hints across nine module reports. Twenty entries repeat the Stockfish alignment warning |

The test app installs alongside a production build. It updates an existing debug installation only when the signing key matches. Keep the existing app installed until its journal is backed up. Use **You → Export JSON backup** on the source device and **You → Restore JSON backup** on the destination. Use a file, especially for long histories.

### Checked on the emulator

- Upgraded a test installation of 2.0.1 with a zero-byte content database and a separate journal. The new version opened offline, replaced the broken copy and loaded edition 5. Separate isolated-journal tests covered saved games, all learning tables, assisted solves, scheduling, current session and preferences.
- Ran the threat sequence including an incorrect g4 tap, finding the d7 pawn, showing the cleared diagonal, the legal pin and replay. Completed the three-hop knight route b1–d2–c4–e5, identified the d5 knight after Qf3+, and finished a 30-second coordinate and color round with the best score updated. Other checks loaded every lesson, puzzle, exam and Vision Gym record from the installed catalog and checked the actual speed practice queries.
- Used placement, lesson steps, hints, wrong answers, replay, openings, sparring entry points, the board editor, sandbox and local play. Force-stopped the app after a hint and confirmed the same exercise and assistance state on return. Played through a solution, stepped back through the moves and continued.
- Exported a JSON file through Android’s document picker, changed the theme, restored the file and confirmed the original theme returned. Invalid inputs were rejected without replacing valid progress. Tested an unavailable native engine and verified the fallback returned a legal move.
- Played and saved a game against an offline bot. An early test showed a 2640 estimate after a two-ply opening. The formula is gone. Game reviews derive accuracy separately for each color from moves classified outside the opening book. No such moves means no percentage. Old reviews use the same calculation. This model describes engine agreement in a game and does not assign a playing rating.
- Tested the home screen and threat board at 320 dp wide with font scale 1.25. Where text needs the space, the small lesson thumbnail gives way to the full lesson title and stage. The compact Gym reserves space for the timer and uses two rows of tabs when labels would break. Checked square names, pieces, selected states and accessible actions in the Compose tree.

### Additional game review tests

Two Compose tests use isolated journals and controlled engine answers. One checks that 1.e4 c5 retains the moves with no rating or accuracy. The other starts with Black to move on move 24, stops analysis, navigates the game and retries. In `8/8/8/8/8/6q1/5k2/7K b - - 0 24`, 24…Qf4 is stalemate. The engine suggests 24…Qg2#. The test plays the equally valid 24…Qh3#, checks the displayed queen and notation, then returns to the original game. The independent chess reviewer checked the same position with python-chess.

### Independent reviews

The AI chess reviewers used independent replay, engine analysis and tablebase results. One independent replay covered 6,509 lines and 26,791 half-moves, including all 5,500 tactical puzzles, with 866 tablebase comparisons. A separate opening review covered 52 chapters, 59 drills, 222 frames, 16 branches, 300 half-moves, 153 direct attack or defense relationships and five pin claims. These counts overlap the main audit. The code in `qa/replay_catalog.py` repeats the independent replay against the final database in the source archive. Findings included incorrect sparring thresholds and sides, missing opening pieces, inaccurate capture explanations and a forced queen interposition that the old trap omitted. The corrected opening checks are in `qa/check_opening_claims.py`.

Independent UI and accessibility reviews identified answer leaks, unhelpful hints, board interaction states, recovery and backup issues. A final review of game analysis identified stale scores on alternate boards, misleading feedback for a different mating move, and numbering for a PGN that starts with Black to move. Corrections include an unscored preview of the actual successful retry, the proper evaluation before a mistake, correct setup move numbers, and a retry option if evaluation fails. The chess reviewer verified the alternative mate and the UI reviewer checked the revised retry states, setup numbering and emulator captures at normal and enlarged text sizes. Both cleared the targeted recheck. The final emulator crash buffer was empty.

## Limits of the evidence

- This is a private debug build. Nothing was published. The chess review was performed by AI agents and tools. No titled human grandmaster certified the curriculum. Structural coverage is complete for the listed records. Finite engine searches and prose review cannot prove every explanation, strategic judgment or alternative move correct.
- The test device was an Android 15 emulator. Physical ARM devices, Android 8, 16 KB page-size devices, every theme and font combination, full TalkBack navigation, hardware haptics and audible TTS were not tested end to end. The emulator exercised the Kotlin fallback. Desktop Stockfish 19 ran the offline audit. On supported ARM devices the app tries the bundled native engine first.
- Android Lint flags the official arm64 Stockfish executable’s page alignment repeatedly across modules. Native engine compatibility on a 16 KB device remains unverified. The remaining findings concern maintenance, SDK targets, resource use and Kotlin optimizations. The APK ships with an offline fallback, but this does not guarantee a device will accept the APK.
- Screenshots document a series of real emulator runs during the changes. The original reported position is the supplied phone screenshot. Generated test data stayed in a private emulator copy. The source archive excludes signing material, downloaded engine binaries, personal journals, build caches and emulator files. The evidence archive contains test output, the signed instrumentation APK and the content receipt.

## ChessMe 3.0.1 Android compatibility retest

Private Android debug build · version code 5

| Check | Result |
|---|---|
| Android Lint | Debug and release each produced nine reports with zero warnings, hints or errors |
| Android SDK | Compile SDK 37.2, target API 37, minimum API 26 |
| APK | SHA-256 `eebd473e42d5e716721ea9cc826a6fc1fb029da75440c66245f18cb21de15033` |
| Stockfish 19 ARM64 | SHA-256 `d90ec9e8be22b81ffafce3e9c55ae47ee264ed1c59395fcfa1d8f2e181045249` |
| Stockfish 19 ARMv7 NEON | SHA-256 `e78e5bd25d1071e66734014b84272309333714646627b3c70c2545251eff23ca` |
| Unit tests | 34 passed |
| On-device suite | Eight passed on Android 15 with 4 KiB pages and eight on Android 17 with 16 KiB pages |
| Packaged content | Edition 5 digest `01e49bd308ab8439369970a0cba2325a372aa7a41246597381882c6966e9e595` |

The earlier Lint run reported 35 warning entries and two hints. Twenty warning entries repeated the ARM64 alignment issue. Nine pointed to the compile SDK. The other warnings covered the target API, SQLite transactions, two unused backup templates and a launcher resource qualifier. The hints covered boxed Compose state. The fixes rebuilt both ARM executables, updated the SDK, used SQLite KTX transactions, removed empty unreferenced XML templates, moved the adaptive icon files to the base folder and used primitive state for the current tab and review progress. The upgraded Lint also exposed an obsolete Lifecycle lint registry and newly visible version recommendations. Gradle, Kotlin, AndroidX, Compose, Kotlinx and the Android test libraries were brought to their verified stable versions. Espresso's newer input implementation let the test suite run on Android 17. [Gradle 9.9.4 release notes](https://docs.gradle.org/9.9.4/release-notes.html) [Lifecycle releases](https://developer.android.com/jetpack/androidx/releases/lifecycle)

### Native verification

Both ARM executables are static Stockfish 19 from the pinned upstream source and network. Android NDK r28c built them for API 26 with 16,384-byte alignment on every load segment. The package manager extracts them for the app's UCI process. The build rejects missing or unaligned engine files. Android zipalign and the independent ELF checker passed against the signed APK, including its 64-bit dependency libraries. The APK's native engine bytes match the rebuilt files. [Android 16 KB page-size guidance](https://developer.android.com/guide/practices/page-sizes) [Pinned Stockfish source](https://github.com/official-stockfish/Stockfish/tree/edb0d9db6731067ec50ce619ff372b463bc4dd5d)

An independent ARM64 guest running the Android kernel reported 16,384-byte pages. The previous binary did not complete its UCI handshake. The exact ARM64 binary extracted from this APK completed the handshake and found Qh5# at search depth five. ARM64's baseline and dot-product variants and ARMv7 NEON also produced legal principal variations and perft(3) = 8,902. The independent reviewer confirmed the mate position with python-chess.

### Android and content verification

The rebuilt app ran offline on both Android emulators. The 16 KiB device ran with the page-size compatibility settings disabled. A QA build with a separately compiled x86-64 Stockfish exercised the same app-to-engine process launch under Android with 16 KiB pages. That QA executable is excluded from the delivered APK. The Android tests covered the content catalog, the exact bishop regression, backup and restoration, the engine fallback, game review, and match recreation. Rotating an active Pass & play game retained e4 and e5. Pressing system Back opened the leave confirmation. The offline content audit checked 10,619 lines, 40,091 positions, 13,240 scored decisions and 1,894 Syzygy positions. The verifier reused the matching Stockfish 19 and Syzygy results. The independent replay covered all 5,500 shipped tactical puzzles. The corruption tests rejected altered data, incorrect pins and defenders, non-mating answers and invented opening percentages.

The independent engine and UI reviewers inspected the engine evidence, backup behavior, match state and navigation. The engine reviewer strengthened the on-device depth assertion and confirmed that the fallback stops at depth four. The UI reviewer caught a test action that was trying to scroll a fixed tab. Both findings were addressed.

ARM engine execution was verified with emulation and an Android ARM64 kernel. Full Android app flows were exercised on x86-64 emulators. Physical ARM phone coverage remains pending.

## ChessMe 3.0.2 interface verification

Private Android test build · version code 6 · `com.chessme.app.debug`

The Learn screen gives daily practice one primary action, with direct access to the current lesson, Vision Gym, and Puzzles. The refreshed interface uses the existing paper-and-sage palette, serif headings, and chess notation keycaps. Game Review uses the full board width, with playback underneath and the evaluation graph and accuracy in an expandable summary. Player strips sit next to the board in matches, including tabletop play. The Unslop review used the existing Android screens and Chess.com’s mobile review controls as design references. [Unslop by Damir Sokolovsky](https://github.com/heydamir/unslop) · [Chess.com mobile Game Review](https://support.chess.com/en/articles/10328363-how-do-i-use-game-review-on-the-app)

## Build and content checks

| Check | Result |
|---|---|
| Debug and release Lint | Zero warnings, hints, or errors across nine modules in each variant |
| JVM tests | 34 passed |
| Android 15, 4 KiB pages | Nine tests passed offline |
| Android 17, 16 KiB pages | Nine tests passed offline with page-size compatibility disabled |
| Chess content | 40,091 positions, 10,619 lines, and all 5,500 puzzles verified |
| Native package | Signature, database bytes, APK alignment, and both Stockfish executables verified |
| APK SHA-256 | `dc87a06fc881e22444c97142d4bed9e0e0118e10f52c4307d9fd09bb8f687dcf` |

The Android suites covered the blocked bishop and legal pin, promotion to a knight, journal and backup round trips, engine fallback, match recreation, summary expansion, and review replay after interrupted analysis. The offline content audit reused the verified Stockfish 19 and Syzygy cache and replayed the approved edition 5 database. The APK uses the previous debug signing key and requests no internet permission. The exact ARM64 executable from the APK completed a UCI handshake and found Qh5# on an ARM64 Android kernel with 16 KiB pages.

## Visual and accessibility checks

Captured the same Learn, Vision Gym, and Game Review views before and after. Checked a standard Android phone layout, 320 dp at 1.6× text, landscape, Paper & Sage, and Obsidian. An active game retained e4 and e5 through rotation. Reopening a lesson restored its stage, and restarting the app restored the practice session and its assistance state.

TalkBack 15.0 identified d7 as a black pawn, read the explanation about the blocked bishop, and identified Next as a button. Hardware touch input with TalkBack’s single-tap activation setting advanced to the next scan and selected g4. The saved accessibility trees record the transition from scan 3 to scan 4 and the relative-pin explanation. Speech was checked using TalkBack’s caption overlay on the emulator.

Full app flows ran on emulators. Native ARM64 execution ran in an Android guest. Physical ARM phones remain untested.
