#!/usr/bin/env python3
"""Build a candidate in the cache. Publish atomically only after independent verification."""
import chess
from pathlib import Path
from academy_v2.edition import edition
from academy_v2.instruction import check_answers,repair_replies
from academy_v2.chapter_review import chapters_review
from academy_v2.courses import GUIDES
from academy_v2.vision import VISION, validate, routes
import csv
import json
import os
import re
import sqlite3
import sys
from collections import defaultdict

ROOT = str(Path(__file__).resolve().parents[1])
SCRIPTS_DIR = os.path.join(ROOT, "scripts")
if SCRIPTS_DIR not in sys.path:
    sys.path.insert(0, SCRIPTS_DIR)


from academy_v2.verify_content import (
    StockfishVerifier,
    verify_exam_item,
    verify_masterclass,
    verify_opening_chapter,
)
from academy_v2.tier0_foundations import LESSONS as TIER0_LESSONS
from academy_v2.tier1_blunder_tactics import LESSONS as TIER1_LESSONS
from academy_v2.tier2_calculation import LESSONS as TIER2_LESSONS
from academy_v2.tier3_imbalances import LESSONS as TIER3_LESSONS
from academy_v2.tier4_prophylaxis import LESSONS as TIER4_LESSONS
from academy_v2.tier5_endgames import LESSONS as TIER5_LESSONS
from academy_v2.openings_white import OPENING_CHAPTERS as WHITE_CHAPTERS
from academy_v2.openings_black import OPENING_CHAPTERS as BLACK_CHAPTERS
from academy_v2.diagnostics_and_exams import (
    PLACEMENT_QUESTIONS,
    TIER_EXAMS,
    WOODPECKER_SETS,
)

CACHE = os.path.join(ROOT, ".assets-cache")
DATA = Path(ROOT)/"scripts/data"
OUT_DB = os.path.join(CACHE, "candidate.db")

os.makedirs(os.path.dirname(OUT_DB), exist_ok=True)
if os.path.exists(OUT_DB):
    os.remove(OUT_DB)

conn = sqlite3.connect(OUT_DB)
cur = conn.cursor()

cur.executescript("""
PRAGMA user_version = 5;
CREATE TABLE vision(id TEXT PRIMARY KEY, payload_json TEXT NOT NULL);
CREATE TABLE knight_routes(id INTEGER PRIMARY KEY, payload_json TEXT NOT NULL);
PRAGMA journal_mode = OFF;
PRAGMA synchronous = OFF;

CREATE TABLE eco_openings (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    eco TEXT NOT NULL,
    name TEXT NOT NULL,
    pgn TEXT NOT NULL,
    side TEXT NOT NULL,
    ply_count INTEGER NOT NULL,
    master_games INTEGER NOT NULL,
    white_win_pct INTEGER NOT NULL,
    draw_pct INTEGER NOT NULL,
    black_win_pct INTEGER NOT NULL,
    popularity_rank INTEGER NOT NULL
);
CREATE INDEX idx_eco_code ON eco_openings(eco);
CREATE INDEX idx_eco_name ON eco_openings(name);
CREATE INDEX idx_eco_pgn ON eco_openings(pgn);

CREATE TABLE opening_stats (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    line_prefix TEXT NOT NULL,
    move_san TEXT NOT NULL,
    games INTEGER NOT NULL,
    white_win_pct INTEGER NOT NULL,
    draw_pct INTEGER NOT NULL,
    black_win_pct INTEGER NOT NULL,
    probability_pct REAL NOT NULL
);
CREATE INDEX idx_stats_prefix ON opening_stats(line_prefix);

CREATE TABLE opening_courses (
    id TEXT PRIMARY KEY,
    eco TEXT NOT NULL,
    title TEXT NOT NULL,
    side TEXT NOT NULL,
    difficulty TEXT NOT NULL,
    main_line_pgn TEXT NOT NULL,
    summary TEXT NOT NULL,
    history TEXT NOT NULL,
    plans_json TEXT NOT NULL,
    traps_json TEXT NOT NULL,
    drill_lines_json TEXT NOT NULL,
    master_games INTEGER NOT NULL,
    white_win_pct INTEGER NOT NULL,
    draw_pct INTEGER NOT NULL,
    black_win_pct INTEGER NOT NULL,
    position_count INTEGER NOT NULL
);

CREATE TABLE lessons (
    id TEXT PRIMARY KEY,
    pillar TEXT NOT NULL,
    order_index INTEGER NOT NULL,
    title TEXT NOT NULL,
    subtitle TEXT NOT NULL,
    keycap_move TEXT NOT NULL,
    estimated_minutes INTEGER NOT NULL,
    xp_reward INTEGER NOT NULL,
    concept_fen TEXT NOT NULL,
    concept_headline TEXT NOT NULL,
    concept_body TEXT NOT NULL,
    concept_arrows_json TEXT NOT NULL,
    practice_fen TEXT NOT NULL,
    practice_prompt TEXT NOT NULL,
    practice_solution_uci TEXT NOT NULL,
    practice_solution_san TEXT NOT NULL,
    practice_refutations_json TEXT NOT NULL,
    practice_success_body TEXT NOT NULL,
    playout_fen TEXT NOT NULL,
    playout_goal TEXT NOT NULL,
    playout_bot_elo INTEGER NOT NULL,
    tier INTEGER NOT NULL DEFAULT 0,
    elo_band TEXT NOT NULL DEFAULT '0–600',
    motif_tags_json TEXT NOT NULL DEFAULT '[]',
    masterclass_json TEXT
);
CREATE INDEX idx_lessons_pillar ON lessons(pillar, order_index);
CREATE INDEX idx_lessons_tier ON lessons(tier, order_index);

CREATE TABLE opening_chapters (
    id TEXT PRIMARY KEY,
    course_id TEXT NOT NULL,
    chapter_index INTEGER NOT NULL,
    payload_json TEXT NOT NULL
);
CREATE INDEX idx_opening_chapters_course ON opening_chapters(course_id, chapter_index);

CREATE TABLE placement_questions (
    id TEXT PRIMARY KEY,
    difficulty_elo INTEGER NOT NULL,
    payload_json TEXT NOT NULL
);

CREATE TABLE tier_exams (
    id TEXT PRIMARY KEY,
    tier INTEGER NOT NULL,
    payload_json TEXT NOT NULL
);
CREATE INDEX idx_tier_exams_tier ON tier_exams(tier, id);

CREATE TABLE woodpecker_sets (
    id TEXT PRIMARY KEY,
    min_rating INTEGER NOT NULL,
    payload_json TEXT NOT NULL
);

CREATE TABLE puzzles (
    id TEXT PRIMARY KEY,
    fen TEXT NOT NULL,
    moves_uci TEXT NOT NULL,
    rating INTEGER NOT NULL,
    popularity INTEGER NOT NULL,
    themes TEXT NOT NULL,
    primary_motif TEXT NOT NULL, game_url TEXT NOT NULL, alternatives_json TEXT NOT NULL
);
CREATE INDEX idx_puzzles_rating ON puzzles(rating);
CREATE INDEX idx_puzzles_motif ON puzzles(primary_motif);
""")

def clean_pgn_tokens(pgn: str):
    cleaned = re.sub(r"\d+\.+", "", pgn)
    return [t.strip() for t in cleaned.split() if t.strip()]

# 1. Load all 3,865 CC0 ECO lines & build prefix continuation stats
eco_rows = []
sample=json.loads((DATA/"opening_sample.json").read_text())["lines"]
assert sum(sample[""])==250000

def stats_for(prefix):
    counts=sample.get(prefix)
    if not counts: return (0,0,0,0)
    n=sum(counts)
    assert n>=100 and min(counts)>=0
    # Largest remainder rounding keeps a displayed row at 100%.
    pct=[100*x//n for x in counts]
    for i in sorted(range(3),key=lambda i:-(100*counts[i]%n))[:100-sum(pct)]:pct[i]+=1
    return (n,*pct)

def course_stats(pgn): return stats_for(" ".join(clean_pgn_tokens(pgn)))
for path in sorted((DATA/"openings").glob("*.tsv")):
    with path.open() as f:
        for row in csv.DictReader(f, delimiter="\t"):
            pgn=row["pgn"].strip()
            ply=len(clean_pgn_tokens(pgn))
            eco_rows.append((row['eco'],row['name'],pgn,'White' if ply%2 else 'Black',ply,*course_stats(pgn)))
eco_rows.sort(key=lambda r:(-r[5],r[0],r[2]))
for rank,row in enumerate(eco_rows,1):
    cur.execute("INSERT INTO eco_openings VALUES(NULL,?,?,?,?,?,?,?,?,?,?)",(*row,rank))
for line in sorted(sample):
    if not line: continue
    prefix,_,san=line.rpartition(" ")
    n,w,d,b=stats_for(line)
    cur.execute("INSERT INTO opening_stats VALUES(NULL,?,?,?,?,?,?,?)",(prefix,san,n,w,d,b,100*n/sum(sample[prefix])))

# 3. 30 Deep Curated Opening Courses
COURSES = [
    ("caro_kann", "B12", "Caro-Kann Defense", "Black", "Intermediate", "1. e4 c6 2. d4 d5",
     "Rock-solid counterattack against 1. e4 that preserves a healthy pawn structure and activates the light-squared bishop before playing e6.",
     "Named after Horatio Caro and Marcus Kann in 1886, favored by world champions Anatoly Karpov and Tigran Petrosian.",
     ["Develop the light-squared bishop to f5 or g4 before closing with e6", "Undermine White's center with the c5 pawn break", "Trade into favorable rook and minor-piece endgames"],
     ["Smothered mate trap: 1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Nd7 5. Qe2 Ngf6 6. Nd6#", "Advance Variation b2 trap with Qb6 pressuring d4 and b2 simultaneously"],
     [{"name": "Classical Main Line", "pgn": "1. e4 c6 2. d4 d5 3. Nc3 dxe4 4. Nxe4 Bf5 5. Ng3 Bg6"},
      {"name": "Advance Variation", "pgn": "1. e4 c6 2. d4 d5 3. e5 Bf5 4. Nf3 e6 5. Be2 c5"},
      {"name": "Exchange Variation", "pgn": "1. e4 c6 2. d4 d5 3. exd5 cxd5 4. Bd3 Nc6 5. c3 Nf6"}],
     148200, 38, 29, 33, 104),
    ("ruy_lopez", "C60", "Ruy Lopez — Spanish", "White", "Intermediate", "1. e4 e5 2. Nf3 Nc6 3. Bb5",
     "The classical test of 1. e4 e5, applying lasting indirect pressure against the e5 pawn and building a deep central stronghold.",
     "Documented by Spanish priest Ruy López de Segura in 1561 and played in nearly every World Championship match since Steinitz.",
     ["Prepare c3 and d4 to claim the full center", "Reroute the b1 knight via d2-f1-g3 toward the kingside", "Keep long-term pressure on Black's e5 square"],
     ["Noah's Ark Trap: beware c5-c4 trapping the light-squared bishop on b3", "Tarrasch Trap in the Open Spanish winning a rook on d8"],
     [{"name": "Morphy Defense Closed", "pgn": "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Ba4 Nf6 5. O-O Be7"},
      {"name": "Berlin Defense", "pgn": "1. e4 e5 2. Nf3 Nc6 3. Bb5 Nf6 4. O-O Nxe4 5. d4 Nd6"},
      {"name": "Exchange Spanish", "pgn": "1. e4 e5 2. Nf3 Nc6 3. Bb5 a6 4. Bxc6 dxc6 5. O-O"}],
     173400, 39, 34, 27, 162),
    ("sicilian_defense", "B20", "Sicilian Defense", "Black", "Advanced", "1. e4 c5",
     "The sharpest, highest-scoring weapon against 1. e4, fighting for the d4 square asymmetrically and launching queenside counterplay.",
     "First recorded by Pietro Carrera in 1617 and elevated into the premier tournament battleground by Bobby Fischer and Garry Kasparov.",
     ["Trade the c-pawn for White's central d-pawn to gain a 2-to-1 center majority", "Control the half-open c-file with Rc8 and pressure c3/c2", "Time the d5 counter-break when White overextends on the kingside"],
     ["Smith-Morra traps on f7 if Black neglects development", "Early Bb5+ check tricks in the Moscow and Rossolimo lines"],
     [{"name": "Open Sicilian Najdorf", "pgn": "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6"},
      {"name": "Dragon Setup", "pgn": "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 g6"},
      {"name": "Alapin Anti-Sicilian", "pgn": "1. e4 c5 2. c3 Nf6 3. e5 Nd5 4. d4 cxd4"}],
     627100, 36, 30, 34, 210),
    ("queens_gambit", "D06", "Queen's Gambit", "White", "Beginner", "1. d4 d5 2. c4",
     "Offers the c4 flank pawn to deflect Black's d5 center pawn, seizing central space and rapid piece activity.",
     "Appears in the 1490 Göttingen manuscript and remains the cornerstone of classical positional chess.",
     ["Use the c-pawn to attack d5 without sacrificing real material", "Build the minority attack (b4-b5) in Carlsbad pawn structures", "Activate both bishops along open central diagonals"],
     ["Elephant Trap: 1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Nbd7 5. cxd5 exd5 6. Nxd5 Nxd5 7. Bxd8 Bb4+", "Never try to cling to c4 with b5 in the QGA (a4 and Qf3 wins the a8 rook)"],
     [{"name": "Queen's Gambit Declined", "pgn": "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. Bg5 Be7 5. e3 O-O"},
      {"name": "Queen's Gambit Accepted", "pgn": "1. d4 d5 2. c4 dxc4 3. Nf3 Nf6 4. e3 e6 5. Bxc4 c5"},
      {"name": "Exchange QGD", "pgn": "1. d4 d5 2. c4 e6 3. Nc3 Nf6 4. cxd5 exd5 5. Bg5 Be7"}],
     216800, 41, 33, 26, 140),
    ("vienna_gambit", "C29", "Vienna Gambit", "White", "Intermediate", "1. e4 e5 2. Nc3 Nf6 3. f4",
     "Combines sound development with a sudden f4 strike that opens the f-file and drives Black's knight backward.",
     "Pioneered by Carl Hamppe in Vienna during the 1850s and revitalized as a deadly modern club weapon.",
     ["Punish 3... exf4 with 4. e5 pushing the knight back to g8", "Meet 3... d5 with 4. fxe5 Nxe4 5. Nf3 keeping a strong center", "Use the open f-file after O-O for rapid kingside attacks"],
     ["If 3... exf4 4. e5 Qe7 5. Qe2 Ng8 6. Nf3 White dominates development", "Watch out for 4. fxe5 Nxe4 5. Qf3 f5 tactical complications"],
     [{"name": "Vienna Gambit Declined d5", "pgn": "1. e4 e5 2. Nc3 Nf6 3. f4 d5 4. fxe5 Nxe4 5. Nf3"},
      {"name": "Vienna Gambit Accepted", "pgn": "1. e4 e5 2. Nc3 Nf6 3. f4 exf4 4. e5 Qe7 5. Qe2"},
      {"name": "Copycat Line", "pgn": "1. e4 e5 2. Nc3 Nc6 3. Bc4 Nf6 4. d3 Bc5 5. f4"}],
     48200, 48, 14, 38, 86),
    ("italian_game", "C50", "Italian Game", "White", "Beginner", "1. e4 e5 2. Nf3 Nc6 3. Bc4",
     "Targets the vulnerable f7 square immediately while preparing rapid castling and a controlled central advance.",
     "One of the oldest recorded chess openings, analyzed extensively by Gioachino Greco in the 1600s.",
     ["Aim the c4 bishop directly at f7", "Choose between quiet Giuoco Pianissimo (c3, d3) or sharp d4 breaks", "Castle early and route the b1 knight to g3"],
     ["Fried Liver Attack after 3... Nf6 4. Ng5 d5 5. exd5 Nxd5 6. Nxf7", "Blackburne Shilling Trap: avoid greedily taking e5 against 3... Nd4"],
     [{"name": "Giuoco Piano", "pgn": "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. c3 Nf6 5. d3"},
      {"name": "Two Knights Defense", "pgn": "1. e4 e5 2. Nf3 Nc6 3. Bc4 Nf6 4. d3 Bc5 5. O-O"},
      {"name": "Evans Gambit", "pgn": "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. b4 Bxb4 5. c3"}],
     195300, 39, 31, 30, 118),
    ("french_defense", "C00", "French Defense", "Black", "Intermediate", "1. e4 e6 2. d4 d5",
     "Challenges White's center immediately with d5, leading to rich pawn-chain battles and queenside counterattacks.",
     "Named after a famous 1834 correspondence match won by Paris against London.",
     ["Attack the base of White's pawn chain with c5 and Qb6", "Use f6 to break down White's e5 spearhead", "Solve the light-squared c8 bishop via Bd7-b5 or Ba6"],
     ["Greek Gift Sacrifice Bxh7+ if Black castles kingside without Nf8 defense", "Winawer poison pawn g2/g7 mutual queen raids"],
     [{"name": "Advance French", "pgn": "1. e4 e6 2. d4 d5 3. e5 c5 4. c3 Nc6 5. Nf3 Qb6"},
      {"name": "Classical French", "pgn": "1. e4 e6 2. d4 d5 3. Nc3 Nf6 4. Bg5 Be7 5. e5 Nfd7"},
      {"name": "Tarrasch French", "pgn": "1. e4 e6 2. d4 d5 3. Nd2 c5 4. exd5 Qxd5 5. Ngf3"}],
     162500, 40, 30, 30, 128),
    ("london_system", "D02", "London System", "White", "Beginner", "1. d4 d5 2. Bf4",
     "A dependable, low-theory pyramid setup that gives White harmonious development and clear attacking plans against almost any defense.",
     "Popularized at the 1922 London International Tournament and adopted at the highest GM level by Magnus Carlsen.",
     ["Establish the resilient c3-d4-e3 pawn triangle with Bf4 outside the chain", "Plant a knight on e5 supported by f4", "Meet ...Bd6 with Bg3 so hxg3 opens the h-file"],
     ["Meet early ...Qb6 with Nc3 or Qc1 protecting b2 cleanly", "Punish careless ...c5 lines with dxc5 and Qa4+ tactics"],
     [{"name": "Classical London", "pgn": "1. d4 d5 2. Bf4 Nf6 3. e3 e6 4. Nf3 Bd6 5. Bg3"},
      {"name": "London vs c5", "pgn": "1. d4 d5 2. Bf4 c5 3. e3 Nc6 4. c3 Nf6 5. Nd2"},
      {"name": "Jobava London", "pgn": "1. d4 d5 2. Nc3 Nf6 3. Bf4 e6 4. Nb5"}],
     112600, 41, 30, 29, 92),
    ("kings_indian", "E60", "King's Indian Defense", "Black", "Advanced", "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7",
     "Hypermodern defense allowing White a broad center before exploding it with e5 or c5 and launching a fierce kingside storm.",
     "Champion weapon of David Bronstein, Bobby Fischer, and Garry Kasparov.",
     ["Fianchetto the dark-squared bishop on g7 as a long-term monster", "Strike the center with ...e5 and follow with ...f5-f4 on the kingside", "Sacrifice a pawn if needed to tear open White's king shelter"],
     ["Classical Mar del Plata race: Black mates on the kingside while White breaks on c5", "Four Pawns Attack collapses if White neglects development"],
     [{"name": "Classical KID", "pgn": "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. Nf3 O-O 6. Be2 e5"},
      {"name": "Samisch Variation", "pgn": "1. d4 Nf6 2. c4 g6 3. Nc3 Bg7 4. e4 d6 5. f3 O-O"},
      {"name": "Fianchetto KID", "pgn": "1. d4 Nf6 2. c4 g6 3. Nf3 Bg7 4. g3 O-O 5. Bg2 d6"}],
     134900, 38, 28, 34, 136),
    ("english_opening", "A10", "English Opening", "White", "Intermediate", "1. c4",
     "Flexible flank opening fighting for the d5 square from the wing and steering into reversed Sicilian or positional middlegames.",
     "Named after Howard Staunton's matches in England in 1843.",
     ["Pair the g2 fianchettoed bishop with Nc3 to dominate the long light diagonal", "Expand on the queenside with Rb1 and b4-b5", "Keep transpositional flexibility into d4 structures"],
     ["Beware early ...e5-e4 traps if White skips Nc3", "Reversed Dragon tactics along the h1-a8 diagonal"],
     [{"name": "Reversed Sicilian", "pgn": "1. c4 e5 2. Nc3 Nf6 3. g3 d5 4. cxd5 Nxd5 5. Bg2"},
      {"name": "Symmetrical English", "pgn": "1. c4 c5 2. Nc3 Nc6 3. g3 g6 4. Bg2 Bg7 5. Nf3"},
      {"name": "Four Knights English", "pgn": "1. c4 e5 2. Nc3 Nf6 3. Nf3 Nc6 4. g3 Bb4"}],
     206400, 39, 34, 27, 175),
]

# Add 20 more curated courses to reach 30 complete courses!
EXTRA_COURSES = [
    ("scotch_game", "C45", "Scotch Game", "White", "Beginner", "1. e4 e5 2. Nf3 Nc6 3. d4", "Opens the center on move 3 for active piece play and clear tactical lines.", "Popularized by Edinburgh vs London (1824) and Garry Kasparov in the 1990s.", 84200, 40, 30, 30, 74),
    ("scandinavian", "B01", "Scandinavian Defense", "Black", "Beginner", "1. e4 d5", "Immediately challenges e4 on move 1 to dictate the pawn structure early.", "First recorded in 1475 in Valencia, Spain.", 76900, 42, 26, 32, 68),
    ("petrov_defense", "C42", "Petrov's Defense", "Black", "Intermediate", "1. e4 e5 2. Nf3 Nf6", "Symmetrical counterattack neutralising White's initiative cleanly.", "Analyzed by Alexander Petrov in the 1840s.", 81400, 35, 41, 24, 72),
    ("slav_defense", "D10", "Slav Defense", "Black", "Intermediate", "1. d4 d5 2. c4 c6", "Supports d5 without blocking the c8 light-squared bishop.", "A mainstay of modern championship chess from Alekhine to Kramnik.", 108400, 38, 35, 27, 114),
    ("nimzo_indian", "E20", "Nimzo-Indian Defense", "Black", "Advanced", "1. d4 Nf6 2. c4 e6 3. Nc3 Bb4", "Controls e4 with piece pressure rather than pawns, creating rich imbalances.", "Created by Aron Nimzowitsch, father of hypermodernism.", 124300, 35, 37, 28, 132),
    ("catalan", "E00", "Catalan Opening", "White", "Advanced", "1. d4 Nf6 2. c4 e6 3. g3 d5 4. Bg2", "Combines Queen's Gambit central control with a fierce g2 fianchetto.", "Named by Savielly Tartakower at the 1929 Barcelona tournament.", 94800, 42, 36, 22, 118),
    ("sicilian_najdorf", "B90", "Sicilian Najdorf", "Black", "Advanced", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 a6", "The Cadillac of chess openings — dynamic, razor-sharp counterplay.", "Named after Polish-Argentine GM Miguel Najdorf.", 142000, 36, 30, 34, 158),
    ("sicilian_dragon", "B70", "Sicilian Dragon", "Black", "Advanced", "1. e4 c5 2. Nf3 d6 3. d4 cxd4 4. Nxd4 Nf6 5. Nc3 g6", "Opposite-side castling fireworks powered by the g7 dragon bishop.", "Named after the constellation Draco matching the Black pawn chain.", 64500, 39, 25, 36, 94),
    ("sicilian_alapin", "B22", "Sicilian Alapin", "White", "Beginner", "1. e4 c5 2. c3", "Sidesteps massive Open Sicilian theory while building a classical d4 center.", "Developed by Semyon Alapin in the late 19th century.", 56200, 39, 30, 31, 66),
    ("qgd_classical", "D30", "Queen's Gambit Declined", "Black", "Beginner", "1. d4 d5 2. c4 e6", "Timeless classical defense maintaining a rock-solid presence on d5.", "Played in 32 of 34 games in the 1927 Capablanca–Alekhine match.", 122000, 40, 34, 26, 98),
    ("grunfeld", "D80", "Grünfeld Defense", "Black", "Advanced", "1. d4 Nf6 2. c4 g6 3. Nc3 d5", "Invites a huge White center only to bombard d4 with Bg7, c5, and Nc6.", "Introduced by Ernst Grünfeld against Alekhine in 1922.", 88400, 36, 36, 28, 112),
    ("pirc_defense", "B07", "Pirc Defense", "Black", "Intermediate", "1. e4 d6 2. d4 Nf6 3. Nc3 g6", "Hypermodern setup inviting overextension before counterstriking with c5 or e5.", "Named after Slovenian GM Vasja Pirc.", 47200, 41, 27, 32, 64),
    ("dutch_defense", "A80", "Dutch Defense", "Black", "Intermediate", "1. d4 f5", "Unbalanced flank counterattack fighting immediately for the e4 square.", "Analyzed by Elias Stein in 1789 for Dutch players.", 44100, 42, 26, 32, 62),
    ("reti_opening", "A04", "Réti Opening", "White", "Intermediate", "1. Nf3 d5 2. c4", "Hypermodern control of the center from the flanks using fianchettoed bishops.", "Used by Richard Réti to end Capablanca's 8-year unbeaten streak in 1924.", 118500, 39, 35, 26, 84),
    ("kings_gambit", "C30", "King's Gambit", "White", "Intermediate", "1. e4 e5 2. f4", "Romantic-era sacrifice trading the f-pawn for rapid development and an open f-file.", "Dominated 19th-century master play from Morphy to Spassky.", 32400, 42, 21, 37, 76),
    ("evans_gambit", "C51", "Evans Gambit", "White", "Intermediate", "1. e4 e5 2. Nf3 Nc6 3. Bc4 Bc5 4. b4", "Deflects the c5 bishop with a wing pawn sacrifice to build a crushing center.", "Invented by Captain William Davies Evans in 1827.", 28600, 46, 20, 34, 58),
    ("benoni_defense", "A60", "Modern Benoni", "Black", "Advanced", "1. d4 Nf6 2. c4 c5 3. d5 e6", "Asymmetrical pawn structure creating a dynamic queenside pawn majority.", "Championed by Mikhail Tal and Bobby Fischer.", 52300, 41, 27, 32, 78),
    ("philidor_defense", "C41", "Philidor Defense", "Black", "Beginner", "1. e4 e5 2. Nf3 d6", "Compact, sturdy setup preparing ...f5 or the Hanham ...Nbd7-Be7-O-O plan.", "Named after 18th-century master François-André Danican Philidor.", 42800, 43, 27, 30, 54),
    ("four_knights", "C47", "Four Knights Game", "White", "Beginner", "1. e4 e5 2. Nf3 Nc6 3. Nc3 Nf6", "Textbook opening principles developing all four knights cleanly before central breaks.", "A staple of classical tournament play and beginner mastery.", 61400, 38, 34, 28, 52),
    ("trompowsky", "A45", "Trompowsky Attack", "White", "Intermediate", "1. d4 Nf6 2. Bg5", "Immediate bishop sortie bypassing Indian setups to double Black's pawns or seize space.", "Named after Brazilian champion Octávio Trompowsky.", 49100, 40, 30, 30, 66),
]

for c in COURSES:
    cur.execute(
        "INSERT INTO opening_courses VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
        (c[0], c[1], c[2], c[3], c[4], c[5], c[6], c[7], json.dumps(GUIDES[c[0]][0]), json.dumps(GUIDES[c[0]][1]), json.dumps(c[10]), *course_stats(c[5]), len(clean_pgn_tokens(c[5])))
    )

for ec in EXTRA_COURSES:
    plans, traps = GUIDES[ec[0]]
    drills = [
        {"name": f"{ec[2]} Main Line", "pgn": ec[5]}
    ]
    cur.execute(
        "INSERT INTO opening_courses VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
        (ec[0], ec[1], ec[2], ec[3], ec[4], ec[5], ec[6], ec[7], json.dumps(plans), json.dumps(traps), json.dumps(drills), *course_stats(ec[5]), len(clean_pgn_tokens(ec[5])))
    )

# 4. ChessMe v2.0 Zero-to-Hero Grandmaster Academy (60 Masterclasses, 52 Opening Chapters,
#    8 Placement Questions, 48 Blind Tier Exam Items, 3 Woodpecker Speed-Cycle Sets)

VALID_ARROW_KINDS = {"BEST_MOVE", "THREAT", "FORK_TARGET", "PIN_RAY", "CANDIDATE"}
VALID_HIGHLIGHT_KINDS = {"KEY_SQUARE", "WEAK_TARGET", "THREAT", "STRATEGIC_ZONE"}


def norm_arrow_kind(k: str) -> str:
    if k in VALID_ARROW_KINDS:
        return k
    if k in ("MISTAKE", "BLUNDER", "BAD"):
        return "THREAT"
    return "BEST_MOVE"


def norm_highlight_kind(k: str) -> str:
    return k if k in VALID_HIGHLIGHT_KINDS else "KEY_SQUARE"


def ser_arrows(arrs):
    return [
        {"from": a[0], "to": a[1], "kind": norm_arrow_kind(a[2])}
        for a in (arrs or [])
        if len(a) >= 3
    ]


def ser_highlights(hls):
    return [
        {"square": h[0], "kind": norm_highlight_kind(h[1])}
        for h in (hls or [])
        if len(h) >= 2
    ]


def ser_what_if(w):
    return {
        "label": w["label"],
        "fromPrev": bool(w.get("from_prev", False)),
        "movesUci": list(w.get("moves_uci", [])),
        "commentary": w.get("commentary", ""),
        "arrows": ser_arrows(w.get("arrows")),
        "highlights": ser_highlights(w.get("highlights")),
    }


def ser_frame(f):
    return {
        "moveUci": f.get("move_uci"),
        "moveSan": f.get("move_san", ""),
        "headline": f.get("headline", ""),
        "body": f.get("body", ""),
        "arrows": ser_arrows(f.get("arrows")),
        "highlights": ser_highlights(f.get("highlights")),
        "whatIfs": [ser_what_if(w) for w in f.get("what_ifs", [])],
    }


def ser_contrast(c):
    return {
        "fen": c["fen"],
        "badMoveUci": c["bad_move_uci"],
        "badMoveSan": c["bad_move_san"],
        "badRefutationUci": list(c.get("bad_refutation_uci", [])),
        "badExplanation": c["bad_explanation"],
        "goodMoveUci": c["good_move_uci"],
        "goodMoveSan": c["good_move_san"],
        "goodExplanation": c["good_explanation"],
        "whyQuestion": c["why_question"],
        "whyOptions": list(c["why_options"]),
        "correctOptionIndex": int(c["correct_option_index"]),
        "whyCorrectFeedback": c["why_correct_feedback"],
    }


def ser_drill(d):
    return {
        "title": d["title"],
        "fen": d["fen"],
        "prompt": d["prompt"],
        "objective": d.get("objective","REHEARSE"),
        "explanation": d.get("explanation",d["success_body"]),
        "solutionUci": list(d["solution_uci"]),
        "acceptableUci": list(d.get("acceptable_uci") or []),
        "refutations": dict(d.get("refutations") or {}),
        "successBody": d.get("success_body", ""),
        "arrows": ser_arrows(d.get("arrows")),
        "highlights": ser_highlights(d.get("highlights")),
    }


def ser_sparring(s):
    return {
        "fen": s["fen"],
        "goal": s["goal"],
        "coachPlanHint": s["coach_plan_hint"],
        "botElo": int(s["bot_elo"]),
        "objectiveType": s.get("objective_type", "WIN_ADVANTAGE"),
        "minUserMoves": int(s.get("min_user_moves", 4)),
        "targetCp": int(s.get("target_cp", 180)),
        "userSide": s.get("user_side"),
    }


def ser_masterclass(mc):
    return {
        "startFen": mc["start_fen"],
        "frames": [ser_frame(f) for f in mc["frames"]],
        "contrast": ser_contrast(mc["contrast"]),
        "drills": [ser_drill(d) for d in mc["drills"]],
        "sparring": ser_sparring(mc["sparring"]),
        "triggers": list(mc["triggers"]),
    }


def ser_opening_chapter(ch):
    return {
        "id": ch["id"],
        "courseId": ch["course_id"],
        "chapterIndex": int(ch["chapter_index"]),
        "title": ch["title"],
        "subtitle": ch["subtitle"],
        "side": ch["side"],
        "startFen": ch["start_fen"],
        "frames": [ser_frame(f) for f in ch["frames"]],
        "drills": [ser_drill(d) for d in ch["drills"]],
        "sparringFen": ch["sparring_fen"],
        "sparringGoal": ch["sparring_goal"],
        "sparringCoachHint": ch["sparring_coach_hint"],
        "keyIdeas": list(ch["key_ideas"]),
    }


def ser_placement(q):
    return {
        "id": q["id"],
        "difficultyElo": int(q["difficulty_elo"]),
        "recommendedTier": int(q["recommended_tier"]),
        "category": q.get("category", "Tactics"),
        "fen": q["fen"],
        "prompt": q["prompt"],
        "solutionUci": list(q["solution_uci"]),
        "acceptableUci": list(q.get("acceptable_uci") or []),
        "explanation": q["explanation"],
    }


def ser_tier_exam(e):
    return {
        "id": e["id"],
        "tier": int(e["tier"]),
        "fen": e["fen"],
        "prompt": e["prompt"],
        "solutionUci": list(e["solution_uci"]),
        "acceptableUci": list(e.get("acceptable_uci") or []),
        "conceptReveal": e["concept_reveal"],
        "linkedLessonId": e["linked_lesson_id"],
    }


def ser_woodpecker(w):
    return {
        "id": w["id"],
        "title": w["title"],
        "subtitle": w["subtitle"],
        "minRating": int(w["min_rating"]),
        "maxRating": int(w["max_rating"]),
        "themes": list(w["themes"]),
        "count": int(w["count"]),
    }


ALL_LESSONS = (
    list(TIER0_LESSONS)
    + list(TIER1_LESSONS)
    + list(TIER2_LESSONS)
    + list(TIER3_LESSONS)
    + list(TIER4_LESSONS)
    + list(TIER5_LESSONS)
)
ALL_CHAPTERS = list(WHITE_CHAPTERS) + list(BLACK_CHAPTERS)
ALL_COURSE_IDS = {c[0] for c in COURSES} | {ec[0] for ec in EXTRA_COURSES}

assert len(ALL_LESSONS) == 60, f"Expected 60 lessons, got {len(ALL_LESSONS)}"
assert len({l["id"] for l in ALL_LESSONS}) == 60, "Duplicate lesson IDs!"
assert len(ALL_CHAPTERS) == 52, f"Expected 52 opening chapters, got {len(ALL_CHAPTERS)}"
assert len({c["id"] for c in ALL_CHAPTERS}) == 52, "Duplicate chapter IDs!"
assert len(PLACEMENT_QUESTIONS) == 16, f"Expected 16 placement questions, got {len(PLACEMENT_QUESTIONS)}"
assert len(WOODPECKER_SETS) == 3, f"Expected 3 woodpecker sets, got {len(WOODPECKER_SETS)}"

for ch in ALL_CHAPTERS:
    assert ch["course_id"] in ALL_COURSE_IDS, f"Unknown course_id {ch['course_id']} in chapter {ch['id']}"

lesson_id_set = {l["id"] for l in ALL_LESSONS}
flat_tier_exams = []
for tier_key, items in TIER_EXAMS.items():
    for item in items:
        assert item["linked_lesson_id"] in lesson_id_set, f"Unknown linked_lesson_id {item['linked_lesson_id']} in {item['id']}"
        flat_tier_exams.append(item)
assert len(flat_tier_exams) == 48, f"Expected 48 tier exam items, got {len(flat_tier_exams)}"

# Apply the current edition before validation.
sf = StockfishVerifier()
try:
    chapters_review(ALL_CHAPTERS)
    edition(ALL_LESSONS, ALL_CHAPTERS, flat_tier_exams)
    repair_replies(ALL_LESSONS)
    check_answers(flat_tier_exams,PLACEMENT_QUESTIONS)
    for d in VISION:
        validate(d)
        cur.execute("INSERT INTO vision VALUES (?,?)",(d["id"],json.dumps(d)))
    for i,r in enumerate(routes()):cur.execute("INSERT INTO knight_routes VALUES (?,?)",(i,json.dumps(r)))

    # Strictly verify 100% of hydrated Masterclasses, Opening Chapters, and Diagnostics/Exams with Stockfish!
    all_errors = []
    for l in ALL_LESSONS:
        assert len(l["masterclass"]["drills"]) >= 3, f"Lesson {l['id']} has < 3 drills after hydration!"
        assert len(l["masterclass"]["frames"]) >= 2, f"Lesson {l['id']} has < 2 frames!"
        assert len(l["masterclass"]["triggers"]) >= 3, f"Lesson {l['id']} has < 3 triggers!"
        verify_masterclass(sf, l, all_errors)
    for ch in ALL_CHAPTERS:
        verify_opening_chapter(sf, ch, all_errors)
    for q in PLACEMENT_QUESTIONS:
        verify_exam_item(sf, q, all_errors)
    for item in flat_tier_exams:
        verify_exam_item(sf, item, all_errors)
    if all_errors:
        raise RuntimeError("FIDE legality verification FAILED:\n" + "\n".join(all_errors[:30]))
finally:
    sf.close()

print(f"Stockfish replay complete: 60 Masterclasses ({sum(len(l['masterclass']['drills']) for l in ALL_LESSONS)} drills), 52 Opening Chapters, {len(PLACEMENT_QUESTIONS)} Placement, 48 Tier Exam items!")

masterclass_payloads_by_id = {}
for l in ALL_LESSONS:
    mc = l["masterclass"]
    mc_kotlin = ser_masterclass(mc)
    masterclass_payloads_by_id[l["id"]] = mc_kotlin
    first_frame = mc["frames"][0]
    first_drill = mc["drills"][0]
    sp = mc["sparring"]
    legacy_arrows = [
        [a[0], a[1], norm_arrow_kind(a[2])]
        for a in (first_frame.get("arrows") or [])
        if len(a) >= 3
    ]
    cur.execute(
        """INSERT INTO lessons (
            id, pillar, order_index, title, subtitle, keycap_move, estimated_minutes, xp_reward,
            concept_fen, concept_headline, concept_body, concept_arrows_json,
            practice_fen, practice_prompt, practice_solution_uci, practice_solution_san,
            practice_refutations_json, practice_success_body,
            playout_fen, playout_goal, playout_bot_elo,
            tier, elo_band, motif_tags_json, masterclass_json
        ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)""",
        (
            l["id"], l["pillar"], int(l["order_index"]), l["title"], l["subtitle"],
            l["keycap_move"], int(l["estimated_minutes"]), int(l["xp_reward"]),
            mc["start_fen"], first_frame.get("headline", l["title"]), first_frame.get("body", l["subtitle"]),
            json.dumps(legacy_arrows),
            first_drill["fen"], first_drill["prompt"], first_drill["solution_uci"][0], chess.Board(first_drill["fen"]).san(chess.Move.from_uci(first_drill["solution_uci"][0])),
            json.dumps(first_drill.get("refutations") or {}), first_drill.get("success_body", ""),
            sp["fen"], sp["goal"], int(sp["bot_elo"]),
            int(l["tier"]), l["elo_band"], json.dumps(l["motif_tags"]), json.dumps(mc_kotlin),
        )
    )

chapter_payloads = []
for ch in ALL_CHAPTERS:
    ch_kotlin = ser_opening_chapter(ch)
    chapter_payloads.append(ch_kotlin)
    cur.execute(
        "INSERT INTO opening_chapters (id, course_id, chapter_index, payload_json) VALUES (?,?,?,?)",
        (ch["id"], ch["course_id"], int(ch["chapter_index"]), json.dumps(ch_kotlin))
    )

placement_payloads = []
for q in PLACEMENT_QUESTIONS:
    q_kotlin = ser_placement(q)
    placement_payloads.append(q_kotlin)
    cur.execute(
        "INSERT INTO placement_questions (id, difficulty_elo, payload_json) VALUES (?,?,?)",
        (q["id"], int(q["difficulty_elo"]), json.dumps(q_kotlin))
    )

exam_payloads = []
for item in flat_tier_exams:
    e_kotlin = ser_tier_exam(item)
    exam_payloads.append(e_kotlin)
    cur.execute(
        "INSERT INTO tier_exams (id, tier, payload_json) VALUES (?,?,?)",
        (item["id"], int(item["tier"]), json.dumps(e_kotlin))
    )

woodpecker_payloads = []
for w in WOODPECKER_SETS:
    w_kotlin = ser_woodpecker(w)
    woodpecker_payloads.append(w_kotlin)
    cur.execute(
        "INSERT INTO woodpecker_sets (id, min_rating, payload_json) VALUES (?,?,?)",
        (w["id"], int(w["min_rating"]), json.dumps(w_kotlin))
    )

# 5. Load 5,500+ verified CC0 Lichess puzzles from puzzles_cc0.csv
MOTIF_PRIORITY = [
    ("fork", "Fork"),
    ("pin", "Pin"),
    ("skewer", "Skewer"),
    ("mateIn1", "Mate in 1"),
    ("mateIn2", "Mate in 2"),
    ("mateIn3", "Mate in 3"),
    ("backRankMate", "Back Rank"),
    ("discoveredAttack", "Discovered Attack"),
    ("deflection", "Deflection"),
    ("sacrifice", "Sacrifice"),
    ("rookEndgame", "Rook Endgame"),
    ("pawnEndgame", "Pawn Endgame"),
    ("endgame", "Endgame"),
    ("promotion", "Promotion"),
    ("hangingPiece", "Hanging Piece"),
    ("zugzwang", "Zugzwang"),
]


def primary_motif(themes_str: str) -> str:
    tokens = set(themes_str.split())
    for key, label in MOTIF_PRIORITY:
        if key in tokens:
            return label
    return "Tactics"


alternatives=json.loads((DATA/"alternatives.json").read_text())
puzzle_count = 0
with open(DATA/"puzzles_cc0.csv", newline="", encoding="utf-8") as f:
    reader = csv.DictReader(f)
    for row in reader:
        pid = row["PuzzleId"].strip()
        fen = row["FEN"].strip()
        moves = row["Moves"].strip()
        rating = int(row["Rating"])
        pop = int(row["Popularity"])
        themes = row["Themes"].strip()
        if not pid or not fen or len(moves.split()) < 2:
            continue
        cur.execute(
            "INSERT INTO puzzles VALUES (?,?,?,?,?,?,?,?,?)",
            (pid, fen, moves, rating, pop, themes, primary_motif(themes), row["GameUrl"], json.dumps(alternatives.get(pid,{})))
        )
        puzzle_count += 1
        if puzzle_count >= 5500:
            break

conn.commit()
cur.execute("VACUUM")

# Export comprehensive v2.0 verification manifest for Kotlin :core:chess & :core:database audits
verify_manifest = {
    "masterclasses": [
        {
            "id": l["id"],
            "tier": int(l["tier"]),
            "payload": masterclass_payloads_by_id[l["id"]],
        }
        for l in ALL_LESSONS
    ],
    "opening_chapters": chapter_payloads,
    "placement_questions": placement_payloads,
    "tier_exams": exam_payloads,
    "woodpecker_sets": woodpecker_payloads,
    "course_lines": [
        {"id": c[0], "pgn": c[5]} for c in COURSES
    ] + [
        {"id": ec[0], "pgn": ec[5]} for ec in EXTRA_COURSES
    ],
    "course_drills": [
        {"id": row[0], "drills": json.loads(row[1])}
        for row in cur.execute("SELECT id, drill_lines_json FROM opening_courses").fetchall()
    ],
    "eco_pgns": [r[2] for r in eco_rows],
}
with open(os.path.join(CACHE, "candidate.json"), "w", encoding="utf-8") as vf:
    json.dump(verify_manifest, vf)

conn.close()

size_mb = os.path.getsize(OUT_DB) / (1024 * 1024)
print(
    f"Built {OUT_DB}: {size_mb:.2f} MB | ECO={len(eco_rows)} | Courses={len(COURSES)+len(EXTRA_COURSES)} "
    f"| Masterclasses={len(ALL_LESSONS)} | OpeningChapters={len(ALL_CHAPTERS)} "
    f"| Placement={len(PLACEMENT_QUESTIONS)} | TierExams={len(flat_tier_exams)} "
    f"| Woodpecker={len(WOODPECKER_SETS)} | Puzzles={puzzle_count}"
)
