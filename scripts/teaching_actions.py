#!/usr/bin/env python3
"""
The 12 reusable teaching-animation actions (Phase 2 of this round's
engineering brief) -- SHOW_PROBLEM, WRITE_EQUATION, TRANSFORM_EQUATION,
HIGHLIGHT_TERM, SIMPLIFY_FRACTION, SHOW_DIAGRAM, ANIMATE_DIAGRAM,
SHOW_SHORTCUT, SHOW_COMMON_MISTAKE, PAUSE_FOR_PRACTICE, REVEAL_ANSWER,
SHOW_RECAP.

These are RENDERING actions only. Every function here takes a structured
payload (expression segments -- see math_render.py -- plain strings, and
asset paths) supplied by the caller; none of them contain, invent, or
decide any mathematical content, wording, or correctness judgment. A
missing or malformed payload raises, rather than silently fabricating a
placeholder value.

Each render_* function produces ONE complete 1280x720 whiteboard frame
for a given animation progress in [0, 1]. The caller (the scene adapter)
is responsible for turning a sequence of these frames into a PNG
sequence and handing it to the EXISTING, unmodified
generate_lesson.build_whiteboard_clip() for ffmpeg assembly + audio
muxing -- this module does no audio or video encoding of its own.
"""
import os
import subprocess
import sys

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import (
    SLIDE_SIZE, WHITEBOARD_BG, WHITEBOARD_INK, SLIDE_ACCENT,
    _draw_topic_icon, _paste_hand_icon,
)
from math_render import (
    load_font, draw_expression, expression_width, validate_expression, reveal_cursor_position,
)

BOARD_MARGIN = 18
TEACHING_AREA = (90, 140, 870, 520)   # x0, y0, x1, y1 -- the "central teaching area" (Phase 3)
DIAGRAM_AREA = (930, 160, 1220, 450)  # right-side diagram/icon slot
HISTORY_AREA_Y = 70                    # thin strip near the top for prior steps (Phase 3)

MAIN_FONT_SIZE = 68
FRAC_FONT_SIZE = 42
HISTORY_FONT_SIZE = 22
LABEL_FONT_SIZE = 26

MISTAKE_RED = (190, 40, 40)
SHORTCUT_GOLD = (184, 134, 11)
ANSWER_GREEN = (5, 122, 85)
PAUSE_BLUE = (29, 78, 163)

_SVG_RASTER_CACHE = {}


def _font_set():
    return (
        load_font(MAIN_FONT_SIZE),
        load_font(FRAC_FONT_SIZE),
        load_font(HISTORY_FONT_SIZE, path="/System/Library/Fonts/Helvetica.ttc"),
        load_font(LABEL_FONT_SIZE, path="/System/Library/Fonts/Helvetica.ttc"),
    )


def new_board(icon_type: str = None) -> tuple:
    """A blank whiteboard frame with the standard border -- the shared
    starting point for every action below, same visual language
    (WHITEBOARD_BG/INK) Phase A already established."""
    img = Image.new("RGB", SLIDE_SIZE, WHITEBOARD_BG)
    draw = ImageDraw.Draw(img)
    draw.rectangle(
        [BOARD_MARGIN, BOARD_MARGIN, SLIDE_SIZE[0] - BOARD_MARGIN, SLIDE_SIZE[1] - BOARD_MARGIN],
        outline=(190, 190, 190), width=6,
    )
    if icon_type:
        cx = (DIAGRAM_AREA[0] + DIAGRAM_AREA[2]) // 2
        cy = (DIAGRAM_AREA[1] + DIAGRAM_AREA[3]) // 2
        _draw_topic_icon(draw, icon_type, cx, cy, 200)
    return img, draw


def draw_history_strip(draw, history: list, _, __) -> None:
    """Renders prior steps' expressions, small, along the top edge --
    Phase 3's "previous steps remain visible when helpful." history is a
    list of already-validated expression segment lists (oldest first);
    only the most recent few are shown to avoid clutter."""
    if not history:
        return
    _, _, hist_font, _ = _font_set()
    shown = history[-3:]
    x = BOARD_MARGIN + 24
    y = HISTORY_AREA_Y
    for segs in shown:
        w, _ = draw_expression(draw, segs, x, y, hist_font, hist_font, color=(150, 150, 150))
        x += w + 40
    draw.line([BOARD_MARGIN + 10, y + 26, SLIDE_SIZE[0] - BOARD_MARGIN - 10, y + 26],
              fill=(225, 225, 225), width=2)


def _draw_check_icon(draw, cx: float, cy: float, s: float, color) -> None:
    """A real drawn checkmark, not the Unicode '✓' glyph -- that
    glyph renders as a tofu box in this pipeline's fonts (confirmed:
    Pillow reports a non-empty mask bbox for the .notdef placeholder
    too, so a bbox check alone can't tell a real glyph from a missing
    one). Same reasoning as every other icon in this codebase already
    being hand-drawn rather than font-glyph-dependent."""
    draw.line([cx - s * 0.5, cy, cx - s * 0.1, cy + s * 0.4], fill=color, width=max(3, round(s * 0.18)))
    draw.line([cx - s * 0.1, cy + s * 0.4, cx + s * 0.55, cy - s * 0.45], fill=color, width=max(3, round(s * 0.18)))


def _draw_cross_icon(draw, cx: float, cy: float, s: float, color) -> None:
    w = max(3, round(s * 0.18))
    draw.line([cx - s * 0.45, cy - s * 0.45, cx + s * 0.45, cy + s * 0.45], fill=color, width=w)
    draw.line([cx - s * 0.45, cy + s * 0.45, cx + s * 0.45, cy - s * 0.45], fill=color, width=w)


def _draw_lightning_icon(draw, cx: float, cy: float, s: float, color) -> None:
    draw.polygon(
        [
            (cx + s * 0.1, cy - s * 0.5), (cx - s * 0.35, cy + s * 0.08), (cx - s * 0.05, cy + s * 0.08),
            (cx - s * 0.1, cy + s * 0.5), (cx + s * 0.35, cy - s * 0.1), (cx + s * 0.05, cy - s * 0.1),
        ],
        fill=color,
    )


def _center_x_for(draw, segments, font, frac_font, area=TEACHING_AREA) -> float:
    w = expression_width(draw, segments, font, frac_font)
    area_w = area[2] - area[0]
    return area[0] + max(0, (area_w - w) / 2)


def _raster_svg(asset_path: str, px_width: int = 520) -> str:
    """Rasterizes a real SVG diagram asset to PNG via the rsvg-convert
    CLI (already installed on this machine, no new Python dependency) --
    cached per (path, width) so a multi-frame animation only shells out
    once. Returns None if the asset can't be rasterized (missing file,
    rsvg-convert unavailable) so callers can fall back to a labeled
    placeholder instead of crashing the whole render."""
    key = (asset_path, px_width)
    if key in _SVG_RASTER_CACHE:
        return _SVG_RASTER_CACHE[key]
    if not asset_path or not os.path.exists(asset_path):
        _SVG_RASTER_CACHE[key] = None
        return None
    out_path = f"/tmp/_svg_raster_{abs(hash(key))}.png"
    try:
        subprocess.run(
            ["rsvg-convert", "-w", str(px_width), "-o", out_path, asset_path],
            check=True, capture_output=True, timeout=10,
        )
        _SVG_RASTER_CACHE[key] = out_path if os.path.exists(out_path) else None
    except (subprocess.CalledProcessError, FileNotFoundError, subprocess.TimeoutExpired):
        _SVG_RASTER_CACHE[key] = None
    return _SVG_RASTER_CACHE[key]


def _paste_diagram_or_placeholder(img, draw, asset_path: str, title: str, reveal_progress: float = 1.0) -> None:
    x0, y0, x1, y1 = DIAGRAM_AREA
    raster = _raster_svg(asset_path) if asset_path else None
    if raster:
        diagram = Image.open(raster).convert("RGBA")
        scale = min((x1 - x0) / diagram.width, (y1 - y0) / diagram.height)
        new_size = (max(1, int(diagram.width * scale)), max(1, int(diagram.height * scale)))
        diagram = diagram.resize(new_size)
        if reveal_progress < 1.0:
            # Progressive reveal: crop from the top down -- a simple,
            # reliable "building up" animation for ANIMATE_DIAGRAM that
            # works on any raster image without needing to understand its
            # content.
            reveal_h = max(1, int(diagram.height * reveal_progress))
            cropped = diagram.crop((0, 0, diagram.width, reveal_h))
            canvas = Image.new("RGBA", diagram.size, (0, 0, 0, 0))
            canvas.paste(cropped, (0, 0))
            diagram = canvas
        px = x0 + (x1 - x0 - diagram.width) // 2
        py = y0 + (y1 - y0 - diagram.height) // 2
        img.paste(diagram, (px, py), diagram)
    else:
        _, _, _, label_font = _font_set()
        draw.rounded_rectangle([x0, y0, x1, y1], radius=12, outline=(190, 190, 190), width=3)
        label = title or "Diagram"
        draw.text(((x0 + x1) / 2, (y0 + y1) / 2 - 14), label, font=label_font,
                   fill=(150, 150, 150), anchor="mm")
        draw.text(((x0 + x1) / 2, (y0 + y1) / 2 + 20), "(asset not rasterizable here)",
                   font=load_font(16, path="/System/Library/Fonts/Helvetica.ttc"),
                   fill=(180, 180, 180), anchor="mm")


# ---------------------------------------------------------------------------
# The 12 actions
# ---------------------------------------------------------------------------

def render_show_problem(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    segments = payload["segments"]
    validate_expression(segments)
    img, draw = new_board(icon_type)
    draw_history_strip(draw, history, img, draw)
    font, frac_font, _, label_font = _font_set()
    cx = _center_x_for(draw, segments, font, frac_font)
    mid_y = (TEACHING_AREA[1] + TEACHING_AREA[3]) / 2
    draw.text((TEACHING_AREA[0], TEACHING_AREA[1] - 40), "QUESTION", font=label_font,
               fill=(140, 140, 140))
    reveal_count = len(segments) * progress
    draw_expression(draw, segments, cx, mid_y, font, frac_font, reveal_count=reveal_count)
    if 0 < progress < 1:
        px, py = reveal_cursor_position(draw, segments, cx, mid_y, font, frac_font, reveal_count)
        _paste_hand_icon(img, px, py, height=120)
    return img


def render_write_equation(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """Progressive left-to-right reveal of a full structured expression --
    the direct replacement for Phase A's plain-text character wipe, now
    operating on real fraction/term runs instead of individual letters."""
    segments = payload["segments"]
    validate_expression(segments)
    img, draw = new_board(icon_type)
    draw_history_strip(draw, history, img, draw)
    font, frac_font, _, _ = _font_set()
    cx = _center_x_for(draw, segments, font, frac_font)
    mid_y = (TEACHING_AREA[1] + TEACHING_AREA[3]) / 2
    reveal_count = len(segments) * progress
    draw_expression(draw, segments, cx, mid_y, font, frac_font,
                     highlight_indices=payload.get("highlight_indices"),
                     reveal_count=reveal_count)
    if 0 < progress < 1:
        px, py = reveal_cursor_position(draw, segments, cx, mid_y, font, frac_font, reveal_count)
        _paste_hand_icon(img, px, py, height=120)
    return img


def render_transform_equation(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """Crossfades from one fully-written expression state to the next --
    a real "progressive equation transformation" (Phase 1 requirement 5),
    e.g. 25/100 morphing into its simplified form, instead of a hard cut."""
    from_segments = payload["from_segments"]
    to_segments = payload["to_segments"]
    validate_expression(from_segments)
    validate_expression(to_segments)

    img_a, draw_a = new_board(icon_type)
    draw_history_strip(draw_a, history, img_a, draw_a)
    font, frac_font, _, _ = _font_set()
    mid_y = (TEACHING_AREA[1] + TEACHING_AREA[3]) / 2
    draw_expression(draw_a, from_segments, _center_x_for(draw_a, from_segments, font, frac_font),
                     mid_y, font, frac_font, highlight_indices=payload.get("from_highlight"))

    img_b, draw_b = new_board(icon_type)
    draw_history_strip(draw_b, history, img_b, draw_b)
    draw_expression(draw_b, to_segments, _center_x_for(draw_b, to_segments, font, frac_font),
                     mid_y, font, frac_font, highlight_indices=payload.get("to_highlight"))

    return Image.blend(img_a, img_b, max(0.0, min(1.0, progress)))


def render_highlight_term(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """Same fully-written expression as WRITE_EQUATION, but with a pulsing
    highlight box (opacity driven by progress) behind the specified term
    indices -- Phase 1 requirement 6 / Phase 3's "important values receive
    visual emphasis" as its own addressable action."""
    segments = payload["segments"]
    targets = payload.get("highlight_indices", [])
    validate_expression(segments)
    img, draw = new_board(icon_type)
    draw_history_strip(draw, history, img, draw)
    font, frac_font, _, _ = _font_set()
    cx = _center_x_for(draw, segments, font, frac_font)
    mid_y = (TEACHING_AREA[1] + TEACHING_AREA[3]) / 2
    pulse = 0.55 + 0.45 * abs(((progress * 2) % 2) - 1)  # gentle pulse, never fully off
    highlight_color = tuple(int(255 - (255 - c) * pulse) for c in (255, 221, 112))
    draw_expression(draw, segments, cx, mid_y, font, frac_font,
                     highlight_indices=targets, highlight_color=highlight_color)
    return img


def render_simplify_fraction(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """num/den -> simplified_num/simplified_den, with an explicit
    "divide by gcd" label -- a named action for the single most common
    percentages/fractions operation, instead of overloading
    TRANSFORM_EQUATION for it."""
    num, den = payload["num"], payload["den"]
    simplified_num, simplified_den = payload["simplified_num"], payload["simplified_den"]
    divisor_label = payload.get("divisor_label", "")

    before = [{"frac": {"num": num, "den": den}}]
    after = [{"frac": {"num": num, "den": den}}, {"text": "  =  "},
             {"frac": {"num": simplified_num, "den": simplified_den}}]
    img = render_transform_equation(
        {"from_segments": before, "to_segments": after}, progress, history, icon_type,
    )
    if divisor_label and progress > 0.5:
        draw = ImageDraw.Draw(img)
        _, _, _, label_font = _font_set()
        cx = (TEACHING_AREA[0] + TEACHING_AREA[2]) / 2
        draw.text((cx, TEACHING_AREA[3] - 20), divisor_label, font=label_font,
                   fill=SLIDE_ACCENT, anchor="mm")
    return img


def render_show_diagram(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    segments = payload.get("segments")
    img, draw = new_board(None)  # icon area is used by the diagram itself here
    draw_history_strip(draw, history, img, draw)
    if segments:
        font, frac_font, _, _ = _font_set()
        cx = _center_x_for(draw, segments, font, frac_font, area=(90, 140, 870, 520))
        draw_expression(draw, segments, cx, (TEACHING_AREA[1] + TEACHING_AREA[3]) / 2, font, frac_font)
    _paste_diagram_or_placeholder(img, draw, payload.get("asset_path"), payload.get("title"))
    return img


def render_animate_diagram(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """Same visual as SHOW_DIAGRAM, but the diagram itself progressively
    reveals (top-down crop, see _paste_diagram_or_placeholder) -- a
    generic "the diagram builds up over time" primitive that works for
    any raster/SVG asset without the renderer needing to understand what
    the diagram depicts."""
    segments = payload.get("segments")
    img, draw = new_board(None)
    draw_history_strip(draw, history, img, draw)
    if segments:
        font, frac_font, _, _ = _font_set()
        cx = _center_x_for(draw, segments, font, frac_font, area=(90, 140, 870, 520))
        draw_expression(draw, segments, cx, (TEACHING_AREA[1] + TEACHING_AREA[3]) / 2, font, frac_font)
    _paste_diagram_or_placeholder(img, draw, payload.get("asset_path"), payload.get("title"), reveal_progress=progress)
    return img


BADGE_PRESETS = {
    "shortcut": (SHORTCUT_GOLD, "SHORTCUT"),
    "mistake": (MISTAKE_RED, "COMMON MISTAKE"),
}


def draw_badge_banner(draw, badge_type: str, label: str = None) -> float:
    """Draws the colored heading banner (gold lightning-bolt 'SHORTCUT',
    red cross 'COMMON MISTAKE', ...) used by the badge-treatment actions
    below. Extracted as its own function so a scene with MULTIPLE stages
    sharing the same banner (e.g. a whole shortcut-themed scene made of
    several different visual actions in sequence) can draw it once per
    frame as a persistent overlay instead of only being available as one
    monolithic action -- see render_frame's badge= parameter.

    Positioned below the history strip's own divider line (see
    draw_history_strip's y + 26), not anchored off TEACHING_AREA -- an
    earlier version anchored this strip directly above TEACHING_AREA and
    it silently overlapped the history strip's text whenever history was
    non-empty (caught visually, not by any test, now guarded by
    test_teaching_actions.LayoutRegressionTests).

    Returns the y-coordinate just below the banner, so callers can keep
    their own content clear of it.
    """
    accent, default_text = BADGE_PRESETS[badge_type]
    icon_fn = {"shortcut": _draw_lightning_icon, "mistake": _draw_cross_icon}[badge_type]
    badge_text = label or default_text
    _, _, _, label_font = _font_set()

    strip_h = 50
    strip_top = HISTORY_AREA_Y + 40
    draw.rectangle([BOARD_MARGIN, strip_top, SLIDE_SIZE[0] - BOARD_MARGIN, strip_top + strip_h], fill=accent)
    icon_cx = TEACHING_AREA[0] + 16
    icon_cy = strip_top + strip_h / 2
    icon_fn(draw, icon_cx, icon_cy, strip_h * 0.5, (255, 255, 255))
    draw.text((TEACHING_AREA[0] + 40, icon_cy), badge_text, font=label_font, fill=(255, 255, 255), anchor="lm")
    return strip_top + strip_h


def _badge_treatment(payload: dict, progress: float, history, icon_type, accent: tuple, badge_text: str, badge_icon) -> Image.Image:
    segments = payload["segments"]
    validate_expression(segments)
    img, draw = new_board(icon_type)
    draw_history_strip(draw, history, img, draw)
    font, frac_font, _, _ = _font_set()

    badge_type = "shortcut" if badge_icon is _draw_lightning_icon else "mistake"
    draw_badge_banner(draw, badge_type, badge_text)

    cx = _center_x_for(draw, segments, font, frac_font)
    mid_y = (TEACHING_AREA[1] + TEACHING_AREA[3]) / 2
    draw_expression(draw, segments, cx, mid_y, font, frac_font,
                     reveal_count=len(segments) * min(1.0, progress * 1.3))
    return img


def render_show_shortcut(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    return _badge_treatment(payload, progress, history, icon_type, SHORTCUT_GOLD, "SHORTCUT", _draw_lightning_icon)


def render_show_common_mistake(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    return _badge_treatment(payload, progress, history, icon_type, MISTAKE_RED, "COMMON MISTAKE", _draw_cross_icon)


def render_pause_for_practice(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """The interactive-pause visual treatment flagged as a known,
    not-yet-built gap in both prior reports -- a distinct card instead of
    silently continuing. prompt_text is approved content supplied by the
    caller, rendered as-is (not invented, not a fraction expression --
    plain prompt copy)."""
    prompt_text = payload["prompt_text"]
    img, draw = new_board(None)
    _, _, _, label_font = _font_set()
    prompt_font = load_font(44, path="/System/Library/Fonts/Helvetica.ttc")

    cx, cy = SLIDE_SIZE[0] / 2, SLIDE_SIZE[1] / 2
    pulse = 0.85 + 0.15 * abs(((progress * 2) % 2) - 1)
    r = 70 * pulse
    draw.ellipse([cx - r, cy - 190 - r, cx + r, cy - 190 + r], outline=PAUSE_BLUE, width=6)
    draw.polygon([(cx - 18, cy - 190 - 26), (cx - 18, cy - 190 + 26), (cx + 26, cy - 190)], fill=PAUSE_BLUE)

    draw.text((cx, cy - 40), "PAUSE AND TRY IT YOURSELF", font=label_font, fill=PAUSE_BLUE, anchor="mm")
    words = prompt_text.split()
    lines, current = [], ""
    for w in words:
        trial = (current + " " + w).strip()
        if draw.textlength(trial, font=prompt_font) > 900:
            lines.append(current)
            current = w
        else:
            current = trial
    if current:
        lines.append(current)
    y = cy + 20
    for line in lines:
        draw.text((cx, y), line, font=prompt_font, fill=WHITEBOARD_INK, anchor="mm")
        y += 54
    return img


def render_reveal_answer(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """The distinct final-answer treatment (Phase 1 requirement 7 / Phase
    3's "the final answer is prominent") -- a bordered, filled box, larger
    font, with a check badge, instead of the answer looking like just
    another written line."""
    segments = payload["segments"]
    validate_expression(segments)
    img, draw = new_board(icon_type)
    draw_history_strip(draw, history, img, draw)
    big_font = load_font(80)
    frac_font = load_font(50)

    # progress*3.0 (full scale by progress~=0.33), not the original
    # progress*1.6 (full scale by progress~=0.61) -- the slower curve was
    # fine for Phase A/B's longer single-action clips, but Phase C's
    # short per-stage windows (a REVEAL_ANSWER stage can be under 3
    # seconds) left barely any time for the answer text itself to be
    # visible once the box finished growing. Backward compatible: same
    # payload/return contract, existing tests only assert frame size.
    box_scale = min(1.0, progress * 3.0)
    w = expression_width(draw, segments, big_font, frac_font)
    box_w = w + 140
    box_h = 150
    box_x0 = (SLIDE_SIZE[0] - box_w) / 2
    box_y0 = (TEACHING_AREA[1] + TEACHING_AREA[3]) / 2 - box_h / 2
    cur_w = box_w * box_scale
    draw.rounded_rectangle(
        [SLIDE_SIZE[0] / 2 - cur_w / 2, box_y0, SLIDE_SIZE[0] / 2 + cur_w / 2, box_y0 + box_h],
        radius=18, fill=(224, 247, 237), outline=ANSWER_GREEN, width=4,
    )
    if box_scale >= 0.98:
        cx = (SLIDE_SIZE[0] - w) / 2
        mid_y = box_y0 + box_h / 2
        draw_expression(draw, segments, cx, mid_y, big_font, frac_font, color=ANSWER_GREEN)
        _, _, _, label_font = _font_set()
        badge_cx, badge_cy = box_x0 + box_w - 56, box_y0 - 14
        _draw_check_icon(draw, badge_cx, badge_cy, 20, ANSWER_GREEN)
        draw.text((badge_cx + 18, badge_cy), "ANSWER", font=label_font, fill=ANSWER_GREEN, anchor="lm")
    return img


def render_show_recap(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """A condensed, multi-line recap of several prior steps shown together
    -- distinct from the thin always-on history strip, used as a deliberate
    "let's look back at the whole solution" closing beat."""
    steps = payload["steps"]  # list of {"label": str, "segments": [...]}
    img, draw = new_board(icon_type)
    _, _, _, label_font = _font_set()
    recap_font = load_font(38)
    frac_font = load_font(26)

    draw.text((TEACHING_AREA[0], 90), "RECAP", font=label_font, fill=(140, 140, 140))
    y = 160
    shown = steps[: max(1, round(len(steps) * progress))] if progress < 1 else steps
    for step in shown:
        draw.text((TEACHING_AREA[0], y), step.get("label", ""), font=label_font, fill=(150, 150, 150))
        draw_expression(draw, step["segments"], TEACHING_AREA[0] + 220, y + 13, recap_font, frac_font)
        y += 70
    return img


ACTIONS = {
    "SHOW_PROBLEM": render_show_problem,
    "WRITE_EQUATION": render_write_equation,
    "TRANSFORM_EQUATION": render_transform_equation,
    "HIGHLIGHT_TERM": render_highlight_term,
    "SIMPLIFY_FRACTION": render_simplify_fraction,
    "SHOW_DIAGRAM": render_show_diagram,
    "ANIMATE_DIAGRAM": render_animate_diagram,
    "SHOW_SHORTCUT": render_show_shortcut,
    "SHOW_COMMON_MISTAKE": render_show_common_mistake,
    "PAUSE_FOR_PRACTICE": render_pause_for_practice,
    "REVEAL_ANSWER": render_reveal_answer,
    "SHOW_RECAP": render_show_recap,
}


def render_frame(action: str, payload: dict, progress: float, history=None, icon_type=None,
                  badge: str = None, badge_label: str = None) -> Image.Image:
    """badge (optional): "shortcut" or "mistake" -- draws the matching
    colored banner on top of whatever this action already renders, so a
    whole multi-stage scene (several different actions in sequence) can
    carry one persistent banner across all of them, not just the
    dedicated SHOW_SHORTCUT/SHOW_COMMON_MISTAKE actions."""
    if action not in ACTIONS:
        raise ValueError(f"Unknown visual action {action!r} -- supported: {sorted(ACTIONS)}")
    img = ACTIONS[action](payload, progress, history=history, icon_type=icon_type)
    if badge:
        draw_badge_banner(ImageDraw.Draw(img), badge, badge_label)
    return img
