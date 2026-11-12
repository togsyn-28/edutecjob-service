#!/usr/bin/env python3
"""
Structured mathematical-expression layout and drawing primitives for the
whiteboard video renderer. Pillow has no math-typesetting support of its
own (no LaTeX, no MathJax/KaTeX anywhere in this stack -- confirmed in
docs/competitive-exam-premium-learning-architecture.md section 1.3) -- this
module is a small, self-contained layout engine built directly on Pillow's
own text-measurement/drawing primitives, not a new rendering engine or a
new dependency. It replaces Phase A's approach of writing a whole equation
as one flat string with a structured model that can align fractions
properly, highlight individual terms, and measure/center real equation
geometry.

An expression is a list of "runs". Each run is one of:
  {"text": "25%"}                          -- plain text/operator/number
  {"frac": {"num": "25", "den": "100"}}     -- a stacked fraction
  {"mul": True}                            -- a multiplication sign (x)

"mul" is its own run type, not plain text containing "×", because
the multiplication-sign glyph (U+00D7) is missing from this pipeline's
whiteboard font (confirmed by rendering it: it produces the font's
.notdef placeholder box, not a real character -- discovered while
building this module). Every other operator used here (%, =, +, -, the
division sign ÷) does render correctly in that font and stays as
plain text; only multiplication needs the drawn-shape workaround.

This is a RENDERING contract, not an educational-content format -- the
actual numerator/denominator/text values are supplied by the caller
(content.Lesson / an approved teaching-scene package), never invented
here. No parsing of free-form strings into fractions is attempted
(e.g. this module does not try to guess that "25/100" means a fraction);
a fraction run must be explicitly specified as one, which keeps the
rendering code from ever making a mathematical judgment call about
content it doesn't own.
"""
from PIL import ImageFont

MAIN_FONT_PATH = "/System/Library/Fonts/MarkerFelt.ttc"
FALLBACK_FONT_PATH = "/System/Library/Fonts/Helvetica.ttc"


def load_font(size: int, path: str = MAIN_FONT_PATH):
    try:
        return ImageFont.truetype(path, size)
    except OSError:
        return ImageFont.truetype(FALLBACK_FONT_PATH, size) if path != FALLBACK_FONT_PATH else ImageFont.load_default()


def validate_expression(segments: list) -> None:
    """Fails loudly on a malformed structured expression, same fail-fast
    posture as the rest of this pipeline (see CoursePackLoader.validate()
    for the precedent) -- a bad content payload should error before
    rendering starts, not produce a blank or garbled frame."""
    if not segments:
        raise ValueError("Expression must have at least one run")
    for i, run in enumerate(segments):
        kinds = [k for k in ("text", "frac", "mul") if k in run]
        if len(kinds) != 1:
            raise ValueError(f"Run {i} must have exactly one of text/frac/mul: {run}")
        if "text" in run:
            if not isinstance(run["text"], str):
                raise ValueError(f"Run {i} text must be a string: {run}")
        elif "frac" in run:
            frac = run["frac"]
            if "num" not in frac or "den" not in frac:
                raise ValueError(f"Run {i} frac must have num and den: {run}")


def _text_size(draw, text: str, font) -> tuple:
    bbox = draw.textbbox((0, 0), text, font=font)
    return bbox[2] - bbox[0], bbox[3] - bbox[1]


def run_width(draw, run: dict, font, frac_font, frac_pad: float = 10.0) -> float:
    if "text" in run:
        w, _ = _text_size(draw, run["text"], font)
        return w
    if "mul" in run:
        return font.size * 0.62
    num_w, _ = _text_size(draw, run["frac"]["num"], frac_font)
    den_w, _ = _text_size(draw, run["frac"]["den"], frac_font)
    return max(num_w, den_w) + frac_pad * 2


def expression_width(draw, segments: list, font, frac_font, frac_pad: float = 10.0) -> float:
    return sum(run_width(draw, r, font, frac_font, frac_pad) for r in segments)


def expression_height(font, frac_font) -> float:
    """A fraction run is the tallest element in any expression this
    module draws (numerator + bar + denominator) -- used by callers to
    reserve enough vertical space before drawing."""
    return frac_font.size * 2.6


def draw_expression(
    draw,
    segments: list,
    x: float,
    mid_y: float,
    font,
    frac_font,
    color=(25, 55, 150),
    highlight_indices=None,
    highlight_color=(255, 221, 112),
    frac_pad: float = 10.0,
    reveal_count: float = None,
) -> tuple:
    """Draws a structured expression left-to-right, vertically centered on
    mid_y. Fractions render as a real numerator/bar/denominator stack, not
    a '25/100' string -- this is the direct fix for "avoid writing all
    equations as plain text."

    highlight_indices: run indices to draw a highlight box behind (for
    HIGHLIGHT_TERM / important-value emphasis).

    reveal_count: if given, a float in [0, len(segments)] controlling a
    progressive left-to-right reveal (whole runs fade/pop in one at a
    time) -- None means draw everything fully opaque, matching Phase A's
    "show the whole beat once written" end state.

    Returns (total_width, height_used).
    """
    validate_expression(segments)
    highlight_indices = set(highlight_indices or [])
    if any(i < 0 or i >= len(segments) for i in highlight_indices):
        raise ValueError(
            f"highlight_indices {sorted(highlight_indices)} out of range for "
            f"{len(segments)}-run expression -- this means the caller's highlight "
            f"target no longer matches this expression's actual runs."
        )
    widths = [run_width(draw, r, font, frac_font, frac_pad) for r in segments]
    xs = []
    cursor = x
    for w in widths:
        xs.append(cursor)
        cursor += w
    total_width = cursor - x
    main_h = font.size

    for i in highlight_indices:
        rx, rw = xs[i], widths[i]
        draw.rounded_rectangle(
            [rx - 8, mid_y - main_h * 0.82, rx + rw + 8, mid_y + main_h * 0.82],
            radius=10, fill=highlight_color,
        )

    for i, run in enumerate(segments):
        if reveal_count is not None:
            run_opacity = max(0.0, min(1.0, reveal_count - i))
            if run_opacity <= 0.0:
                continue
        rx, rw = xs[i], widths[i]
        if "text" in run:
            draw.text((rx, mid_y), run["text"], font=font, fill=color, anchor="lm")
        elif "mul" in run:
            s = font.size * 0.22
            cx = rx + rw / 2
            lw = max(3, round(font.size * 0.07))
            draw.line([cx - s, mid_y - s, cx + s, mid_y + s], fill=color, width=lw)
            draw.line([cx - s, mid_y + s, cx + s, mid_y - s], fill=color, width=lw)
        else:
            num, den = run["frac"]["num"], run["frac"]["den"]
            cx = rx + rw / 2
            bar_half = (rw - frac_pad * 0.6) / 2
            draw.text((cx, mid_y - frac_font.size * 0.62), num, font=frac_font, fill=color, anchor="mm")
            draw.line([cx - bar_half, mid_y, cx + bar_half, mid_y], fill=color, width=4)
            draw.text((cx, mid_y + frac_font.size * 0.62), den, font=frac_font, fill=color, anchor="mm")

    return total_width, expression_height(font, frac_font)


def reveal_cursor_position(draw, segments: list, x: float, mid_y: float, font, frac_font,
                            reveal_count: float, frac_pad: float = 10.0) -> tuple:
    """Where the 'pen' currently is for a given reveal_count (same
    progressive-reveal semantics as draw_expression's reveal_count
    parameter) -- used to position a hand/pen icon at the active writing
    point, same idea as Phase A's per-character pen tracking but now
    operating on whole runs."""
    validate_expression(segments)
    widths = [run_width(draw, r, font, frac_font, frac_pad) for r in segments]
    cursor = x
    for i, w in enumerate(widths):
        run_opacity = max(0.0, min(1.0, reveal_count - i))
        if run_opacity <= 0.0:
            break
        cursor += w * min(1.0, run_opacity)
        if run_opacity < 1.0:
            break
    return cursor, mid_y


def expression_to_plain_text(segments: list) -> str:
    """Flattens a structured expression back to a plain string, purely for
    captions/accessibility text/logging -- never used for the on-screen
    rendering itself (that always goes through draw_expression so
    fractions render as real fractions)."""
    validate_expression(segments)
    parts = []
    for run in segments:
        if "text" in run:
            parts.append(run["text"])
        elif "mul" in run:
            parts.append("×")
        else:
            parts.append(f"{run['frac']['num']}/{run['frac']['den']}")
    return "".join(parts)
