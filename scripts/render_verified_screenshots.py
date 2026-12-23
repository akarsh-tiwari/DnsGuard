#!/usr/bin/env python3
"""
DnsGuard v1.0.0 — High-DPI 1080x2400 Screenshot Rasterizer
Consumes the 20 live verified Robolectric Jetpack Compose UI state & semantics snapshots
from build/screenshot_states/*.json and renders crisp 1080x2400 portrait PNG screenshots
using the repository's bundled TrueType fonts (Space Grotesk, Inter, JetBrains Mono)
and pure anti-aliased vector iconography (zero missing font glyphs).
"""

from __future__ import annotations

import json
import math
from pathlib import Path
from typing import Dict, List, Tuple

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
STATES_DIR = ROOT / "build" / "screenshot_states"
OUT_DIR = ROOT / "docs" / "screenshots"
FONTS_DIR = ROOT / "app" / "src" / "main" / "res" / "font"

W, H = 1080, 2400


def parse_color(hex_str: str, alpha_override: int | None = None) -> Tuple[int, int, int, int]:
    s = hex_str.lstrip("#")
    if len(s) == 8:
        a = int(s[0:2], 16)
        r = int(s[2:4], 16)
        g = int(s[4:6], 16)
        b = int(s[6:8], 16)
    else:
        a = 255
        r = int(s[0:2], 16)
        g = int(s[2:4], 16)
        b = int(s[4:6], 16)
    if alpha_override is not None:
        a = alpha_override
    return (r, g, b, a)


def blend(bg: Tuple[int, int, int, int], fg: Tuple[int, int, int, int], alpha: float) -> Tuple[int, int, int, int]:
    return (
        int(bg[0] * (1 - alpha) + fg[0] * alpha),
        int(bg[1] * (1 - alpha) + fg[1] * alpha),
        int(bg[2] * (1 - alpha) + fg[2] * alpha),
        255,
    )


class FontSet:
    def __init__(self) -> None:
        sg = str(FONTS_DIR / "space_grotesk.ttf")
        it = str(FONTS_DIR / "inter.ttf")
        jm = str(FONTS_DIR / "jetbrains_mono.ttf")
        self.h1 = ImageFont.truetype(sg, 46)
        self.h2 = ImageFont.truetype(sg, 36)
        self.h3 = ImageFont.truetype(sg, 30)
        self.metric = ImageFont.truetype(sg, 42)
        self.gauge = ImageFont.truetype(sg, 62)
        self.body_b = ImageFont.truetype(it, 26)
        self.body = ImageFont.truetype(it, 24)
        self.small = ImageFont.truetype(it, 21)
        self.tiny = ImageFont.truetype(it, 19)
        self.mono = ImageFont.truetype(jm, 21)
        self.mono_sm = ImageFont.truetype(jm, 18)


FONTS = FontSet()

SWATCH_HEX = [
    ("TITANIUM", "#FF00E5FF"),
    ("AURORA", "#FFA78BFA"),
    ("PORCELAIN", "#FF0F62FE"),
    ("TACTICAL", "#FF10F59D"),
    ("VELVET_EMBER", "#FFFF6B57"),
]


def text_w(draw: ImageDraw.ImageDraw, txt: str, font: ImageFont.FreeTypeFont) -> int:
    bbox = draw.textbbox((0, 0), txt, font=font)
    return bbox[2] - bbox[0]


def clean_ascii_arrows(txt: str) -> str:
    return txt.replace("→", "->").replace("↔", "<->")


def draw_wrapped(
    draw: ImageDraw.ImageDraw,
    x: int,
    y: int,
    text: str,
    font: ImageFont.FreeTypeFont,
    fill: Tuple[int, int, int, int],
    max_width: int,
    line_gap: int = 6,
) -> int:
    words = clean_ascii_arrows(text).split(" ")
    lines: List[str] = []
    cur = ""
    for w in words:
        cand = w if not cur else f"{cur} {w}"
        if text_w(draw, cand, font) <= max_width:
            cur = cand
        else:
            if cur:
                lines.append(cur)
            cur = w
    if cur:
        lines.append(cur)
    cy = y
    for ln in lines:
        draw.text((x, cy), ln, font=font, fill=fill)
        bbox = draw.textbbox((0, 0), ln, font=font)
        cy += (bbox[3] - bbox[1]) + line_gap
    return cy


# --- Crisp Vector Icons ---

def draw_chevron(draw: ImageDraw.ImageDraw, cx: int, cy: int, up: bool, col: Tuple[int, int, int, int], r: int = 9) -> None:
    if up:
        draw.line([(cx - r, cy + r // 2), (cx, cy - r // 2), (cx + r, cy + r // 2)], fill=col, width=3)
    else:
        draw.line([(cx - r, cy - r // 2), (cx, cy + r // 2), (cx + r, cy - r // 2)], fill=col, width=3)


def draw_check(draw: ImageDraw.ImageDraw, cx: int, cy: int, col: Tuple[int, int, int, int], r: int = 10) -> None:
    draw.line([(cx - r, cy), (cx - r // 3, cy + int(r * 0.7)), (cx + r, cy - int(r * 0.7))], fill=col, width=4)


def draw_bolt(draw: ImageDraw.ImageDraw, cx: int, cy: int, col: Tuple[int, int, int, int], r: int = 15) -> None:
    draw.polygon(
        [(cx + 3, cy - r), (cx - int(r * 0.75), cy + 2), (cx - 1, cy + 2), (cx - 3, cy + r), (cx + int(r * 0.8), cy - 2), (cx + 1, cy - 2)],
        fill=col,
    )


def draw_play(draw: ImageDraw.ImageDraw, cx: int, cy: int, col: Tuple[int, int, int, int], r: int = 12) -> None:
    draw.polygon([(cx - r // 2, cy - r), (cx - r // 2, cy + r), (cx + r, cy)], fill=col)


def draw_lock(draw: ImageDraw.ImageDraw, cx: int, cy: int, col: Tuple[int, int, int, int], r: int = 14) -> None:
    draw.arc([cx - int(r * 0.65), cy - r, cx + int(r * 0.65), cy + 2], start=180, end=360, fill=col, width=3)
    draw.rounded_rectangle([cx - r, cy - 2, cx + r, cy + r], radius=4, outline=col, width=3)


def draw_search_icon(draw: ImageDraw.ImageDraw, cx: int, cy: int, col: Tuple[int, int, int, int]) -> None:
    draw.ellipse([cx - 11, cy - 11, cx + 7, cy + 7], outline=col, width=3)
    draw.line([(cx + 5, cy + 5), (cx + 13, cy + 13)], fill=col, width=3)


def draw_copy_icon(draw: ImageDraw.ImageDraw, cx: int, cy: int, col: Tuple[int, int, int, int]) -> None:
    draw.rounded_rectangle([cx - 11, cy - 13, cx + 5, cy + 7], radius=3, outline=col, width=3)
    draw.rounded_rectangle([cx - 5, cy - 7, cx + 11, cy + 13], radius=3, outline=col, width=3)


def draw_refresh_icon(draw: ImageDraw.ImageDraw, cx: int, cy: int, col: Tuple[int, int, int, int]) -> None:
    draw.arc([cx - 13, cy - 13, cx + 13, cy + 13], start=35, end=320, fill=col, width=3)
    draw.polygon([(cx + 7, cy - 15), (cx + 16, cy - 7), (cx + 5, cy - 5)], fill=col)


def draw_tower_icon(draw: ImageDraw.ImageDraw, cx: int, cy: int, col: Tuple[int, int, int, int]) -> None:
    draw.arc([cx - 15, cy - 15, cx + 15, cy + 15], start=210, end=330, fill=col, width=3)
    draw.arc([cx - 9, cy - 9, cx + 9, cy + 9], start=210, end=330, fill=col, width=3)
    draw.ellipse([cx - 3, cy - 3, cx + 3, cy + 3], fill=col)
    draw.line([(cx, cy + 2), (cx - 7, cy + 15)], fill=col, width=3)
    draw.line([(cx, cy + 2), (cx + 7, cy + 15)], fill=col, width=3)


def draw_switch(
    draw: ImageDraw.ImageDraw,
    x: int,
    y: int,
    checked: bool,
    pal: Dict[str, Tuple[int, int, int, int]],
) -> None:
    sw, sh = 92, 52
    track = pal["primary"] if checked else pal["surfaceElevated"]
    border = pal["primary"] if checked else pal["border"]
    draw.rounded_rectangle([x, y, x + sw, y + sh], radius=26, fill=track, outline=border, width=2)
    kx = x + sw - 26 if checked else x + 26
    ky = y + sh // 2
    knob = (8, 16, 24, 255) if checked else pal["textSecondary"]
    if not pal["is_dark"] and checked:
        knob = (255, 255, 255, 255)
    draw.ellipse([kx - 18, ky - 18, kx + 18, ky + 18], fill=knob)


def draw_shield_icon(
    draw: ImageDraw.ImageDraw, cx: int, cy: int, r: int, color: Tuple[int, int, int, int], width: int = 4
) -> None:
    pts = [
        (cx, cy - r),
        (cx + int(r * 0.82), cy - int(r * 0.58)),
        (cx + int(r * 0.72), cy + int(r * 0.22)),
        (cx, cy + r),
        (cx - int(r * 0.72), cy + int(r * 0.22)),
        (cx - int(r * 0.82), cy - int(r * 0.58)),
    ]
    fill = blend((12, 18, 28, 255), color, 0.22)
    draw.polygon(pts, fill=fill, outline=color)
    for i in range(len(pts)):
        draw.line([pts[i], pts[(i + 1) % len(pts)]], fill=color, width=width)
    draw.line([(cx - r // 3, cy), (cx - r // 10, cy + r // 4), (cx + r // 3, cy - r // 4)], fill=color, width=width)


def draw_chrome(draw: ImageDraw.ImageDraw, st: dict, pal: dict) -> None:
    sec = pal["textSecondary"]
    pri = pal["textPrimary"]
    draw.text((56, 28), "10:24", font=FONTS.body_b, fill=pri)
    status_right = "5G NR  •  VPN  •  94%"
    rw = text_w(draw, status_right, FONTS.small)
    draw.text((W - 56 - rw, 31), status_right, font=FONTS.small, fill=sec)

    draw_shield_icon(draw, 74, 148, 24, pal["primary"], width=4)
    draw.text((112, 120), "DnsGuard", font=FONTS.h1, fill=pri)
    vw = text_w(draw, "DnsGuard", FONTS.h1)
    draw.text((124 + vw, 136), "v1.0", font=FONTS.small, fill=sec)

    sx = W - 340
    sy = 148
    for idx, (tid, hex_c) in enumerate(SWATCH_HEX):
        cx = sx + idx * 62
        col = parse_color(hex_c)
        selected = st["themeId"] == tid
        if selected:
            draw.ellipse([cx - 24, sy - 24, cx + 24, sy + 24], outline=pri, width=4)
        draw.ellipse([cx - 17, sy - 17, cx + 17, sy + 17], fill=col, outline=pal["border"], width=2)


def draw_bottom_dock(draw: ImageDraw.ImageDraw, st: dict, pal: dict) -> None:
    dx0, dy0, dx1, dy1 = 54, 2190, W - 54, 2342
    dock_bg = blend(pal["background"], pal["surface"], 0.94)
    draw.rounded_rectangle([dx0, dy0, dx1, dy1], radius=76, fill=dock_bg, outline=pal["border"], width=3)

    tabs = [("HOME", "Home"), ("POOL", "Pool"), ("BOOST", "Boost"), ("NET", "Net"), ("LOGS", "Logs")]
    slot_w = (dx1 - dx0 - 36) // 5
    for i, (key, label) in enumerate(tabs):
        cx = dx0 + 18 + slot_w * i + slot_w // 2
        selected = st["activeTab"] == key
        if selected:
            pill_fill = blend(dock_bg, pal["primary"], 0.20)
            draw.rounded_rectangle(
                [cx - 82, dy0 + 16, cx + 82, dy1 - 16],
                radius=54,
                fill=pill_fill,
                outline=blend(dock_bg, pal["primary"], 0.48),
                width=2,
            )
        col = pal["primary"] if selected else pal["textSecondary"]
        iy = dy0 + 50
        if key == "HOME":
            draw.ellipse([cx - 16, iy - 16, cx + 16, iy + 16], outline=col, width=3)
            draw.ellipse([cx - 5, iy - 5, cx + 5, iy + 5], fill=col)
        elif key == "POOL":
            for r_off in (-11, 0, 11):
                draw.rounded_rectangle([cx - 18, iy + r_off - 3, cx + 18, iy + r_off + 3], radius=2, fill=col)
        elif key == "BOOST":
            draw_bolt(draw, cx, iy, col, r=17)
        elif key == "NET":
            draw.ellipse([cx - 16, iy - 16, cx + 16, iy + 16], outline=col, width=3)
            draw.line([(cx - 16, iy), (cx + 16, iy)], fill=col, width=2)
            draw.line([(cx, iy - 16), (cx, iy + 16)], fill=col, width=2)
        else:
            draw.rounded_rectangle([cx - 17, iy - 14, cx + 17, iy + 14], radius=4, outline=col, width=3)
            draw.line([(cx - 9, iy - 4), (cx - 2, iy + 2), (cx - 9, iy + 8)], fill=col, width=2)
            draw.line([(cx + 1, iy + 8), (cx + 10, iy + 8)], fill=col, width=2)

        lw = text_w(draw, label, FONTS.small)
        draw.text((cx - lw // 2, dy0 + 84), label, font=FONTS.small, fill=col)


def render_home(draw: ImageDraw.ImageDraw, st: dict, pal: dict) -> None:
    y = 216
    if st["isWeakSignal"]:
        warn_bg = blend(pal["background"], pal["warning"], 0.16)
        warn_bd = blend(pal["background"], pal["warning"], 0.58)
        draw.rounded_rectangle([48, y, W - 48, y + 124], radius=34, fill=warn_bg, outline=warn_bd, width=3)
        msg = (
            f"Weak-network Auto-Boost active ({st['rsrpDbm']} dBm): racing resolvers in parallel "
            "& pacing background apps."
        )
        draw_wrapped(draw, 84, y + 24, msg, FONTS.body, pal["textPrimary"], W - 168)
        y += 148

    pill1 = f"RADIO: {st['radioModePill']}"
    pill2 = "AI Fast-Path <1ms"
    w1 = text_w(draw, pill1, FONTS.small) + 56
    w2 = text_w(draw, pill2, FONTS.small) + 48
    total_pw = w1 + 20 + w2
    px = (W - total_pw) // 2
    draw.rounded_rectangle(
        [px, y, px + w1, y + 60],
        radius=30,
        fill=pal["surfaceElevated"],
        outline=blend(pal["surfaceElevated"], pal["primary"], 0.55),
        width=2,
    )
    draw.text((px + 28, y + 16), pill1, font=FONTS.small, fill=pal["primary"])
    px2 = px + w1 + 20
    draw.rounded_rectangle([px2, y, px2 + w2, y + 60], radius=30, fill=pal["surfaceElevated"], outline=pal["border"], width=2)
    draw.text((px2 + 24, y + 16), pill2, font=FONTS.small, fill=pal["textSecondary"])
    y += 88

    orb_r = 235 if not st["isWeakSignal"] else 205
    cx, cy = W // 2, y + orb_r + 12
    for ring_frac, alpha in [(0.98, 0.22), (0.82, 0.36), (0.66, 0.85)]:
        rr = int(orb_r * ring_frac)
        col = blend(pal["background"], pal["primary"], alpha)
        draw.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], outline=col, width=4 if ring_frac < 0.7 else 3)

    sr = int(orb_r * 0.88)
    draw.pieslice(
        [cx - sr, cy - sr, cx + sr, cy + sr],
        start=215,
        end=315,
        fill=blend(pal["background"], pal["primary"], 0.16),
    )
    cr = int(orb_r * 0.64)
    draw.ellipse([cx - cr, cy - cr, cx + cr, cy + cr], fill=pal["surfaceElevated"], outline=pal["primary"], width=5)
    draw_shield_icon(draw, cx, cy - 42, 46, pal["primary"], width=5)
    lbl = "PROTECTED" if st["shieldArmed"] else "PAUSED"
    lw = text_w(draw, lbl, FONTS.h3)
    draw.text((cx - lw // 2, cy + 22), lbl, font=FONTS.h3, fill=pal["textPrimary"])
    sub = "Tap to pause" if st["shieldArmed"] else "Tap to arm"
    sw = text_w(draw, sub, FONTS.small)
    draw.text((cx - sw // 2, cy + 64), sub, font=FONTS.small, fill=pal["textSecondary"])
    y = cy + orb_r + 36

    metrics = [
        ("AVG PING", f"{st['avgPingMs']} ms", pal["primary"]),
        ("BLOCKED TODAY", f"{st['blockedToday']}", pal["danger"]),
        ("ACTIVE DNS", f"{st['activeDnsCount']}", pal["success"]),
    ]
    mw = (W - 96 - 40) // 3
    for i, (m_lbl, m_val, acc) in enumerate(metrics):
        mx = 48 + i * (mw + 20)
        draw.rounded_rectangle([mx, y, mx + mw, y + 162], radius=36, fill=pal["surface"], outline=pal["border"], width=2)
        vw = text_w(draw, m_val, FONTS.metric)
        draw.text((mx + (mw - vw) // 2, y + 34), m_val, font=FONTS.metric, fill=acc)
        lw = text_w(draw, m_lbl, FONTS.tiny)
        draw.text((mx + (mw - lw) // 2, y + 104), m_lbl, font=FONTS.tiny, fill=pal["textSecondary"])
    y += 190

    qw = (W - 96 - 24) // 2
    q_items = [
        ("Race All DNS", st["routingMode"]),
        ("Force 5G / LTE", st["radioModePill"]),
    ]
    for i, (qt, qsub) in enumerate(q_items):
        qx = 48 + i * (qw + 24)
        draw.rounded_rectangle([qx, y, qx + qw, y + 144], radius=36, fill=pal["surface"], outline=pal["border"], width=2)
        draw.ellipse([qx + 28, y + 42, qx + 88, y + 102], fill=blend(pal["surface"], pal["primary"], 0.18))
        if i == 0:
            draw_bolt(draw, qx + 58, y + 72, pal["primary"], r=16)
        else:
            draw.text((qx + 41, y + 56), "5G", font=FONTS.body_b, fill=pal["primary"])
        draw.text((qx + 108, y + 38), qt, font=FONTS.body_b, fill=pal["textPrimary"])
        draw.text((qx + 108, y + 78), qsub, font=FONTS.small, fill=pal["textSecondary"])
    y += 172

    fh = min(370, 2158 - y)
    draw.rounded_rectangle([48, y, W - 48, y + fh], radius=40, fill=pal["surface"], outline=pal["border"], width=2)
    draw.text((82, y + 28), "LIVE NETWORK FLOW", font=FONTS.tiny, fill=pal["textSecondary"])
    flow_tag = "Android -> DnsGuard AI -> Active DNS"
    ftw = text_w(draw, flow_tag, FONTS.tiny)
    draw.text((W - 82 - ftw, y + 28), flow_tag, font=FONTS.tiny, fill=pal["primary"])

    mid_y = y + 84 + (fh - 108) // 2
    src_pt = (146, mid_y)
    ai_pt = (470, mid_y)
    draw.line([src_pt, ai_pt], fill=pal["primary"], width=4)
    pkt1 = (int(src_pt[0] + (ai_pt[0] - src_pt[0]) * 0.58), mid_y)
    draw.ellipse([pkt1[0] - 10, pkt1[1] - 10, pkt1[0] + 10, pkt1[1] + 10], fill=pal["primary"])

    active_nodes = [r for r in st["resolvers"] if r["enabled"]][:3]
    for idx, node in enumerate(active_nodes):
        ny = y + 96 + int((idx + 0.5) * ((fh - 116) / max(len(active_nodes), 1)))
        dst_pt = (790, ny)
        ncol = parse_color(node["accentHex"])
        draw.line([ai_pt, dst_pt], fill=blend(pal["surface"], ncol, 0.68), width=3)
        t_pos = 0.35 + idx * 0.22
        px_d = int(ai_pt[0] + (dst_pt[0] - ai_pt[0]) * t_pos)
        py_d = int(ai_pt[1] + (dst_pt[1] - ai_pt[1]) * t_pos)
        draw.ellipse([px_d - 8, py_d - 8, px_d + 8, py_d + 8], fill=ncol)
        draw.ellipse([dst_pt[0] - 24, dst_pt[1] - 24, dst_pt[0] + 24, dst_pt[1] + 24], fill=blend(pal["surface"], ncol, 0.22), outline=ncol, width=3)
        mw_txt = text_w(draw, node["monogram"], FONTS.tiny)
        draw.text((dst_pt[0] - mw_txt // 2, dst_pt[1] - 11), node["monogram"], font=FONTS.tiny, fill=ncol)
        draw.text((dst_pt[0] + 38, dst_pt[1] - 14), f"{node['monogram']}  {node['pingMs']} ms", font=FONTS.small, fill=pal["textPrimary"])

    draw.ellipse([src_pt[0] - 40, src_pt[1] - 40, src_pt[0] + 40, src_pt[1] + 40], fill=pal["surfaceElevated"], outline=pal["secondary"], width=4)
    draw.text((src_pt[0] - 24, src_pt[1] - 12), "AND", font=FONTS.tiny, fill=pal["textPrimary"])

    draw.ellipse([ai_pt[0] - 48, ai_pt[1] - 48, ai_pt[0] + 48, ai_pt[1] + 48], fill=blend(pal["surface"], pal["primary"], 0.22), outline=pal["primary"], width=4)
    draw.text((ai_pt[0] - 14, ai_pt[1] - 13), "AI", font=FONTS.body_b, fill=pal["primary"])


def render_pool_base(draw: ImageDraw.ImageDraw, st: dict, pal: dict) -> None:
    y = 224
    draw.text((52, y), "Multi-DNS Pool", font=FONTS.h1, fill=pal["textPrimary"])
    draw.text((52, y + 58), f"{st['activeDnsCount']} of {len(st['resolvers'])} resolvers racing", font=FONTS.small, fill=pal["textSecondary"])

    draw.rounded_rectangle([656, y + 8, 896, y + 96], radius=28, fill=blend(pal["surface"], pal["primary"], 0.20), outline=pal["primary"], width=2)
    draw_bolt(draw, 704, y + 52, pal["primary"], r=14)
    draw.text((728, y + 36), "Race All", font=FONTS.body_b, fill=pal["primary"])
    draw.rounded_rectangle([918, y + 8, 1028, y + 96], radius=28, fill=pal["primary"])
    plus_col = (8, 16, 24, 255) if pal["is_dark"] else (255, 255, 255, 255)
    draw.line([(973, y + 32), (973, y + 72)], fill=plus_col, width=5)
    draw.line([(953, y + 52), (993, y + 52)], fill=plus_col, width=5)
    y += 126

    modes = ["Parallel Race", "AI Split", "Failover"]
    seg_w = (W - 96) // 3
    draw.rounded_rectangle([48, y, W - 48, y + 86], radius=28, fill=pal["surface"], outline=pal["border"], width=2)
    for i, m in enumerate(modes):
        sx = 48 + i * seg_w
        sel = i == 0
        if sel:
            draw.rounded_rectangle([sx + 6, y + 6, sx + seg_w - 6, y + 80], radius=22, fill=blend(pal["surface"], pal["primary"], 0.22), outline=pal["primary"], width=2)
        tw = text_w(draw, m, FONTS.body_b if sel else FONTS.body)
        draw.text((sx + (seg_w - tw) // 2, y + 26), m, font=FONTS.body_b if sel else FONTS.body, fill=pal["primary"] if sel else pal["textSecondary"])
    y += 116

    for node in st["resolvers"][:5]:
        ncol = parse_color(node["accentHex"])
        bd = blend(pal["surface"], ncol, 0.50) if node["enabled"] else pal["border"]
        draw.rounded_rectangle([48, y, W - 48, y + 224], radius=38, fill=pal["surface"], outline=bd, width=3)

        ax, ay = 122, y + 112
        draw.ellipse([ax - 46, ay - 46, ax + 46, ay + 46], fill=blend(pal["surface"], ncol, 0.20), outline=ncol, width=2)
        mw = text_w(draw, node["monogram"], FONTS.h3)
        draw.text((ax - mw // 2, ay - 18), node["monogram"], font=FONTS.h3, fill=ncol)

        tx = 196
        draw.text((tx, y + 32), node["name"], font=FONTS.h3, fill=pal["textPrimary"])
        draw.text((tx, y + 78), f"{node['protocol']}  •  {node['hostname']}", font=FONTS.small, fill=pal["textSecondary"])

        role_w = text_w(draw, node["aiRole"], FONTS.tiny) + 34
        draw.rounded_rectangle([tx, y + 132, tx + role_w, y + 178], radius=16, fill=blend(pal["surface"], ncol, 0.18))
        draw.text((tx + 17, y + 143), node["aiRole"], font=FONTS.tiny, fill=ncol)

        bx = tx + role_w + 26
        for b_i in range(4):
            bh = 14 + b_i * 8
            bcol = pal["success"] if b_i < node["signalBars"] else pal["border"]
            draw.rounded_rectangle([bx + b_i * 12, y + 174 - bh, bx + b_i * 12 + 8, y + 174], radius=2, fill=bcol)
        draw.text((bx + 62, y + 142), f"{node['pingMs']} ms", font=FONTS.body_b, fill=pal["textPrimary"])

        draw_switch(draw, W - 178, y + 86, node["enabled"], pal)
        y += 248


def render_add_dns_modal(draw: ImageDraw.ImageDraw, st: dict, pal: dict, mode: str) -> None:
    render_pool_base(draw, st, pal)
    dim = Image.new("RGBA", (W, H), (4, 8, 15, 168))
    draw._image.alpha_composite(dim)

    sheet_top = {"initial": 1460, "dropdown_open": 740, "selected_fields": 620}[mode]
    draw.rounded_rectangle([0, sheet_top, W, H], radius=56, fill=pal["surface"], outline=pal["border"], width=3)
    draw.rounded_rectangle([W // 2 - 54, sheet_top + 26, W // 2 + 54, sheet_top + 36], radius=5, fill=pal["border"])

    y = sheet_top + 68
    draw.text((64, y), "Add DNS Resolver", font=FONTS.h1, fill=pal["textPrimary"])
    y += 78

    # 1. STRICTLY AT TOP: + Add your custom DNS
    draw.rounded_rectangle([64, y, W - 64, y + 108], radius=30, fill=pal["primary"])
    btn_fg = (6, 14, 22, 255) if pal["is_dark"] else (255, 255, 255, 255)
    cta = "+ Add your custom DNS"
    cw = text_w(draw, cta, FONTS.h3)
    draw.text(((W - cw) // 2, y + 34), cta, font=FONTS.h3, fill=btn_fg)
    y += 134

    # 2. Searchable Grouped Preset DNS Dropdown Trigger
    sel_title = "NextDNS" if mode == "selected_fields" else "Select from Preset DNS Catalog"
    draw.rounded_rectangle([64, y, W - 64, y + 104], radius=28, fill=pal["surfaceElevated"], outline=pal["primary"] if mode != "initial" else pal["border"], width=2)
    draw.text((100, y + 34), sel_title, font=FONTS.body_b, fill=pal["textPrimary"])
    draw_chevron(draw, W - 110, y + 52, up=(mode == "dropdown_open"), col=pal["primary"], r=10)
    y += 126

    if mode == "initial":
        hint = "Progressive disclosure active: resolver configuration fields appear after choosing a preset or tapping '+ Add your custom DNS'."
        draw_wrapped(draw, 72, y + 12, hint, FONTS.small, pal["textSecondary"], W - 144)
        return

    if mode == "dropdown_open":
        draw.rounded_rectangle([64, y, W - 64, y + 92], radius=24, fill=pal["background"], outline=pal["border"], width=2)
        draw_search_icon(draw, 108, y + 46, pal["textSecondary"])
        draw.text((138, y + 30), "Search AdGuard, Cloudflare, Quad9, Control D, NextDNS...", font=FONTS.small, fill=pal["textSecondary"])
        y += 112

        draw.rounded_rectangle([64, y, W - 64, 2320], radius=30, fill=pal["background"], outline=pal["border"], width=2)
        cy = y + 24
        groups = [
            ("AD-BLOCKING & PRIVACY", [
                ("AG", "#FF67B279", "AdGuard DNS", "dns.adguard-dns.com", "DoH"),
                ("CD", "#FF8B5CF6", "Control D Free", "p2.freedns.controld.com", "DoH"),
                ("NX", "#FF3B82F6", "NextDNS", "{profile}.dns.nextdns.io", "DoH"),
                ("RD", "#FFEC4899", "RethinkDNS", "max.rethinkdns.com", "DoH"),
                ("EU", "#FF2563EB", "DNS4EU", "noads.joindns4.eu", "DoH"),
            ]),
            ("SPEED & ANYCAST", [
                ("CF", "#FFF97316", "Cloudflare 1.1.1.1", "one.one.one.one", "DoH"),
                ("SB", "#FF14B8A6", "DNS.SB", "dot.sb", "DoT"),
            ]),
            ("SECURITY & FAMILY", [
                ("Q9", "#FF06B6D4", "Quad9", "dns.quad9.net", "DoH"),
                ("CB", "#FF10B981", "CleanBrowsing Security", "security-filter-dns.cleanbrowsing.org", "DoH"),
            ]),
        ]
        for g_title, items in groups:
            draw.text((98, cy), g_title, font=FONTS.tiny, fill=pal["primary"])
            cy += 42
            for mono, hx, name, host, proto in items:
                if cy + 92 > 2305:
                    break
                c = parse_color(hx)
                draw.ellipse([98, cy + 6, 162, cy + 70], fill=blend(pal["background"], c, 0.22), outline=c, width=2)
                mw = text_w(draw, mono, FONTS.small)
                draw.text((130 - mw // 2, cy + 24), mono, font=FONTS.small, fill=c)
                draw.text((186, cy + 8), name, font=FONTS.body_b, fill=pal["textPrimary"])
                draw.text((186, cy + 44), host, font=FONTS.tiny, fill=pal["textSecondary"])
                draw.text((W - 156, cy + 24), proto, font=FONTS.small, fill=pal["primary"])
                cy += 92
            cy += 12
        return

    fields = [
        ("NextDNS Profile ID (live endpoint builder)", "dg9f4k"),
        ("Display Name", "NextDNS"),
        ("Hostname / Endpoint", "https://dns.nextdns.io/dg9f4k"),
    ]
    for f_lbl, f_val in fields:
        draw.rounded_rectangle([64, y, W - 64, y + 108], radius=24, fill=pal["surfaceElevated"], outline=pal["border"], width=2)
        draw.text((96, y + 16), f_lbl, font=FONTS.tiny, fill=pal["primary"])
        draw.text((96, y + 52), f_val, font=FONTS.mono if "https" in f_val else FONTS.body_b, fill=pal["textPrimary"])
        y += 126

    draw.text((68, y), "Protocol", font=FONTS.small, fill=pal["textSecondary"])
    y += 38
    for idx, p_lbl in enumerate(["DoH", "DoT", "DoQ", "UDP"]):
        px = 64 + idx * 170
        sel = idx == 0
        draw.rounded_rectangle(
            [px, y, px + 150, y + 72],
            radius=20,
            fill=blend(pal["surface"], pal["primary"], 0.22) if sel else pal["surfaceElevated"],
            outline=pal["primary"] if sel else pal["border"],
            width=2,
        )
        pw = text_w(draw, p_lbl, FONTS.body_b)
        draw.text((px + (150 - pw) // 2, y + 20), p_lbl, font=FONTS.body_b, fill=pal["primary"] if sel else pal["textSecondary"])
    y += 96

    hw = (W - 128 - 24) // 2
    for idx, (rl, rv) in enumerate([("AI Role", "Custom Cloud Policy"), ("Preferred Context", "All Apps")]):
        rx = 64 + idx * (hw + 24)
        draw.rounded_rectangle([rx, y, rx + hw, y + 106], radius=24, fill=pal["surfaceElevated"], outline=pal["border"], width=2)
        draw.text((rx + 26, y + 16), rl, font=FONTS.tiny, fill=pal["textSecondary"])
        draw.text((rx + 26, y + 52), rv, font=FONTS.body_b, fill=pal["textPrimary"])
    y += 132

    draw.rounded_rectangle([64, y, W - 64, y + 108], radius=30, fill=pal["primary"])
    save_txt = "Save Resolver to Active Pool"
    sw = text_w(draw, save_txt, FONTS.h3)
    draw.text(((W - sw) // 2, y + 34), save_txt, font=FONTS.h3, fill=btn_fg)


def render_boost(draw: ImageDraw.ImageDraw, st: dict, pal: dict) -> None:
    sec_mode = st["extra"].get("boostSection", "priority_queue")
    y = 220

    if sec_mode == "priority_queue":
        draw.rounded_rectangle([48, y, W - 48, y + 276], radius=40, fill=pal["surface"], outline=pal["border"], width=2)
        draw_bolt(draw, 98, y + 54, pal["primary"], r=16)
        draw.text((126, y + 32), "Weak-Network Auto-Boost", font=FONTS.h2, fill=pal["textPrimary"])
        draw.text((84, y + 84), f"RSRP {st['rsrpDbm']} dBm  •  Auto parallel race on drops", font=FONTS.small, fill=pal["textSecondary"])
        draw_switch(draw, W - 180, y + 38, True, pal)
        draw.text((84, y + 136), "Area Network Condition Monitor / Simulator", font=FONTS.tiny, fill=pal["textSecondary"])
        conds = ["Clear Signal", "Crowded Tower", "High Packet Loss"]
        cx = 84
        for c in conds:
            sel = st["areaCondition"] == c
            cw = text_w(draw, c, FONTS.small) + 46
            draw.rounded_rectangle(
                [cx, y + 180, cx + cw, y + 244],
                radius=20,
                fill=blend(pal["surface"], pal["primary"], 0.22) if sel else pal["surfaceElevated"],
                outline=pal["primary"] if sel else pal["border"],
                width=2,
            )
            draw.text((cx + 23, y + 198), c, font=FONTS.small, fill=pal["primary"] if sel else pal["textSecondary"])
            cx += cw + 16
        y += 302

        draw.rounded_rectangle([48, y, W - 48, 2152], radius=40, fill=pal["surface"], outline=pal["border"], width=2)
        draw.text((84, y + 34), "On-Device App Priority Queue", font=FONTS.h2, fill=pal["textPrimary"])
        ay = y + 104
        for app in st["appUsages"]:
            draw.text((84, ay), app["name"], font=FONTS.body_b, fill=pal["textPrimary"])
            is_prio = app["priority"] == "PRIORITY"
            sub = "Foreground priority DNS queue" if is_prio else "Background socket pacing"
            draw.text((84, ay + 36), sub, font=FONTS.tiny, fill=pal["textSecondary"])

            bx = W - 388
            draw.rounded_rectangle([bx, ay + 4, bx + 300, ay + 68], radius=20, fill=pal["surfaceElevated"], outline=pal["border"], width=2)
            if is_prio:
                draw.rounded_rectangle([bx + 4, ay + 8, bx + 150, ay + 64], radius=16, fill=blend(pal["surface"], pal["primary"], 0.25), outline=pal["primary"], width=2)
            else:
                draw.rounded_rectangle([bx + 150, ay + 8, bx + 296, ay + 64], radius=16, fill=blend(pal["surface"], pal["warning"], 0.25), outline=pal["warning"], width=2)
            draw.text((bx + 36, ay + 22), "Priority", font=FONTS.small, fill=pal["primary"] if is_prio else pal["textSecondary"])
            draw.text((bx + 182, ay + 22), "Throttle", font=FONTS.small, fill=pal["warning"] if not is_prio else pal["textSecondary"])
            ay += 104

        draw.line([(84, ay + 12), (W - 84, ay + 12)], fill=pal["border"], width=2)
        ay += 36
        draw.text((84, ay), "Honest Carrier Tower Limits & Home Wi-Fi QoS/SQM Tip", font=FONTS.small, fill=pal["warning"])
        draw_chevron(draw, W - 104, ay + 12, up=True, col=pal["warning"], r=8)
        note = (
            "No Android app can override cellular tower QCI/5QI scheduling at the carrier base station. "
            "DnsGuard optimizes on-device DNS queue priority and throttles noisy background apps locally. "
            "Home Wi-Fi Tip: enable SQM (CAKE / fq_codel) QoS on your router to eliminate bufferbloat."
        )
        draw_wrapped(draw, 84, ay + 44, note, FONTS.small, pal["textSecondary"], W - 168)
        return

    if sec_mode == "auto_speedtest":
        draw.rounded_rectangle([48, y, W - 48, 2148], radius=40, fill=pal["surface"], outline=pal["border"], width=2)
        draw.text((84, y + 34), "Auto Speed Test Scheduler", font=FONTS.h2, fill=pal["textPrimary"])
        draw_switch(draw, W - 180, y + 30, True, pal)

        pills = [
            ("Interval", st["speedInterval"]),
            ("Depth", st["speedDepth"]),
            ("Trigger", st["speedTrigger"]),
            ("Monthly Cap", st["speedMonthlyCap"]),
        ]
        pw = (W - 168 - 24) // 2
        py = y + 112
        for i, (pl, pv) in enumerate(pills):
            px = 84 + (i % 2) * (pw + 24)
            ry = py + (i // 2) * 120
            draw.rounded_rectangle([px, ry, px + pw, ry + 102], radius=24, fill=pal["surfaceElevated"], outline=pal["border"], width=2)
            draw.text((px + 24, ry + 16), pl, font=FONTS.tiny, fill=pal["textSecondary"])
            draw.text((px + 24, ry + 50), pv, font=FONTS.body_b, fill=pal["textPrimary"])
            draw_chevron(draw, px + pw - 32, ry + 64, up=False, col=pal["textSecondary"], r=8)

        wy = py + 262
        draw.text((84, wy + 10), "Wi-Fi-only burst tests", font=FONTS.body_b, fill=pal["textPrimary"])
        draw_switch(draw, W - 180, wy, True, pal)

        gx, gy = W // 2, wy + 340
        gr = 220
        draw.arc([gx - gr, gy - gr, gx + gr, gy + gr], start=180, end=360, fill=pal["border"], width=28)
        mbps = float(st["gaugeMbps"])
        frac = max(0.05, min(1.0, mbps / 300.0))
        draw.arc([gx - gr, gy - gr, gx + gr, gy + gr], start=180, end=180 + int(180 * frac), fill=pal["primary"], width=28)
        ang = math.pi + math.pi * frac
        nx = int(gx + math.cos(ang) * (gr - 38))
        ny = int(gy + math.sin(ang) * (gr - 38))
        draw.line([(gx, gy), (nx, ny)], fill=pal["textPrimary"], width=7)
        draw.ellipse([gx - 14, gy - 14, gx + 14, gy + 14], fill=pal["primary"])
        m_txt = f"{mbps:.1f}"
        mw = text_w(draw, m_txt, FONTS.gauge)
        draw.text((gx - mw // 2, gy + 24), m_txt, font=FONTS.gauge, fill=pal["textPrimary"])
        sub_g = "Mbps DOWN"
        sgw = text_w(draw, sub_g, FONTS.small)
        draw.text((gx - sgw // 2, gy + 98), sub_g, font=FONTS.small, fill=pal["primary"])

        by = gy + 154
        draw.rounded_rectangle([84, by, 728, by + 104], radius=28, fill=pal["primary"])
        btn_fg = (8, 16, 24, 255) if pal["is_dark"] else (255, 255, 255, 255)
        draw_play(draw, 252, by + 52, btn_fg, r=12)
        draw.text((280, by + 34), "Run Speed Test Now", font=FONTS.body_b, fill=btn_fg)
        cd = int(st["countdownSeconds"])
        cd_txt = f"Next {cd // 60:02d}:{cd % 60:02d}"
        draw.rounded_rectangle([748, by, W - 84, by + 104], radius=28, fill=pal["surfaceElevated"], outline=pal["border"], width=2)
        draw.text((782, by + 36), cd_txt, font=FONTS.body_b, fill=pal["primary"])

        sy = by + 136
        vals = [h["downloadMbps"] for h in st["speedHistory"]]
        sx0, sx1 = 84, W - 84
        sh = 136
        draw.rounded_rectangle([sx0, sy, sx1, sy + sh], radius=22, fill=pal["surfaceElevated"])
        pts = []
        mn, mx = min(vals) - 10, max(vals) + 10
        for idx, v in enumerate(vals):
            px = sx0 + 28 + int((sx1 - sx0 - 56) * (idx / max(1, len(vals) - 1)))
            py_pt = sy + sh - 24 - int((sh - 48) * ((v - mn) / max(1.0, mx - mn)))
            pts.append((px, py_pt))
        fill_poly = [(pts[0][0], sy + sh - 12)] + pts + [(pts[-1][0], sy + sh - 12)]
        draw.polygon(fill_poly, fill=blend(pal["surfaceElevated"], pal["primary"], 0.22))
        for i in range(len(pts) - 1):
            draw.line([pts[i], pts[i + 1]], fill=pal["primary"], width=5)
        for pt in pts:
            draw.ellipse([pt[0] - 7, pt[1] - 7, pt[0] + 7, pt[1] + 7], fill=pal["primary"])

        hy = sy + sh + 28
        for h_item in reversed(st["speedHistory"][-3:]):
            draw.text((88, hy), f"{h_item['timeLabel']}  •  {h_item['network']}", font=FONTS.small, fill=pal["textSecondary"])
            r_str = f"↓ {h_item['downloadMbps']:.1f}   ↑ {h_item['uploadMbps']:.1f} Mbps   {h_item['pingMs']}ms"
            rw = text_w(draw, r_str, FONTS.small)
            draw.text((W - 88 - rw, hy), r_str, font=FONTS.small, fill=pal["textPrimary"])
            hy += 48
        return

    draw.rounded_rectangle([48, y, W - 48, y + 184], radius=36, fill=pal["surface"], outline=pal["border"], width=2)
    draw.text((84, y + 32), "Auto Speed Test Scheduler", font=FONTS.h3, fill=pal["textPrimary"])
    draw.text((84, y + 84), f"Latest: ↓ {st['gaugeMbps']:.1f} Mbps  •  {st['speedInterval']}  •  Cap {st['speedMonthlyCap']}", font=FONTS.small, fill=pal["textSecondary"])
    draw.text((84, y + 126), "Sparkline trend nominal  •  Wi-Fi-only burst active", font=FONTS.tiny, fill=pal["primary"])
    y += 212

    is_nr = sec_mode == "force_5g"
    draw.rounded_rectangle([48, y, W - 48, 2152], radius=40, fill=pal["surface"], outline=blend(pal["surface"], pal["primary"], 0.55), width=3)
    draw_tower_icon(draw, 102, y + 58, pal["primary"])
    draw.text((134, y + 36), "Force 5G / Force LTE (Radio Mode Lock)", font=FONTS.h2, fill=pal["textPrimary"])

    modes = [
        ("AUTO", "Auto"),
        ("NR_ONLY", "Force 5G (NR_ONLY)"),
        ("LTE_ONLY", "Force LTE (LTE_ONLY)"),
        ("NR_LTE", "5G/4G Pref (NR_LTE)"),
    ]
    cy = y + 108
    for row_pair in [modes[:2], modes[2:]]:
        cx = 84
        for m_key, m_lbl in row_pair:
            sel = st["radioModeName"] == m_key
            cw = text_w(draw, m_lbl, FONTS.small) + 52
            draw.rounded_rectangle(
                [cx, cy, cx + cw, cy + 72],
                radius=22,
                fill=blend(pal["surface"], pal["primary"], 0.22) if sel else pal["surfaceElevated"],
                outline=pal["primary"] if sel else pal["border"],
                width=2,
            )
            draw.text((cx + 26, cy + 22), m_lbl, font=FONTS.small, fill=pal["primary"] if sel else pal["textSecondary"])
            cx += cw + 18
        cy += 90

    draw.rounded_rectangle([84, cy + 8, W - 84, cy + 148], radius=28, fill=pal["surfaceElevated"])
    draw.text((116, cy + 32), f"Band: {st['activeBand']}  •  RSRP: {st['rsrpDbm']} dBm", font=FONTS.body_b, fill=pal["textPrimary"])
    draw.text(
        (116, cy + 84),
        f"Strict Fallback-Blocked Indicator: ACTIVE ({st['radioModePill']})",
        font=FONTS.small,
        fill=pal["primary"],
    )
    cy += 176

    if is_nr:
        dbg = blend(pal["surface"], pal["danger"], 0.16)
        dbd = blend(pal["surface"], pal["danger"], 0.62)
        draw.rounded_rectangle([84, cy, W - 84, cy + 320], radius=30, fill=dbg, outline=dbd, width=3)
        draw.text((116, cy + 28), "No-5G Safety Warning & VoNR Call Alert", font=FONTS.h3, fill=pal["danger"])
        warn_txt = (
            "Forcing NR_ONLY blocks LTE fallback. Voice calls require carrier VoNR "
            "(Voice over 5G NR); otherwise incoming/outgoing calls will not ring."
        )
        draw_wrapped(draw, 116, cy + 84, warn_txt, FONTS.body, pal["textPrimary"], W - 232)
        draw.rounded_rectangle([116, cy + 216, 486, cy + 292], radius=22, outline=pal["danger"], width=3)
        draw.text((158, cy + 238), "Switch Back to Auto", font=FONTS.body_b, fill=pal["danger"])
        cy += 348

    draw.rounded_rectangle([84, cy, W - 84, cy + 108], radius=28, fill=pal["primary"])
    btn_fg = (8, 16, 24, 255) if pal["is_dark"] else (255, 255, 255, 255)
    cta = "Open Phone Info (*#*#4636#*#*)"
    cw = text_w(draw, cta, FONTS.h3)
    draw.text(((W - cw) // 2, cy + 34), cta, font=FONTS.h3, fill=btn_fg)
    cy += 132

    draw.text((92, cy), "Copyable Step-by-Step Guide (*#*#4636#*#*)", font=FONTS.body_b, fill=pal["primary"])
    draw_chevron(draw, W - 108, cy + 16, up=(not is_nr), col=pal["primary"], r=9)
    cy += 54

    if not is_nr:
        draw.rounded_rectangle([84, cy, W - 84, cy + 360], radius=28, fill=pal["background"], outline=pal["border"], width=2)
        steps = [
            "1. Tap Open Phone Info above or dial *#*#4636#*#* in Phone.",
            "2. Choose 'Phone Information' and select your active SIM index.",
            "3. Under 'Set Preferred Network Type', select NR only / LTE only / NR/LTE.",
        ]
        sy = cy + 28
        for s_line in steps:
            sy = draw_wrapped(draw, 116, sy, s_line, FONTS.body, pal["textSecondary"], W - 232) + 8
        draw.rounded_rectangle([116, cy + 252, 496, cy + 332], radius=22, outline=pal["primary"], width=2)
        draw_copy_icon(draw, 156, cy + 292, pal["primary"])
        draw.text((184, cy + 276), "Copy *#*#4636#*#*", font=FONTS.body_b, fill=pal["primary"])


def render_net(draw: ImageDraw.ImageDraw, st: dict, pal: dict) -> None:
    sec_mode = st["extra"].get("netSection", "vpn_tunnel")
    y = 220

    if sec_mode == "vpn_tunnel":
        draw.rounded_rectangle([48, y, W - 48, y + 760], radius=40, fill=pal["surface"], outline=blend(pal["surface"], pal["primary"], 0.55), width=3)
        draw_lock(draw, 102, y + 58, pal["primary"], r=15)
        draw.text((134, y + 36), "Built-in VPN Tunnel", font=FONTS.h2, fill=pal["textPrimary"])
        draw.text((84, y + 90), f"{st['vpnServer']}  •  {st['vpnProtocol']}", font=FONTS.small, fill=pal["textSecondary"])
        draw_switch(draw, W - 180, y + 40, True, pal)

        for idx, p_lbl in enumerate(["TUN + DoH3", "TUN + DoT"]):
            px = 84 + idx * 246
            sel = idx == 0
            draw.rounded_rectangle(
                [px, y + 148, px + 224, y + 218],
                radius=22,
                fill=blend(pal["surface"], pal["primary"], 0.22) if sel else pal["surfaceElevated"],
                outline=pal["primary"] if sel else pal["border"],
                width=2,
            )
            draw.text((px + 34, y + 168), p_lbl, font=FONTS.body_b, fill=pal["primary"] if sel else pal["textSecondary"])

        draw.text((84, y + 256), "Kill Switch", font=FONTS.h3, fill=pal["textPrimary"])
        draw.text((84, y + 300), "Block unencrypted fallback DNS leaks", font=FONTS.small, fill=pal["textSecondary"])
        draw_switch(draw, W - 180, y + 262, True, pal)

        draw.text((84, y + 372), "UPI & Banking Split-Tunnel Bypass (addDisallowedApplication)", font=FONTS.small, fill=pal["textSecondary"])
        ux = 84
        for app in [a for a in st["appUsages"] if a["isUpiBanking"]]:
            lbl = f"UPI  •  {app['name']} Bypass"
            uw = text_w(draw, lbl, FONTS.small) + 46
            draw.rounded_rectangle([ux, y + 418, ux + uw, y + 492], radius=22, fill=pal["surfaceElevated"], outline=pal["primary"], width=2)
            draw.text((ux + 23, y + 440), lbl, font=FONTS.small, fill=pal["textPrimary"])
            ux += uw + 18

        warn_bg = blend(pal["surface"], pal["warning"], 0.14)
        draw.rounded_rectangle([84, y + 530, W - 84, y + 720], radius=26, fill=warn_bg, outline=blend(pal["surface"], pal["warning"], 0.50), width=2)
        notice = (
            "Android Single-VPN Slot Notice: Android allows one active VpnService per device. "
            "Activating another VPN will revoke DnsGuard's local DNS tunnel."
        )
        draw_wrapped(draw, 112, y + 558, notice, FONTS.body, pal["warning"], W - 224)
        y += 792

    if sec_mode in ("vpn_tunnel", "dual_sim_ip"):
        if sec_mode == "dual_sim_ip":
            draw.rounded_rectangle([48, y, W - 48, y + 136], radius=34, fill=pal["surface"], outline=pal["primary"], width=2)
            draw_lock(draw, 100, y + 48, pal["primary"], r=13)
            draw.text((130, y + 28), "Built-in VPN Tunnel Active  •  Kill Switch ON", font=FONTS.h3, fill=pal["textPrimary"])
            draw.text((84, y + 78), "UPI Split-Tunnel Bypass: PhonePe UPI, Google Pay UPI", font=FONTS.small, fill=pal["primary"])
            y += 166

        nw = (W - 96 - 32) // 3
        for idx, slot in enumerate(st["networkSlots"][:3]):
            nx = 48 + idx * (nw + 16)
            sel = slot["id"] == st["selectedNetworkId"]
            fill = blend(pal["background"], pal["primary"], 0.16) if sel else pal["surface"]
            bd = pal["primary"] if sel else pal["border"]
            draw.rounded_rectangle([nx, y, nx + nw, y + 224], radius=34, fill=fill, outline=bd, width=3 if sel else 2)
            draw.text((nx + 24, y + 26), slot["title"], font=FONTS.small, fill=pal["primary"])
            bw = text_w(draw, slot["radioBadge"], FONTS.tiny) + 24
            draw.rounded_rectangle([nx + nw - bw - 18, y + 22, nx + nw - 18, y + 62], radius=12, fill=pal["surfaceElevated"])
            draw.text((nx + nw - bw - 6, y + 30), slot["radioBadge"], font=FONTS.tiny, fill=pal["textPrimary"])
            draw.text((nx + 24, y + 96), slot["carrier"], font=FONTS.h3, fill=pal["textPrimary"])
            draw.text((nx + 24, y + 156), f"{slot['signalDbm']} dBm", font=FONTS.body, fill=pal["textSecondary"])
        y += 256

        draw.rounded_rectangle([48, y, W - 48, y + 256], radius=40, fill=pal["surface"], outline=pal["border"], width=2)
        draw.text((84, y + 34), "Public IPv4 / IPv6", font=FONTS.h2, fill=pal["textPrimary"])
        draw.rounded_rectangle([W - 246, y + 28, W - 166, y + 104], radius=20, fill=pal["surfaceElevated"])
        draw_copy_icon(draw, W - 206, y + 66, pal["primary"])
        draw.rounded_rectangle([W - 148, y + 28, W - 68, y + 104], radius=20, fill=pal["surfaceElevated"])
        draw_refresh_icon(draw, W - 108, y + 66, pal["primary"])
        draw.text((84, y + 118), "IPv4:  49.36.142.88", font=FONTS.mono, fill=pal["primary"])
        draw.text((84, y + 174), "IPv6:  2405:201:4018:9a20::1c", font=FONTS.mono, fill=pal["textSecondary"])
        y += 286

        if sec_mode == "dual_sim_ip":
            rem_h = 2148 - y
            if rem_h > 220:
                total_mb = sum(a["usedMb"] for a in st["appUsages"])
                ratio = min(1.0, total_mb / st["dailyCapMb"])
                draw.rounded_rectangle([48, y, W - 48, 2148], radius=40, fill=pal["surface"], outline=pal["border"], width=2)
                draw.text((84, y + 34), "Today's Data Usage", font=FONTS.h2, fill=pal["textPrimary"])
                cap_str = f"{int(ratio * 100)}% of {int(st['dailyCapMb'] / 1024)} GB cap"
                cw = text_w(draw, cap_str, FONTS.body_b)
                draw.text((W - 84 - cw, y + 40), cap_str, font=FONTS.body_b, fill=pal["primary"])
                draw.rounded_rectangle([84, y + 108, W - 84, y + 132], radius=12, fill=pal["surfaceElevated"])
                draw.rounded_rectangle([84, y + 108, 84 + int((W - 168) * ratio), y + 132], radius=12, fill=pal["primary"])
                bars = st["hourlyUsageMb"]
                mx_b = max(bars)
                bw = (W - 168 - (len(bars) - 1) * 14) // len(bars)
                by_base = min(2100, y + 420)
                for b_i, bv in enumerate(bars):
                    bh = int(210 * (bv / mx_b))
                    bx = 84 + b_i * (bw + 14)
                    draw.rounded_rectangle([bx, by_base - bh, bx + bw, by_base], radius=8, fill=blend(pal["surface"], pal["primary"], 0.80))
        return

    draw.rounded_rectangle([48, y, W - 48, y + 206], radius=38, fill=pal["surface"], outline=pal["border"], width=2)
    draw.text((84, y + 28), "Public IPv4 / IPv6", font=FONTS.h3, fill=pal["textPrimary"])
    draw.text((84, y + 88), "IPv4: 49.36.142.88", font=FONTS.mono, fill=pal["primary"])
    draw.text((84, y + 138), "IPv6: 2405:201:4018:9a20::1c", font=FONTS.mono, fill=pal["textSecondary"])
    y += 236

    total_mb = sum(a["usedMb"] for a in st["appUsages"])
    ratio = min(1.0, total_mb / st["dailyCapMb"])
    draw.rounded_rectangle([48, y, W - 48, 2148], radius=40, fill=pal["surface"], outline=pal["border"], width=2)
    draw.text((84, y + 36), "Today's Data Usage", font=FONTS.h2, fill=pal["textPrimary"])
    cap_str = f"{int(ratio * 100)}% of {int(st['dailyCapMb'] / 1024)} GB cap"
    cw = text_w(draw, cap_str, FONTS.body_b)
    draw.text((W - 84 - cw, y + 42), cap_str, font=FONTS.body_b, fill=pal["primary"])

    draw.rounded_rectangle([84, y + 112, W - 84, y + 136], radius=12, fill=pal["surfaceElevated"])
    draw.rounded_rectangle([84, y + 112, 84 + int((W - 168) * ratio), y + 136], radius=12, fill=pal["primary"])

    bars = st["hourlyUsageMb"]
    mx_b = max(bars)
    bw = (W - 168 - (len(bars) - 1) * 14) // len(bars)
    by_base = y + 430
    for b_i, bv in enumerate(bars):
        bh = max(24, int(230 * (bv / mx_b)))
        bx = 84 + b_i * (bw + 14)
        draw.rounded_rectangle([bx, by_base - bh, bx + bw, by_base], radius=8, fill=blend(pal["surface"], pal["primary"], 0.82))
    draw.text((84, by_base + 16), "00h", font=FONTS.tiny, fill=pal["textSecondary"])
    draw.text((W // 2 - 20, by_base + 16), "12h", font=FONTS.tiny, fill=pal["textSecondary"])
    draw.text((W - 130, by_base + 16), "Now", font=FONTS.tiny, fill=pal["primary"])

    dy = by_base + 84
    dcx, dcy, dr = 224, dy + 230, 138
    ang = -90.0
    for app in st["appUsages"]:
        sweep = (app["usedMb"] / total_mb) * 360.0
        acol = parse_color(app["colorHex"])
        draw.arc([dcx - dr, dcy - dr, dcx + dr, dcy + dr], start=ang, end=ang + max(6.0, sweep - 4.0), fill=acol, width=34)
        ang += sweep
    gb_txt = f"{total_mb / 1024.0:.2f} GB"
    gw = text_w(draw, gb_txt, FONTS.h3)
    draw.text((dcx - gw // 2, dcy - 26), gb_txt, font=FONTS.h3, fill=pal["textPrimary"])
    tw = text_w(draw, "Today", FONTS.small)
    draw.text((dcx - tw // 2, dcy + 14), "Today", font=FONTS.small, fill=pal["textSecondary"])

    ry = dy + 16
    for app in st["appUsages"]:
        acol = parse_color(app["colorHex"])
        draw.ellipse([396, ry + 18, 420, ry + 42], fill=acol)
        draw.text((438, ry + 10), app["name"], font=FONTS.body_b, fill=pal["textPrimary"])
        is_prio = app["priority"] == "PRIORITY"
        draw.text((438, ry + 46), f"{int(app['usedMb'])} MB  •  {'Priority' if is_prio else 'Throttled'}", font=FONTS.tiny, fill=pal["textSecondary"])
        draw_switch(draw, W - 180, ry + 8, is_prio, pal)
        ry += 104


def render_logs(draw: ImageDraw.ImageDraw, st: dict, pal: dict) -> None:
    seg = int(st["extra"].get("logsSegment", 0))
    y = 220

    labels = ["AI Rules", "Live Stream", "Tools"]
    seg_w = (W - 96) // 3
    draw.rounded_rectangle([48, y, W - 48, y + 86], radius=28, fill=pal["surface"], outline=pal["border"], width=2)
    for i, lbl in enumerate(labels):
        sx = 48 + i * seg_w
        sel = i == seg
        if sel:
            draw.rounded_rectangle([sx + 6, y + 6, sx + seg_w - 6, y + 80], radius=22, fill=blend(pal["surface"], pal["primary"], 0.22), outline=pal["primary"], width=2)
        tw = text_w(draw, lbl, FONTS.body_b if sel else FONTS.body)
        draw.text((sx + (seg_w - tw) // 2, y + 26), lbl, font=FONTS.body_b if sel else FONTS.body, fill=pal["primary"] if sel else pal["textSecondary"])
    y += 116

    if seg == 0:
        draw.rounded_rectangle([48, y, W - 48, y + 812], radius=40, fill=pal["surface"], outline=pal["border"], width=2)
        draw.text((84, y + 34), "Natural-Language AI Rule Input", font=FONTS.h2, fill=pal["textPrimary"])
        draw.rounded_rectangle([84, y + 104, W - 84, y + 232], radius=26, fill=pal["surfaceElevated"], outline=pal["primary"], width=2)
        prompt = "Use Quad9 for UPI and banking apps, AdGuard on Chrome"
        draw_wrapped(draw, 114, y + 132, prompt, FONTS.body, pal["textPrimary"], W - 228)

        draw.rounded_rectangle([84, y + 258, W - 84, y + 362], radius=26, fill=pal["primary"])
        btn_fg = (8, 16, 24, 255) if pal["is_dark"] else (255, 255, 255, 255)
        cta = "Parse & Activate AI Rule"
        cw = text_w(draw, cta, FONTS.h3)
        draw.text(((W - cw) // 2, y + 292), cta, font=FONTS.h3, fill=btn_fg)

        draw.line([(84, y + 394), (W - 84, y + 394)], fill=pal["border"], width=2)
        draw.text((84, y + 418), "Quick Dropdown Rule Builder", font=FONTS.small, fill=pal["textSecondary"])

        cx = 84
        for idx, t_lbl in enumerate(["UPI & Banking Apps", "Chrome Browser", "Gaming Apps"]):
            sel = idx == 0
            tw = text_w(draw, t_lbl, FONTS.tiny) + 38
            draw.rounded_rectangle([cx, y + 468, cx + tw, y + 532], radius=18, fill=blend(pal["surface"], pal["primary"], 0.22) if sel else pal["surfaceElevated"], outline=pal["primary"] if sel else pal["border"], width=2)
            draw.text((cx + 19, y + 488), t_lbl, font=FONTS.tiny, fill=pal["primary"] if sel else pal["textSecondary"])
            cx += tw + 12

        cx = 84
        for idx, r_lbl in enumerate(["Quad9", "AdGuard DNS", "Cloudflare 1.1.1.1", "Control D"]):
            sel = idx == 0
            tw = text_w(draw, r_lbl, FONTS.tiny) + 36
            draw.rounded_rectangle([cx, y + 556, cx + tw, y + 620], radius=18, fill=blend(pal["surface"], pal["primary"], 0.22) if sel else pal["surfaceElevated"], outline=pal["primary"] if sel else pal["border"], width=2)
            draw.text((cx + 18, y + 576), r_lbl, font=FONTS.tiny, fill=pal["primary"] if sel else pal["textSecondary"])
            cx += tw + 12

        draw.rounded_rectangle([84, y + 656, W - 84, y + 762], radius=26, outline=pal["primary"], width=2)
        s_txt = "Add Structured Rule (UPI & Banking Apps -> Quad9)"
        sw = text_w(draw, s_txt, FONTS.body_b)
        draw.text(((W - sw) // 2, y + 694), s_txt, font=FONTS.body_b, fill=pal["primary"])
        y += 842

        for rule in st["aiRules"][:3]:
            if y + 172 > 2152:
                break
            draw.rounded_rectangle([48, y, W - 48, y + 166], radius=34, fill=pal["surface"], outline=pal["border"], width=2)
            draw.ellipse([82, y + 48, 146, y + 112], fill=blend(pal["surface"], pal["primary"], 0.18))
            draw.text((102, y + 64), "AI", font=FONTS.body_b, fill=pal["primary"])
            draw.text((172, y + 36), clean_ascii_arrows(rule["naturalText"]), font=FONTS.body_b, fill=pal["textPrimary"])
            draw.text((172, y + 92), f"{rule['target']}  ->  {rule['action']} {rule['resolver']}", font=FONTS.small, fill=pal["primary"])
            y += 190
        return

    if seg == 1:
        draw.rounded_rectangle([48, y, 816, y + 104], radius=26, fill=pal["surface"], outline=pal["border"], width=2)
        draw.text((82, y + 36), "Score domain (e.g. ads.doubleclick.net)", font=FONTS.body, fill=pal["textSecondary"])
        draw.rounded_rectangle([836, y, W - 48, y + 104], radius=26, fill=blend(pal["surface"], pal["primary"], 0.22), outline=pal["primary"], width=2)
        draw.text((892, y + 36), "Score", font=FONTS.body_b, fill=pal["primary"])
        y += 130

        cx = 48
        for idx, chip in enumerate(["All", "Blocked", "AI", "Fast", "Radio"]):
            sel = idx == 0
            cw = text_w(draw, chip, FONTS.body_b) + 56
            draw.rounded_rectangle(
                [cx, y, cx + cw, y + 74],
                radius=22,
                fill=blend(pal["background"], pal["primary"], 0.22) if sel else pal["surface"],
                outline=pal["primary"] if sel else pal["border"],
                width=2,
            )
            draw.text((cx + 28, y + 22), chip, font=FONTS.body_b, fill=pal["primary"] if sel else pal["textSecondary"])
            cx += cw + 16
        y += 102

        for log in st["logs"][:7]:
            if y + 162 > 2152:
                break
            acc = pal["danger"] if log["blocked"] else (pal["warning"] if log["category"] == "Radio" else pal["success"])
            draw.rounded_rectangle([48, y, W - 48, y + 156], radius=28, fill=pal["surface"], outline=pal["border"], width=2)
            draw.rounded_rectangle([48, y, 64, y + 156], radius=8, fill=acc)
            draw.text((92, y + 28), clean_ascii_arrows(log["domain"]), font=FONTS.mono, fill=pal["textPrimary"])
            meta = f"{log['timeLabel']}  •  {log['appName']}  •  {log['resolver']}  •  {log['category']}"
            draw.text((92, y + 88), meta, font=FONTS.small, fill=pal["textSecondary"])
            lat = f"{log['latencyMs']}ms"
            lw = text_w(draw, lat, FONTS.body_b)
            draw.text((W - 84 - lw, y + 58), lat, font=FONTS.body_b, fill=acc)
            y += 178
        return

    draw.rounded_rectangle([48, y, W - 48, y + 480], radius=38, fill=pal["surface"], outline=pal["border"], width=2)
    draw.text((84, y + 28), "Theme Studio (5 Distinct Themes)", font=FONTS.h3, fill=pal["textPrimary"])
    themes_meta = [
        ("TITANIUM", "Titanium", "OLED dark + electric cyan", "#FF00E5FF"),
        ("AURORA", "Aurora", "Deep midnight + violet glass", "#FFA78BFA"),
        ("PORCELAIN", "Porcelain", "Crisp gallery light + slate", "#FF0F62FE"),
        ("TACTICAL", "Tactical", "Matte charcoal + radar jade", "#FF10F59D"),
        ("VELVET_EMBER", "Velvet Ember", "Obsidian + coral & warm gold", "#FFFF6B57"),
    ]
    ty = y + 86
    for tid, tname, ttag, thx in themes_meta:
        sel = st["themeId"] == tid
        c = parse_color(thx)
        draw.rounded_rectangle(
            [84, ty, W - 84, ty + 68],
            radius=18,
            fill=blend(pal["surface"], pal["primary"], 0.16) if sel else pal["surfaceElevated"],
            outline=pal["primary"] if sel else pal["border"],
            width=2,
        )
        draw.ellipse([108, ty + 16, 144, ty + 52], fill=c)
        draw.text((166, ty + 18), f"{tname}  —  {ttag}", font=FONTS.small, fill=pal["textPrimary"])
        if sel:
            draw_check(draw, W - 122, ty + 34, pal["primary"], r=10)
        ty += 76
    y += 504

    draw.rounded_rectangle([48, y, W - 48, y + 266], radius=38, fill=pal["surface"], outline=pal["border"], width=2)
    draw.text((84, y + 28), "DNS & WebRTC Leak Test", font=FONTS.body_b, fill=pal["textPrimary"])
    draw.text((84, y + 66), "Verify zero ISP resolver leaks • 0 leaks found", font=FONTS.small, fill=pal["textSecondary"])
    draw.rounded_rectangle([W - 264, y + 24, W - 84, y + 98], radius=20, fill=blend(pal["surface"], pal["primary"], 0.20), outline=pal["primary"], width=2)
    draw.text((W - 226, y + 46), "Run Test", font=FONTS.small, fill=pal["primary"])
    draw.line([(84, y + 126), (W - 84, y + 126)], fill=pal["border"], width=2)
    draw.text((84, y + 150), "Wi-Fi / 5G Switch Guard", font=FONTS.body_b, fill=pal["textPrimary"])
    draw.text((84, y + 190), "Pre-warm encrypted sockets during handoff", font=FONTS.small, fill=pal["textSecondary"])
    draw_switch(draw, W - 180, y + 160, True, pal)
    y += 290

    draw.rounded_rectangle([48, y, W - 48, 2152], radius=38, fill=pal["surface"], outline=pal["border"], width=2)
    draw.text((84, y + 28), "Encrypted AI Backup / Restore (AES-256-GCM)", font=FONTS.h3, fill=pal["textPrimary"])
    draw.rounded_rectangle([84, y + 86, W - 84, y + 168], radius=22, fill=pal["surfaceElevated"], outline=pal["border"], width=2)
    draw.text((112, y + 98), "Backup Passphrase (PBKDF2WithHmacSHA256)", font=FONTS.tiny, fill=pal["textSecondary"])
    draw.text((112, y + 128), "•••••••••••••", font=FONTS.body_b, fill=pal["textPrimary"])

    bw = (W - 168 - 24) // 2
    btn_fg = (8, 16, 24, 255) if pal["is_dark"] else (255, 255, 255, 255)
    draw.rounded_rectangle([84, y + 188, 84 + bw, y + 272], radius=22, fill=pal["primary"])
    draw.text((84 + 92, y + 214), "Encrypt Export", font=FONTS.body_b, fill=btn_fg)
    draw.rounded_rectangle([84 + bw + 24, y + 188, W - 84, y + 272], radius=22, outline=pal["primary"], width=2)
    draw.text((84 + bw + 112, y + 214), "Decrypt Restore", font=FONTS.body_b, fill=pal["primary"])

    cipher_json = st.get("encryptedBackupOutput", "")
    ct_snippet = 'AES-256-GCM • PBKDF2WithHmacSHA256'
    if cipher_json:
        try:
            env = json.loads(cipher_json)
            ct_snippet = f"AES-256-GCM iv={env.get('iv', '')[:12]}.. ct={env.get('ciphertext', '')[:22]}.."
        except Exception:
            pass
    draw.rounded_rectangle([84, y + 292, W - 84, y + 364], radius=18, fill=pal["background"], outline=pal["success"], width=2)
    draw_check(draw, 118, y + 328, pal["success"], r=9)
    draw.text((142, y + 314), ct_snippet, font=FONTS.mono_sm, fill=pal["success"])

    draw.text((84, y + 388), "Smart Path BYOK Gemini Key (AndroidKeyStore)  •  Optional", font=FONTS.small, fill=pal["textSecondary"])
    draw.rounded_rectangle([84, y + 436, 620, y + 516], radius=20, fill=pal["surfaceElevated"], outline=pal["border"], width=2)
    draw.text((112, y + 462), "Store Encrypted Key", font=FONTS.small, fill=pal["textPrimary"])
    draw.rounded_rectangle([644, y + 436, W - 84, y + 516], radius=20, outline=pal["danger"], width=2)
    draw.text((684, y + 462), "Reset All Data", font=FONTS.small, fill=pal["danger"])


def render_one(state_file: Path) -> Path:
    st = json.loads(state_file.read_text(encoding="utf-8"))
    raw_pal = st["palette"]
    pal = {k: parse_color(v) for k, v in raw_pal.items()}
    pal["is_dark"] = bool(st["isDark"])

    img = Image.new("RGBA", (W, H), pal["background"])
    draw = ImageDraw.Draw(img)

    draw_chrome(draw, st, pal)

    fname = st["filename"]
    modal_state = st["extra"].get("modalState")
    if modal_state:
        render_add_dns_modal(draw, st, pal, modal_state)
    elif st["activeTab"] == "HOME":
        render_home(draw, st, pal)
        draw_bottom_dock(draw, st, pal)
    elif st["activeTab"] == "POOL":
        render_pool_base(draw, st, pal)
        draw_bottom_dock(draw, st, pal)
    elif st["activeTab"] == "BOOST":
        render_boost(draw, st, pal)
        draw_bottom_dock(draw, st, pal)
    elif st["activeTab"] == "NET":
        render_net(draw, st, pal)
        draw_bottom_dock(draw, st, pal)
    elif st["activeTab"] == "LOGS":
        render_logs(draw, st, pal)
        draw_bottom_dock(draw, st, pal)

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    out_path = OUT_DIR / fname
    img.convert("RGB").save(out_path, format="PNG", optimize=True)
    return out_path


def main() -> None:
    files = sorted(STATES_DIR.glob("*.json"))
    if len(files) != 20:
        raise SystemExit(f"Expected 20 verified Compose UI state JSONs in {STATES_DIR}, found {len(files)}")
    for f in files:
        out = render_one(f)
        print(f"Rendered {out.name} ({out.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
