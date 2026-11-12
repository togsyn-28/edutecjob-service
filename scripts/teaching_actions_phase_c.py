#!/usr/bin/env python3
"""
Phase C visual-action extensions -- NEW capabilities needed by the
six-scene gold-standard video that the original 12 Phase B actions don't
cover: a procedural percent-grid diagram, a multi-line aligned equation
stack, a side-by-side incorrect-vs-correct comparison, and a silent
countdown. This module imports from teaching_actions.py / math_render.py
and adds to them -- it does not modify either file, and every Phase B
action/function still behaves exactly as before (see
test_math_render.py / test_teaching_actions.py, unmodified and still
passing). "Reuse the Phase B modules... do not replace the existing
architecture" is satisfied by extension, the same way Phase B itself
extended Phase A's generate_lesson.py rather than rewriting it.

Every function here is a RENDERING action, same contract as Phase B's:
takes a structured payload (numbers/text/flags only, no mathematical
content invented), returns one 1280x720 frame.
"""
import os
import sys

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import SLIDE_SIZE, WHITEBOARD_INK, SLIDE_ACCENT
from math_render import load_font, draw_expression, expression_width, validate_expression
import teaching_actions as ta

GRID_GREEN = (5, 122, 85)
GRID_UNSHADED = (226, 232, 240)
ANSWER_GREEN = ta.ANSWER_GREEN
MISTAKE_RED = ta.MISTAKE_RED


# ---------------------------------------------------------------------------
# SHOW_PERCENT_GRID -- a procedural NxN grid demonstrating a percentage as
# "shaded cells out of total cells", then grouped into equal sections.
# Not a diagram asset (no SVG/PNG involved) -- drawn cell-by-cell so the
# shading/grouping can be genuinely animated and parameterized for any
# percentage, not just 25%.
# ---------------------------------------------------------------------------

GRID_AREA = (140, 160, 620, 560)  # square-ish area the grid itself occupies


def render_show_percent_grid(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """payload:
      rows, cols            grid dimensions (e.g. 10x10 = 100 cells)
      highlighted           how many cells are shaded (reading order within the
                             first group -- see group_rows/group_cols)
      group_rows, group_cols  how the grid is divided into equal rectangular
                             groups (e.g. 2x2 = 4 groups) -- highlighted must
                             equal exactly one group's cell count, so the
                             "shade 25" and "this is one whole group" stages
                             show the SAME region, not two different ones
      phase                 one of "appear" | "shade" | "group" | "highlight_and_transform"
      transform_segments    required when phase == "highlight_and_transform":
                             the equation (e.g. 25% = 1/4) shown beside the grid
    """
    rows, cols = payload["rows"], payload["cols"]
    highlighted = payload["highlighted"]
    group_rows, group_cols = payload["group_rows"], payload["group_cols"]
    phase = payload["phase"]

    group_cell_rows = rows // group_rows
    group_cell_cols = cols // group_cols
    cells_per_group = group_cell_rows * group_cell_cols
    if highlighted != cells_per_group:
        raise ValueError(
            f"highlighted ({highlighted}) must equal one group's cell count "
            f"({cells_per_group}) so the shaded region and the highlighted group coincide"
        )

    img, draw = ta.new_board(None if phase == "highlight_and_transform" else icon_type)
    ta.draw_history_strip(draw, history, img, draw)

    x0, y0, x1, y1 = GRID_AREA
    if phase == "highlight_and_transform":
        # Shrink the grid into the diagram-slot position, matching
        # SHOW_DIAGRAM's layout, to make room for the equation.
        x0, y0, x1, y1 = ta.DIAGRAM_AREA
    cell_w = (x1 - x0) / cols
    cell_h = (y1 - y0) / rows

    appear_frac = 1.0 if phase != "appear" else max(0.0, min(1.0, progress))
    cells_to_draw = round(rows * cols * appear_frac) if phase == "appear" else rows * cols

    shade_frac = 0.0
    if phase == "shade":
        shade_frac = max(0.0, min(1.0, progress))
    elif phase in ("group", "highlight_and_transform"):
        shade_frac = 1.0

    group_frac = 0.0
    if phase == "group":
        group_frac = max(0.0, min(1.0, progress))
    elif phase == "highlight_and_transform":
        group_frac = 1.0

    drawn = 0
    for r in range(rows):
        for c in range(cols):
            if drawn >= cells_to_draw:
                break
            drawn += 1
            cx0, cy0 = x0 + c * cell_w, y0 + r * cell_h
            cx1, cy1 = cx0 + cell_w, cy0 + cell_h
            idx_in_group0 = (r % group_cell_rows) * group_cell_cols + (c % group_cell_cols)
            is_in_first_group = (r < group_cell_rows) and (c < group_cell_cols)
            shaded = is_in_first_group and shade_frac > 0 and (idx_in_group0 / cells_per_group) < shade_frac
            fill = GRID_GREEN if shaded else GRID_UNSHADED
            draw.rectangle([cx0 + 1, cy0 + 1, cx1 - 1, cy1 - 1], fill=fill, outline=(255, 255, 255), width=1)

    draw.rectangle([x0, y0, x1, y1], outline=WHITEBOARD_INK, width=3)

    if group_frac > 0:
        for g in range(1, group_cols):
            gx = x0 + g * (x1 - x0) / group_cols
            draw.line([gx, y0, gx, y0 + (y1 - y0) * min(1.0, group_frac * group_cols)],
                      fill=WHITEBOARD_INK, width=5)
        for g in range(1, group_rows):
            gy = y0 + g * (y1 - y0) / group_rows
            draw.line([x0, gy, x0 + (x1 - x0) * min(1.0, group_frac * group_rows), gy],
                      fill=WHITEBOARD_INK, width=5)

    if phase == "highlight_and_transform":
        glow = 0.4 + 0.6 * min(1.0, progress * 2)
        gx1 = x0 + group_cell_cols * cell_w
        gy1 = y0 + group_cell_rows * cell_h
        draw.rectangle([x0 - 4, y0 - 4, gx1 + 4, gy1 + 4],
                        outline=tuple(int(c * glow) for c in (255, 193, 7)), width=6)
        if progress > 0.3:
            segments = payload["transform_segments"]
            validate_expression(segments)
            font = load_font(ta.MAIN_FONT_SIZE)
            frac_font = load_font(ta.FRAC_FONT_SIZE)
            cx = ta._center_x_for(draw, segments, font, frac_font)
            mid_y = (ta.TEACHING_AREA[1] + ta.TEACHING_AREA[3]) / 2
            reveal = len(segments) * min(1.0, (progress - 0.3) / 0.7)
            draw_expression(draw, segments, cx, mid_y, font, frac_font, reveal_count=reveal)

    return img


# ---------------------------------------------------------------------------
# WRITE_EQUATION_SEQUENCE -- a vertically stacked, left-aligned multi-line
# derivation (each line after the first starts with "=", so the equals
# signs align vertically by construction), one line revealed at a time.
# The final line can be shown boxed, same visual language as Phase B's
# REVEAL_ANSWER.
# ---------------------------------------------------------------------------

def render_write_equation_sequence(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """payload:
      lines              list of {"segments": [...], "highlight_indices": [...]}
      visible_lines      how many lines (from the start) are shown at all
                          (fully opaque) before this frame's own reveal
      reveal_line_index   which line index is actively being written this
                          frame (0-based) -- None means no line is mid-reveal
      final_line_boxed    bool -- if the last configured line is fully
                          visible, draw it in an answer-style box instead
                          of plain text
    """
    lines = payload["lines"]
    visible_lines = payload.get("visible_lines", len(lines))
    reveal_line_index = payload.get("reveal_line_index")
    final_boxed = payload.get("final_line_boxed", False)

    img, draw = ta.new_board(icon_type)
    ta.draw_history_strip(draw, history, img, draw)
    font = load_font(50)
    frac_font = load_font(32)

    left_x = ta.TEACHING_AREA[0] + 40
    line_h = 78
    total_h = line_h * min(visible_lines, len(lines))
    top_y = (ta.TEACHING_AREA[1] + ta.TEACHING_AREA[3]) / 2 - total_h / 2 + line_h / 2

    is_last_line_fully_shown = (
        final_boxed and visible_lines >= len(lines) and reveal_line_index is None
    )
    for i in range(min(visible_lines, len(lines))):
        line = lines[i]
        validate_expression(line["segments"])
        mid_y = top_y + i * line_h
        reveal_count = None
        if i == reveal_line_index:
            reveal_count = len(line["segments"]) * progress
        if is_last_line_fully_shown and i == len(lines) - 1:
            _draw_boxed_line(draw, line["segments"], left_x, mid_y, font, frac_font)
        else:
            draw_expression(draw, line["segments"], left_x, mid_y, font, frac_font,
                             highlight_indices=line.get("highlight_indices"), reveal_count=reveal_count)
    return img


def _draw_boxed_line(draw, segments, left_x, mid_y, font, frac_font):
    w = expression_width(draw, segments, font, frac_font)
    draw.rounded_rectangle([left_x - 16, mid_y - 44, left_x + w + 16, mid_y + 44],
                            radius=12, fill=(224, 247, 237), outline=ANSWER_GREEN, width=3)
    draw_expression(draw, segments, left_x, mid_y, font, frac_font, color=ANSWER_GREEN)


# ---------------------------------------------------------------------------
# SHOW_MISTAKE_VS_CORRECT -- two side-by-side panels.
# ---------------------------------------------------------------------------

PANEL_LEFT = (90, 220, 560, 420)
PANEL_RIGHT = (640, 220, 1110, 420)


def render_show_mistake_vs_correct(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """payload:
      incorrect  {"segments": [...]} -- always shown if present
      correct    {"segments": [...]} or None -- shown only once supplied
                 (lets a scene first show just the incorrect panel, then
                 add the correct one as a later stage, without redrawing
                 code elsewhere)
    """
    img, draw = ta.new_board(None)
    ta.draw_history_strip(draw, history, img, draw)
    font = load_font(46)
    frac_font = load_font(30)
    _, _, _, label_font = _font_set_helv()

    incorrect = payload.get("incorrect")
    correct = payload.get("correct")

    if incorrect:
        validate_expression(incorrect["segments"])
        x0, y0, x1, y1 = PANEL_LEFT
        draw.rounded_rectangle([x0, y0, x1, y1], radius=14, fill=(253, 232, 232), outline=MISTAKE_RED, width=4)
        ta._draw_cross_icon(draw, x0 + 36, y0 + 36, 22, MISTAKE_RED)
        draw.text((x0 + 70, y0 + 36), "INCORRECT", font=label_font, fill=MISTAKE_RED, anchor="lm")
        cx = x0 + (x1 - x0 - expression_width(draw, incorrect["segments"], font, frac_font)) / 2
        draw_expression(draw, incorrect["segments"], cx, (y0 + y1) / 2 + 20, font, frac_font, color=MISTAKE_RED)

    if correct:
        validate_expression(correct["segments"])
        x0, y0, x1, y1 = PANEL_RIGHT
        reveal = max(0.0, min(1.0, progress))
        draw.rounded_rectangle([x0, y0, x1, y1], radius=14, fill=(224, 247, 237), outline=ANSWER_GREEN, width=4)
        ta._draw_check_icon(draw, x0 + 36, y0 + 36, 22, ANSWER_GREEN)
        draw.text((x0 + 70, y0 + 36), "CORRECT", font=label_font, fill=ANSWER_GREEN, anchor="lm")
        cx = x0 + (x1 - x0 - expression_width(draw, correct["segments"], font, frac_font)) / 2
        draw_expression(draw, correct["segments"], cx, (y0 + y1) / 2 + 20, font, frac_font,
                         color=ANSWER_GREEN, reveal_count=len(correct["segments"]) * reveal)

    return img


def _font_set_helv():
    return ta._font_set()


# ---------------------------------------------------------------------------
# SHOW_COUNTDOWN -- question stays visible, a silent numeric countdown
# plays. This action is intended to be rendered WITHOUT any narration
# audio (see competitive_exam_scene_adapter_phase_c.py's silent-clip
# support) -- "keep the countdown silent" in the approved content.
# ---------------------------------------------------------------------------

def render_show_countdown(payload: dict, progress: float, history=None, icon_type=None) -> Image.Image:
    """payload:
      segments      the question, kept visible throughout (e.g. "Find 25% of 360.")
      seconds       total countdown length (e.g. 5)
    progress in [0,1] maps linearly onto "seconds" remaining, counting down.
    """
    segments = payload["segments"]
    seconds = payload["seconds"]
    validate_expression(segments)

    img, draw = ta.new_board(None)
    font = load_font(60)
    frac_font = load_font(40)
    _, _, _, label_font = _font_set_helv()

    draw.text((ta.TEACHING_AREA[0], 90), "YOUR TURN", font=label_font, fill=(140, 140, 140))
    cx = ta._center_x_for(draw, segments, font, frac_font)
    draw_expression(draw, segments, cx, 220, font, frac_font)

    remaining = max(0, seconds - int(progress * seconds))
    remaining = min(seconds, remaining)
    count_font = load_font(140)
    cx2, cy2 = SLIDE_SIZE[0] / 2, 430
    pulse = 1.0 - 0.15 * (progress * seconds - int(progress * seconds))
    r = 90 * pulse
    draw.ellipse([cx2 - r, cy2 - r, cx2 + r, cy2 + r], outline=SLIDE_ACCENT, width=6)
    draw.text((cx2, cy2), str(max(1, remaining)), font=count_font, fill=SLIDE_ACCENT, anchor="mm")

    return img


PHASE_C_ACTIONS = {
    "SHOW_PERCENT_GRID": render_show_percent_grid,
    "WRITE_EQUATION_SEQUENCE": render_write_equation_sequence,
    "SHOW_MISTAKE_VS_CORRECT": render_show_mistake_vs_correct,
    "SHOW_COUNTDOWN": render_show_countdown,
}
