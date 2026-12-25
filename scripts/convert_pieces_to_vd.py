#!/usr/bin/env python3
"""
Converts exact open-source SVG chess piece sets (cburnett, pop_sticker, kosal, merida, alpha)
into crisp native Android Vector Drawables in core/designsystem/src/main/res/drawable/.
- piece_cburnett_{w,b}{k,q,r,b,n,p}.xml : exact verbatim CBurnett Staunton geometry
- piece_sticker_{w,b}{k,q,r,b,n,p}.xml  : exact CBurnett + thick white die-cut outer sticker halo
- piece_kosal_{w,b}{k,q,r,b,n,p}.xml    : sharp modern geometric Kosal pieces
- piece_merida_{w,b}{k,q,r,b,n,p}.xml   : classic carved Merida pieces
- piece_alpha_{w,b}{k,q,r,b,n,p}.xml    : bold high-contrast Alpha tournament pieces
"""

import os
import re
import xml.etree.ElementTree as ET

BASE = "/home/albyent/Projects/ChessMe/.assets-cache/pieces"
OUT_DIR = "/home/albyent/Projects/ChessMe/core/designsystem/src/main/res/drawable"
os.makedirs(OUT_DIR, exist_ok=True)

NS = "{http://www.w3.org/2000/svg}"

def parse_style(style_str):
    out = {}
    if not style_str:
        return out
    for part in style_str.split(";"):
        if ":" in part:
            k, v = part.split(":", 1)
            out[k.strip()] = v.strip()
    return out

def normalize_color(val, default_fill="#FF000000"):
    if not val or val == "none":
        return None
    val = val.strip().lower()
    if val.startswith("url("):
        return default_fill
    named = {
        "black": "#FF000000",
        "white": "#FFFFFFFF",
        "none": None,
        "transparent": None,
    }
    if val in named:
        return named[val]
    if val.startswith("#"):
        h = val[1:]
        if len(h) == 3:
            h = "".join(c * 2 for c in h)
        if len(h) == 6:
            return f"#FF{h.upper()}"
        if len(h) == 8:
            return f"#{h.upper()}"
    return default_fill

def circle_to_path(cx, cy, r):
    return (
        f"M {cx - r:.3f},{cy:.3f} "
        f"a {r:.3f},{r:.3f} 0 1,0 {2*r:.3f},0 "
        f"a {r:.3f},{r:.3f} 0 1,0 {-2*r:.3f},0 Z"
    )

def ellipse_to_path(cx, cy, rx, ry):
    return (
        f"M {cx - rx:.3f},{cy:.3f} "
        f"a {rx:.3f},{ry:.3f} 0 1,0 {2*rx:.3f},0 "
        f"a {rx:.3f},{ry:.3f} 0 1,0 {-2*rx:.3f},0 Z"
    )

def rect_to_path(x, y, w, h):
    return f"M {x:.3f},{y:.3f} h {w:.3f} v {h:.3f} h {-w:.3f} Z"

def polygon_to_path(points_str, close=True):
    nums = re.findall(r"[-+]?\d*\.?\d+(?:[eE][-+]?\d+)?", points_str)
    pts = [(float(nums[i]), float(nums[i+1])) for i in range(0, len(nums) - 1, 2)]
    if not pts:
        return ""
    d = f"M {pts[0][0]:.3f},{pts[0][1]:.3f}"
    for x, y in pts[1:]:
        d += f" L {x:.3f},{y:.3f}"
    if close:
        d += " Z"
    return d

def line_to_path(x1, y1, x2, y2):
    return f"M {x1:.3f},{y1:.3f} L {x2:.3f},{y2:.3f}"

def parse_transform(t_str):
    """Returns dict of translateX, translateY, scaleX, scaleY, rotation."""
    res = {}
    if not t_str:
        return res
    m = re.search(r"translate\(\s*([^,\s)]+)(?:[,\s]+([^)]+))?\s*\)", t_str)
    if m:
        res["tx"] = float(m.group(1))
        res["ty"] = float(m.group(2)) if m.group(2) else 0.0
    m = re.search(r"scale\(\s*([^,\s)]+)(?:[,\s]+([^)]+))?\s*\)", t_str)
    if m:
        res["sx"] = float(m.group(1))
        res["sy"] = float(m.group(2)) if m.group(2) else float(m.group(1))
    m = re.search(r"rotate\(\s*([^,\s)]+)(?:[,\s]+([^,\s)]+)[,\s]+([^)]+))?\s*\)", t_str)
    if m:
        res["rot"] = float(m.group(1))
        if m.group(2) and m.group(3):
            res["px"] = float(m.group(2))
            res["py"] = float(m.group(3))
    m = re.search(r"matrix\(\s*([^)]+)\s*\)", t_str)
    if m:
        vals = [float(x) for x in re.split(r"[,\s]+", m.group(1).strip())]
        if len(vals) == 6:
            a, b, c, d, e, f = vals
            res["sx"] = a
            res["sy"] = d
            res["tx"] = e
            res["ty"] = f
    return res

def parse_css_classes(root):
    """Extracts .className{...} rules from any <style> tags in the SVG."""
    rules = {}
    for elem in root.iter():
        tag = elem.tag.replace(NS, "")
        if tag == "style" and elem.text:
            for m in re.finditer(r"\.([A-Za-z0-9_-]+)\s*\{([^}]*)\}", elem.text):
                cls = m.group(1).strip()
                rules[cls] = parse_style(m.group(2))
    return rules

def extract_elements(elem, inherited, is_white_piece, css_classes=None):
    """Recursively extracts vector items (groups & paths) cleanly."""
    tag = elem.tag.replace(NS, "")
    if tag in ("defs", "linearGradient", "radialGradient", "metadata", "title", "desc", "clipPath", "style"):
        return []

    cur = dict(inherited)
    if css_classes:
        for cls in elem.attrib.get("class", "").split():
            if cls in css_classes:
                for k, v in css_classes[cls].items():
                    cur[k] = v
    style = parse_style(elem.attrib.get("style", ""))
    for k in ("fill", "stroke", "stroke-width", "stroke-linecap", "stroke-linejoin", "fill-rule", "opacity", "fill-opacity", "stroke-opacity"):
        if k in elem.attrib:
            cur[k] = elem.attrib[k]
        if k in style:
            cur[k] = style[k]

    transform = parse_transform(elem.attrib.get("transform", ""))

    if tag in ("svg", "g"):
        children = []
        for ch in elem:
            children.extend(extract_elements(ch, cur, is_white_piece, css_classes))
        if transform:
            return [("group", transform, children)]
        return children

    d = None
    if tag == "path":
        d = elem.attrib.get("d", "").strip()
    elif tag == "circle":
        d = circle_to_path(float(elem.attrib.get("cx", 0)), float(elem.attrib.get("cy", 0)), float(elem.attrib.get("r", 0)))
    elif tag == "ellipse":
        d = ellipse_to_path(float(elem.attrib.get("cx", 0)), float(elem.attrib.get("cy", 0)), float(elem.attrib.get("rx", 0)), float(elem.attrib.get("ry", 0)))
    elif tag == "rect":
        d = rect_to_path(float(elem.attrib.get("x", 0)), float(elem.attrib.get("y", 0)), float(elem.attrib.get("width", 0)), float(elem.attrib.get("height", 0)))
    elif tag == "polygon":
        d = polygon_to_path(elem.attrib.get("points", ""), close=True)
    elif tag == "polyline":
        d = polygon_to_path(elem.attrib.get("points", ""), close=False)
    elif tag == "line":
        d = line_to_path(float(elem.attrib.get("x1", 0)), float(elem.attrib.get("y1", 0)), float(elem.attrib.get("x2", 0)), float(elem.attrib.get("y2", 0)))

    if not d:
        return []

    # Android VectorDrawable doesn't support SVG scientific notation well on older parsers; keep clean paths
    default_grad_fill = "#FFFDF7" if is_white_piece else "#1E1B18"
    fill = normalize_color(cur.get("fill", "#000000"), default_grad_fill)
    stroke = normalize_color(cur.get("stroke", "none"), "#FF000000")
    sw_raw = cur.get("stroke-width", "0")
    sw = float(re.sub(r"[^0-9.]", "", sw_raw) or "0") if stroke else 0.0
    fill_rule = "evenOdd" if cur.get("fill-rule", "").lower() == "evenodd" else "nonZero"
    cap = cur.get("stroke-linecap", "round").lower()
    if cap not in ("butt", "round", "square"):
        cap = "round"
    join = cur.get("stroke-linejoin", "round").lower()
    if join not in ("miter", "round", "bevel"):
        join = "round"

    item = ("path", {
        "d": d,
        "fill": fill,
        "stroke": stroke,
        "sw": sw,
        "fill_rule": fill_rule,
        "cap": cap,
        "join": join,
    })
    if transform:
        return [("group", transform, [item])]
    return [item]

def emit_items_xml(items, indent="    ", halo_pass=False, halo_width=5.8, stroke_boost=1.0, merida_warm=False):
    lines = []
    for item in items:
        if item[0] == "group":
            _, tr, children = item
            attrs = []
            if "tx" in tr: attrs.append(f'android:translateX="{tr["tx"]:.3f}"')
            if "ty" in tr: attrs.append(f'android:translateY="{tr["ty"]:.3f}"')
            if "sx" in tr: attrs.append(f'android:scaleX="{tr["sx"]:.4f}"')
            if "sy" in tr: attrs.append(f'android:scaleY="{tr["sy"]:.4f}"')
            if "rot" in tr: attrs.append(f'android:rotation="{tr["rot"]:.3f}"')
            if "px" in tr: attrs.append(f'android:pivotX="{tr["px"]:.3f}"')
            if "py" in tr: attrs.append(f'android:pivotY="{tr["py"]:.3f}"')
            lines.append(f'{indent}<group {" ".join(attrs)}>')
            lines.extend(emit_items_xml(children, indent + "    ", halo_pass, halo_width, stroke_boost, merida_warm))
            lines.append(f'{indent}</group>')
        else:
            _, p = item
            if halo_pass:
                # Skip tiny interior detail strokes in the white outer halo pass
                if p["fill"] is None and p["stroke"] in ("#FFFFFFFF", "#FFECECEC", "#FFEFE9DF"):
                    continue
                lines.append(
                    f'{indent}<path\n'
                    f'{indent}    android:pathData="{p["d"]}"\n'
                    f'{indent}    android:fillColor="#FFFFFFFF"\n'
                    f'{indent}    android:strokeColor="#FFFFFFFF"\n'
                    f'{indent}    android:strokeWidth="{halo_width:.2f}"\n'
                    f'{indent}    android:strokeLineCap="round"\n'
                    f'{indent}    android:strokeLineJoin="round"/>'
                )
            else:
                attrs = [f'android:pathData="{p["d"]}"']
                fill = p["fill"]
                if merida_warm and fill == "#FFFDF7":
                    fill = "#FFF8E8"
                if fill:
                    attrs.append(f'android:fillColor="{fill}"')
                    if p["fill_rule"] == "evenOdd":
                        attrs.append('android:fillType="evenOdd"')
                if p["stroke"] and p["sw"] > 0:
                    sw = p["sw"] * stroke_boost
                    attrs.append(f'android:strokeColor="{p["stroke"]}"')
                    attrs.append(f'android:strokeWidth="{sw:.2f}"')
                    attrs.append(f'android:strokeLineCap="{p["cap"]}"')
                    attrs.append(f'android:strokeLineJoin="{p["join"]}"')
                if len(attrs) > 1:
                    joined = f'\n{indent}    '.join(attrs)
                    lines.append(f'{indent}<path\n{indent}    {joined}/>')
    return lines

def convert_svg_to_vd(svg_path, out_path, is_white_piece, sticker=False, merida_warm=False):
    tree = ET.parse(svg_path)
    root = tree.getroot()
    vb = root.attrib.get("viewBox", "0 0 45 45").split()
    vx, vy, vw, vh = [float(x) for x in vb]
    css_classes = parse_css_classes(root)
    items = extract_elements(root, {}, is_white_piece, css_classes)

    pad = 4.0 if sticker else 0.0
    final_w = vw + pad * 2
    final_h = vh + pad * 2

    body = []
    if pad > 0 or vx != 0 or vy != 0:
        body.append(f'    <group android:translateX="{pad - vx:.3f}" android:translateY="{pad - vy:.3f}">')
        sub_indent = "        "
    else:
        sub_indent = "    "

    if sticker:
        body.extend(emit_items_xml(items, sub_indent, halo_pass=True, halo_width=5.8))
        body.extend(emit_items_xml(items, sub_indent, halo_pass=False, stroke_boost=1.35))
    else:
        body.extend(emit_items_xml(items, sub_indent, halo_pass=False, stroke_boost=1.0, merida_warm=merida_warm))

    if pad > 0 or vx != 0 or vy != 0:
        body.append('    </group>')

    xml_out = (
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    android:width="48dp"\n'
        '    android:height="48dp"\n'
        f'    android:viewportWidth="{final_w:.2f}"\n'
        f'    android:viewportHeight="{final_h:.2f}">\n'
        + "\n".join(body)
        + "\n</vector>\n"
    )
    with open(out_path, "w", encoding="utf-8") as f:
        f.write(xml_out)

count = 0
for c in ("w", "b"):
    is_white = (c == "w")
    for p in ("K", "Q", "R", "B", "N", "P"):
        pl = p.lower()
        # 1. Exact CBurnett Classic
        convert_svg_to_vd(f"{BASE}/cburnett/{c}{p}.svg", f"{OUT_DIR}/piece_cburnett_{c}{pl}.xml", is_white, sticker=False)
        # 2. Exact Pop Sticker (CBurnett + thick die-cut white halo + bold stroke)
        convert_svg_to_vd(f"{BASE}/cburnett/{c}{p}.svg", f"{OUT_DIR}/piece_sticker_{c}{pl}.xml", is_white, sticker=True)
        # 3. Kosal Modern Geometric
        convert_svg_to_vd(f"{BASE}/kosal/{c}{p}.svg", f"{OUT_DIR}/piece_kosal_{c}{pl}.xml", is_white, sticker=False)
        # 4. Merida Classic Carved
        convert_svg_to_vd(f"{BASE}/merida/{c}{p}.svg", f"{OUT_DIR}/piece_merida_{c}{pl}.xml", is_white, sticker=False, merida_warm=True)
        # 5. Alpha Bold
        convert_svg_to_vd(f"{BASE}/alpha/{c}{p}.svg", f"{OUT_DIR}/piece_alpha_{c}{pl}.xml", is_white, sticker=False)
        count += 5

print(f"Generated {count} exact Android Vector Drawable chess piece resources in {OUT_DIR}")
