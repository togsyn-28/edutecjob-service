#!/usr/bin/env python3
"""Automated tests for competitive_exam_scene_adapter_phase_c.py's
validation and frame-range logic -- deliberately does NOT call
render_scene_sequence_phase_c (real Polly/ffmpeg cost). Run with:
  python3 -m unittest test_competitive_exam_scene_adapter_phase_c -v
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from competitive_exam_scene_adapter import MissingContentError
from competitive_exam_scene_adapter_phase_c import (
    validate_scene_phase_c, _stage_frame_ranges, render_frame_combined, ALL_ACTIONS,
)


class ValidateScenePhaseCTests(unittest.TestCase):
    def test_accepts_simple_narrated_scene(self):
        validate_scene_phase_c({
            "scene_id": "S1", "narration_text": "Find 25% of 240.",
            "visual_action": "SHOW_PROBLEM", "payload": {"segments": [{"text": "Find 25% of 240."}]},
        })

    def test_rejects_narrated_scene_missing_narration_text(self):
        with self.assertRaises(MissingContentError):
            validate_scene_phase_c({
                "scene_id": "S1", "visual_action": "SHOW_PROBLEM",
                "payload": {"segments": [{"text": "x"}]},
            })

    def test_accepts_silent_scene_without_narration_text(self):
        validate_scene_phase_c({
            "scene_id": "S5a", "silent": True, "duration_seconds": 5,
            "visual_action": "SHOW_COUNTDOWN",
            "payload": {"segments": [{"text": "Find 25% of 360."}], "seconds": 5},
        })

    def test_rejects_silent_scene_missing_duration(self):
        with self.assertRaises(MissingContentError):
            validate_scene_phase_c({
                "scene_id": "S5a", "silent": True,
                "visual_action": "SHOW_COUNTDOWN", "payload": {},
            })

    def test_accepts_multi_stage_scene_without_top_level_visual_action(self):
        validate_scene_phase_c({
            "scene_id": "S1", "narration_text": "...",
            "stages": [
                {"visual_action": "SHOW_PROBLEM", "payload": {"segments": [{"text": "x"}]}, "weight": 5},
                {"visual_action": "SHOW_PERCENT_GRID", "payload": {"rows": 10}, "weight": 10},
            ],
        })

    def test_rejects_stage_missing_payload(self):
        with self.assertRaises(MissingContentError):
            validate_scene_phase_c({
                "scene_id": "S1", "narration_text": "...",
                "stages": [{"visual_action": "SHOW_PROBLEM", "weight": 5}],
            })


class StageFrameRangeTests(unittest.TestCase):
    def test_ranges_cover_every_frame_with_no_gaps(self):
        stages = [{"weight": 1}, {"weight": 2}, {"weight": 1}]
        ranges = _stage_frame_ranges(stages, 40)
        self.assertEqual(ranges[0][0], 0)
        self.assertEqual(ranges[-1][1], 40)
        for i in range(len(ranges) - 1):
            self.assertEqual(ranges[i][1], ranges[i + 1][0])  # no gap, no overlap

    def test_every_stage_gets_at_least_one_frame(self):
        stages = [{"weight": 100}, {"weight": 1}, {"weight": 1}]
        ranges = _stage_frame_ranges(stages, 10)
        for start, end in ranges:
            self.assertGreaterEqual(end - start, 1)

    def test_proportional_to_weight(self):
        stages = [{"weight": 1}, {"weight": 3}]
        ranges = _stage_frame_ranges(stages, 40)
        len0 = ranges[0][1] - ranges[0][0]
        len1 = ranges[1][1] - ranges[1][0]
        self.assertAlmostEqual(len1 / len0, 3.0, delta=0.5)


class RenderFrameCombinedTests(unittest.TestCase):
    def test_dispatches_to_base_action(self):
        img = render_frame_combined("SHOW_PROBLEM", {"segments": [{"text": "x"}]}, 0.5)
        self.assertEqual(img.size, (1280, 720))

    def test_dispatches_to_phase_c_action(self):
        img = render_frame_combined(
            "SHOW_COUNTDOWN", {"segments": [{"text": "x"}], "seconds": 5}, 0.5,
        )
        self.assertEqual(img.size, (1280, 720))

    def test_badge_applies_to_phase_c_action_too(self):
        img = render_frame_combined(
            "SHOW_PERCENT_GRID",
            {"rows": 10, "cols": 10, "highlighted": 25, "group_rows": 2, "group_cols": 2, "phase": "appear"},
            0.5, badge="shortcut",
        )
        self.assertEqual(img.size, (1280, 720))

    def test_unknown_action_raises(self):
        with self.assertRaises(ValueError):
            render_frame_combined("NOT_REAL", {}, 0.5)

    def test_all_actions_set_is_union_of_base_and_phase_c(self):
        from teaching_actions import ACTIONS as base
        from teaching_actions_phase_c import PHASE_C_ACTIONS as phase_c
        self.assertEqual(set(ALL_ACTIONS), set(base) | set(phase_c))
        self.assertEqual(len(ALL_ACTIONS), len(base) + len(phase_c))  # no name collisions


if __name__ == "__main__":
    unittest.main()
