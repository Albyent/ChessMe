"""
ChessMe v2.0 Grandmaster Academy — Tier 0: Absolute Zero (0–600 Elo)
10 Masterclasses (t0_01 .. t0_10) teaching board vision, piece mechanics,
counting attackers, check/checkmate (CPR), stalemate & draws, special rules,
piece values, mate-in-1 patterns, basic checkmating techniques, and a complete
first-game survival blueprint.
"""

LESSONS = [
    # =========================================================================
    # t0_01: The Board, Coordinates & Reading Chess
    # =========================================================================
    {
        "id": "t0_01",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 1,
        "title": "The Board, Coordinates & Reading Chess",
        "subtitle": "Read files, ranks, diagonals, and chess notation like a native speaker",
        "keycap_move": "e4",
        "estimated_minutes": 10,
        "xp_reward": 40,
        "elo_band": "0–600",
        "motif_tags": ["opening", "vision", "hangingPiece"],
        "masterclass": {
            "start_fen": "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "White on the Right, Files a–h, Ranks 1–8",
                    "body": (
                        "Every square on the chessboard has a GPS address: a letter from 'a' to 'h' "
                        "(a file, running up and down) and a number from 1 to 8 (a rank, running left to right). "
                        "Before move one, check the two setup rules: 'White on the right' (h1 is a light square) and "
                        "'Queen on her own color' (White's Queen starts on light d1, Black's on dark d8). The four squares "
                        "in the middle — d4, e4, d5, and e5 — are the prime real estate of chess."
                    ),
                    "arrows": [
                        ["a1", "a8", "CANDIDATE"],
                        ["a1", "h1", "CANDIDATE"],
                    ],
                    "highlights": [
                        ["d4", "STRATEGIC_ZONE"],
                        ["e4", "STRATEGIC_ZONE"],
                        ["d5", "STRATEGIC_ZONE"],
                        ["e5", "STRATEGIC_ZONE"],
                        ["h1", "KEY_SQUARE"],
                    ],
                    "what_ifs": [],
                },
                {
                    "move_uci": "e2e4",
                    "move_san": "e4",
                    "headline": "1. e4 — Pawns Need No Letter",
                    "body": (
                        "When a pawn moves, we simply write its destination square: 'e4'. Why is 1. e4 the most famous "
                        "first move in chess history? In one stroke, you stake a claim in the center, control d5 and f5, "
                        "and swing open two highways — the d1–h5 diagonal for your Queen and the f1–a6 diagonal for your Bishop."
                    ),
                    "arrows": [
                        ["e2", "e4", "BEST_MOVE"],
                        ["f1", "c4", "CANDIDATE"],
                        ["d1", "h5", "CANDIDATE"],
                    ],
                    "highlights": [
                        ["e4", "KEY_SQUARE"],
                        ["d5", "STRATEGIC_ZONE"],
                        ["f5", "STRATEGIC_ZONE"],
                    ],
                    "what_ifs": [
                        {
                            "label": "What if 1. h4? (Edge pawn)",
                            "from_prev": True,
                            "moves_uci": ["h2h4", "d7d5"],
                            "commentary": (
                                "Pushing an edge pawn like h4 ignores the center completely and leaves your Rook's corner "
                                "drafty. Black happily takes over the middle with 1... d5."
                            ),
                            "arrows": [
                                ["h2", "h4", "MISTAKE"],
                                ["d7", "d5", "BEST_MOVE"],
                            ],
                            "highlights": [["d5", "KEY_SQUARE"]],
                        }
                    ],
                },
                {
                    "move_uci": "e7e5",
                    "move_san": "e5",
                    "headline": "1... e5 — Black Answers in the Center",
                    "body": (
                        "Notice the three dots in '1... e5'? In chess notation, three dots tell you it is Black's move. "
                        "Black mirrors your claim on the e-file so you cannot steamroll the middle uncontested. "
                        "Now both e-pawns face each other nose-to-nose."
                    ),
                    "arrows": [["e7", "e5", "BEST_MOVE"]],
                    "highlights": [
                        ["e5", "KEY_SQUARE"],
                        ["d4", "STRATEGIC_ZONE"],
                        ["f4", "STRATEGIC_ZONE"],
                    ],
                    "what_ifs": [],
                },
                {
                    "move_uci": "g1f3",
                    "move_san": "Nf3",
                    "headline": "2. Nf3 — Why 'N' Means Knight",
                    "body": (
                        "Piece moves start with a capital letter: K = King, Q = Queen, R = Rook, B = Bishop, and N = Knight "
                        "(because K is already taken by the King!). Here 2. Nf3 leaps toward the center and immediately puts "
                        "a target on Black's undefended pawn on e5."
                    ),
                    "arrows": [
                        ["g1", "f3", "BEST_MOVE"],
                        ["f3", "e5", "THREAT"],
                    ],
                    "highlights": [
                        ["f3", "KEY_SQUARE"],
                        ["e5", "WEAK_TARGET"],
                    ],
                    "what_ifs": [
                        {
                            "label": "What if 2. Qh5? (Early Queen)",
                            "from_prev": True,
                            "moves_uci": ["d1h5", "b8c6"],
                            "commentary": (
                                "Beginners love tossing the Queen to h5, hoping Black forgets about e5. "
                                "A calm 2... Nc6 defends e5 while developing a piece — and soon the White Queen gets chased around."
                            ),
                            "arrows": [
                                ["d1", "h5", "MISTAKE"],
                                ["b8", "c6", "BEST_MOVE"],
                            ],
                            "highlights": [["e5", "KEY_SQUARE"]],
                        }
                    ],
                },
                {
                    "move_uci": "b8c6",
                    "move_san": "Nc6",
                    "headline": "2... Nc6 — Reading Defense by Coordinates",
                    "body": (
                        "Black reads your threat on e5 and defends it cleanly with 2... Nc6. Every time your opponent moves, "
                        "trace the squares their piece now reaches. Here, the Knight on c6 guards e5 and also eyes d4."
                    ),
                    "arrows": [
                        ["b8", "c6", "BEST_MOVE"],
                        ["c6", "e5", "CANDIDATE"],
                    ],
                    "highlights": [
                        ["c6", "KEY_SQUARE"],
                        ["e5", "KEY_SQUARE"],
                    ],
                    "what_ifs": [],
                },
                {
                    "move_uci": "f1c4",
                    "move_san": "Bc4",
                    "headline": "3. Bc4 — Aiming Down the Diagonal",
                    "body": (
                        "Now your light-squared Bishop glides out to c4, aiming straight down the a2–g8 diagonal at f7 — "
                        "the weakest square in Black's camp because only the Black King defends it. Notice also that your "
                        "f1 and g1 squares are now empty, meaning Kingside castling (written O-O) is ready on the very next turn!"
                    ),
                    "arrows": [
                        ["f1", "c4", "BEST_MOVE"],
                        ["c4", "f7", "THREAT"],
                    ],
                    "highlights": [
                        ["c4", "KEY_SQUARE"],
                        ["f7", "WEAK_TARGET"],
                    ],
                    "what_ifs": [
                        {
                            "label": "See captures ('x') & check ('+')",
                            "from_prev": False,
                            "moves_uci": ["g8f6", "f3g5", "d7d5", "e4d5"],
                            "commentary": (
                                "In notation, an 'x' means capture (exd5 = e-pawn captures on d5), a '+' means check, "
                                "and '#' means checkmate. Just like reading sheet music, once these symbols click, "
                                "you can read any game from the last 500 years."
                            ),
                            "arrows": [["e4", "d5", "BEST_MOVE"]],
                            "highlights": [["d5", "KEY_SQUARE"]],
                        }
                    ],
                },
            ],
            "contrast": {
                "fen": "rnbqkbnr/pppp1ppp/8/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R b KQkq - 1 2",
                "bad_move_uci": "f7f6",
                "bad_move_san": "f6?",
                "bad_refutation_uci": ["f3e5", "f6e5", "d1h5"],
                "bad_explanation": (
                    "2... f6? tries to guard e5 with a pawn, but it rips open the e8–h5 diagonal straight to the Black King! "
                    "White sacrifices the Knight with 3. Nxe5! fxe5 4. Qh5+ — winning the Rook or forcing mate."
                ),
                "good_move_uci": "b8c6",
                "good_move_san": "Nc6!",
                "good_explanation": (
                    "2... Nc6! defends the e5 pawn with a developing piece while keeping the f7 pawn safely glued "
                    "in front of the Black King."
                ),
                "why_question": "Why is 2... Nc6 vastly better than 2... f6 to defend the e5 pawn?",
                "why_options": [
                    "Nc6 develops a piece toward the center and keeps the King's f7–e8 diagonal closed.",
                    "Pawns are not allowed to move one square forward on move 2.",
                    "Knights are worth fewer points than pawns, so they make cheaper defenders.",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "Spot on! Defending with a developing piece keeps your King's shelter intact and brings a new fighter into the game."
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: Capture on the e-File",
                    "fen": "4k3/ppp2ppp/8/4n3/4P3/2N2N2/PPP2PPP/4K3 w - - 0 1",
                    "prompt": "Black left their Knight completely undefended on e5. Play Nxe5 to capture it!",
                    "solution_uci": ["f3e5"],
                    "refutations": {
                        "c3d5": "Moving to d5 ignores the free Knight sitting right on e5!",
                        "e1e2": "No need to walk the King when your f3 Knight can snap off e5 for free.",
                    },
                    "success_body": "Clean capture! Reading 'Nxe5' means your Knight jumps onto the e5 square and removes Black's piece.",
                    "arrows": [["f3", "e5", "BEST_MOVE"]],
                    "highlights": [["e5", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 2: Ride the Long Diagonal to h8",
                    "fen": "4k2r/ppp2p1p/8/8/8/8/PBP2PPP/4K3 w - - 0 1",
                    "prompt": "Trace the a1–h8 light-square diagonal! Capture the unprotected Rook on h8 with your Bishop.",
                    "solution_uci": ["b2h8"],
                    "refutations": {
                        "b2d4": "Bd4 stops halfway up the diagonal — look all the way to the h8 corner to win the free Rook!",
                    },
                    "success_body": "Bullseye! Scanning the entire length of a diagonal from corner to corner saves you from missing free Rooks.",
                    "arrows": [["b2", "h8", "BEST_MOVE"]],
                    "highlights": [["h8", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 3: Double Up on the d-File",
                    "fen": "3r2k1/4bppp/8/8/3Q4/8/5PPP/3R2K1 w - - 0 1",
                    "prompt": "Look straight up the d-file to d8! Play Qxd8+ to break through, then finish checkmate on d8 after Black recaptures.",
                    "solution_uci": ["d4d8", "e7d8", "d1d8"],
                    "refutations": {
                        "d4a4": "Moving off the d-file lets Black escape. Look straight up the d-file at d8!",
                    },
                    "success_body": "Checkmate on d8! Files work like highways — when your Queen and Rook line up on the d-file, d8 collapses.",
                    "arrows": [["d4", "d8", "BEST_MOVE"], ["d1", "d8", "CANDIDATE"]],
                    "highlights": [["d8", "KEY_SQUARE"]],
                },
            ],
            "sparring": {
                "fen": "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                "goal": "Play the first 5 moves cleanly: take the center (e4 or d4), develop Knights and Bishops, and guard your pieces.",
                "coach_plan_hint": "Start with e4, bring out Nf3 and Bc4, and watch for any free enemy pieces.",
                "bot_elo": 400,
                "objective_type": "SOLID_PLAY",
                "min_user_moves": 5,
                "target_cp": 50,
            },
            "triggers": [
                "When setting up the board -> Check 'White on the right' (h1 light) -> Place each Queen on her own color (d1/d8).",
                "When your opponent makes a move -> Read the destination square and trace its files/diagonals -> Spot every square it now attacks.",
                "When reading notation -> Look for Piece Letter + Capture ('x') + Destination + Check ('+') -> Visualize the move before touching a piece.",
            ],
        },
    },

    # =========================================================================
    # t0_02: How Every Piece Moves & Controls Space
    # =========================================================================
    {
        "id": "t0_02",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 2,
        "title": "How Every Piece Moves & Controls Space",
        "subtitle": "Why central pieces are monsters and edge pieces fall asleep",
        "keycap_move": "Nf3",
        "estimated_minutes": 12,
        "xp_reward": 40,
        "elo_band": "0–600",
        "motif_tags": ["vision", "center", "rookEndgame"],
        "masterclass": {
            "start_fen": "r3k2r/ppp2ppp/8/8/8/8/PPP2PPP/R1B1K1NR w KQkq - 0 1",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "Every Piece Loves Activity — Not Corners",
                    "body": (
                        "Knowing legal moves is only step one; knowing WHERE pieces shine is how you beat opponents. "
                        "Right now White's Rook on a1, Bishop on c1, and Knight on g1 are sitting on the back rank "
                        "controlling barely any squares. Watch how each piece transforms when we place it on its favorite turf."
                    ),
                    "arrows": [
                        ["g1", "f3", "CANDIDATE"],
                        ["c1", "f4", "CANDIDATE"],
                        ["a1", "d1", "CANDIDATE"],
                    ],
                    "highlights": [
                        ["d4", "STRATEGIC_ZONE"],
                        ["e4", "STRATEGIC_ZONE"],
                        ["d5", "STRATEGIC_ZONE"],
                        ["e5", "STRATEGIC_ZONE"],
                    ],
                    "what_ifs": [],
                },
                {
                    "move_uci": "g1f3",
                    "move_san": "Nf3",
                    "headline": "Knights: The Only Piece That Jumps",
                    "body": (
                        "The Knight moves in an 'L' shape (two squares one way, one square sideways) and always lands on the "
                        "opposite color square it started on. Crucially, Knights are the ONLY pieces that can hop right over "
                        "other pieces. From f3, this Knight controls 8 squares — compared to only 2 squares in a corner!"
                    ),
                    "arrows": [
                        ["g1", "f3", "BEST_MOVE"],
                        ["f3", "d4", "CANDIDATE"],
                        ["f3", "e5", "CANDIDATE"],
                    ],
                    "highlights": [["f3", "KEY_SQUARE"]],
                    "what_ifs": [
                        {
                            "label": "What if 1. Nh3? (Knight on the rim)",
                            "from_prev": True,
                            "moves_uci": ["g1h3", "a8d8"],
                            "commentary": (
                                "Grandmasters repeat one rhyme forever: 'A Knight on the rim is dim!' "
                                "On h3, your Knight only sees 4 squares and ignores the center completely."
                            ),
                            "arrows": [["g1", "h3", "MISTAKE"]],
                            "highlights": [["h3", "WEAK_TARGET"]],
                        }
                    ],
                },
                {
                    "move_uci": "a8d8",
                    "move_san": "Rd8",
                    "headline": "Rooks Love Open Files",
                    "body": (
                        "Rooks slide straight up, down, left, and right as far as the road is clear. "
                        "Notice there are NO pawns on the d-file or e-file — those are called 'open files'. "
                        "Black's Rook immediately claims the open d-file like a sniper down an empty hallway."
                    ),
                    "arrows": [
                        ["a8", "d8", "BEST_MOVE"],
                        ["d8", "d1", "THREAT"],
                    ],
                    "highlights": [["d8", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "c1f4",
                    "move_san": "Bf4",
                    "headline": "Bishops: Long-Range Diagonal Snipers",
                    "body": (
                        "A Bishop slides diagonally and stays on one square color for its entire life! "
                        "By stepping out to f4, White's dark-squared Bishop slices all the way across the board, "
                        "putting immediate pressure on Black's c7 pawn while eyeing both wings at once."
                    ),
                    "arrows": [
                        ["c1", "f4", "BEST_MOVE"],
                        ["f4", "c7", "THREAT"],
                    ],
                    "highlights": [
                        ["f4", "KEY_SQUARE"],
                        ["c7", "WEAK_TARGET"],
                    ],
                    "what_ifs": [],
                },
                {
                    "move_uci": "c7c6",
                    "move_san": "c6",
                    "headline": "Pawns: Tiny Soldiers That Never Walk Back",
                    "body": (
                        "Pawns march straight forward one square (or two from their starting rank), capture diagonally forward, "
                        "and can NEVER move backward. Here Black nudges c6 to step out of the Bishop's sight and build a "
                        "little wall against White's Knight."
                    ),
                    "arrows": [["c7", "c6", "BEST_MOVE"]],
                    "highlights": [["c6", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "a1d1",
                    "move_san": "Rd1",
                    "headline": "Contesting the Open File",
                    "body": (
                        "Never hand your opponent a free highway! White swings the a1-Rook onto d1 to challenge Black's Rook "
                        "for control of the open d-file. Look at the difference from frame 1: every White piece is now active, "
                        "centralized, and working as a team."
                    ),
                    "arrows": [
                        ["a1", "d1", "BEST_MOVE"],
                        ["d1", "d8", "CANDIDATE"],
                    ],
                    "highlights": [["d1", "KEY_SQUARE"]],
                    "what_ifs": [
                        {
                            "label": "What if Black trades Rooks?",
                            "from_prev": False,
                            "moves_uci": ["d8d1", "e1d1"],
                            "commentary": (
                                "If Black trades with Rxd1+, White recaptures with the King (Kxd1). "
                                "In a simplified position with no Queens, the King becomes a proud fighter toward the center!"
                            ),
                            "arrows": [["e1", "d1", "BEST_MOVE"]],
                            "highlights": [["d1", "KEY_SQUARE"]],
                        }
                    ],
                },
            ],
            "contrast": {
                "fen": "r2qk2r/ppp2ppp/2n5/3p4/3P4/8/PPP2PPP/R2QKB1R w KQkq - 0 1",
                "bad_move_uci": "f1a6",
                "bad_move_san": "Ba6??",
                "bad_refutation_uci": ["b7a6"],
                "bad_explanation": (
                    "Sliding the Bishop to a6 drops it right in front of the b7 pawn! Remember: pawns capture diagonally "
                    "forward, so 1... bxa6 wins your Bishop for nothing."
                ),
                "good_move_uci": "f1b5",
                "good_move_san": "Bb5!",
                "good_explanation": (
                    "1. Bb5! puts the Bishop on a safe, active diagonal AND pins the c6 Knight to Black's King on e8 — "
                    "maximum range with zero risk."
                ),
                "why_question": "Why does a Knight or Bishop belong near the center instead of the edge of the board?",
                "why_options": [
                    "Central pieces attack far more squares and can swing to either side of the board quickly.",
                    "Edge squares are illegal for Knights and Bishops after move 5.",
                    "Pieces in the center cannot be captured by pawns.",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "Exactly! A central Knight controls up to 8 squares (vs 2 in a corner), and a central Bishop slices both halves of the board."
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: Hop the Wall With the Knight",
                    "fen": "4k3/ppp2ppp/8/4q3/8/8/PPPPPPPP/4K1NR w - - 0 1",
                    "prompt": "Your pawns are still on the 2nd rank, blocking sliding pieces — but Knights can jump! Leap out to f3 to attack Black's Queen on e5.",
                    "solution_uci": ["g1f3"],
                    "refutations": {
                        "g1h3": "Nh3 puts the Knight on the rim and misses the attack on Black's Queen!",
                    },
                    "success_body": "Nice jump! Knights love closed walls because they leap straight over pawns while attacking the Queen.",
                    "arrows": [["g1", "f3", "BEST_MOVE"], ["f3", "e5", "THREAT"]],
                    "highlights": [["f3", "KEY_SQUARE"]],
                },
                {
                    "title": "Drill 2: Queen Combines Rook + Bishop",
                    "fen": "4k2r/ppp2p1p/8/2Q5/8/8/PPP2PPP/4K3 w - - 0 1",
                    "prompt": "Your Queen moves like a Rook AND a Bishop. Play a check on the e-file (Qe5+) that ALSO hits Black's undefended Rook on h8, then capture the Rook!",
                    "solution_uci": ["c5e5", "e8d8", "e5h8"],
                    "refutations": {
                        "c5c7": "Qxc7 only grabs a pawn — use your Queen's combined Rook+Bishop power (Qe5+) to check the King AND hit h8!",
                    },
                    "success_body": "Boom! Qe5+ checked vertically like a Rook AND hit h8 along the diagonal like a Bishop — that is why the Queen is worth 9 points!",
                    "arrows": [["c5", "e5", "BEST_MOVE"], ["e5", "h8", "FORK_TARGET"]],
                    "highlights": [["e5", "KEY_SQUARE"], ["h8", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 3: Claim the Open File With Check",
                    "fen": "3k4/ppp2ppp/8/8/8/8/PPP2PPP/R3K3 w - - 0 1",
                    "prompt": "The d-file is wide open! Swing your Rook onto the open d-file with check.",
                    "solution_uci": ["a1d1"],
                    "refutations": {
                        "a1b1": "Rb1 stays on a closed file blocked by your own b2 pawn. Put Rooks on OPEN files!",
                    },
                    "success_body": "Textbooks are written about moves like Rd1+! Rooks are happiest on open files where nothing blocks their laser beam.",
                    "arrows": [["a1", "d1", "BEST_MOVE"], ["d1", "d8", "THREAT"]],
                    "highlights": [["d1", "KEY_SQUARE"]],
                },
            ],
            "sparring": {
                "fen": "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4",
                "goal": "Activate your remaining pieces: castle, develop the b1 Knight and c1 Bishop, and aim your Rooks toward open files.",
                "coach_plan_hint": "Castle Kingside (O-O), nudge d3 to free your c1 Bishop, and bring your pieces toward the middle.",
                "bot_elo": 400,
                "objective_type": "SOLID_PLAY",
                "min_user_moves": 5,
                "target_cp": 40,
            },
            "triggers": [
                "When placing a Knight -> Avoid the a/h edge ('Knight on the rim is dim') -> Jump toward c3/d4/e5/f3.",
                "When looking for a Rook home -> Scan for files with zero pawns -> Slide your Rook onto the open file.",
                "When moving a pawn -> Remember pawns can NEVER move back -> Check which diagonal or square it leaves behind before pushing.",
            ],
        },
    },

    # =========================================================================
    # t0_03: Capturing, Defending & Counting Attackers
    # =========================================================================
    {
        "id": "t0_03",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 3,
        "title": "Capturing, Defending & Counting Attackers",
        "subtitle": "Simple arithmetic that saves you from 80% of beginner blunders",
        "keycap_move": "exd5",
        "estimated_minutes": 12,
        "xp_reward": 40,
        "elo_band": "0–600",
        "motif_tags": ["hangingPiece", "capturingDefender", "defensiveMove"],
        "masterclass": {
            "start_fen": "r1bqkb1r/ppp2ppp/2n2n2/3pp3/4P3/2N2N2/PPPP1PPP/R1BQKB1R w KQkq - 0 4",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "The Golden Math: Attackers vs. Defenders",
                    "body": (
                        "Before you capture ANYTHING in chess, pause for two seconds and count: how many pieces attack "
                        "that square, and how many pieces defend it? Look at Black's d5 pawn right now: White attacks d5 "
                        "twice (the e4 pawn and the c3 Knight), and Black defends d5 twice (the f6 Knight and the d8 Queen). "
                        "2 vs. 2 means it is evenly defended — watch how smart counting wins material anyway!"
                    ),
                    "arrows": [
                        ["e4", "d5", "CANDIDATE"],
                        ["c3", "d5", "CANDIDATE"],
                        ["f6", "d5", "THREAT"],
                        ["d8", "d5", "THREAT"],
                    ],
                    "highlights": [["d5", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "e4d5",
                    "move_san": "exd5",
                    "headline": "1. exd5 — Always Capture With the Cheapest Piece First",
                    "body": (
                        "White captures first with the 1-point pawn (never start a trade with a Knight or Queen when a pawn can go first!). "
                        "Now White is temporarily up a pawn, and Black must recapture to keep material equal."
                    ),
                    "arrows": [["e4", "d5", "BEST_MOVE"]],
                    "highlights": [["d5", "KEY_SQUARE"]],
                    "what_ifs": [
                        {
                            "label": "What if 1. Nxd5? (Knight first)",
                            "from_prev": True,
                            "moves_uci": ["c3d5", "f6d5", "e4d5", "d8d5"],
                            "commentary": (
                                "Taking with the Knight first still trades evenly here, but notice that Black's Queen lands "
                                "right in the center on d5. Taking with the pawn first forces Black's Knight onto d5 instead."
                            ),
                            "arrows": [["d8", "d5", "CANDIDATE"]],
                            "highlights": [["d5", "KEY_SQUARE"]],
                        }
                    ],
                },
                {
                    "move_uci": "f6d5",
                    "move_san": "Nxd5",
                    "headline": "1... Nxd5 — Recapturing With the Cheaper Defender",
                    "body": (
                        "Black correctly recaptures with the Knight instead of the Queen. Now check Black's e5 pawn: "
                        "White attacks e5 ONCE (f3 Knight), and Black defends e5 ONCE (c6 Knight). "
                        "1 vs. 1 means taking now loses a Knight — so let's change the math!"
                    ),
                    "arrows": [
                        ["f6", "d5", "BEST_MOVE"],
                        ["f3", "e5", "CANDIDATE"],
                        ["c6", "e5", "THREAT"],
                    ],
                    "highlights": [["e5", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "f1b5",
                    "move_san": "Bb5",
                    "headline": "2. Bb5! — Attacking the Defender!",
                    "body": (
                        "Here is a Grandmaster secret: if a square is guarded 1-on-1, you can either ADD an attacker "
                        "or ATTACK THE DEFENDER! By pinning the c6 Knight to Black's King, that c6 Knight can no longer "
                        "legally move to recapture on e5. Suddenly e5 has 1 attacker and ZERO real defenders!"
                    ),
                    "arrows": [
                        ["f1", "b5", "BEST_MOVE"],
                        ["b5", "e8", "THREAT"],
                        ["f3", "e5", "FORK_TARGET"],
                    ],
                    "highlights": [
                        ["c6", "WEAK_TARGET"],
                        ["e5", "WEAK_TARGET"],
                    ],
                    "what_ifs": [
                        {
                            "label": "What if Black ignores e5 (2... a6)?",
                            "from_prev": False,
                            "moves_uci": ["a7a6", "b5c6", "b7c6", "f3e5"],
                            "commentary": (
                                "If Black gets distracted by 2... a6, White trades off the defender with Bxc6+ bxc6 "
                                "and then scoops up the e5 pawn for free with Nxe5!"
                            ),
                            "arrows": [["f3", "e5", "BEST_MOVE"]],
                            "highlights": [["e5", "KEY_SQUARE"]],
                        }
                    ],
                },
                {
                    "move_uci": "d5c3",
                    "move_san": "Nxc3",
                    "headline": "2... Nxc3 — Trading Into Safety",
                    "body": (
                        "Black swaps Knights on c3. Whenever your opponent captures one of your pieces, "
                        "stay calm and check your cleanest recapture — here either bxc3 or dxc3 wins the Knight right back."
                    ),
                    "arrows": [["d5", "c3", "CANDIDATE"]],
                    "highlights": [["c3", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "b2c3",
                    "move_san": "bxc3",
                    "headline": "3. bxc3 — Recapture Toward the Center",
                    "body": (
                        "White recaptures toward the center with bxc3, building support for a future d4 push "
                        "while STILL threatening Nxe5! Mastering attacker-vs-defender math turns messy boards into clean wins."
                    ),
                    "arrows": [
                        ["b2", "c3", "BEST_MOVE"],
                        ["f3", "e5", "THREAT"],
                    ],
                    "highlights": [
                        ["c3", "KEY_SQUARE"],
                        ["e5", "WEAK_TARGET"],
                    ],
                    "what_ifs": [],
                },
            ],
            "contrast": {
                "fen": "r1bqk2r/pppp1ppp/2n2n2/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4",
                "bad_move_uci": "f3e5",
                "bad_move_san": "Nxe5??",
                "bad_refutation_uci": ["c6e5"],
                "bad_explanation": (
                    "Counting error! White attacks e5 ONCE (f3 Knight) and Black defends e5 ONCE (c6 Knight). "
                    "Capturing 1-on-1 with a 3-point Knight to win a 1-point pawn loses 2 points immediately after 4... Nxe5!"
                ),
                "good_move_uci": "b1c3",
                "good_move_san": "Nc3!",
                "good_explanation": (
                    "Instead of donating a Knight, 4. Nc3! develops safely, guards e4, and builds your army "
                    "without losing a single point."
                ),
                "why_question": "When is it safe to capture an enemy pawn with your Knight?",
                "why_options": [
                    "Only when the pawn is undefended, or when you have more attackers than defenders and win the trade math.",
                    "Whenever the pawn is on the 5th rank.",
                    "Whenever your Knight is defended by your own Queen.",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "Right! Even if your Knight is defended, trading a 3-point Knight for a 1-point pawn is a bad deal unless you win material overall."
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: Outnumber 2 vs. 1 (Cheapest Piece First!)",
                    "fen": "4k3/ppp2ppp/3p4/4p3/3P4/5N2/PPP2PPP/4K3 w - - 0 1",
                    "prompt": "White attacks e5 TWICE (d4 pawn + f3 Knight) and Black defends e5 ONCE (d6 pawn). Capture with the CHEAPEST piece first to win the pawn cleanly!",
                    "solution_uci": ["d4e5", "d6e5", "f3e5"],
                    "refutations": {
                        "f3e5": "Always capture with the CHEAPEST piece first! Nxe5 first lets dxe5 win your 3-point Knight for a 1-point pawn!",
                    },
                    "success_body": "Textbook 2-vs-1 math! Leading with dxe5 forces Black to trade pawns, leaving your Knight to scoop up the last pawn for free.",
                    "arrows": [["d4", "e5", "BEST_MOVE"], ["f3", "e5", "CANDIDATE"]],
                    "highlights": [["e5", "KEY_SQUARE"]],
                },
                {
                    "title": "Drill 2: Add a Second Attacker to f7",
                    "fen": "4k3/ppp2ppp/3b4/4p3/2B1P3/5N2/PPP2PPP/4K3 w - - 0 1",
                    "prompt": "Right now f7 is attacked ONCE (Bc4) and defended ONCE (Ke8). Jump your Knight to g5 to put TWO attackers on f7!",
                    "solution_uci": ["f3g5"],
                    "refutations": {
                        "c4f7": "Bxf7+?? loses your Bishop to Kxf7 because 1 attacker vs 1 defender fails!",
                        "f3e5": "Nxe5?? loses your Knight to Bxe5 — always count defenders before capturing!",
                    },
                    "success_body": "Smart! By playing Ng5, you now outnumber Black's defense on f7 (2 attackers vs. 1 defender).",
                    "arrows": [["f3", "g5", "BEST_MOVE"], ["g5", "f7", "THREAT"], ["c4", "f7", "THREAT"]],
                    "highlights": [["f7", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 3: Remove the Defender, Win the Piece!",
                    "fen": "6k1/5ppp/5n2/6B1/4b3/2N5/5PPP/6K1 w - - 0 1",
                    "prompt": "Black's Bishop on e4 is guarded ONLY by the Knight on f6. Trade off that defender first (Bxf6), then win the undefended Bishop on e4!",
                    "solution_uci": ["g5f6", "g7f6", "c3e4"],
                    "refutations": {
                        "c3e4": "Taking e4 right away only makes an even 3-for-3 trade after Nxe4. Remove the defender on f6 first to win a FULL piece!",
                    },
                    "success_body": "Grandmaster vision! Eliminating the sole defender on f6 dropped e4's defense from 1 to 0, handing you a free Bishop.",
                    "arrows": [["g5", "f6", "BEST_MOVE"], ["c3", "e4", "FORK_TARGET"]],
                    "highlights": [["f6", "WEAK_TARGET"], ["e4", "WEAK_TARGET"]],
                },
            ],
            "sparring": {
                "fen": "r1bqk2r/ppp2ppp/2n2n2/3pp3/4P3/2N2N2/PPPP1PPP/R1BQKB1R w KQkq - 0 4",
                "goal": "Play cleanly without hanging a single piece. Count attackers vs. defenders before every capture!",
                "coach_plan_hint": "Play exd5 or Bb5, keep your pieces guarded, and punish any undefended Black piece.",
                "bot_elo": 450,
                "objective_type": "WIN_ADVANTAGE",
                "min_user_moves": 5,
                "target_cp": 150,
            },
            "triggers": [
                "Before any capture -> Count Attackers vs. Defenders on that square -> Only capture if the trade math favors you.",
                "When you outnumber defenders -> Lead with your CHEAPEST attacker first -> Save your higher-value pieces for the final capture.",
                "When a target is guarded 1-on-1 -> Don't jump in yet -> Add a 2nd attacker or eliminate the sole defender first.",
            ],
        },
    },

    # =========================================================================
    # t0_04: Check, Escapes (CPR) & Checkmate
    # =========================================================================
    {
        "id": "t0_04",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 4,
        "title": "Check, Escapes (CPR) & Checkmate",
        "subtitle": "Master Capture, Protect, Run — and recognize when the game is over",
        "keycap_move": "Rd8#",
        "estimated_minutes": 11,
        "xp_reward": 40,
        "elo_band": "0–600",
        "motif_tags": ["mateIn1", "defensiveMove", "kingSafety"],
        "masterclass": {
            "start_fen": "r1bqk2r/pppp1ppp/2n2n2/4p3/1bB1P3/2N2N2/PPPP1PPP/R1BQK2R b KQkq - 4 4",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "Check = Emergency! Run C-P-R",
                    "body": (
                        "When your King is in check, EVERYTHING ELSE STOPS — you are legally required to get out of check "
                        "immediately. Never panic! Just run through the three-letter checklist C-P-R: "
                        "Capture the checking piece, Protect (block) the line of attack, or Run the King to a safe square."
                    ),
                    "arrows": [["b4", "e1", "CANDIDATE"]],
                    "highlights": [["e1", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "b4c3",
                    "move_san": "Bxc3",
                    "headline": "Setting Up a Real Check Sequence",
                    "body": (
                        "Let's see CPR in action in a real tactical sequence. Black trades off our Knight on c3 first, "
                        "clearing the road for a risky pawn grab."
                    ),
                    "arrows": [["b4", "c3", "CANDIDATE"]],
                    "highlights": [["c3", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "d2c3",
                    "move_san": "dxc3",
                    "headline": "Recapturing and Opening the Queen's File",
                    "body": (
                        "White recaptures toward the center with dxc3, opening the c1-Bishop and the d-file for our Queen. "
                        "Watch how quickly checks take over the game when Black gets greedy."
                    ),
                    "arrows": [["d2", "c3", "BEST_MOVE"]],
                    "highlights": [["c3", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "f6e4",
                    "move_san": "Nxe4",
                    "headline": "Black Snatches e4 — Leaving f7 Exposed!",
                    "body": (
                        "Black grabs the e4 pawn, leaving f7 vulnerable to our Bishop on c4. "
                        "Now White launches a forcing check that drags Black's King straight into the open!"
                    ),
                    "arrows": [
                        ["f6", "e4", "MISTAKE"],
                        ["c4", "f7", "THREAT"],
                    ],
                    "highlights": [["f7", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "c4f7",
                    "move_san": "Bxf7+",
                    "headline": "CHECK! Now Black Must Run C-P-R",
                    "body": (
                        "White strikes with Bxf7+! Black's King is in check, so run C-P-R for Black: "
                        "Protect (block)? Impossible — the Bishop is right next to the King! "
                        "Capture? Yes, Kxf7! Run? Yes, Ke7 or Kf8. Capture (Kxf7) is best so Black doesn't stay down a piece."
                    ),
                    "arrows": [["c4", "f7", "BEST_MOVE"]],
                    "highlights": [
                        ["f7", "THREAT"],
                        ["e8", "WEAK_TARGET"],
                    ],
                    "what_ifs": [
                        {
                            "label": "What if Black Runs (Ke7) instead?",
                            "from_prev": False,
                            "moves_uci": ["e8e7", "d1d5", "e4f6", "c1g5"],
                            "commentary": (
                                "If Black runs to e7 instead of capturing, White's Queen and Bishop swarm the exposed King! "
                                "Always check Capture first in CPR before automatically running."
                            ),
                            "arrows": [["c1", "g5", "BEST_MOVE"]],
                            "highlights": [["e7", "WEAK_TARGET"]],
                        }
                    ],
                },
                {
                    "move_uci": "e8f7",
                    "move_san": "Kxf7",
                    "headline": "Kxf7 — And When Zero CPR Escapes Exist: Checkmate!",
                    "body": (
                        "Black chose C (Capture) with Kxf7 — the best CPR escape — yet White still has Qd5+, "
                        "giving check AND winning the Knight on e4 right back! And whenever NONE of Capture, Protect, "
                        "or Run is legal, the King is trapped forever: that is Checkmate (#)."
                    ),
                    "arrows": [
                        ["d1", "d5", "BEST_MOVE"],
                        ["d5", "e4", "FORK_TARGET"],
                        ["d5", "f7", "THREAT"],
                    ],
                    "highlights": [["f7", "WEAK_TARGET"], ["e4", "WEAK_TARGET"]],
                    "what_ifs": [
                        {
                            "label": "See the Qd5+ recovery!",
                            "from_prev": False,
                            "moves_uci": ["d1d5", "f7e8", "d5e4"],
                            "commentary": (
                                "Qd5+ forces Black to run CPR again (Ke8 or Kf8), and on the next move Qxe4 wins the Knight back "
                                "while Black's King has lost the right to castle forever!"
                            ),
                            "arrows": [["d5", "e4", "BEST_MOVE"]],
                            "highlights": [["e4", "KEY_SQUARE"]],
                        }
                    ],
                },
            ],
            "contrast": {
                "fen": "4k3/ppp2ppp/8/8/8/2N5/PPP2PPP/3qK2R w K - 0 1",
                "bad_move_uci": "e1d1",
                "bad_move_san": "Kxd1?",
                "bad_refutation_uci": ["e8d7"],
                "bad_explanation": (
                    "Kxd1 captures the Queen, yes — but moving your King gives up your right to castle forever "
                    "when you had a Knight ready to do the exact same job!"
                ),
                "good_move_uci": "c3d1",
                "good_move_san": "Nxd1!",
                "good_explanation": (
                    "Both moves use C (Capture) from CPR, but Nxd1! wins the Queen while keeping your King untouched "
                    "on e1 so you can still castle to safety!"
                ),
                "why_question": "Your King is in check from an enemy Knight on f2. Which CPR escape is NEVER possible against a Knight check?",
                "why_options": [
                    "Protect (Block) — because Knights jump over pieces, so nothing can step in between!",
                    "Capture — Knights can never be captured while giving check.",
                    "Run — Kings cannot move when checked by a Knight.",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "Brilliant! Because a Knight hops over pieces, you can NEVER block a Knight check — you must either Capture the Knight or Run the King."
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: C = Capture the Checking Piece!",
                    "fen": "4k3/ppp2ppp/8/q7/R7/8/PPP2PPP/4K3 w - - 0 1",
                    "prompt": "Black's Queen on a5 is checking your King! Don't run or block — check 'C' in C-P-R first and capture the Queen!",
                    "solution_uci": ["a4a5"],
                    "refutations": {
                        "c2c3": "Blocking with c3 saves your King, but lets Black's Queen escape! Always check C = Capture first!",
                        "e1d1": "Running lets Black's Queen escape for free — your Rook on a4 can capture it!",
                        "e1f1": "Running lets Black's Queen escape — your Rook on a4 can capture it!",
                    },
                    "success_body": "Boom! Always check 'C' (Capture) first in C-P-R — beginners often run away from free Queens!",
                    "arrows": [["a4", "a5", "BEST_MOVE"]],
                    "highlights": [["a5", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 2: P = Protect (Block) Safely!",
                    "fen": "r5k1/5ppp/8/8/2B5/4Q3/5PPP/r5K1 w - - 0 1",
                    "prompt": "Your King is trapped on g1 in check from Ra1 — no Capture, no Run! Block with the RIGHT piece (don't throw away your Queen!).",
                    "solution_uci": ["c4f1"],
                    "refutations": {
                        "e3e1": "Qe1?? loses your Queen AND gets you checkmated on e1 next move! Block with your Bishop instead!",
                        "e3c1": "Qc1?? throws away your 9-point Queen to Rxc1+! Use your Bishop on c4 to block on f1.",
                    },
                    "success_body": "Lifesaver! Bf1 blocks the check AND is guarded by your King on g1, keeping your massive Queen advantage intact.",
                    "arrows": [["c4", "f1", "BEST_MOVE"]],
                    "highlights": [["f1", "KEY_SQUARE"]],
                },
                {
                    "title": "Drill 3: Zero CPR Escapes = Checkmate!",
                    "fen": "6k1/5ppp/8/8/8/8/5PPP/3R2K1 w - - 0 1",
                    "prompt": "Deliver Checkmate in 1 so Black has ZERO Capture, ZERO Protect, and ZERO Run squares!",
                    "solution_uci": ["d1d8"],
                    "refutations": {
                        "d1d7": "Rd7 doesn't even give check — slide all the way to the 8th rank!",
                    },
                    "success_body": "Checkmate! Black's own pawns on f7, g7, and h7 act like prison bars, leaving zero CPR escapes.",
                    "arrows": [["d1", "d8", "BEST_MOVE"]],
                    "highlights": [["g8", "WEAK_TARGET"], ["d8", "KEY_SQUARE"]],
                },
            ],
            "sparring": {
                "fen": "r1bqk2r/pppp1ppp/2n2n2/4p3/2B1P3/5Q2/PPPP1PPP/RNB1K1NR w KQkq - 4 4",
                "goal": "Use checks and piece coordination safely to build a winning advantage without letting your own King get caught.",
                "coach_plan_hint": "Develop your Knights and castle, and always run C-P-R calmly whenever Black gives check.",
                "bot_elo": 450,
                "objective_type": "WIN_ADVANTAGE",
                "min_user_moves": 5,
                "target_cp": 150,
            },
            "triggers": [
                "When your King is in check -> Run C-P-R in order -> First check Capture, then Protect (block), then Run.",
                "When checked by a Knight -> Remember Knights jump over blockers -> Only Capture or Run can save you.",
                "Before playing a check -> Ask 'Is it Checkmate or does it win material?' -> Never give pointless checks that just help the opponent improve.",
            ],
        },
    },

    # =========================================================================
    # t0_05: Stalemate & Draw Rules
    # =========================================================================
    {
        "id": "t0_05",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 5,
        "title": "Stalemate & Draw Rules",
        "subtitle": "Never accidentally draw a won game — and learn how to swindle a draw when lost",
        "keycap_move": "Rxf2!",
        "estimated_minutes": 12,
        "xp_reward": 40,
        "elo_band": "0–600",
        "motif_tags": ["endgame", "queenEndgame", "defensiveMove"],
        "masterclass": {
            "start_fen": "6k1/8/5K2/8/5Q2/8/8/8 w - - 0 1",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "Stalemate: Not in Check + Zero Legal Moves = Draw!",
                    "body": (
                        "Here is the single biggest heartbreak in beginner chess: you are up a Queen (or three Queens!), "
                        "you surround the enemy King without giving check, they have ZERO legal moves... and the arbiter "
                        "declares a DRAW (Stalemate, 0.5–0.5)! Let's watch how to finish a won endgame cleanly without ever stalemating."
                    ),
                    "arrows": [["f4", "g5", "CANDIDATE"]],
                    "highlights": [["g8", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "f4g5",
                    "move_san": "Qg5+",
                    "headline": "1. Qg5+ — Checks Can NEVER Be Stalemate!",
                    "body": (
                        "Golden safety habit when you're winning big: if every move you play is a CHECK, it is "
                        "mathematically IMPOSSIBLE to stalemate your opponent! Qg5+ pushes Black's King toward the corner "
                        "with zero risk."
                    ),
                    "arrows": [["f4", "g5", "BEST_MOVE"]],
                    "highlights": [["g5", "KEY_SQUARE"], ["h8", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "g8h8",
                    "move_san": "Kh8",
                    "headline": "1... Kh8 — The Corner Stalemate Trap!",
                    "body": (
                        "Black slips into the h8 corner, secretly praying White gets careless and cuts off g8 without "
                        "giving check. Whenever an enemy King hides in a corner with no pawns left, turn your Stalemate radar to 100%!"
                    ),
                    "arrows": [["g8", "h8", "CANDIDATE"]],
                    "highlights": [["h8", "THREAT"], ["g8", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "f6g6",
                    "move_san": "Kg6",
                    "headline": "2. Kg6! — Always Leave One Legal Square Until Mate",
                    "body": (
                        "Before you play a non-check like Kg6, ask one question: 'Where is Black's legal move?' "
                        "Here Black STILL has g8! Because g8 is legal, this is NOT stalemate — and on the very next turn, "
                        "our Queen and King deliver checkmate."
                    ),
                    "arrows": [
                        ["f6", "g6", "BEST_MOVE"],
                        ["h8", "g8", "CANDIDATE"],
                    ],
                    "highlights": [["g6", "KEY_SQUARE"], ["g8", "STRATEGIC_ZONE"]],
                    "what_ifs": [
                        {
                            "label": "What if 2. Qg6?? (Instant Stalemate!)",
                            "from_prev": True,
                            "moves_uci": ["g5g6"],
                            "commentary": (
                                "DISASTER! Qg6?? attacks g8, g7, and h7 without checking the King on h8. "
                                "Black has ZERO legal moves and is NOT in check — instant Stalemate draw from a completely won game!"
                            ),
                            "arrows": [["g5", "g6", "MISTAKE"]],
                            "highlights": [["h8", "THREAT"]],
                        }
                    ],
                },
                {
                    "move_uci": "h8g8",
                    "move_san": "Kg8",
                    "headline": "2... Kg8 — Forced Into the Final Square",
                    "body": (
                        "Black takes their only legal move to g8. Remember the other ways a chess game can end in a draw too: "
                        "Threefold Repetition (same position 3 times), the 50-Move Rule (50 moves with no pawn move or capture), "
                        "Insufficient Material (like lone King + Knight vs. King), and Perpetual Check."
                    ),
                    "arrows": [["h8", "g8", "CANDIDATE"]],
                    "highlights": [["g8", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "g5d8",
                    "move_san": "Qd8#",
                    "headline": "3. Qd8# — Clean Checkmate!",
                    "body": (
                        "Qd8# delivers check on the 8th rank while our King on g6 seals off f7, g7, and h7. "
                        "Zero stalemate, zero drama — 1–0!"
                    ),
                    "arrows": [["g5", "d8", "BEST_MOVE"], ["d8", "g8", "THREAT"]],
                    "highlights": [["d8", "KEY_SQUARE"], ["g8", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
            ],
            "contrast": {
                "fen": "7k/4Q3/8/6K1/8/8/8/8 w - - 0 1",
                "bad_move_uci": "e7f7",
                "bad_move_san": "Qf7??",
                "bad_refutation_uci": [],
                "bad_explanation": (
                    "Qf7?? is an instant STALEMATE! Look at Black's King on h8: it is NOT in check, yet Qf7 takes away "
                    "g8, g7, and h7. Zero legal moves = 0.5–0.5 draw!"
                ),
                "good_move_uci": "g5g6",
                "good_move_san": "Kg6!",
                "good_explanation": (
                    "Kg6! brings your King into mating position while deliberately leaving g8 open for Black's King. "
                    "After 1... Kg8, White plays 2. Qg7# or 2. Qe8# for checkmate!"
                ),
                "why_question": "What is the exact difference between Checkmate and Stalemate?",
                "why_options": [
                    "In both, the player has zero legal moves — in Checkmate their King IS in check (loss), while in Stalemate their King is NOT in check (draw).",
                    "Stalemate happens when both players only have Pawns left.",
                    "Stalemate only happens when the game passes 50 moves.",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "Nailed it! Zero legal moves + IN check = Checkmate. Zero legal moves + NOT in check = Stalemate (Draw)."
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: Avoid Stalemate, Deliver Mate in 2!",
                    "fen": "7k/4Q3/8/6K1/8/8/8/8 w - - 0 1",
                    "prompt": "Don't stalemate Black! Bring your King to g6 (leaving g8 open), then deliver the Kiss of Death on g7!",
                    "solution_uci": ["g5g6", "h8g8", "e7g7"],
                    "refutations": {
                        "e7f7": "Qf7?? is STALEMATE! Black has zero legal moves and isn't in check — step your King to g6 instead!",
                        "e7f6": "Qf6+ lets Black run; Kg6! forces mate on the very next move!",
                    },
                    "success_body": "Ice cold! Leaving Black that one tiny breathing square on g8 avoided stalemate and sealed checkmate one move later.",
                    "arrows": [["g5", "g6", "BEST_MOVE"], ["e7", "g7", "CANDIDATE"]],
                    "highlights": [["g6", "KEY_SQUARE"], ["g7", "KEY_SQUARE"]],
                },
                {
                    "title": "Drill 2: Swindle a Stalemate When Lost!",
                    "fen": "8/8/8/8/8/6pk/3R1q2/7K w - - 0 1",
                    "prompt": "Black is threatening Qg2# checkmate! Notice your King on h1 is nearly trapped — sacrifice your Rook on f2 to force Stalemate!",
                    "solution_uci": ["d2f2"],
                    "refutations": {
                        "d2d1": "Moving away allows Black to play Qg2# checkmate! Sacrifice the Rook with Rxf2! to force Stalemate.",
                        "d2d3": "Rd3 allows Qg2# or Qh2# checkmate! Look at Rxf2! — if gxf2, your King has zero moves!",
                    },
                    "success_body": "WHAT A SWINDLE! If Black recaptures gxf2, your King on h1 is NOT in check and has ZERO legal moves (g1 is guarded by f2, g2/h2 by Kh3) — Stalemate draw saved!",
                    "arrows": [["d2", "f2", "BEST_MOVE"]],
                    "highlights": [["f2", "KEY_SQUARE"], ["h1", "STRATEGIC_ZONE"]],
                },
                {
                    "title": "Drill 3: Perpetual Check Rescue!",
                    "fen": "5rk1/5p1p/8/8/8/4Q3/q1r2PPP/6K1 w - - 0 1",
                    "prompt": "You are down a whole Rook and about to get crushed! Force a Perpetual Check draw by checking on g5, then checking on f6!",
                    "solution_uci": ["e3g5", "g8h8", "g5f6"],
                    "refutations": {
                        "e3e1": "Defending passively down a Rook loses slowly. Force a draw immediately with Qg5+ and Qf6+!",
                    },
                    "success_body": "Perpetual check! Black's King must bounce between h8 and g8 forever (Qg5+ Kh8 Qf6+ Kg8), securing a Threefold Repetition draw!",
                    "arrows": [["e3", "g5", "BEST_MOVE"], ["g5", "f6", "CANDIDATE"]],
                    "highlights": [["g5", "KEY_SQUARE"], ["f6", "KEY_SQUARE"]],
                },
            ],
            "sparring": {
                "fen": "7k/8/4K3/8/2Q5/8/8/8 w - - 0 1",
                "goal": "Checkmate Black's lone King cleanly without accidentally allowing Stalemate!",
                "coach_plan_hint": "Bring your King closer while always verifying Black still has at least one legal move — or keep checking!",
                "bot_elo": 500,
                "objective_type": "CHECKMATE",
                "min_user_moves": 3,
                "target_cp": 900,
            },
            "triggers": [
                "When winning against a lone King -> Before any non-check move, verify the opponent still has at least one legal move -> Never allow accidental Stalemate.",
                "When low on time in a won endgame -> Give checks whenever possible -> A checking move can NEVER be Stalemate.",
                "When completely lost -> Check if your King is boxed in with no pawn moves -> Look for a desperate piece sacrifice to force Stalemate or Perpetual Check!",
            ],
        },
    },

    # =========================================================================
    # t0_06: Special Rules: Castling, En Passant & Promotion
    # =========================================================================
    {
        "id": "t0_06",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 6,
        "title": "Special Rules: Castling, En Passant & Promotion",
        "subtitle": "Master chess's three secret superpowers — and their exact legal rules",
        "keycap_move": "O-O",
        "estimated_minutes": 12,
        "xp_reward": 40,
        "elo_band": "0–600",
        "motif_tags": ["castling", "enPassant", "promotion"],
        "masterclass": {
            "start_fen": "r1bqk2r/pppp1ppp/2n2n2/4P3/2B5/5N2/PPP2PPP/RNBQK2R w KQkq - 0 5",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "The Three Special Rules Every Player Must Know",
                    "body": (
                        "Chess has three special moves that surprise beginners: Castling (two pieces moving at once!), "
                        "En Passant ('in passing' pawn capture), and Pawn Promotion (turning a humble 1-point pawn into a "
                        "9-point Queen!). Let's watch them happen live on the board."
                    ),
                    "arrows": [["e1", "g1", "CANDIDATE"], ["h1", "f1", "CANDIDATE"]],
                    "highlights": [["g1", "KEY_SQUARE"], ["e5", "STRATEGIC_ZONE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "e1g1",
                    "move_san": "O-O",
                    "headline": "1. O-O — Castling: Safety + Rook Power in One Turn",
                    "body": (
                        "To castle, move your King TWO squares toward the Rook (e1 to g1) and hop the Rook over to f1. "
                        "Remember the 4 rules of Castling: (1) Neither the King nor that Rook has ever moved, "
                        "(2) The squares between them are empty, (3) Your King is NOT in check right now, and "
                        "(4) Your King does NOT pass through or land on an attacked square."
                    ),
                    "arrows": [["e1", "g1", "BEST_MOVE"], ["h1", "f1", "BEST_MOVE"]],
                    "highlights": [["g1", "KEY_SQUARE"], ["f1", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "d7d5",
                    "move_san": "d5",
                    "headline": "1... d5 — Stepping Right Past Our 5th-Rank Pawn!",
                    "body": (
                        "Watch closely! Black's d-pawn jumps TWO squares from its starting rank (d7 to d5), landing right "
                        "side-by-side with White's pawn on e5. Centuries ago, chess added 'En Passant' so pawns couldn't "
                        "use their two-square jump to sneak past enemy pawns unscathed."
                    ),
                    "arrows": [["d7", "d5", "CANDIDATE"]],
                    "highlights": [["d5", "WEAK_TARGET"], ["d6", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "e5d6",
                    "move_san": "exd6",
                    "headline": "2. exd6 (En Passant!) — Use It Immediately or Lose It!",
                    "body": (
                        "White captures Black's d5 pawn 'in passing' by sliding diagonally onto the empty d6 square — "
                        "removing the d5 pawn from the board! Crucial rule: En Passant is ONLY legal on the very next turn "
                        "after the two-square pawn jump. Wait one move, and the chance is gone forever."
                    ),
                    "arrows": [["e5", "d6", "BEST_MOVE"]],
                    "highlights": [["d6", "KEY_SQUARE"], ["d5", "WEAK_TARGET"]],
                    "what_ifs": [
                        {
                            "label": "What if White waits (2. Bb5)?",
                            "from_prev": True,
                            "moves_uci": ["c4b5", "f6e4"],
                            "commentary": (
                                "Once White plays Bb5 instead of exd6, the en passant window slams shut forever — "
                                "on the next turn exd6 is no longer legal!"
                            ),
                            "arrows": [["c4", "b5", "CANDIDATE"]],
                            "highlights": [["d5", "STRATEGIC_ZONE"]],
                        }
                    ],
                },
                {
                    "move_uci": "c7d6",
                    "move_san": "cxd6",
                    "headline": "2... cxd6 — Opening the e-File for Our Castled Rook",
                    "body": (
                        "Black recaptures the pawn with the c-pawn. Notice how Castling already paid off: our Rook on f1 "
                        "is ready to slide straight onto the wide-open e-file and attack Black's uncastled King!"
                    ),
                    "arrows": [["c7", "d6", "CANDIDATE"], ["f1", "e1", "THREAT"]],
                    "highlights": [["e8", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "f1e1",
                    "move_san": "Re1+",
                    "headline": "3. Re1+ — And Don't Forget Promotion!",
                    "body": (
                        "White's castled Rook fires down the e-file with check! And what about the third special rule, "
                        "Pawn Promotion? Whenever any pawn reaches the far back rank (rank 8 for White, rank 1 for Black), "
                        "it MUST promote immediately — usually into a brand-new Queen (even if you already have one on the board!)."
                    ),
                    "arrows": [["f1", "e1", "BEST_MOVE"], ["e1", "e8", "THREAT"]],
                    "highlights": [["e1", "KEY_SQUARE"], ["e8", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
            ],
            "contrast": {
                "fen": "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4",
                "bad_move_uci": "e1f1",
                "bad_move_san": "Kf1??",
                "bad_refutation_uci": ["f6e4"],
                "bad_explanation": (
                    "Walking your King to f1 manually gives up castling forever AND locks your h1 Rook in a prison corner! "
                    "Black immediately pounces on e4 and f2."
                ),
                "good_move_uci": "e1g1",
                "good_move_san": "O-O!",
                "good_explanation": (
                    "Castling (O-O!) tucks your King safely behind three pawns AND activates your Rook to f1 in a single turn!"
                ),
                "why_question": "Which condition makes Castling ILLEGAL?",
                "why_options": [
                    "Your King is currently in check, or would pass through or land on an attacked square.",
                    "Your Rook is currently attacked by an enemy Bishop.",
                    "Your opponent has already castled earlier in the game.",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "Spot on! Fun trivia: your Rook CAN be under attack (or pass through an attacked square when castling Queenside) — only the KING cannot be in, pass through, or land in check!"
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: Castle Kingside to Safety",
                    "fen": "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4",
                    "prompt": "Both squares between your King and h1-Rook are clear. Castle Kingside (O-O) to protect your King and activate your Rook!",
                    "solution_uci": ["e1g1"],
                    "refutations": {
                        "e1f1": "Kf1 loses castling rights and traps your Rook on h1! Move your King TWO squares to g1 to castle.",
                        "h1f1": "Moving the Rook first loses castling rights forever! Move the King two squares to g1 instead.",
                    },
                    "success_body": "Textbook O-O! Remember: always grab the King first (e1 -> g1) so the Rook hops over automatically.",
                    "arrows": [["e1", "g1", "BEST_MOVE"]],
                    "highlights": [["g1", "KEY_SQUARE"], ["f1", "KEY_SQUARE"]],
                },
                {
                    "title": "Drill 2: Strike With En Passant!",
                    "fen": "4k3/ppp1p1pp/8/3pPp2/8/8/PPP2PPP/4K3 w - f6 0 2",
                    "prompt": "Black just pushed f7–f5 right past your e5 pawn! Capture En Passant on f6 before your one-turn window disappears!",
                    "solution_uci": ["e5f6"],
                    "refutations": {
                        "e5e6": "Pushing e6 gives up your one-turn right to capture en passant! Slide diagonally to f6 to remove the f5 pawn.",
                    },
                    "success_body": "En Passant executed! You removed the f5 pawn 'in passing' and tore open Black's pawn structure.",
                    "arrows": [["e5", "f6", "BEST_MOVE"]],
                    "highlights": [["f6", "KEY_SQUARE"], ["f5", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 3: Promote to a Queen & Checkmate!",
                    "fen": "r5k1/4Pppp/8/8/8/8/5PPP/4R1K1 w - - 0 1",
                    "prompt": "Your e7 pawn is one step from glory! Promote to a Queen with check (e8=Q+), then finish checkmate on e8 after Black captures!",
                    "solution_uci": ["e7e8q", "a8e8", "e1e8"],
                    "refutations": {
                        "e7e8n": "Underpromoting to a Knight doesn't give check and lets Black stop you — promote to a Queen (e8=Q+)!",
                    },
                    "success_body": "Checkmate! Promoting to a brand-new Queen forced Black's Rook to capture, clearing the way for Rxe8#!",
                    "arrows": [["e7", "e8", "BEST_MOVE"], ["e1", "e8", "CANDIDATE"]],
                    "highlights": [["e8", "KEY_SQUARE"]],
                },
            ],
            "sparring": {
                "fen": "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/3P1N2/PPP2PPP/RNBQK2R w KQkq - 0 5",
                "goal": "Castle early, develop smoothly, and look for any opportunity to use your special rules cleanly.",
                "coach_plan_hint": "Castle right away (O-O), bring out Nc3 and Bg5 or Be3, and keep your center solid.",
                "bot_elo": 450,
                "objective_type": "SOLID_PLAY",
                "min_user_moves": 5,
                "target_cp": 50,
            },
            "triggers": [
                "When f1 and g1 are empty -> Check the 4 Castling conditions -> Castle early (O-O) to protect your King and free your Rook.",
                "When an enemy pawn jumps 2 squares beside your 5th-rank pawn -> Remember En Passant lasts ONE turn only -> Decide immediately if capturing opens a winning line.",
                "When your pawn reaches the 7th rank -> Calculate promotion checks -> Promote to a Queen 99% of the time (unless a Knight forks or prevents stalemate).",
            ],
        },
    },

    # =========================================================================
    # t0_07: Piece Values & Good vs. Bad Trades
    # =========================================================================
    {
        "id": "t0_07",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 7,
        "title": "Piece Values & Good vs. Bad Trades",
        "subtitle": "Know the 1-3-3-5-9 scoreboard so you never make a losing swap",
        "keycap_move": "Nxf6+",
        "estimated_minutes": 12,
        "xp_reward": 40,
        "elo_band": "0–600",
        "motif_tags": ["advantage", "hangingPiece", "pin"],
        "masterclass": {
            "start_fen": "r1bqk1nr/pppp1ppp/2n5/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQK2R w KQkq - 4 4",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "The 1–3–3–5–9 Scoreboard",
                    "body": (
                        "Every piece has a built-in price tag: Pawn = 1, Knight = 3, Bishop = 3, Rook = 5, Queen = 9, "
                        "and the King is priceless (lose him and it's game over). Memorize those five numbers! "
                        "Trading a 3-point Bishop for a 5-point Rook is called 'winning the Exchange' (+2 points) — "
                        "while letting a 1-point pawn trap your 3-point piece is a painful loss."
                    ),
                    "arrows": [["c2", "c3", "CANDIDATE"], ["d2", "d4", "CANDIDATE"]],
                    "highlights": [["d4", "STRATEGIC_ZONE"], ["e4", "STRATEGIC_ZONE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "c2c3",
                    "move_san": "c3",
                    "headline": "1. c3 — Preparing to Push With a 1-Point Pawn",
                    "body": (
                        "Why are pawns so annoying to enemy pieces? Because a 1-point pawn can attack a 3-point Bishop "
                        "or 9-point Queen, and the big piece MUST run away — trading a 3-point piece for a 1-point pawn "
                        "loses 2 points on the spot! White plays c3 to support d4."
                    ),
                    "arrows": [["c2", "c3", "BEST_MOVE"], ["c3", "d4", "CANDIDATE"]],
                    "highlights": [["d4", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "g8f6",
                    "move_san": "Nf6",
                    "headline": "1... Nf6 — Black Develops a 3-Point Knight",
                    "body": (
                        "Black brings out their Knight (3 points), attacking White's e4 pawn. Notice that White can answer "
                        "actively right in the center instead of defending passively."
                    ),
                    "arrows": [["g8", "f6", "BEST_MOVE"], ["f6", "e4", "THREAT"]],
                    "highlights": [["f6", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "d2d4",
                    "move_san": "d4",
                    "headline": "2. d4! — A 1-Point Pawn Bullies a 3-Point Bishop",
                    "body": (
                        "White thrusts d4, attacking Black's e5 pawn AND Black's 3-point Bishop on c5 at the exact same time! "
                        "Because 1 < 3, Black's Bishop cannot stand there and get captured."
                    ),
                    "arrows": [
                        ["d2", "d4", "BEST_MOVE"],
                        ["d4", "c5", "THREAT"],
                        ["d4", "e5", "THREAT"],
                    ],
                    "highlights": [["d4", "KEY_SQUARE"], ["c5", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "e5d4",
                    "move_san": "exd4",
                    "headline": "2... exd4 — Equal Pawn Swap (1 for 1)",
                    "body": (
                        "Black trades 1 point for 1 point on d4 — completely fair. Now White recaptures with the c3 pawn."
                    ),
                    "arrows": [["e5", "d4", "CANDIDATE"]],
                    "highlights": [["d4", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "c3d4",
                    "move_san": "cxd4",
                    "headline": "3. cxd4 — Respect the Price Tag!",
                    "body": (
                        "Once again, White's 1-point pawn points straight at Black's 3-point Bishop on c5! "
                        "Black MUST retreat the Bishop (like Bb4+ or Bb6). Trying to capture d4 with the Bishop would "
                        "trade 3 points for 1 point — a bad trade that hands White a winning edge."
                    ),
                    "arrows": [["c3", "d4", "BEST_MOVE"], ["d4", "c5", "THREAT"]],
                    "highlights": [["d4", "KEY_SQUARE"], ["c5", "WEAK_TARGET"]],
                    "what_ifs": [
                        {
                            "label": "What if Black takes 3... Bxd4??",
                            "from_prev": False,
                            "moves_uci": ["c5d4", "f3d4", "c6d4", "d1d4"],
                            "commentary": (
                                "Bad trade math! Black gave up a 3-point Bishop + 3-point Knight (6 pts) for a 1-point pawn "
                                "+ 3-point Knight (4 pts) — losing 2 full points AND leaving White's Queen dominating the center!"
                            ),
                            "arrows": [["d1", "d4", "BEST_MOVE"]],
                            "highlights": [["d4", "KEY_SQUARE"]],
                        }
                    ],
                },
            ],
            "contrast": {
                "fen": "4k3/ppp2ppp/3p4/4n3/8/2N5/PPP2PPP/4R1K1 w - - 0 1",
                "bad_move_uci": "e1e5",
                "bad_move_san": "Rxe5??",
                "bad_refutation_uci": ["d6e5"],
                "bad_explanation": (
                    "Rxe5?? trades your 5-point Rook for a 3-point Knight after 1... dxe5! You just lost the Exchange (-2 points) "
                    "when you had a way to win that Knight for FREE!"
                ),
                "good_move_uci": "f2f4",
                "good_move_san": "f4!",
                "good_explanation": (
                    "1. f4! attacks the pinned 3-point Knight with a humble 1-point pawn! Because the Knight is pinned to Black's "
                    "King on e8 by Re1, it cannot move — you win 3 points for nothing!"
                ),
                "why_question": "Why is trading your Rook (5) for an opponent's Knight (3) almost always a bad deal?",
                "why_options": [
                    "You lose 2 points of material ('losing the Exchange'), giving your opponent a much stronger endgame piece.",
                    "Knights are worth 5 points and Rooks are worth 3 points.",
                    "You are not allowed to trade Rooks until the Queen is off the board.",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "Exactly! Giving up a 5-point Rook for a 3-point Knight or Bishop puts you down 'the Exchange' (-2 points)."
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: Win the Exchange (Trade 3 for 5!)",
                    "fen": "4k3/ppp2ppp/5r2/3N4/8/8/PPP2PPP/4K3 w - - 0 1",
                    "prompt": "Your 3-point Knight can win either a 1-point pawn on c7 OR a 5-point Rook on f6. Do the math and win the Exchange!",
                    "solution_uci": ["d5f6"],
                    "refutations": {
                        "d5c7": "Nxc7+ only wins a 1-point pawn and lets Black's 5-point Rook escape! Grab the Rook with Nxf6+!",
                    },
                    "success_body": "Sweet +2 Exchange! Trading a 3-point Knight for a 5-point Rook is a bargain you take every single day.",
                    "arrows": [["d5", "f6", "BEST_MOVE"]],
                    "highlights": [["f6", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 2: Always Take the Bigger Prize (9 > 5!)",
                    "fen": "4k3/ppp2ppp/8/2q3r1/8/4B3/PPP2PPP/4K3 w - - 0 1",
                    "prompt": "Your Bishop attacks BOTH a 5-point Rook on g5 and a 9-point Queen on c5. Grab the bigger prize!",
                    "solution_uci": ["e3c5"],
                    "refutations": {
                        "e3g5": "Bxg5 wins a 5-point Rook — nice, except there's a FREE 9-point Queen sitting on c5!",
                    },
                    "success_body": "9 beats 5! Before you snap off the first free piece you see, always check if a bigger prize is hanging too.",
                    "arrows": [["e3", "c5", "BEST_MOVE"]],
                    "highlights": [["c5", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 3: Capture With the Cheaper Piece to Keep the Rook!",
                    "fen": "4k3/ppp2ppp/3p4/4r3/8/5N2/PPP2PPP/4R1K1 w - - 0 1",
                    "prompt": "Black's 5-point Rook on e5 is attacked by your Knight (3) and Rook (5). Take with the CHEAPER piece first so you finish up a Rook instead of a Knight!",
                    "solution_uci": ["f3e5", "d6e5", "e1e5"],
                    "refutations": {
                        "e1e5": "Taking with your 5-point Rook first trades Rook for Rook (keeping a 3-point Knight), whereas Nxe5! first leaves you with a 5-point Rook!",
                    },
                    "success_body": "Brilliant arithmetic! Starting with Nxe5! traded your 3-point Knight for Black's 5-point Rook — leaving you with a dominant 5-point Rook on e5!",
                    "arrows": [["f3", "e5", "BEST_MOVE"], ["e1", "e5", "CANDIDATE"]],
                    "highlights": [["e5", "KEY_SQUARE"]],
                },
            ],
            "sparring": {
                "fen": "r1bqk2r/ppp2ppp/2n2n2/3pp3/1bB1P3/2NP1N2/PPP2PPP/R1BQK2R w KQkq - 0 5",
                "goal": "Make smart trades using the 1-3-3-5-9 value scale and win a clear material advantage.",
                "coach_plan_hint": "Keep your pieces worth more than what attacks them, trade favorably, and pounce on any blundered piece.",
                "bot_elo": 500,
                "objective_type": "WIN_ADVANTAGE",
                "min_user_moves": 5,
                "target_cp": 180,
            },
            "triggers": [
                "Before making a trade -> Compare values (P=1, N=3, B=3, R=5, Q=9) -> Never trade down unless you force Checkmate.",
                "When attacking a target with multiple pieces -> Capture with your CHEAPEST piece first -> Keep your heavier artillery on the board.",
                "When a 1-point pawn attacks your 3-point piece -> Move or counterattack immediately -> Don't let pawns bully away your advantage.",
            ],
        },
    },

    # =========================================================================
    # t0_08: Checkmate in One: Everyday Mating Vision
    # =========================================================================
    {
        "id": "t0_08",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 8,
        "title": "Checkmate in One: Everyday Mating Vision",
        "subtitle": "Train your eyes to spot Kiss of Death, Back-Rank, and Corner Mates instantly",
        "keycap_move": "Qxh7#",
        "estimated_minutes": 12,
        "xp_reward": 40,
        "elo_band": "0–600",
        "motif_tags": ["mateIn1", "mateIn2", "kingsideAttack"],
        "masterclass": {
            "start_fen": "r1bq1rk1/ppp2ppp/2n5/3pQ3/3P4/3B1N2/PPP2PPP/R1B2RK1 w - - 0 8",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "The #1 Mating Pattern: Queen + Helper = Kiss of Death",
                    "body": (
                        "Look at Black's castled King on g8. Notice something missing? Usually Black has a Knight on f6 "
                        "defending the h7 square — but right now h7 is ONLY guarded by the Black King! "
                        "Whenever a Bishop or Knight aims at a square right next to the enemy King, bring your Queen in for the 'Kiss of Death'."
                    ),
                    "arrows": [["d3", "h7", "THREAT"], ["e5", "h5", "CANDIDATE"]],
                    "highlights": [["h7", "WEAK_TARGET"], ["g8", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "e5h5",
                    "move_san": "Qh5",
                    "headline": "1. Qh5! — Threatening Checkmate in One (Qxh7#)",
                    "body": (
                        "Boom! White's Queen swings over to h5 to join the d3-Bishop in aiming straight at h7. "
                        "If Black plays a sleepy developing move and misses the threat, Qxh7# ends the game on the spot!"
                    ),
                    "arrows": [
                        ["e5", "h5", "BEST_MOVE"],
                        ["h5", "h7", "THREAT"],
                        ["d3", "h7", "THREAT"],
                    ],
                    "highlights": [["h7", "WEAK_TARGET"]],
                    "what_ifs": [
                        {
                            "label": "What if Black misses it (1... a6??)?",
                            "from_prev": False,
                            "moves_uci": ["a7a6", "h5h7"],
                            "commentary": (
                                "Qxh7# — The Kiss of Death! The Queen kisses the King right on the nose, taking away every "
                                "escape square (g8, f8, g7, h8), while the d3-Bishop protects her from afar!"
                            ),
                            "arrows": [["h5", "h7", "BEST_MOVE"]],
                            "highlights": [["h7", "KEY_SQUARE"], ["g8", "WEAK_TARGET"]],
                        }
                    ],
                },
                {
                    "move_uci": "g7g6",
                    "move_san": "g6",
                    "headline": "1... g6 — Blocking the Diagonal Leaves Dark-Square Holes",
                    "body": (
                        "Black sees Qxh7# just in time and pushes g6 to slam the door on our d3-Bishop. "
                        "Great defense? Not quite! Pushing g6 weakens the dark squares f6, g7, and h7 permanently."
                    ),
                    "arrows": [["g7", "g6", "CANDIDATE"]],
                    "highlights": [["f6", "WEAK_TARGET"], ["h6", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "h5h6",
                    "move_san": "Qh6",
                    "headline": "2. Qh6 — Invading the Weak Dark Squares",
                    "body": (
                        "White's Queen sneaks right onto h6! Remember: checkmate is a team sport. "
                        "The Queen alone cannot mate on g7 or h7 while the King guards them — she just needs ONE helper!"
                    ),
                    "arrows": [["h5", "h6", "BEST_MOVE"], ["f3", "g5", "CANDIDATE"]],
                    "highlights": [["h6", "KEY_SQUARE"], ["h7", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "c8e6",
                    "move_san": "Be6",
                    "headline": "2... Be6 — Black Forgets About Our Knight!",
                    "body": (
                        "Black casually develops a Bishop on the far side of the board, forgetting that White's Knight "
                        "on f3 is one jump away from joining the mating attack."
                    ),
                    "arrows": [["c8", "e6", "MISTAKE"]],
                    "highlights": [["g5", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "f3g5",
                    "move_san": "Ng5!",
                    "headline": "3. Ng5! — New Helper, Unstoppable Mate!",
                    "body": (
                        "Now the Knight on g5 teams up with Qh6 to threaten Qxh7# all over again! "
                        "Notice the pattern: Queen + Bishop, Queen + Knight, or Rook + Knight — train your eyes to look "
                        "for TWO attackers aiming at one square beside the enemy King."
                    ),
                    "arrows": [
                        ["f3", "g5", "BEST_MOVE"],
                        ["g5", "h7", "THREAT"],
                        ["h6", "h7", "THREAT"],
                    ],
                    "highlights": [["g5", "KEY_SQUARE"], ["h7", "WEAK_TARGET"]],
                    "what_ifs": [
                        {
                            "label": "See Black try 3... Re8 to run away!",
                            "from_prev": False,
                            "moves_uci": ["f8e8", "h6h7", "g8f8", "h7f7"],
                            "commentary": (
                                "Even if Black clears f8 with Re8, White plays Qxh7+ Kf8 and Qxf7# — the Knight on g5 "
                                "guards f7 too! Another instant Kiss of Death!"
                            ),
                            "arrows": [["h7", "f7", "BEST_MOVE"]],
                            "highlights": [["f7", "KEY_SQUARE"]],
                        }
                    ],
                },
            ],
            "contrast": {
                "fen": "r4rk1/pp3ppp/2n5/7Q/8/3B4/PPP2PPP/R5K1 w - - 0 1",
                "bad_move_uci": "d3h7",
                "bad_move_san": "Bxh7+?",
                "bad_refutation_uci": ["g8h8"],
                "bad_explanation": (
                    "So many beginners click Bxh7+ out of habit because they are scared to move the Queen next to the King! "
                    "After 1... Kh8, Black escapes checkmate and keeps fighting."
                ),
                "good_move_uci": "h5h7",
                "good_move_san": "Qxh7#",
                "good_explanation": (
                    "Qxh7# is INSTANT CHECKMATE! Your Bishop guards the Queen from d3, and the Queen covers every single "
                    "square around the Black King!"
                ),
                "why_question": "Why is Qxh7# checkmate, while Bxh7+ lets Black's King escape?",
                "why_options": [
                    "The Queen covers ALL adjacent squares (including h8 and g7) while the Bishop guards her; a Bishop alone leaves h8 open.",
                    "A Bishop is not legally allowed to deliver checkmate on the h-file.",
                    "Black's Rook on f8 can capture the Bishop on h7.",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "Exactly! For the Kiss of Death, always put the QUEEN right next to the enemy King and let the minor piece guard her from behind."
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: Queen + Knight Kiss of Death",
                    "fen": "5rk1/5ppp/8/6NQ/8/8/5PPP/6K1 w - - 0 1",
                    "prompt": "Your Knight on g5 is the perfect bodyguard for h7. Deliver Checkmate in 1!",
                    "solution_uci": ["h5h7"],
                    "refutations": {
                        "g5h7": "Nxh7 only wins a pawn — use the Knight as the bodyguard and deliver the Kiss of Death with the Queen (Qxh7#)!",
                    },
                    "success_body": "Checkmate! Remember: Helper guards from afar, Queen delivers the Kiss of Death up close.",
                    "arrows": [["h5", "h7", "BEST_MOVE"], ["g5", "h7", "CANDIDATE"]],
                    "highlights": [["h7", "KEY_SQUARE"]],
                },
                {
                    "title": "Drill 2: The Arabian Corner Mate (Rook + Knight)",
                    "fen": "7k/8/5N2/8/8/8/7P/6RK w - - 0 1",
                    "prompt": "Your Knight on f6 guards g8 AND blocks the King's escape to h7! Deliver Checkmate in 1 with your Rook.",
                    "solution_uci": ["g1g8"],
                    "refutations": {
                        "g1g7": "Rg7 is STALEMATE! Give check right on g8 where your Knight protects the Rook!",
                    },
                    "success_body": "Arabian Mate! One of the oldest mating patterns in chess — a Rook + Knight team up to seal the corner completely.",
                    "arrows": [["g1", "g8", "BEST_MOVE"], ["f6", "g8", "CANDIDATE"]],
                    "highlights": [["g8", "KEY_SQUARE"], ["h8", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 3: Two-Move Kiss of Death on g8!",
                    "fen": "6k1/pp3ppp/8/2b5/2B5/5Q2/5PPP/6K1 w - - 0 1",
                    "prompt": "Watch the a2–g8 diagonal! Smash f7 with your Queen (supported by Bc4), then deliver the Kiss of Death on g8!",
                    "solution_uci": ["f3f7", "g8h8", "f7g8"],
                    "refutations": {
                        "c4f7": "Bxf7+ lets Black slide to h8 without mate on the next move — lead with the Queen (Qxf7+)!",
                    },
                    "success_body": "Flawless 2-move mate! Notice that Qf8+? would have been captured by Black's Bishop on c5, so Qg8# was the exact killer blow!",
                    "arrows": [["f3", "f7", "BEST_MOVE"], ["f7", "g8", "CANDIDATE"]],
                    "highlights": [["f7", "KEY_SQUARE"], ["g8", "KEY_SQUARE"]],
                },
            ],
            "sparring": {
                "fen": "r1bq1rk1/ppp2ppp/2n5/3p4/3P4/3B1N2/PPP2PPP/R1BQ1RK1 w - - 0 8",
                "goal": "Build a kingside mating attack using your Bishop, Queen, and Knight without hanging pieces.",
                "coach_plan_hint": "Bring Qh5 or Ng5 to aim at h7, and always watch for Mate-in-1 patterns before making a quiet move!",
                "bot_elo": 500,
                "objective_type": "WIN_ADVANTAGE",
                "min_user_moves": 5,
                "target_cp": 200,
            },
            "triggers": [
                "Before every move -> Scan all checks right next to the enemy King -> Spot any guarded Kiss of Death (Queen + Helper).",
                "When you have Queen + Bishop aimed at the same square -> Put the QUEEN on the mating square, not the Bishop -> Queen covers all escape squares.",
                "When the enemy King is stuck behind unmoved pawns -> Check the back rank -> One open Rook check can end the game instantly.",
            ],
        },
    },

    # =========================================================================
    # t0_09: Basic Mating Techniques: Ladder Mate & Queen Box
    # =========================================================================
    {
        "id": "t0_09",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 9,
        "title": "Basic Mating Techniques: Ladder Mate & Queen Box",
        "subtitle": "Convert your extra Rooks or Queen into effortless, zero-stress checkmate",
        "keycap_move": "Ra8#",
        "estimated_minutes": 12,
        "xp_reward": 40,
        "elo_band": "0–600",
        "motif_tags": ["rookEndgame", "queenEndgame", "mateIn2"],
        "masterclass": {
            "start_fen": "8/8/8/4k3/8/8/1R6/R5K1 w - - 0 1",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "The Two-Rook Ladder (Lawnmower) Method",
                    "body": (
                        "You have two Rooks against a lone King — an easy win if you have a system, or a 40-move circus if you chase "
                        "the King randomly! The secret is the Ladder Method: one Rook builds an invisible FENCE so the King cannot "
                        "come forward, and the other Rook leaps one rank higher to PUSH the King backward."
                    ),
                    "arrows": [["a1", "a4", "CANDIDATE"], ["b2", "b5", "CANDIDATE"]],
                    "highlights": [["e5", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "a1a4",
                    "move_san": "Ra4",
                    "headline": "1. Ra4 — Build the Fence First!",
                    "body": (
                        "Notice we didn't even give check yet! Ra4 builds an electric fence across the entire 4th rank. "
                        "Black's King is now trapped in the northern half of the board forever."
                    ),
                    "arrows": [["a1", "a4", "BEST_MOVE"], ["a4", "h4", "STRATEGIC_ZONE" if False else "CANDIDATE"]],
                    "highlights": [["a4", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "e5d5",
                    "move_san": "Kd5",
                    "headline": "1... Kd5 — Black Hunts Our Rooks",
                    "body": (
                        "Black's only defense is to march toward our Rooks and try to attack them. "
                        "No problem at all — our second Rook is ready to climb the ladder!"
                    ),
                    "arrows": [["e5", "d5", "CANDIDATE"]],
                    "highlights": [["d5", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "b2b5",
                    "move_san": "Rb5+",
                    "headline": "2. Rb5+ — Alternate Rooks Like Climbing Stairs!",
                    "body": (
                        "Now the b-Rook leaps PAST the 4th-rank fence onto the 5th rank with check! "
                        "Because Ra4 blocks the entire 4th rank, Black's King is forced backward onto the 6th rank."
                    ),
                    "arrows": [["b2", "b5", "BEST_MOVE"], ["b5", "d5", "THREAT"]],
                    "highlights": [["b5", "KEY_SQUARE"]],
                    "what_ifs": [
                        {
                            "label": "What if 2. Ra5+? (Wrong Rook!)",
                            "from_prev": True,
                            "moves_uci": ["a4a5", "d5d4"],
                            "commentary": (
                                "If you push with the SAME Rook (Ra5+), you just took down your own 4th-rank fence! "
                                "Black happily steps forward to d4 and escapes back to the center."
                            ),
                            "arrows": [["a4", "a5", "MISTAKE"], ["d5", "d4", "THREAT"]],
                            "highlights": [["d4", "WEAK_TARGET"]],
                        }
                    ],
                },
                {
                    "move_uci": "d5c6",
                    "move_san": "Kc6",
                    "headline": "2... Kc6 — What When the King Attacks Your Rook?",
                    "body": (
                        "Aha! Black's King steps up AND threatens to capture our Rook on b5! "
                        "This is the #1 place beginners blunder a Rook. What is the Grandmaster fix? "
                        "Simply slide the attacked Rook ALL the way to the opposite edge of the board — on the SAME rank!"
                    ),
                    "arrows": [["d5", "c6", "CANDIDATE"], ["c6", "b5", "THREAT"]],
                    "highlights": [["b5", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "b5h5",
                    "move_san": "Rh5!",
                    "headline": "3. Rh5! — Safe on the Far Side, Fence Still Intact!",
                    "body": (
                        "Genius! Sliding from b5 to h5 keeps the 5th-rank fence completely sealed while moving your Rook "
                        "miles away from Black's King. From here, you simply keep climbing: Ra6+, Rh7+, Ra8#!"
                    ),
                    "arrows": [["b5", "h5", "BEST_MOVE"]],
                    "highlights": [["h5", "KEY_SQUARE"]],
                    "what_ifs": [
                        {
                            "label": "Watch the Ladder finish in Checkmate!",
                            "from_prev": False,
                            "moves_uci": ["c6d6", "a4a6", "d6c7", "h5h7", "c7b8", "a6a8"],
                            "commentary": (
                                "Ra6+, Rh7+, Ra8# — alternating Rooks rank by rank pushes the King off the edge of the board for effortless checkmate!"
                            ),
                            "arrows": [["a6", "a8", "BEST_MOVE"]],
                            "highlights": [["a8", "KEY_SQUARE"], ["b8", "WEAK_TARGET"]],
                        }
                    ],
                },
            ],
            "contrast": {
                "fen": "8/8/2k5/1R6/R7/8/8/6K1 w - - 0 1",
                "bad_move_uci": "a4a6",
                "bad_move_san": "Ra6+??",
                "bad_refutation_uci": ["c6b5"],
                "bad_explanation": (
                    "Tunnel vision! You were so excited to climb the ladder with Ra6+ that you didn't notice Black's King "
                    "on c6 was attacking your b5 Rook! 1... Kxb5 snaps it off for free."
                ),
                "good_move_uci": "b5h5",
                "good_move_san": "Rh5!",
                "good_explanation": (
                    "1. Rh5! slides your attacked Rook to the far side of the board along the exact same 5th rank — "
                    "keeping Black's King trapped while saving your Rook!"
                ),
                "why_question": "In a Two-Rook Ladder Mate, what should you do the instant the enemy King gets close enough to attack one of your Rooks?",
                "why_options": [
                    "Slide the attacked Rook all the way to the opposite side of the board along that same rank.",
                    "Give check with your other Rook and let the King capture the first one.",
                    "Retreat both Rooks all the way back to the 1st rank.",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "Yes! Sliding to the far edge along the same rank keeps your barrier unbroken and leaves the enemy King miles behind."
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: Finish the Ladder Mate in 2!",
                    "fen": "8/3k4/R7/7R/8/8/8/6K1 w - - 0 1",
                    "prompt": "Your a6-Rook holds the 6th-rank fence! Alternate Rooks to climb the final two steps: Rh7+ followed by Ra8#!",
                    "solution_uci": ["h5h7", "d7c8", "a6a8"],
                    "refutations": {
                        "a6a7": "Ra7+ lifts your 6th-rank fence and lets Black's King step forward! Use the OTHER Rook (Rh7+)!",
                    },
                    "success_body": "Lawnmower perfection! Rh7+ pushed Black onto the 8th rank, and Ra8# closed the coffin.",
                    "arrows": [["h5", "h7", "BEST_MOVE"], ["a6", "a8", "CANDIDATE"]],
                    "highlights": [["h7", "KEY_SQUARE"], ["a8", "KEY_SQUARE"]],
                },
                {
                    "title": "Drill 2: Queen Box Checkmate in 1!",
                    "fen": "6k1/8/6K1/8/1Q6/8/8/8 w - - 0 1",
                    "prompt": "Your King on g6 has already trapped Black's King on the 8th rank! Swing your Queen up to the 8th rank for instant Checkmate.",
                    "solution_uci": ["b4b8"],
                    "refutations": {
                        "b4f4": "Qf4+ lets Black escape to h8! Slide straight up the b-file to b8 for Checkmate!",
                        "b4e7": "Qe7 isn't check — finish the game on the spot with Qb8#!",
                    },
                    "success_body": "Checkmate! Whenever your King faces the enemy King on the edge of the board (Opposition!), any safe Queen or Rook check on the back rank is instant mate.",
                    "arrows": [["b4", "b8", "BEST_MOVE"]],
                    "highlights": [["b8", "KEY_SQUARE"], ["g8", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 3: Queen + King Edge Finish in 2!",
                    "fen": "7k/8/5K2/8/1Q6/8/8/8 w - - 0 1",
                    "prompt": "Black's King is pinned to the corner! Force Black to h7 with Qf8+, then deliver the supported Kiss of Death on g7!",
                    "solution_uci": ["b4f8", "h8h7", "f8g7"],
                    "refutations": {
                        "b4b8": "Qb8+ Kh7 doesn't mate on the next move — try Qf8+ so your Queen teams up with Kf6 on g7!",
                    },
                    "success_body": "Smooth as silk! Qf8+ forced Kh7, and Qg7# (guarded by Kf6) ended the game with zero risk of stalemate.",
                    "arrows": [["b4", "f8", "BEST_MOVE"], ["f8", "g7", "CANDIDATE"]],
                    "highlights": [["f8", "KEY_SQUARE"], ["g7", "KEY_SQUARE"]],
                },
            ],
            "sparring": {
                "fen": "8/8/8/3k4/8/8/1R6/R5K1 w - - 0 1",
                "goal": "Execute the Two-Rook Ladder Mate cleanly against the bot!",
                "coach_plan_hint": "Cut the King off on a rank, alternate Rooks step by step, and slide to the far edge if the King attacks a Rook.",
                "bot_elo": 550,
                "objective_type": "CHECKMATE",
                "min_user_moves": 4,
                "target_cp": 900,
            },
            "triggers": [
                "When checkmating with two Rooks -> Use one Rook as the fence and the other as the pusher -> Alternate Rooks rank-by-rank.",
                "When the enemy King attacks your Ladder Rook -> Slide it to the opposite edge on the SAME rank -> Never drop the barrier.",
                "When checkmating with Queen + King -> Shrink the box to the edge, then march your King in -> Always leave one legal square until the final mating blow.",
            ],
        },
    },

    # =========================================================================
    # t0_10: First Game Survival Blueprint
    # =========================================================================
    {
        "id": "t0_10",
        "tier": 0,
        "pillar": "Tier 0 · Absolute Zero",
        "order_index": 10,
        "title": "First Game Survival Blueprint",
        "subtitle": "Combine every Tier 0 skill into a calm, blunder-free game plan from move 1 to checkmate",
        "keycap_move": "d3",
        "estimated_minutes": 14,
        "xp_reward": 60,
        "elo_band": "0–600",
        "motif_tags": ["opening", "castling", "mateIn2"],
        "masterclass": {
            "start_fen": "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
            "frames": [
                {
                    "move_uci": None,
                    "move_san": "",
                    "headline": "Your 5-Step Survival Blueprint for Every Game",
                    "body": (
                        "You now know how every piece moves, how to count attackers, how to survive checks (CPR), "
                        "how to castle, and how to deliver checkmate! Let's stitch all of Tier 0 into one rock-solid "
                        "opening-to-checkmate blueprint you can play in your very next game."
                    ),
                    "arrows": [["e2", "e4", "CANDIDATE"], ["g1", "f3", "CANDIDATE"]],
                    "highlights": [["e4", "STRATEGIC_ZONE"], ["d4", "STRATEGIC_ZONE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "e2e4",
                    "move_san": "e4",
                    "headline": "Step 1: Claim the Center (1. e4)",
                    "body": (
                        "Start every game by putting a pawn in the center (1. e4 or 1. d4). This immediately frees your "
                        "Queen and Bishop and stakes a claim on the four central squares."
                    ),
                    "arrows": [["e2", "e4", "BEST_MOVE"]],
                    "highlights": [["e4", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "e7e5",
                    "move_san": "e5",
                    "headline": "Read Your Opponent's Move Every Turn",
                    "body": (
                        "Black mirrors with 1... e5. Make it a lifetime habit: every time your opponent moves, ask "
                        "'What is their last move attacking?' Here e5 controls d4 and f4 — nothing of ours is in danger yet."
                    ),
                    "arrows": [["e7", "e5", "CANDIDATE"]],
                    "highlights": [["e5", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "g1f3",
                    "move_san": "Nf3",
                    "headline": "Step 2: Develop Knights & Bishops Toward the Middle",
                    "body": (
                        "2. Nf3 brings your Knight off the back rank toward the center AND attacks e5 — forcing Black to respond! "
                        "Notice we haven't touched our Queen or edge pawns at all."
                    ),
                    "arrows": [["g1", "f3", "BEST_MOVE"], ["f3", "e5", "THREAT"]],
                    "highlights": [["f3", "KEY_SQUARE"], ["e5", "WEAK_TARGET"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "b8c6",
                    "move_san": "Nc6",
                    "headline": "2... Nc6 — Black Counts and Defends",
                    "body": (
                        "Black correctly defends e5 (1 attacker vs. 1 defender). Because we know our counting math, "
                        "we do NOT play Nxe5?? — instead we bring out another piece!"
                    ),
                    "arrows": [["b8", "c6", "BEST_MOVE"]],
                    "highlights": [["c6", "KEY_SQUARE"]],
                    "what_ifs": [],
                },
                {
                    "move_uci": "f1c4",
                    "move_san": "Bc4",
                    "headline": "Step 3: Aim the Bishop & Clear the Path to Castle",
                    "body": (
                        "3. Bc4 develops our light-squared Bishop to an active diagonal aimed at f7 AND empties the last "
                        "square between our King and h1-Rook so we can castle next turn!"
                    ),
                    "arrows": [["f1", "c4", "BEST_MOVE"], ["e1", "g1", "CANDIDATE"]],
                    "highlights": [["c4", "KEY_SQUARE"], ["g1", "STRATEGIC_ZONE"]],
                    "what_ifs": [
                        {
                            "label": "Complete Blueprint: 3... Bc5 4. O-O Nf6 5. d3!",
                            "from_prev": False,
                            "moves_uci": ["f8c5", "e1g1", "g8f6", "d2d3"],
                            "commentary": (
                                "Look at this dream setup after 4. O-O and 5. d3: King safely castled, e4 pawn solidly guarded "
                                "against Black's Nf6, c1-Bishop ready to join the game, and zero hanging pieces. "
                                "Play like this and you will cruise straight past 600 Elo!"
                            ),
                            "arrows": [["d2", "d3", "BEST_MOVE"], ["d3", "e4", "CANDIDATE"]],
                            "highlights": [["g1", "KEY_SQUARE"], ["e4", "KEY_SQUARE"]],
                        }
                    ],
                },
            ],
            "contrast": {
                "fen": "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/5N2/PPPP1PPP/RNBQ1RK1 w kq - 6 5",
                "bad_move_uci": "a2a3",
                "bad_move_san": "a3?",
                "bad_refutation_uci": ["f6e4"],
                "bad_explanation": (
                    "You forgot to ask 'What did my opponent's last move (4... Nf6) attack?'! "
                    "Playing a sleepy edge move like a3 lets Black snap off your center pawn on e4 for free!"
                ),
                "good_move_uci": "d2d3",
                "good_move_san": "d3!",
                "good_explanation": (
                    "5. d3! spots Black's threat on e4, guards it solidly with a pawn, AND opens the diagonal for your "
                    "c1-Bishop so the rest of your army can enter the battle!"
                ),
                "why_question": "Every single time your opponent makes a move, what is the FIRST question you should ask yourself?",
                "why_options": [
                    "What is my opponent's move attacking or threatening right now?",
                    "How fast can I bring my Queen to h5?",
                    "Which edge pawn can I push next?",
                ],
                "correct_option_index": 0,
                "why_correct_feedback": (
                    "YES! Simply asking 'What did they just attack?' before making your own move cuts beginner blunders in half overnight."
                ),
            },
            "drills": [
                {
                    "title": "Drill 1: Survival Opening Priority — Castle!",
                    "fen": "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/3P1N2/PPP2PPP/RNBQK2R w KQkq - 0 5",
                    "prompt": "Your center is solid and your pieces are out. Complete Step 3 of the Survival Blueprint by castling Kingside!",
                    "solution_uci": ["e1g1"],
                    "refutations": {
                        "h2h3": "Don't waste time on edge pawns while your King is still stuck in the center — castle with O-O!",
                    },
                    "success_body": "Safe King, active Rook, rock-solid center! That is Tier 0 mastery in one move.",
                    "arrows": [["e1", "g1", "BEST_MOVE"]],
                    "highlights": [["g1", "KEY_SQUARE"]],
                },
                {
                    "title": "Drill 2: Count 3 vs. 1 and Win Material!",
                    "fen": "r1b1k2r/ppp1qppp/2n2n2/2bpp3/2B1P3/2NP1N2/PPP2PPP/R1BQ1RK1 w kq - 0 6",
                    "prompt": "Black pushed d5 into a storm! Count d5: White attacks it 3 times (e4, Nc3, Bc4) vs. Black's 1 defender (Nf6). Lead with your cheapest piece (exd5) and win a piece!",
                    "solution_uci": ["e4d5", "f6d5", "c3d5"],
                    "refutations": {
                        "c4d5": "Bxd5 works too, but ALWAYS capture with your CHEAPEST piece first (exd5!) to win maximum material cleanly!",
                    },
                    "success_body": "Clinical! exd5 followed by Nxd5 wins a full piece AND hits Black's Queen on e7 with tempo!",
                    "arrows": [["e4", "d5", "BEST_MOVE"], ["c3", "d5", "CANDIDATE"]],
                    "highlights": [["d5", "KEY_SQUARE"], ["e7", "WEAK_TARGET"]],
                },
                {
                    "title": "Drill 3: Tier 0 Graduation Checkmate in 2!",
                    "fen": "4rk2/ppp2p1p/8/7Q/8/8/PPP2PPP/4R1K1 w - - 0 1",
                    "prompt": "Put everything together! Check Black's King on h6 to force it onto the back rank, then deliver Checkmate on e8!",
                    "solution_uci": ["h5h6", "f8g8", "e1e8"],
                    "refutations": {
                        "e1e8": "Rxe8+?? loses your Rook to Kxe8! Force the King into the corner with Qh6+ first!",
                    },
                    "success_body": "CHECKMATE! Congratulations — you have mastered the complete Tier 0 Foundation Blueprint. Welcome to Tier 1!",
                    "arrows": [["h5", "h6", "BEST_MOVE"], ["e1", "e8", "CANDIDATE"]],
                    "highlights": [["h6", "KEY_SQUARE"], ["e8", "KEY_SQUARE"]],
                },
            ],
            "sparring": {
                "fen": "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1",
                "goal": "Play a full opening into the middlegame using your Survival Blueprint: center, develop, castle, count attackers, and punish mistakes!",
                "coach_plan_hint": "1. e4, Nf3, Bc4, O-O, d3 — then ask 'What is undefended?' on every turn.",
                "bot_elo": 550,
                "objective_type": "WIN_ADVANTAGE",
                "min_user_moves": 6,
                "target_cp": 180,
            },
            "triggers": [
                "On moves 1–5 -> Center pawn, Knights & Bishops out, Castle early -> Build a fortress before starting an attack.",
                "After every opponent move -> Ask 'What is this attacking?' -> Defend or counterattack before chasing your own dream.",
                "Before moving any piece -> Check 'Is the square I'm landing on safe?' -> Zero one-move blunders wins 90% of games under 600 Elo!",
            ],
        },
    },
]
