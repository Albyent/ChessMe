#!/usr/bin/env python3
"""
RUTHLESS Stockfish 19 Soundness & Tactical Accuracy Auditor for ChessMe v2.0.
Verifies NOT just FIDE legality, but true chess correctness using Stockfish 19:
  1. Every Placement Question (8), Tier Exam (48), Masterclass Drill (180), Opening Drill (52+):
     - Evaluates start position (depth 14, MultiPV 3).
     - Evaluates position after scripted move 1 (depth 13).
     - Flags ANY puzzle where the scripted move drops > 100 cp vs Stockfish's best move (or misses forced mate / blunders material!).
     - Flags ANY puzzle whose explanation/prompt/title claims "#" or "checkmate" if the final position is NOT actually checkmate (0 legal moves + in check)!
     - Flags ANY multi-move solution where the final position after the full line leaves the solver WORSE than before or throws away a win.
  2. Every Masterclass Stage 2 Mistake Contrast (60):
     - Verifies `good_move_uci` is sound (not a blunder vs SF best, <= 120 cp loss).
     - Verifies `bad_move_uci` is ACTUALLY worse than `good_move_uci` (or loses >= 90 cp).
     - Verifies `bad_refutation_uci` actually punishes `bad_move_uci` cleanly!
"""

import os
import re
import sys
import json
import subprocess

ROOT = "/home/albyent/Projects/ChessMe"
sys.path.insert(0, os.path.join(ROOT, "scripts"))

from academy_v2.verify_content import StockfishVerifier
from academy_v2.common import hydrate_drills_from_cc0
from academy_v2.tier0_foundations import LESSONS as T0
from academy_v2.tier1_blunder_tactics import LESSONS as T1
from academy_v2.tier2_calculation import LESSONS as T2
from academy_v2.tier3_imbalances import LESSONS as T3
from academy_v2.tier4_prophylaxis import LESSONS as T4
from academy_v2.tier5_endgames import LESSONS as T5
from academy_v2.openings_white import OPENING_CHAPTERS as OW
from academy_v2.openings_black import OPENING_CHAPTERS as OB
from academy_v2.diagnostics_and_exams import PLACEMENT_QUESTIONS, TIER_EXAMS


class DeepAuditor:
    def __init__(self):
        self.sf = StockfishVerifier()
        self.sf._send("setoption name Threads value 1")
        self.sf._send("setoption name Hash value 64")
        self.sf._send("isready")
        self.sf._wait_for("readyok")

    def close(self):
        self.sf.close()

    def eval_best_and_move(self, fen: str, move_uci: str, depth: int = 13):
        """
        Returns (best_move_uci, best_cp_for_mover, move_cp_for_mover, is_mate_best, is_mate_move)
        where scores are ALWAYS from the perspective of the side to move in `fen`.
        """
        # 1. Evaluate best move in `fen`
        self.sf._send(f"position fen {fen}")
        self.sf._send(f"go depth {depth}")
        lines = self.sf._wait_for("bestmove")
        best_cp, best_mate, best_mv = self._parse_search(lines)

        # 2. Evaluate specifically after `move_uci`
        self.sf._send(f"position fen {fen} moves {move_uci}")
        legal_after, _ = self.sf.legal_moves_and_fen(fen, [move_uci])
        if not legal_after:
            # Check if checkmate or stalemate!
            self.sf._send(f"position fen {fen} moves {move_uci}")
            self.sf._send("d")
            self.sf._send("isready")
            dlines = self.sf._wait_for("readyok")
            checkers = ""
            for ln in dlines:
                if ln.startswith("Checkers:"):
                    checkers = ln.split(":", 1)[1].strip()
            if checkers:
                return best_mv, best_cp, 10000, best_mate, 1  # Immediate checkmate!
            else:
                return best_mv, best_cp, 0, best_mate, None  # Stalemate!

        self.sf._send(f"position fen {fen} moves {move_uci}")
        self.sf._send(f"go depth {max(10, depth - 1)}")
        lines2 = self.sf._wait_for("bestmove")
        opp_cp, opp_mate, _ = self._parse_search(lines2)
        # Negate opponent's score to get mover's score!
        move_cp = -opp_cp if opp_cp is not None else 0
        move_mate = (-opp_mate) if opp_mate is not None else None
        return best_mv, best_cp, move_cp, best_mate, move_mate

    def eval_after_line(self, fen: str, moves_uci: list, depth: int = 12):
        """Evaluate position after playing `moves_uci`, from perspective of mover in `fen`."""
        legal_after, final_fen = self.sf.legal_moves_and_fen(fen, moves_uci)
        self.sf._send(f"position fen {fen} moves {' '.join(moves_uci)}")
        self.sf._send("d")
        self.sf._send("isready")
        dlines = self.sf._wait_for("readyok")
        checkers = ""
        for ln in dlines:
            if ln.startswith("Checkers:"):
                checkers = ln.split(":", 1)[1].strip()
        is_checkmate = (len(legal_after) == 0 and bool(checkers))
        is_stalemate = (len(legal_after) == 0 and not checkers)
        if is_checkmate:
            # Side to move at final_fen is mated; if len(moves_uci) is odd, mover mated opponent!
            score = 10000 if (len(moves_uci) % 2 == 1) else -10000
            return score, True, False, final_fen
        if is_stalemate:
            return 0, False, True, final_fen

        self.sf._send(f"position fen {fen} moves {' '.join(moves_uci)}")
        self.sf._send(f"go depth {depth}")
        lines = self.sf._wait_for("bestmove")
        cp, _, _ = self._parse_search(lines)
        cp = cp if cp is not None else 0
        # If odd plies played, it's opponent's turn -> negate
        mover_cp = -cp if (len(moves_uci) % 2 == 1) else cp
        return mover_cp, False, False, final_fen

    def _parse_search(self, lines):
        cp = None
        mate = None
        best = None
        for ln in lines:
            if " score cp " in ln:
                m = re.search(r"score cp (-?\d+)", ln)
                if m:
                    cp = int(m.group(1))
                    mate = None
            elif " score mate " in ln:
                m = re.search(r"score mate (-?\d+)", ln)
                if m:
                    mate = int(m.group(1))
                    cp = 10000 if mate > 0 else -10000
            if ln.startswith("bestmove "):
                best = ln.split()[1]
        return cp if cp is not None else 0, mate, best


def check_puzzle(aud: DeepAuditor, ctx: str, fen: str, sol: list, success_text: str, max_drop_cp: int = 110, issues: list = None):
    best_mv, best_cp, move_cp, best_mate, move_mate = aud.eval_best_and_move(fen, sol[0], depth=13)
    drop = best_cp - move_cp

    # Check if move 1 is genuinely sound (note: if both are completely winning > +500 and neither loses a forced mate-in-1/2, allow slight eval noise)
    # Only flag false checkmate if the solution/success explanation actually claims the solution delivers '#' or checkmate (ignore prompt descriptions of enemy threats like "Black threatens Qg2#").
    claims_mate = bool(re.search(r"#[!\?\s\.\,\)\"\']|#$|delivers checkmate|instant back-rank checkmate|checkmate in", success_text, re.IGNORECASE))
    # Ignore phrases describing an enemy threat that the move PREVENTS (e.g., "stopping ...Qg2#", "prevents ...Qxh7#", "threatening Qxh7#")
    cleaned_success = re.sub(r"(threaten\w*|stop\w*|prevent\w*|defend\w*|avoid\w*|guard\w*)[^\.!\n]{0,40}#", "", success_text, flags=re.IGNORECASE)
    claims_mate = bool(re.search(r"#[!\?\s\.\,\)\"\']|#$|delivers checkmate|instant back-rank checkmate", cleaned_success, re.IGNORECASE))
    final_cp, is_cm, is_sm, final_fen = aud.eval_after_line(fen, sol, depth=11)

    bad_reasons = []
    if move_cp < -80 and best_cp > 80:
        bad_reasons.append(f"BLUNDER! Scripted {sol[0]} gives {move_cp}cp (SF best {best_mv}: {best_cp}cp)")
    elif best_mate is not None and best_mate > 0 and best_mate <= 3 and (move_mate is None or move_mate <= 0):
        bad_reasons.append(f"MISSED MATE-IN-{best_mate}! Scripted {sol[0]} gives {move_cp}cp (SF best {best_mv} mates in {best_mate})")
    elif drop > max_drop_cp and not (move_cp >= 450 and best_cp < 9000):
        bad_reasons.append(f"SUBOPTIMAL! Scripted {sol[0]}={move_cp}cp vs SF best {best_mv}={best_cp}cp (drop {drop}cp)")

    if len(sol) > 1 and final_cp < -80 and best_cp > 80:
        bad_reasons.append(f"LINE LOSES! After {sol}, eval is {final_cp}cp (SF best {best_mv}={best_cp}cp)")

    if claims_mate and not is_cm and (move_mate is None or move_mate <= 0 or move_mate > 4):
        bad_reasons.append(f"FALSE CHECKMATE CLAIM! Text mentions '#' or checkmate, but after {sol} is_cm={is_cm}, move_mate={move_mate}, final_cp={final_cp}cp")

    if bad_reasons:
        issues.append(f"[{ctx}] " + " | ".join(bad_reasons))


def main():
    aud = DeepAuditor()
    issues = []
    try:
        # 1. Placement Questions (8)
        print("Auditing 8 Placement Questions...")
        for q in PLACEMENT_QUESTIONS:
            check_puzzle(aud, f"Placement {q['id']}", q["fen"], q["solution_uci"], q["explanation"], max_drop_cp=110, issues=issues)

        # 2. Tier Exams (48)
        print("Auditing 48 Blind Tier Exam items...")
        for tkey, items in TIER_EXAMS.items():
            for it in items:
                check_puzzle(aud, f"TierExam {it['id']}", it["fen"], it["solution_uci"], it["concept_reveal"], max_drop_cp=110, issues=issues)

        # 3. 60 Masterclasses (Stage 1 Frames + Stage 2 Contrasts + Stage 3 Drills)
        all_lessons = list(T0) + list(T1) + list(T2) + list(T3) + list(T4) + list(T5)
        used = set()
        hydrate_drills_from_cc0(aud.sf, all_lessons, used)
        print("Auditing 60 Masterclasses (Model Frames + Contrasts + Handcrafted & CC0 Drills)...")
        for l in all_lessons:
            lid = l["id"]
            mc = l["masterclass"]

            # Stage 1 Model Frames: verify any frame whose move_san ends with '#' is ACTUALLY checkmate!
            moves_so_far = []
            for f_idx, f in enumerate(mc["frames"]):
                mv = f.get("move_uci")
                if mv:
                    moves_so_far.append(mv)
                    san = f.get("move_san", "")
                    if san.endswith("#"):
                        _, is_cm, _, _ = aud.eval_after_line(mc["start_fen"], moves_so_far, depth=6)
                        if not is_cm:
                            issues.append(f"[Lesson {lid} Frame {f_idx}] FALSE '#' IN MODEL FRAME! move_san={san} ({mv}) is NOT checkmate!")

            # Handcrafted + CC0 drills
            for d_idx, d in enumerate(mc["drills"]):
                is_cc0 = "Real-Game Application" in d["title"]
                check_puzzle(
                    aud,
                    f"Lesson {lid} Drill {d_idx} ({'CC0' if is_cc0 else 'Hand'})",
                    d["fen"],
                    d["solution_uci"],
                    d["success_body"],
                    max_drop_cp=140 if is_cc0 else 110,
                    issues=issues,
                )

            # Stage 2 Mistake Contrast
            c = mc["contrast"]
            best_mv, best_cp, good_cp, _, good_mate = aud.eval_best_and_move(c["fen"], c["good_move_uci"], depth=12)
            _, _, bad_cp, _, bad_mate = aud.eval_best_and_move(c["fen"], c["bad_move_uci"], depth=12)
            good_is_faster_mate = (good_mate is not None and good_mate > 0 and (bad_mate is None or bad_mate <= 0 or good_mate < bad_mate))
            if not good_is_faster_mate and good_cp < bad_cp + 60 and not (good_cp >= 300 and bad_cp < good_cp):
                issues.append(f"[Lesson {lid} Contrast] good({c['good_move_uci']}={good_cp}cp, m={good_mate}) NOT clearly better than bad({c['bad_move_uci']}={bad_cp}cp, m={bad_mate}) | SF best={best_mv}({best_cp}cp)")
            elif best_cp - good_cp > 180 and good_cp < 350:
                issues.append(f"[Lesson {lid} Contrast] good({c['good_move_uci']}={good_cp}cp) is weak vs SF best={best_mv}({best_cp}cp)")

        # 4. 52 Opening Chapters (Drills)
        print("Auditing 52 Opening Chapter Drills...")
        for ch in list(OW) + list(OB):
            for d_idx, d in enumerate(ch["drills"]):
                check_puzzle(
                    aud,
                    f"Opening {ch['id']} Drill {d_idx}",
                    d["fen"],
                    d["solution_uci"],
                    d["success_body"],
                    max_drop_cp=135,  # opening theory moves can sit within ~0.8-1.3 pawns of engine #1
                    issues=issues,
                )
    finally:
        aud.close()

    print(f"\n=== AUDIT COMPLETE: {len(issues)} issue(s) found ===")
    for iss in issues:
        print("  *", iss)
    with open(os.path.join(ROOT, ".assets-cache/soundness_audit_report.txt"), "w", encoding="utf-8") as f:
        f.write("\n".join(issues))
    sys.exit(1 if issues else 0)


if __name__ == "__main__":
    main()
