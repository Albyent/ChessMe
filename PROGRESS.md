# Historical build notes
This checklist describes the earlier build. See [the 3.0 verification record](VERIFICATION.md) for the current test edition.

- [x] Architecture & Unslop Design System (`DESIGN.md` + 10 Stitch screens, including exact CBurnett & Pop Sticker Piece Studio)
- [x] Native Kotlin multi-module Android workspace (`:app`, `:core:{chess,engine,coach,database,designsystem}`, `:feature:{learn,openings,play,analyze,you}`)
- [x] Offline bundled assets: Stockfish 19 (`arm64-v8a`, `armeabi-v7a`), 2.95 MB `chessme_content.db` (3,865 ECO openings, 30 courses, 50 interactive lessons, 5,500 CC0 Lichess puzzles), 60 exact vector piece drawables (`cburnett`, `sticker`, `kosal`, `merida`, `alpha`), bundled variable fonts (`Newsreader`, `Instrument Sans`, `JetBrains Mono`)
- [x] Full multi-module compilation & unit test pass (Perft d1–d4, FIDE legality verification of all 50 lessons + 30 courses + 5,500 puzzles, Stockfish 19 UCI, Fallback exact `Mate(1)`, Coach motifs & TTS, PGN/SAN edge cases, SM-2 scheduler, App catalogs)
- [x] Android Lint (`lintDebug` + `lintVitalRelease`) & Craft Studio QA (`edge-case-critic`, `beta-qol-reviewer`, `polish-auditor`) — all genuine findings fixed
- [x] Live 100% offline walkthrough & visual screenshot verification on Android 15 KVM emulator (`ChessMe_API35`, Wi-Fi & mobile data disabled)
- [x] Final verified debug & R8-minified release APKs built + `walkthrough.md` completed
