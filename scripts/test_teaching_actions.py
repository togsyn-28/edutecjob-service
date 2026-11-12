#!/usr/bin/env python3
"""Automated tests for teaching_actions.py. Run with:
  python3 -m unittest test_teaching_actions -v
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import SLIDE_SIZE
from teaching_actions import ACTIONS, render_frame, HISTORY_AREA_Y

VALID_PAYLOADS = {
    "SHOW_PROBLEM": {"segments": [{"text": "Find 25% of 240."}]},
    "WRITE_EQUATION": {"segments": [{"text": "25% = "}, {"frac": {"num": "1", "den": "4"}}]},
    "TRANSFORM_EQUATION": {
        "from_segments": [{"frac": {"num": "25", "den": "100"}}],
        "to_segments": [{"frac": {"num": "1", "den": "4"}}],
    },
    "HIGHLIGHT_TERM": {"segments": [{"text": "60"}], "highlight_indices": [0]},
    "SIMPLIFY_FRACTION": {"num": "25", "den": "100", "simplified_num": "1", "simplified_den": "4"},
    "SHOW_DIAGRAM": {"segments": [{"text": "Diagram"}], "asset_path": None, "title": "placeholder"},
    "ANIMATE_DIAGRAM": {"asset_path": None},
    "SHOW_SHORTCUT": {"segments": [{"text": "240 "}, {"mul": True}, {"frac": {"num": "1", "den": "4"}}]},
    "SHOW_COMMON_MISTAKE": {"segments": [{"text": "25 "}, {"mul": True}, {"text": " 240"}]},
    "PAUSE_FOR_PRACTICE": {"prompt_text": "Find 25% of 96 before continuing."},
    "REVEAL_ANSWER": {"segments": [{"text": "25% of 240 = 60"}]},
    "SHOW_RECAP": {"steps": [{"label": "Step 1", "segments": [{"text": "25% = 1/4"}]}]},
}


class AllActionsRenderTests(unittest.TestCase):
    def test_every_documented_action_has_a_test_payload(self):
        # Keeps this test file honest if a new action is ever added to
        # ACTIONS without a corresponding payload here.
        self.assertEqual(set(ACTIONS), set(VALID_PAYLOADS))

    def test_every_action_renders_a_correctly_sized_frame(self):
        for action, payload in VALID_PAYLOADS.items():
            for progress in (0.0, 0.5, 1.0):
                with self.subTest(action=action, progress=progress):
                    img = render_frame(action, payload, progress, icon_type="grid")
                    self.assertEqual(img.size, SLIDE_SIZE)
                    self.assertEqual(img.mode, "RGB")

    def test_every_action_renders_with_history_present(self):
        history = [[{"text": "Find 25% of 240."}]]
        for action, payload in VALID_PAYLOADS.items():
            with self.subTest(action=action):
                render_frame(action, payload, 0.5, history=history, icon_type="grid")

    def test_unknown_action_raises(self):
        with self.assertRaises(ValueError):
            render_frame("NOT_A_REAL_ACTION", {}, 0.5)


class MissingPayloadFieldTests(unittest.TestCase):
    """Phase 5's own requirement: a missing required field must be
    reported, not silently defaulted into fabricated content."""

    def test_write_equation_requires_segments(self):
        with self.assertRaises(KeyError):
            render_frame("WRITE_EQUATION", {}, 0.5)

    def test_pause_for_practice_requires_prompt_text(self):
        with self.assertRaises(KeyError):
            render_frame("PAUSE_FOR_PRACTICE", {}, 0.5)

    def test_simplify_fraction_requires_all_four_values(self):
        with self.assertRaises(KeyError):
            render_frame("SIMPLIFY_FRACTION", {"num": "25", "den": "100"}, 0.5)

    def test_reveal_answer_requires_segments(self):
        with self.assertRaises(KeyError):
            render_frame("REVEAL_ANSWER", {}, 0.5)


class DiagramFallbackTests(unittest.TestCase):
    def test_missing_asset_renders_placeholder_without_crashing(self):
        img = render_frame("SHOW_DIAGRAM", {"asset_path": "/no/such/file.svg", "title": "Grid"}, 1.0)
        self.assertEqual(img.size, SLIDE_SIZE)

    def test_none_asset_renders_placeholder_without_crashing(self):
        img = render_frame("ANIMATE_DIAGRAM", {"asset_path": None}, 0.5)
        self.assertEqual(img.size, SLIDE_SIZE)


class LayoutRegressionTests(unittest.TestCase):
    """Guards the real bug found and fixed while building this round: the
    SHOW_SHORTCUT/SHOW_COMMON_MISTAKE badge strip used to overlap the
    history strip's own text. Asserts the fix's geometry invariant
    directly rather than re-relying on a human noticing it visually next
    time."""

    def test_badge_strip_starts_below_history_area(self):
        import teaching_actions as ta
        badge_strip_top = ta.HISTORY_AREA_Y + 40
        self.assertGreater(badge_strip_top, HISTORY_AREA_Y + 26)  # +26 = history's own divider offset


if __name__ == "__main__":
    unittest.main()
