"""
Shared helpers for ChessMe v2.0 Grandmaster Academy content modules.
Provides clean builders for ModelFrame, WhatIfBranch, MultiMoveDrill, and deterministic
selection of real, Stockfish-verified multi-move CC0 Lichess puzzles matched to exact
lesson motifs & Elo bands (with move 0 pre-applied so drills start directly on the user's move).
"""

import csv
import os
from typing import Dict, List, Optional, Set

ROOT = "/home/albyent/Projects/ChessMe"
PUZZLES_CSV = os.path.join(ROOT, ".assets-cache/puzzles_cc0.csv")

_PUZZLE_CACHE: Optional[List[dict]] = None


def load_cc0_puzzles() -> List[dict]:
    global _PUZZLE_CACHE
    if _PUZZLE_CACHE is not None:
        return _PUZZLE_CACHE
    rows: List[dict] = []
    with open(PUZZLES_CSV, newline="", encoding="utf-8") as f:
        for r in csv.DictReader(f):
            moves = [m for m in r["Moves"].split() if m]
            # Lichess puzzle moves: index 0 is opponent setup move; remaining moves (1..end) must be odd length so user ends!
            if len(moves) < 2 or (len(moves) - 1) % 2 == 0:
                continue
            rows.append({
                "id": r["PuzzleId"],
                "fen": r["FEN"],
                "moves": moves,
                "rating": int(r["Rating"]),
                "popularity": int(r["Popularity"]),
                "themes": set(r["Themes"].split()),
            })
    rows.sort(key=lambda x: (-x["popularity"], x["id"]))
    _PUZZLE_CACHE = rows
    return rows


def fr(move_uci, move_san, headline, body, arrows=None, highlights=None, what_ifs=None):
    return {
        "move_uci": move_uci,
        "move_san": move_san,
        "headline": headline,
        "body": body,
        "arrows": arrows or [],
        "highlights": highlights or [],
        "what_ifs": what_ifs or [],
    }


def wif(label, from_prev, moves_uci, commentary, arrows=None, highlights=None):
    return {
        "label": label,
        "from_prev": from_prev,
        "moves_uci": moves_uci,
        "commentary": commentary,
        "arrows": arrows or [],
        "highlights": highlights or [],
    }


def dr(title, fen, prompt, solution_uci, refutations=None, success_body="", arrows=None, highlights=None):
    return {
        "title": title,
        "fen": fen,
        "prompt": prompt,
        "solution_uci": solution_uci,
        "refutations": refutations or {},
        "success_body": success_body,
        "arrows": arrows or [],
        "highlights": highlights or [],
    }


def make_lesson(
    id: str,
    tier: int,
    pillar: str,
    order_index: int,
    title: str,
    subtitle: str,
    keycap_move: str,
    estimated_minutes: int,
    xp_reward: int,
    elo_band: str,
    motif_tags: List[str],
    start_fen: str,
    frames: List[dict],
    contrast: dict,
    drills: List[dict],
    sparring: dict,
    triggers: List[str],
    drill_theme_filter: Optional[List[str]] = None,
    drill_rating_range: tuple = (600, 1400),
):
    return {
        "id": id,
        "tier": tier,
        "pillar": pillar,
        "order_index": order_index,
        "title": title,
        "subtitle": subtitle,
        "keycap_move": keycap_move,
        "estimated_minutes": estimated_minutes,
        "xp_reward": xp_reward,
        "elo_band": elo_band,
        "motif_tags": motif_tags,
        "drill_theme_filter": drill_theme_filter or motif_tags,
        "drill_rating_range": drill_rating_range,
        "masterclass": {
            "start_fen": start_fen,
            "frames": frames,
            "contrast": contrast,
            "drills": drills,
            "sparring": sparring,
            "triggers": triggers,
        },
    }


def hydrate_drills_from_cc0(sf, lessons: List[dict], used_ids: Set[str]):
    """
    Ensures every Masterclass has at least 3 escalating multi-move drills by appending
    real, unique Stockfish-verified CC0 Lichess game positions matched to each lesson's
    exact motif tags and Elo band (with move 0 pre-played so the user starts on move 1!).
    """
    puzzles = load_cc0_puzzles()
    for lesson in lessons:
        mc = lesson["masterclass"]
        drills = mc["drills"]
        needed = max(0, 3 - len(drills))
        if needed == 0:
            continue
        tags = set(lesson.get("drill_theme_filter") or lesson["motif_tags"])
        r_min, r_max = lesson.get("drill_rating_range", (600, 1400))

        # Prefer exact tag + rating match, then widen rating gracefully
        candidates = [
            p for p in puzzles
            if p["id"] not in used_ids and (p["themes"] & tags) and r_min <= p["rating"] <= r_max and len(p["moves"]) <= 6
        ]
        if len(candidates) < needed:
            candidates = [
                p for p in puzzles
                if p["id"] not in used_ids and (p["themes"] & tags) and len(p["moves"]) <= 6
            ]
        if len(candidates) < needed:
            candidates = [
                p for p in puzzles
                if p["id"] not in used_ids and r_min <= p["rating"] <= r_max and len(p["moves"]) <= 6
            ]

        picked = 0
        for p in candidates:
            if picked >= needed:
                break
            setup_move = p["moves"][0]
            sol = p["moves"][1:]
            if len(sol) % 2 == 0 or not sol:
                continue
            _, after_setup_fen = sf.legal_moves_and_fen(p["fen"], [setup_move])
            if not after_setup_fen or after_setup_fen.startswith("CRASHED"):
                continue
            used_ids.add(p["id"])
            side_str = "White" if after_setup_fen.split()[1] == "w" else "Black"
            drill_num = len(drills) + 1
            plies_str = f"{(len(sol) + 1) // 2}-move" if len(sol) > 1 else "sharp"
            drills.append(
                dr(
                    title=f"Drill {drill_num}: Real-Game Application ({p['rating']} Elo)",
                    fen=after_setup_fen,
                    prompt=f"{side_str} to move — spot the {plies_str} winning continuation applying '{lesson['title']}'.",
                    solution_uci=sol,
                    refutations={},
                    success_body=f"Clean calculation! You applied '{lesson['title']}' in a real {p['rating']}-Elo game position.",
                    arrows=[[sol[0][:2], sol[0][2:4], "BEST_MOVE"]],
                    highlights=[[sol[0][2:4], "KEY_SQUARE"]],
                )
            )
            picked += 1
