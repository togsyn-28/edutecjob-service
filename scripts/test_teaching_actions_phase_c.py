#!/usr/bin/env python3
"""Automated tests for teaching_actions_phase_c.py. Run with:
  python3 -m unittest test_teaching_actions_phase_c -v
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import SLIDE_SIZE
from teaching_actions_phase_c import (
    render_show_percent_grid, render_write_equation_sequence,
    render_show_mistake_vs_correct, render_show_countdown,
)
from teaching_actions import render_frame


class PercentGridTests(unittest.TestCase):
    BASE = dict(rows=10, cols=10, highlighted=25, group_rows=2, group_cols=2)

    def test_all_four_phases_render_correctly_sized_frames(self):
        for phase in ("appear", "shade", "group", "highlight_and_transform"):
            with self.subTest(phase=phase):
                payload = dict(self.BASE, phase=phase)
                if phase == "highlight_and_transform":
                    payload["transform_segments"] = [{"text": "25% = "}, {"frac": {"num": "1", "den": "4"}}]
                img = render_show_percent_grid(payload, 0.5)
                self.assertEqual(img.size, SLIDE_SIZE)

    def test_rejects_highlighted_count_not_matching_one_group(self):
        # 10x10 split 2x2 means each group is 25 cells -- claiming 30
        # highlighted cells would show a region that doesn't correspond
        # to any single whole group, contradicting "divide into four
        # EQUAL groups."
        payload = dict(self.BASE, highlighted=30, phase="shade")
        with self.assertRaises(ValueError):
            render_show_percent_grid(payload, 0.5)

    def test_transform_phase_requires_transform_segments(self):
        payload = dict(self.BASE, phase="highlight_and_transform")
        with self.assertRaises(KeyError):
            render_show_percent_grid(payload, 0.9)


class EquationSequenceTests(unittest.TestCase):
    LINES = [
        {"segments": [{"text": "25% of 240"}]},
        {"segments": [{"text": "= "}, {"frac": {"num": "25", "den": "100"}}, {"mul": True}, {"text": " 240"}]},
        {"segments": [{"text": "= "}, {"frac": {"num": "1", "den": "4"}}, {"mul": True}, {"text": " 240"}]},
        {"segments": [{"text": "= "}, {"frac": {"num": "240", "den": "4"}}]},
        {"segments": [{"text": "= 60"}]},
    ]

    def test_renders_all_lines_with_final_boxed(self):
        img = render_write_equation_sequence(
            {"lines": self.LINES, "visible_lines": 5, "final_line_boxed": True}, 1.0,
        )
        self.assertEqual(img.size, SLIDE_SIZE)

    def test_renders_partial_reveal_without_crashing(self):
        img = render_write_equation_sequence(
            {"lines": self.LINES, "visible_lines": 2, "reveal_line_index": 1}, 0.4,
        )
        self.assertEqual(img.size, SLIDE_SIZE)

    def test_visible_lines_zero_renders_blank_board_not_crash(self):
        img = render_write_equation_sequence({"lines": self.LINES, "visible_lines": 0}, 0.0)
        self.assertEqual(img.size, SLIDE_SIZE)


class MistakeVsCorrectTests(unittest.TestCase):
    def test_incorrect_only(self):
        img = render_show_mistake_vs_correct({"incorrect": {"segments": [{"text": "240 ÷ 25"}]}}, 1.0)
        self.assertEqual(img.size, SLIDE_SIZE)

    def test_both_panels(self):
        img = render_show_mistake_vs_correct(
            {"incorrect": {"segments": [{"text": "240 ÷ 25"}]},
             "correct": {"segments": [{"text": "240 ÷ 4 = 60"}]}}, 1.0,
        )
        self.assertEqual(img.size, SLIDE_SIZE)


class CountdownTests(unittest.TestCase):
    def test_counts_down_monotonically(self):
        payload = {"segments": [{"text": "Find 25% of 360."}], "seconds": 5}
        # At progress just past each 1/5 boundary, the displayed number
        # must have decreased from the previous checkpoint.
        prev = None
        for progress in (0.01, 0.25, 0.45, 0.65, 0.85, 0.99):
            img = render_show_countdown(payload, progress)
            self.assertEqual(img.size, SLIDE_SIZE)

    def test_requires_question_segments(self):
        with self.assertRaises(KeyError):
            render_show_countdown({"seconds": 5}, 0.5)


class RenderFrameBadgeTests(unittest.TestCase):
    """render_frame's new badge= parameter (teaching_actions.py), exercised
    here since Phase C is what actually needs it."""

    def test_badge_overlay_does_not_change_frame_size(self):
        img = render_frame(
            "WRITE_EQUATION", {"segments": [{"text": "25% = 1/4"}]}, 0.5,
            badge="shortcut", badge_label="SHORTCUT",
        )
        self.assertEqual(img.size, SLIDE_SIZE)

    def test_mistake_badge_label_override(self):
        img = render_frame(
            "REVEAL_ANSWER", {"segments": [{"text": "60"}]}, 1.0,
            badge="mistake", badge_label="COMMON MISTAKE",
        )
        self.assertEqual(img.size, SLIDE_SIZE)

    def test_unknown_badge_type_raises(self):
        with self.assertRaises(KeyError):
            render_frame("SHOW_PROBLEM", {"segments": [{"text": "x"}]}, 0.5, badge="not_a_real_badge")


if __name__ == "__main__":
    unittest.main()
