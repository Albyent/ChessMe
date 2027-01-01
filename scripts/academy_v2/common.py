"""Shared builders for lessons, variations, and drills."""
from typing import List, Optional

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
