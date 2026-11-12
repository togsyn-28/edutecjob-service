#!/usr/bin/env python3
"""Automated tests for math_render.py. Run with:
  python3 -m unittest test_math_render -v
No new test framework dependency -- unittest is Python's standard library,
consistent with this scripts/ directory having no existing pytest usage.
"""
import os
import sys
import unittest

from PIL import Image, ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from math_render import (
    validate_expression, run_width, expression_width, draw_expression,
    reveal_cursor_position, expression_to_plain_text, load_font,
)


def _draw():
    img = Image.new("RGB", (100, 100))
    return img, ImageDraw.Draw(img)


class ValidateExpressionTests(unittest.TestCase):
    def test_rejects_empty(self):
        with self.assertRaises(ValueError):
            validate_expression([])

    def test_rejects_run_with_neither_text_nor_frac(self):
        with self.assertRaises(ValueError):
            validate_expression([{"unknown": "x"}])

    def test_rejects_run_with_both_text_and_frac(self):
        with self.assertRaises(ValueError):
            validate_expression([{"text": "x", "frac": {"num": "1", "den": "2"}}])

    def test_rejects_frac_missing_denominator(self):
        with self.assertRaises(ValueError):
            validate_expression([{"frac": {"num": "1"}}])

    def test_rejects_non_string_text(self):
        with self.assertRaises(ValueError):
            validate_expression([{"text": 25}])

    def test_accepts_valid_mixed_expression(self):
        validate_expression([{"text": "25% = "}, {"frac": {"num": "1", "den": "4"}}, {"mul": True}])


class MeasurementTests(unittest.TestCase):
    def setUp(self):
        self.img, self.draw = _draw()
        self.font = load_font(50)
        self.frac_font = load_font(30)

    def test_text_run_width_positive(self):
        w = run_width(self.draw, {"text": "240"}, self.font, self.frac_font)
        self.assertGreater(w, 0)

    def test_frac_run_wider_than_narrower_text_equivalent(self):
        # A fraction run must reserve at least as much horizontal room as
        # its longer side (numerator or denominator) plus padding -- a
        # fraction that's narrower than its own denominator text would be
        # a real layout bug (clipped digits).
        frac_w = run_width(self.draw, {"frac": {"num": "1", "den": "100"}}, self.font, self.frac_font)
        den_w = run_width(self.draw, {"text": "100"}, self.frac_font, self.frac_font)
        self.assertGreaterEqual(frac_w, den_w)

    def test_mul_run_has_fixed_reasonable_width(self):
        w = run_width(self.draw, {"mul": True}, self.font, self.frac_font)
        self.assertGreater(w, 0)
        self.assertLess(w, self.font.size)  # narrower than a full character cell

    def test_expression_width_is_sum_of_runs(self):
        segments = [{"text": "240 "}, {"mul": True}, {"text": " 4"}]
        total = expression_width(self.draw, segments, self.font, self.frac_font)
        individual = sum(run_width(self.draw, s, self.font, self.frac_font) for s in segments)
        self.assertAlmostEqual(total, individual)


class DrawExpressionTests(unittest.TestCase):
    def setUp(self):
        self.font = load_font(50)
        self.frac_font = load_font(30)

    def test_draws_without_raising_for_every_run_type(self):
        img = Image.new("RGB", (1280, 720))
        draw = ImageDraw.Draw(img)
        segments = [
            {"text": "25% = "},
            {"frac": {"num": "25", "den": "100"}},
            {"text": " "},
            {"mul": True},
            {"text": " "},
            {"frac": {"num": "1", "den": "4"}},
        ]
        w, h = draw_expression(draw, segments, 50, 300, self.font, self.frac_font)
        self.assertGreater(w, 0)
        self.assertGreater(h, 0)

    def test_rejects_invalid_expression_before_drawing(self):
        img = Image.new("RGB", (1280, 720))
        draw = ImageDraw.Draw(img)
        with self.assertRaises(ValueError):
            draw_expression(draw, [{"bad": 1}], 0, 0, self.font, self.frac_font)

    def test_highlight_indices_out_of_range_raise_clear_error(self):
        # A content/engineering mismatch (highlighting a term index that
        # doesn't exist in this expression) must fail with a clear,
        # diagnosable error -- not an unrelated IndexError stack trace,
        # and not a silent no-op that could mask a real schema mismatch.
        img = Image.new("RGB", (1280, 720))
        draw = ImageDraw.Draw(img)
        with self.assertRaises(ValueError):
            draw_expression(draw, [{"text": "60"}], 50, 300, self.font, self.frac_font,
                             highlight_indices=[5])


class RevealTests(unittest.TestCase):
    def setUp(self):
        self.img, self.draw = _draw()
        self.font = load_font(50)
        self.frac_font = load_font(30)
        self.segments = [{"text": "25% = "}, {"frac": {"num": "1", "den": "4"}}]

    def test_reveal_cursor_at_zero_progress_stays_at_start(self):
        x, _ = reveal_cursor_position(self.draw, self.segments, 100, 50, self.font, self.frac_font, 0.0)
        self.assertEqual(x, 100)

    def test_reveal_cursor_at_full_progress_reaches_full_width(self):
        full_width = expression_width(self.draw, self.segments, self.font, self.frac_font)
        x, _ = reveal_cursor_position(
            self.draw, self.segments, 100, 50, self.font, self.frac_font, len(self.segments),
        )
        self.assertAlmostEqual(x, 100 + full_width, delta=1.0)

    def test_reveal_cursor_advances_monotonically(self):
        xs = [
            reveal_cursor_position(self.draw, self.segments, 100, 50, self.font, self.frac_font, p)[0]
            for p in (0.0, 0.3, 0.6, 1.0, 1.5, 2.0)
        ]
        self.assertEqual(xs, sorted(xs))


class PlainTextRoundTripTests(unittest.TestCase):
    def test_flattens_text_and_frac_and_mul(self):
        segments = [{"text": "240 "}, {"mul": True}, {"text": " "}, {"frac": {"num": "1", "den": "4"}}]
        flat = expression_to_plain_text(segments)
        self.assertIn("240", flat)
        self.assertIn("1/4", flat)
        self.assertIn("×", flat)


if __name__ == "__main__":
    unittest.main()
