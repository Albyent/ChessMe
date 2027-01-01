"""Independent python-chess recheck of the final asset, without using its builder or verifier."""
from collections import Counter
import json
from pathlib import Path
import re
import sqlite3

import chess

if not __debug__:
    raise RuntimeError("Run this check without Python's -O flag.")

ROOT = Path(__file__).resolve().parents[1]
ASSET = ROOT / "core/database/src/main/assets/databases/chessme_content.db"
TABLES = json.loads((ROOT / "scripts/data/syzygy.json").read_text())
INVERSE = {"win": "loss", "loss": "win", "draw": "draw",
           "cursed-win": "blessed-loss", "blessed-loss": "cursed-win"}
stats = Counter()


def replay(name, fen, moves, solver=None):
    board = chess.Board(fen)
    stats["lines"] += 1
    assert board.is_valid(), (name, fen)
    for index, uci in enumerate(moves):
        move = board.parse_uci(uci)
        assert move and board.is_legal(move), (name, board.fen(), uci)
        stats["plies"] += 1
        if index % 2 == solver and (probe := TABLES.get(board.fen())) is not None:
            assert probe["moves"].get(uci) == INVERSE[probe["outcome"]], (name, board.fen(), uci)
            stats["probes"] += 1
        board.push(move)
        assert board.is_valid(), (name, board.fen())
    return board


def drill(name, data):
    moves = data["solutionUci"]
    assert len(moves) % 2 == 1, name
    replay(name, data["fen"], moves, 0)
    for uci in data.get("acceptableUci", []):
        replay(name, data["fen"], [uci], 0)
    for uci in data.get("refutations", {}):
        replay(name, data["fen"], [uci])


def lesson(name, item):
    for index, exercise in enumerate(item["drills"]):
        drill(f"{name}/drill{index+1}", exercise)
    if "contrast" in item:
        c = item["contrast"]
        replay(name, c["fen"], [c["goodMoveUci"]], 0)
        replay(name, c["fen"], [c["badMoveUci"], *c["badRefutationUci"]])
    board = chess.Board(item["startFen"])
    for frame in item["frames"]:
        previous = board.fen()
        if uci := frame["moveUci"]:
            assert board.san(board.parse_uci(uci)) == frame["moveSan"], (name, previous)
            board = replay(name, previous, [uci], 0)
        for branch in frame["whatIfs"]:
            replay(name, previous if branch["fromPrev"] else board.fen(), branch["movesUci"])
    spar = item.get("sparring")
    start = chess.Board(spar["fen"] if spar else item["sparringFen"])
    assert start.is_valid() and not start.is_game_over(), (name, start.fen())
    if spar and (probe := TABLES.get(start.fen())):
        side = "white" if start.turn else "black"
        wdl = probe["outcome"]
        if (spar.get("userSide") or side).lower() != side:
            wdl = INVERSE[wdl]
        assert wdl != "loss", (name, wdl)
        if spar["objectiveType"] in ("CHECKMATE", "WIN_ADVANTAGE"):
            assert wdl == "win", (name, wdl)


def opening(name, pgn):
    board = chess.Board()
    for san in re.sub(r"\d+\.+", "", pgn).split():
        board.push_san(san.strip("!?"))
    assert board.is_valid(), (name, board.fen())


def audit(db):
    for name, raw in db.execute("SELECT id, masterclass_json FROM lessons UNION ALL "
                                "SELECT id, payload_json FROM opening_chapters"):
        lesson(name, json.loads(raw))
    for name, raw in db.execute("SELECT id, payload_json FROM placement_questions UNION ALL "
                                "SELECT id, payload_json FROM tier_exams"):
        drill(name, json.loads(raw))
    for name, raw in db.execute("SELECT id, payload_json FROM vision"):
        task = json.loads(raw)
        replay(name, task["fen"], task["movesUci"])
    for name, fen, line, themes, extra in db.execute(
            "SELECT id, fen, moves_uci, themes, alternatives_json FROM puzzles"):
        moves = line.split()
        board = replay(name, fen, moves, 1)
        stats["puzzles"] += 1
        assert moves and len(moves) % 2 == 0, name
        assert not board.is_game_over() or board.is_checkmate(), name
        for theme in themes.split():
            if theme == "mate" or re.fullmatch(r"mateIn[1-5]", theme):
                assert board.is_checkmate(), name
                if theme != "mate":
                    assert int(theme[-1]) * 2 == len(moves), (name, theme)
        for ply, alternatives in json.loads(extra).items():
            for uci in alternatives:
                replay(name, fen, moves[:int(ply)+1] + [uci], 1)
    for name, pgn in db.execute("SELECT id, pgn FROM eco_openings UNION ALL "
                                "SELECT id, main_line_pgn FROM opening_courses"):
        opening(name, pgn)
        stats["openings"] += 1
    for name, raw in db.execute("SELECT id, drill_lines_json FROM opening_courses"):
        for entry in json.loads(raw):
            opening(name, entry["pgn"])
            stats["repertoires"] += 1


if __name__ == "__main__":
    with sqlite3.connect(ASSET.as_uri() + "?mode=ro", uri=True) as database:
        audit(database)
    assert stats["puzzles"] == 5500 and stats["openings"] == 3895 and stats["repertoires"] == 50
    print(stats)
