#!/usr/bin/env python3
"""Automated tests for competitive_exam_scene_adapter.py's validation
logic -- deliberately does NOT call render_scene_sequence() (that would
cost real Polly API calls); covers the free, fast-failing contract checks
that must happen before any rendering is attempted. Run with:
  python3 -m unittest test_competitive_exam_scene_adapter -v
"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from competitive_exam_scene_adapter import MissingContentError, validate_scene, validate_sequence

VALID_SCENE = {
    "scene_id": "S1",
    "visual_action": "WRITE_EQUATION",
    "payload": {"segments": [{"text": "25% = 1/4"}]},
    "narration_text": "Twenty-five percent equals one quarter.",
}


class ValidateSceneTests(unittest.TestCase):
    def test_accepts_a_complete_scene(self):
        validate_scene(dict(VALID_SCENE))

    def test_rejects_missing_scene_id(self):
        scene = dict(VALID_SCENE)
        del scene["scene_id"]
        with self.assertRaises(MissingContentError):
            validate_scene(scene)

    def test_rejects_missing_visual_action(self):
        scene = dict(VALID_SCENE)
        del scene["visual_action"]
        with self.assertRaises(MissingContentError):
            validate_scene(scene)

    def test_rejects_missing_payload(self):
        scene = dict(VALID_SCENE)
        del scene["payload"]
        with self.assertRaises(MissingContentError):
            validate_scene(scene)

    def test_rejects_missing_narration_text(self):
        scene = dict(VALID_SCENE)
        del scene["narration_text"]
        with self.assertRaises(MissingContentError):
            validate_scene(scene)

    def test_rejects_empty_narration_text(self):
        scene = dict(VALID_SCENE)
        scene["narration_text"] = ""
        with self.assertRaises(MissingContentError):
            validate_scene(scene)

    def test_missing_content_error_reports_exact_fields(self):
        scene = dict(VALID_SCENE)
        del scene["narration_text"]
        del scene["payload"]
        try:
            validate_scene(scene)
            self.fail("expected MissingContentError")
        except MissingContentError as e:
            self.assertEqual(e.scene_id, "S1")
            self.assertIn("payload", e.missing_fields)
            self.assertIn("narration_text", e.missing_fields)

    def test_add_to_history_requires_history_segments(self):
        scene = dict(VALID_SCENE)
        scene["add_to_history"] = True
        with self.assertRaises(MissingContentError):
            validate_scene(scene)

    def test_add_to_history_with_segments_is_accepted(self):
        scene = dict(VALID_SCENE)
        scene["add_to_history"] = True
        scene["history_segments"] = [{"text": "25% = 1/4"}]
        validate_scene(scene)


class ValidateSequenceTests(unittest.TestCase):
    def test_rejects_empty_sequence(self):
        with self.assertRaises(MissingContentError):
            validate_sequence([])

    def test_rejects_duplicate_scene_ids(self):
        with self.assertRaises(ValueError):
            validate_sequence([dict(VALID_SCENE), dict(VALID_SCENE)])

    def test_accepts_a_valid_multi_scene_sequence(self):
        second = dict(VALID_SCENE)
        second["scene_id"] = "S2"
        validate_sequence([dict(VALID_SCENE), second])

    def test_reports_the_specific_incomplete_scene_in_a_longer_sequence(self):
        broken = dict(VALID_SCENE)
        broken["scene_id"] = "S2"
        del broken["narration_text"]
        try:
            validate_sequence([dict(VALID_SCENE), broken])
            self.fail("expected MissingContentError")
        except MissingContentError as e:
            self.assertEqual(e.scene_id, "S2")


if __name__ == "__main__":
    unittest.main()
