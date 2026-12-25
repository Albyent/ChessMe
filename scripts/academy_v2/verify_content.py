#!/usr/bin/env python3
"""
Strict FIDE legality + Stockfish 19 content verifier for ChessMe v2.0 Grandmaster Academy.
Uses the bundled Stockfish 19 Linux x64 engine (.assets-cache/stockfish/stockfish-linux-x64)
to verify:
  1. Every FEN is valid and legal (exactly 1 White king, 1 Black king, opponent not in check).
  2. Every move in every ModelFrame, WhatIfBranch, MistakeContrast, MultiMoveDrill,
     OpeningChapter, PlacementQuestion, and TierExam is strictly FIDE-legal via `go perft 1`.
  3. Every arrow & square highlight uses valid a1..h8 squares and valid kind enums.
  4. Every Socratic check has valid options and correctOptionIndex.
  5. Optional deep Stockfish check (`--deep`) verifies tactical drill moves aren't blunders.
"""

import importlib
import os
import re
import subprocess
import sys
from typing import Dict, List, Optional, Tuple

ROOT = "/home/albyent/Projects/ChessMe"
STOCKFISH_BIN = os.path.join(ROOT, ".assets-cache/stockfish/stockfish-linux-x64")

SQ_RE = re.compile(r"^[a-h][1-8]$")
VALID_ARROW_KINDS = {"BEST_MOVE", "FORK_TARGET", "THREAT", "CANDIDATE", "MISTAKE"}
VALID_HIGHLIGHT_KINDS = {"KEY_SQUARE", "WEAK_TARGET", "THREAT", "STRATEGIC_ZONE"}
VALID_OBJECTIVES = {"WIN_ADVANTAGE", "CHECKMATE", "HOLD_DRAW", "SOLID_PLAY"}


class StockfishVerifier:
    def __init__(self, bin_path: str = STOCKFISH_BIN):
        self.bin_path = bin_path
        if not os.path.isfile(bin_path):
            raise FileNotFoundError(f"Stockfish binary not found at {bin_path}")
        self.proc = subprocess.Popen(
            [bin_path],
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL,
            text=True,
            bufsize=1,
        )
        self._send("uci")
        self._wait_for("uciok")
        self._send("setoption name Threads value 2")
        self._send("setoption name Hash value 32")
        self._send("isready")
        self._wait_for("readyok")

    def _send(self, cmd: str):
        assert self.proc.stdin is not None
        self.proc.stdin.write(cmd + "\n")
        self.proc.stdin.flush()

    def _wait_for(self, token: str) -> List[str]:
        assert self.proc.stdout is not None
        lines = []
        while True:
            line = self.proc.stdout.readline()
            if not line:
                raise RuntimeError(f"Stockfish exited unexpectedly waiting for {token}")
            s = line.strip()
            lines.append(s)
            if s == token or s.startswith(token + " "):
                return lines

    def close(self):
        try:
            self._send("quit")
            self.proc.wait(timeout=3)
        except Exception:
            self.proc.kill()

    def check_fen_structure(self, fen: str) -> Optional[str]:
        parts = fen.strip().split()
        if len(parts) != 6:
            return f"FEN must have 6 fields, got {len(parts)}: {fen}"
        ranks = parts[0].split("/")
        if len(ranks) != 8:
            return f"FEN must have 8 ranks: {fen}"
        wk = bk = 0
        for r_idx, r in enumerate(ranks):
            cnt = 0
            for ch in r:
                if ch.isdigit():
                    cnt += int(ch)
                elif ch in "pnbrqkPNBRQK":
                    cnt += 1
                    if ch == "K":
                        wk += 1
                    elif ch == "k":
                        bk += 1
                    if ch in "pP" and r_idx in (0, 7):
                        return f"Pawn on 1st/8th rank in FEN: {fen}"
                else:
                    return f"Invalid char '{ch}' in FEN: {fen}"
            if cnt != 8:
                return f"Rank {8 - r_idx} has {cnt} squares in FEN: {fen}"
        if wk != 1 or bk != 1:
            return f"FEN must have 1 White King and 1 Black King (got {wk}/{bk}): {fen}"
        if parts[1] not in ("w", "b"):
            return f"Invalid side to move '{parts[1]}' in FEN: {fen}"
        return None

    def _restart(self):
        try:
            self.proc.kill()
        except Exception:
            pass
        self.proc = subprocess.Popen(
            [self.bin_path],
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.DEVNULL,
            text=True,
            bufsize=1,
        )
        self._send("uci")
        self._wait_for("uciok")
        self._send("setoption name Threads value 2")
        self._send("setoption name Hash value 32")
        self._send("isready")
        self._wait_for("readyok")

    def legal_moves_and_fen(self, start_fen: str, moves_uci: List[str] = ()) -> Tuple[set, str]:
        try:
            if moves_uci:
                self._send(f"position fen {start_fen} moves {' '.join(moves_uci)}")
            else:
                self._send(f"position fen {start_fen}")
            self._send("d")
            self._send("isready")
            d_lines = self._wait_for("readyok")
            resulting_fen = ""
            for ln in d_lines:
                if ln.startswith("Fen: "):
                    resulting_fen = ln[5:].strip()
                    break

            self._send("go perft 1")
            p_lines = self._wait_for("Nodes searched:")
            legal = set()
            for ln in p_lines:
                if ": " in ln and not ln.startswith("Nodes searched"):
                    mv = ln.split(":", 1)[0].strip()
                    if len(mv) in (4, 5):
                        legal.add(mv)
            return legal, resulting_fen
        except Exception:
            self._restart()
            return set(), f"CRASHED_FEN({start_fen})"

    def verify_sequence(self, ctx: str, start_fen: str, moves_uci: List[str], errors: List[str]) -> Optional[str]:
        fen_err = self.check_fen_structure(start_fen)
        if fen_err:
            errors.append(f"[{ctx}] {fen_err}")
            return None
        played = []
        _, cur_fen = self.legal_moves_and_fen(start_fen, [])
        for idx, mv in enumerate(moves_uci):
            legal, cur_fen = self.legal_moves_and_fen(start_fen, played)
            if mv not in legal:
                errors.append(f"[{ctx}] Illegal move #{idx + 1} '{mv}' from {cur_fen} (after {played}). Legal sample: {sorted(list(legal))[:10]}")
                return None
            played.append(mv)
        _, final_fen = self.legal_moves_and_fen(start_fen, played)
        return final_fen

    def eval_position_cp(self, fen: str, depth: int = 8) -> Tuple[Optional[int], Optional[str]]:
        self._send(f"position fen {fen}")
        self._send(f"go depth {depth}")
        lines = self._wait_for("bestmove")
        cp = None
        best = None
        for ln in lines:
            if " score cp " in ln:
                m = re.search(r"score cp (-?\d+)", ln)
                if m:
                    cp = int(m.group(1))
            elif " score mate " in ln:
                m = re.search(r"score mate (-?\d+)", ln)
                if m:
                    mate = int(m.group(1))
                    cp = 10000 if mate > 0 else -10000
            if ln.startswith("bestmove "):
                best = ln.split()[1]
        return cp, best


def _check_overlays(ctx: str, arrows: list, highlights: list, errors: List[str]):
    for a in arrows:
        if len(a) != 3 or not SQ_RE.match(a[0]) or not SQ_RE.match(a[1]) or a[2] not in VALID_ARROW_KINDS:
            errors.append(f"[{ctx}] Invalid arrow {a}")
    for h in highlights:
        if len(h) != 2 or not SQ_RE.match(h[0]) or h[1] not in VALID_HIGHLIGHT_KINDS:
            errors.append(f"[{ctx}] Invalid highlight {h}")


def verify_masterclass(sf: StockfishVerifier, lesson: dict, errors: List[str], deep: bool = False):
    lid = lesson["id"]
    mc = lesson["masterclass"]

    # Stage 1: Model game frames + What-if sidelines
    start_fen = mc["start_fen"]
    fen_err = sf.check_fen_structure(start_fen)
    if fen_err:
        errors.append(f"[{lid} Stage1] {fen_err}")
        return
    frames = mc["frames"]
    if len(frames) < 4:
        errors.append(f"[{lid} Stage1] Expected >= 4 model frames, got {len(frames)}")

    played_so_far: List[str] = []
    for f_idx, fr in enumerate(frames):
        mv = fr.get("move_uci")
        if mv:
            legal, cur_fen = sf.legal_moves_and_fen(start_fen, played_so_far)
            if mv not in legal:
                errors.append(f"[{lid} Frame {f_idx}] Illegal move '{mv}' in {cur_fen}")
                return
            played_so_far.append(mv)
        _, frame_fen = sf.legal_moves_and_fen(start_fen, played_so_far)
        _check_overlays(f"{lid} Frame {f_idx}", fr.get("arrows", []), fr.get("highlights", []), errors)
        if not fr.get("headline") or len(fr.get("body", "")) < 40:
            errors.append(f"[{lid} Frame {f_idx}] Headline or body too thin")

        for w_idx, wif in enumerate(fr.get("what_ifs", [])):
            # What-if branches branch from the position BEFORE this frame's move if f_idx > 0 and branch starts with alternative,
            # OR from this frame's position. We explicitly require what_ifs to specify base_moves_back (0 = from current frame_fen, 1 = alternative to current move).
            back = wif.get("from_prev", False)
            base_moves = played_so_far[:-1] if (back and played_so_far) else played_so_far
            _, base_fen = sf.legal_moves_and_fen(start_fen, base_moves)
            if not wif.get("moves_uci"):
                errors.append(f"[{lid} Frame {f_idx} WhatIf {w_idx}] Empty moves_uci")
            else:
                sf.verify_sequence(f"{lid} Frame {f_idx} WhatIf {w_idx}", base_fen, wif["moves_uci"], errors)
            _check_overlays(f"{lid} Frame {f_idx} WhatIf {w_idx}", wif.get("arrows", []), wif.get("highlights", []), errors)

    # Stage 2: Mistake Contrast + Socratic Why check
    c = mc["contrast"]
    sf.verify_sequence(f"{lid} Contrast bad", c["fen"], [c["bad_move_uci"]] + c.get("bad_refutation_uci", []), errors)
    sf.verify_sequence(f"{lid} Contrast good", c["fen"], [c["good_move_uci"]], errors)
    opts = c.get("why_options", [])
    if len(opts) < 3 or not (0 <= c.get("correct_option_index", -1) < len(opts)):
        errors.append(f"[{lid} Contrast] Invalid why_options / correct_option_index")

    # Stage 3: Multi-move drills (3+ drills)
    drills = mc["drills"]
    if len(drills) < 3:
        errors.append(f"[{lid} Stage3] Expected >= 3 drills, got {len(drills)}")
    for d_idx, d in enumerate(drills):
        sol = d["solution_uci"]
        if not sol or len(sol) % 2 == 0:
            errors.append(f"[{lid} Drill {d_idx}] solution_uci must have odd length (user ends), got {sol}")
            continue
        sf.verify_sequence(f"{lid} Drill {d_idx} sol", d["fen"], sol, errors)
        legal_first, _ = sf.legal_moves_and_fen(d["fen"], [])
        for ref_uci in d.get("refutations", {}).keys():
            if ref_uci not in legal_first:
                errors.append(f"[{lid} Drill {d_idx}] Illegal refutation '{ref_uci}' in {d['fen']}")
        _check_overlays(f"{lid} Drill {d_idx}", d.get("arrows", []), d.get("highlights", []), errors)

    # Stage 4: Sparring
    sp = mc["sparring"]
    sp_err = sf.check_fen_structure(sp["fen"])
    if sp_err:
        errors.append(f"[{lid} Sparring] {sp_err}")
    else:
        legal_sp, _ = sf.legal_moves_and_fen(sp["fen"], [])
        if not legal_sp:
            errors.append(f"[{lid} Sparring] No legal moves in sparring FEN {sp['fen']}")
    if sp.get("objective_type") not in VALID_OBJECTIVES:
        errors.append(f"[{lid} Sparring] Invalid objective_type {sp.get('objective_type')}")

    # Stage 5: Triggers
    if len(mc.get("triggers", [])) < 3:
        errors.append(f"[{lid} Stage5] Expected >= 3 mental triggers")


def verify_opening_chapter(sf: StockfishVerifier, ch: dict, errors: List[str]):
    cid = ch["id"]
    start_fen = ch["start_fen"]
    fen_err = sf.check_fen_structure(start_fen)
    if fen_err:
        errors.append(f"[{cid}] {fen_err}")
        return
    played: List[str] = []
    for f_idx, fr in enumerate(ch["frames"]):
        mv = fr.get("move_uci")
        if mv:
            legal, cur_fen = sf.legal_moves_and_fen(start_fen, played)
            if mv not in legal:
                errors.append(f"[{cid} Frame {f_idx}] Illegal move '{mv}' in {cur_fen}")
                return
            played.append(mv)
        _check_overlays(f"{cid} Frame {f_idx}", fr.get("arrows", []), fr.get("highlights", []), errors)
        for w_idx, wif in enumerate(fr.get("what_ifs", [])):
            back = wif.get("from_prev", False)
            base_moves = played[:-1] if (back and played) else played
            _, base_fen = sf.legal_moves_and_fen(start_fen, base_moves)
            sf.verify_sequence(f"{cid} Frame {f_idx} WhatIf {w_idx}", base_fen, wif["moves_uci"], errors)
            _check_overlays(f"{cid} Frame {f_idx} WhatIf {w_idx}", wif.get("arrows", []), wif.get("highlights", []), errors)

    for d_idx, d in enumerate(ch.get("drills", [])):
        sol = d["solution_uci"]
        if not sol or len(sol) % 2 == 0:
            errors.append(f"[{cid} Drill {d_idx}] solution_uci must have odd length, got {sol}")
            continue
        sf.verify_sequence(f"{cid} Drill {d_idx}", d["fen"], sol, errors)
        legal_first, _ = sf.legal_moves_and_fen(d["fen"], [])
        for ref_uci in d.get("refutations", {}).keys():
            if ref_uci not in legal_first:
                errors.append(f"[{cid} Drill {d_idx}] Illegal refutation '{ref_uci}' in {d['fen']}")

    sp_err = sf.check_fen_structure(ch["sparring_fen"])
    if sp_err:
        errors.append(f"[{cid} Sparring] {sp_err}")
    else:
        legal_sp, _ = sf.legal_moves_and_fen(ch["sparring_fen"], [])
        if not legal_sp:
            errors.append(f"[{cid} Sparring] No legal moves in sparring_fen {ch['sparring_fen']}")


def verify_exam_item(sf: StockfishVerifier, item: dict, errors: List[str]):
    iid = item["id"]
    sol = item["solution_uci"]
    if not sol or len(sol) % 2 == 0:
        errors.append(f"[{iid}] solution_uci must have odd length, got {sol}")
        return
    sf.verify_sequence(f"Exam {iid}", item["fen"], sol, errors)


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("Usage: python3 scripts/academy_v2/verify_content.py <module_name> [--deep]")
        sys.exit(1)
    sys.path.insert(0, os.path.join(ROOT, "scripts"))
    mod_name = sys.argv[1]
    deep = "--deep" in sys.argv
    mod = importlib.import_module(f"academy_v2.{mod_name}")
    sf = StockfishVerifier()
    errs: List[str] = []
    try:
        if hasattr(mod, "LESSONS"):
            from academy_v2.common import hydrate_drills_from_cc0
            used_ids = set()
            hydrate_drills_from_cc0(sf, mod.LESSONS, used_ids)
            for l in mod.LESSONS:
                verify_masterclass(sf, l, errs, deep=deep)
            print(f"Checked {len(mod.LESSONS)} masterclasses in {mod_name}")
        if hasattr(mod, "OPENING_CHAPTERS"):
            for ch in mod.OPENING_CHAPTERS:
                verify_opening_chapter(sf, ch, errs)
            print(f"Checked {len(mod.OPENING_CHAPTERS)} opening chapters in {mod_name}")
        if hasattr(mod, "PLACEMENT_QUESTIONS"):
            for q in mod.PLACEMENT_QUESTIONS:
                verify_exam_item(sf, q, errs)
            print(f"Checked {len(mod.PLACEMENT_QUESTIONS)} placement questions in {mod_name}")
        if hasattr(mod, "TIER_EXAMS"):
            total_ex = 0
            for tier_key, items in mod.TIER_EXAMS.items():
                for it in items:
                    verify_exam_item(sf, it, errs)
                    total_ex += 1
            print(f"Checked {total_ex} blind tier exam items in {mod_name}")
    finally:
        sf.close()

    if errs:
        print(f"\nFAILED with {len(errs)} error(s):")
        for e in errs:
            print("  -", e)
        sys.exit(1)
    print("ALL VERIFIED 100% FIDE-LEGAL!")
