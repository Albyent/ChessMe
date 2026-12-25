#!/usr/bin/env python3
"""
Generates the 12 bespoke 'Pop Sticker' chess piece SVGs & Android Vector Drawables
(piece_sticker_{w,b}{k,q,r,b,n,p}.xml) matching the exact Really Bad Chess / Pop Duotone
chunky flat-vector silhouette & white die-cut sticker halo aesthetic:
  - Pawn: compact round head + chubby bell torso + rounded pill base bar
  - Rook: 3-merlon castle turret slightly narrower than flared trapezoid body + curved base bar
  - Knight: blocky arched horse head with crisp triangular ear, angled snout, eye dash & curved base bar
  - Bishop: dome mitre with perched ball finial, bold '+' cross, and M-waved S-curve ribbon wings with center notch
  - Queen: iconic 4-point splayed crown with 4 bold balls (2 tall inner, 2 outer) + curved base bar
  - King: wide royal 2-lobe crown with crisp '+' cross on top (white center bulb on white king) + curved base bar
  - Crisp white die-cut sticker halo around every outer contour
"""

import os

OUT_VD_DIR = "/home/albyent/Projects/ChessMe/core/designsystem/src/main/res/drawable"
OUT_SVG_DIR = "/home/albyent/Projects/ChessMe/.assets-cache/pieces/pop_sticker"
os.makedirs(OUT_VD_DIR, exist_ok=True)
os.makedirs(OUT_SVG_DIR, exist_ok=True)

INK = "#141414"
WHITE = "#FFFFFF"

def circle_path(cx, cy, r):
    return (
        f"M {cx - r:.2f},{cy:.2f} "
        f"a {r:.2f},{r:.2f} 0 1,0 {2*r:.2f},0 "
        f"a {r:.2f},{r:.2f} 0 1,0 {-2*r:.2f},0 Z"
    )

def piece_spec(piece_code, is_white):
    """
    Returns (halo_paths, main_paths) on a 56x56 viewport.
    """
    sw = 2.85

    if piece_code == "p":
        # Compact chubby bell pawn matching d2, e2, f1
        head = circle_path(28.0, 18.2, 5.8)
        body = (
            "M 23.4,23.2 "
            "C 20.6,27.4 17.6,32.6 16.6,39.2 "
            "L 39.4,39.2 "
            "C 38.4,32.6 35.4,27.4 32.6,23.2 Z"
        )
        base = (
            "M 16.4,39.2 L 39.6,39.2 L 39.6,43.2 "
            "C 39.6,45.2 37.8,46.4 35.4,46.4 "
            "L 20.6,46.4 C 18.2,46.4 16.4,45.2 16.4,43.2 Z"
        )
        halo = [head, body, base]
        if is_white:
            main = [
                {"d": body, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": head, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": base, "fill": WHITE, "stroke": INK, "sw": sw},
            ]
        else:
            main = [
                {"d": body, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": head, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": base, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": "M 17.6,39.2 L 38.4,39.2", "fill": None, "stroke": WHITE, "sw": 2.3},
            ]
        return halo, main

    if piece_code == "r":
        # Tapered 3-merlon castle rook matching g8, a1, d1
        turret = (
            "M 16.2,10.6 L 21.6,10.6 L 21.6,14.8 L 25.2,14.8 L 25.2,10.6 "
            "L 30.8,10.6 L 30.8,14.8 L 34.4,14.8 L 34.4,10.6 L 39.8,10.6 "
            "L 39.8,21.0 L 16.2,21.0 Z"
        )
        shaft = (
            "M 18.8,21.0 L 37.2,21.0 L 38.6,34.0 "
            "C 41.2,35.6 43.2,37.4 43.2,39.8 L 12.8,39.8 "
            "C 12.8,37.4 14.8,35.6 17.4,34.0 Z"
        )
        base = (
            "M 12.8,39.8 Q 28.0,42.4 43.2,39.8 "
            "L 43.2,44.6 Q 28.0,47.6 12.8,44.6 Z"
        )
        halo = [turret, shaft, base]
        if is_white:
            main = [
                {"d": shaft, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": turret, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": base, "fill": WHITE, "stroke": INK, "sw": sw},
            ]
        else:
            main = [
                {"d": shaft, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": turret, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": base, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": "M 13.8,39.8 Q 28.0,42.6 42.2,39.8", "fill": None, "stroke": WHITE, "sw": 2.4},
            ]
        return halo, main

    if piece_code == "n":
        # Blocky horse head with crisp ear, angled snout, jaw tuck & curved base band (a2, g1, c8, f8)
        body = (
            "M 17.2,39.6 "
            "C 17.4,35.4 20.6,32.2 25.4,29.6 "
            "C 22.4,29.2 18.6,31.2 15.2,31.4 "
            "C 11.8,31.6 9.6,29.0 10.6,25.6 "
            "C 11.8,21.8 17.2,17.2 22.8,13.6 "
            "C 24.4,12.6 25.8,12.0 27.0,11.6 "
            "L 29.2,7.8 L 32.8,12.0 "
            "C 39.0,14.8 42.8,22.2 42.8,39.6 Z"
        )
        base = (
            "M 16.6,39.6 Q 29.8,41.8 43.0,39.6 "
            "L 43.0,44.6 Q 29.8,47.0 16.6,44.6 Z"
        )
        halo = [body, base]
        if is_white:
            main = [
                {"d": body, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": base, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": "M 22.2,20.2 L 25.4,18.4", "fill": None, "stroke": INK, "sw": 2.7},
                {"d": circle_path(14.6, 26.8, 1.3), "fill": INK, "stroke": None, "sw": 0.0},
                {"d": "M 25.4,29.6 C 28.2,28.0 30.2,25.8 31.2,23.2", "fill": None, "stroke": INK, "sw": 2.4},
            ]
        else:
            main = [
                {"d": body, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": base, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": "M 22.0,20.6 L 25.4,18.2", "fill": None, "stroke": WHITE, "sw": 2.6},
                {"d": circle_path(14.8, 26.8, 1.1), "fill": WHITE, "stroke": None, "sw": 0.0},
                {"d": "M 17.4,39.6 Q 29.8,42.0 42.2,39.6", "fill": None, "stroke": WHITE, "sw": 2.5},
            ]
        return halo, main

    if piece_code == "b":
        # Wide dome mitre + perched round ball + crisp '+' cross + distinct M-waved S-curve ribbon wings with center arch
        finial = circle_path(28.0, 11.4, 3.2)
        mitre = (
            "M 28.0,14.4 "
            "C 21.0,16.8 16.4,22.8 17.0,29.0 "
            "C 17.4,32.2 19.4,33.8 20.8,34.8 "
            "L 35.2,34.8 "
            "C 36.6,33.8 38.6,32.2 39.0,29.0 "
            "C 39.6,22.8 35.0,16.8 28.0,14.4 Z"
        )
        # Pronounced double-wave ribbon with deep central inverted-V arch matching b7, d7, e7, f2, g2
        ribbons = (
            "M 28.0,39.8 "
            "C 25.2,44.4 20.6,45.6 17.0,43.0 "
            "C 14.8,41.4 13.0,42.8 11.4,44.4 "
            "C 10.2,45.4 8.4,44.4 8.6,42.4 "
            "C 8.8,39.8 12.0,38.0 15.8,38.8 "
            "C 18.8,39.4 20.6,37.4 22.0,35.6 "
            "L 34.0,35.6 "
            "C 35.4,37.4 37.2,39.4 40.2,38.8 "
            "C 44.0,38.0 47.2,39.8 47.4,42.4 "
            "C 47.6,44.4 45.8,45.4 44.6,44.4 "
            "C 43.0,42.8 41.2,41.4 39.0,43.0 "
            "C 35.4,45.6 30.8,44.4 28.0,39.8 Z"
        )
        cross_v = "M 28.0,21.6 L 28.0,28.8"
        cross_h = "M 24.4,25.2 L 31.6,25.2"
        halo = [finial, mitre, ribbons]
        if is_white:
            main = [
                {"d": ribbons, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": mitre, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": finial, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": cross_v, "fill": None, "stroke": INK, "sw": 2.7},
                {"d": cross_h, "fill": None, "stroke": INK, "sw": 2.7},
            ]
        else:
            main = [
                {"d": ribbons, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": mitre, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": finial, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": cross_v, "fill": None, "stroke": WHITE, "sw": 2.8},
                {"d": cross_h, "fill": None, "stroke": WHITE, "sw": 2.8},
                {"d": "M 20.4,35.2 L 35.6,35.2", "fill": None, "stroke": WHITE, "sw": 2.4},
            ]
        return halo, main

    if piece_code == "q":
        # Iconic 4-POINT splayed crown with 4 circular balls (2 tall inner, 2 shorter outer) matching a8, b8, d8, h8, b1, c1, h1!
        balls = [
            circle_path(9.6, 20.4, 2.8),
            circle_path(21.4, 12.6, 2.9),
            circle_path(34.6, 12.6, 2.9),
            circle_path(46.4, 20.4, 2.8),
        ]
        crown = (
            "M 16.6,38.4 "
            "L 11.2,22.8 L 20.4,30.0 "
            "L 21.8,15.6 L 28.0,28.8 "
            "L 34.2,15.6 L 35.6,30.0 "
            "L 44.8,22.8 L 39.4,38.4 Z"
        )
        base = (
            "M 16.2,39.2 Q 28.0,42.0 39.8,39.2 "
            "L 39.8,44.4 Q 28.0,47.2 16.2,44.4 Z"
        )
        halo = balls + [crown, base]
        if is_white:
            main = (
                [{"d": crown, "fill": WHITE, "stroke": INK, "sw": sw}]
                + [{"d": b, "fill": WHITE, "stroke": INK, "sw": 2.5} for b in balls]
                + [{"d": base, "fill": WHITE, "stroke": INK, "sw": sw}]
            )
        else:
            main = (
                [{"d": crown, "fill": INK, "stroke": INK, "sw": 2.0}]
                + [{"d": b, "fill": INK, "stroke": INK, "sw": 1.4} for b in balls]
                + [{"d": base, "fill": INK, "stroke": INK, "sw": 2.0}]
                + [{"d": "M 17.0,39.2 Q 28.0,42.0 39.0,39.2", "fill": None, "stroke": WHITE, "sw": 2.5}]
            )
        return halo, main

    if piece_code == "k":
        # Wide royal 2-lobe crown + distinct crisp '+' cross on top + curved base bar matching e8 & e1!
        cross = (
            "M 26.0,8.2 L 30.0,8.2 L 30.0,11.6 L 33.4,11.6 "
            "L 33.4,15.6 L 30.0,15.6 L 30.0,21.0 L 26.0,21.0 "
            "L 26.0,15.6 L 22.6,15.6 L 22.6,11.6 L 26.0,11.6 Z"
        )
        lobes = (
            "M 16.4,39.0 "
            "C 9.6,34.4 8.2,26.4 11.4,21.8 "
            "C 14.4,17.6 22.4,18.2 28.0,22.8 "
            "C 33.6,18.2 41.6,17.6 44.6,21.8 "
            "C 47.8,26.4 46.4,34.4 39.6,39.0 Z"
        )
        # Subtle center bulb visible on white king (e1)
        center_bulb = (
            "M 28.0,20.2 "
            "C 24.4,21.6 23.6,26.8 25.4,32.6 "
            "L 28.0,38.8 L 30.6,32.6 "
            "C 32.4,26.8 31.6,21.6 28.0,20.2 Z"
        )
        base = (
            "M 16.2,39.2 Q 28.0,42.2 39.8,39.2 "
            "L 39.8,44.6 Q 28.0,47.6 16.2,44.6 Z"
        )
        halo = [cross, lobes, base]
        if is_white:
            main = [
                {"d": cross, "fill": WHITE, "stroke": INK, "sw": 2.4},
                {"d": lobes, "fill": WHITE, "stroke": INK, "sw": sw},
                {"d": center_bulb, "fill": WHITE, "stroke": INK, "sw": 2.4},
                {"d": base, "fill": WHITE, "stroke": INK, "sw": sw},
            ]
        else:
            main = [
                {"d": cross, "fill": INK, "stroke": INK, "sw": 1.6},
                {"d": lobes, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": base, "fill": INK, "stroke": INK, "sw": 2.0},
                {"d": "M 17.0,39.2 Q 28.0,42.2 39.0,39.2", "fill": None, "stroke": WHITE, "sw": 2.5},
            ]
        return halo, main

    raise ValueError(piece_code)

def write_piece(color_char, piece_char):
    is_white = (color_char == "w")
    halo_paths, main_paths = piece_spec(piece_char.lower(), is_white)
    halo_w = 6.8

    # 1. Emit Android Vector Drawable
    vd_lines = [
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
        '    android:width="48dp"',
        '    android:height="48dp"',
        '    android:viewportWidth="56.00"',
        '    android:viewportHeight="56.00">',
        '    <!-- Crisp white die-cut sticker outer halo -->',
    ]
    for d in halo_paths:
        vd_lines.append(
            f'    <path\n'
            f'        android:pathData="{d}"\n'
            f'        android:fillColor="#FFFFFFFF"\n'
            f'        android:strokeColor="#FFFFFFFF"\n'
            f'        android:strokeWidth="{halo_w:.2f}"\n'
            f'        android:strokeLineCap="round"\n'
            f'        android:strokeLineJoin="round"/>'
        )
    vd_lines.append('    <!-- Bespoke Really Bad Chess / Pop Sticker piece artwork -->')
    for p in main_paths:
        attrs = [f'android:pathData="{p["d"]}"']
        if p["fill"]:
            attrs.append(f'android:fillColor="#FF{p["fill"][1:].upper()}"')
        if p["stroke"] and p["sw"] > 0:
            attrs.append(f'android:strokeColor="#FF{p["stroke"][1:].upper()}"')
            attrs.append(f'android:strokeWidth="{p["sw"]:.2f}"')
            attrs.append('android:strokeLineCap="round"')
            attrs.append('android:strokeLineJoin="round"')
        vd_lines.append("    <path\n        " + "\n        ".join(attrs) + "/>")
    vd_lines.append("</vector>\n")

    vd_path = os.path.join(OUT_VD_DIR, f"piece_sticker_{color_char}{piece_char.lower()}.xml")
    with open(vd_path, "w", encoding="utf-8") as f:
        f.write("\n".join(vd_lines))

    # 2. Emit standalone SVG
    svg_lines = ['<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 56 56">']
    for d in halo_paths:
        svg_lines.append(
            f'  <path d="{d}" fill="#FFFFFF" stroke="#FFFFFF" stroke-width="{halo_w:.2f}" stroke-linecap="round" stroke-linejoin="round"/>'
        )
    for p in main_paths:
        fill = p["fill"] or "none"
        stroke = p["stroke"] or "none"
        sw = f'{p["sw"]:.2f}' if p["stroke"] and p["sw"] > 0 else "0"
        svg_lines.append(
            f'  <path d="{p["d"]}" fill="{fill}" stroke="{stroke}" stroke-width="{sw}" stroke-linecap="round" stroke-linejoin="round"/>'
        )
    svg_lines.append("</svg>\n")

    svg_path = os.path.join(OUT_SVG_DIR, f"{color_char}{piece_char}.svg")
    with open(svg_path, "w", encoding="utf-8") as f:
        f.write("\n".join(svg_lines))

if __name__ == "__main__":
    for c in ("w", "b"):
        for p in ("K", "Q", "R", "B", "N", "P"):
            write_piece(c, p)
    print(f"Generated 12 refined bespoke Pop Sticker pieces in {OUT_VD_DIR} and {OUT_SVG_DIR}")
