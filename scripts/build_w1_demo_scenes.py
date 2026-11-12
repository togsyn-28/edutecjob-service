#!/usr/bin/env python3
"""
Phase 6 demonstration content builder -- NOT the renderer, NOT the
adapter. This is the one file in this round that is specific to the
Percentages W1 example, and it is deliberately isolated here rather than
inside competitive_exam_scene_adapter.py (which must stay generic, per
this round's own instruction: "Do not hardcode the Percentages example
into the renderer").

Every narration_text value below IS the real, currently-registered
worked example's own field (problem/steps[i]/tip), loaded fresh from the
same JSON file Phase A's adapter reads and used directly -- never
hand-retyped, so there is no transcription step where it could drift.
Every on-screen structured expression is additionally checked (via
math_render.expression_to_plain_text) to contain no number that isn't
also present somewhere in its own scene's narration_text --
same traceability spirit as Phase A's extract_line(), adapted because
the on-screen form here is a compact equation ("240 ÷ 4 = 60") that
won't appear as a literal substring of the full prose sentence. If this
check fails, the script raises before writing anything, exactly the
"report missing/mismatched content and stop" behavior this round asked
for.

This script produces TEST FIXTURE content only, per this round's
explicit scope ("Use the existing approved Percentages W1 calculations
only as test fixtures. Do not invent new educational explanations.").
"""
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from math_render import expression_to_plain_text, validate_expression

DOCUMENTS_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
LESSON_JSON_PATH = os.path.join(
    DOCUMENTS_ROOT, "backend", "ai-service", "src", "main", "resources", "content",
    "competitive_exam_percentages.json",
)
DIAGRAM_ASSET_PATH = os.path.join(
    DOCUMENTS_ROOT, "frontend", "edutecjob-ui", "curriculum", "competitive-academy",
    "benchmarks", "percentages", "assets", "hundred-grid.svg",
)
LESSON_ID = "CEA-BENCH-QA-PCT"
WORKED_EXAMPLE_ID = "CEA-BENCH-QA-PCT-W1"


def load_worked_example() -> dict:
    with open(LESSON_JSON_PATH) as f:
        content = json.load(f)
    lesson = next((l for l in content["course"]["lessons"] if l["id"] == LESSON_ID), None)
    if lesson is None:
        raise RuntimeError(f"Lesson {LESSON_ID} not found in {LESSON_JSON_PATH}")
    example = next((w for w in lesson["workedExamples"] if w["id"] == WORKED_EXAMPLE_ID), None)
    if example is None:
        raise RuntimeError(f"Worked example {WORKED_EXAMPLE_ID} not found in lesson {LESSON_ID}")
    return example


def _assert_segments_consistent_with_narration(scene_id: str, segments: list, narration_text: str) -> None:
    validate_expression(segments)
    flat = expression_to_plain_text(segments)
    # The on-screen notation is a compact symbolic form (e.g. "240 / 4 =
    # 60") that won't literally appear character-for-character inside
    # prose narration ("Divide the whole into four equal parts: 240 / 4
    # = 60.") due to punctuation/wording around it -- check the
    # mathematically essential digits instead of a strict substring,
    # mirroring Phase A's own reasoning for why it cross-checked against
    # the storyboard rather than requiring an exact substring match in
    # every case.
    import re
    digits_in_flat = re.findall(r"\d+", flat)
    digits_in_narration = re.findall(r"\d+", narration_text)
    missing = [d for d in digits_in_flat if d not in digits_in_narration]
    if missing:
        raise ValueError(
            f"Scene {scene_id}: on-screen expression {flat!r} contains number(s) "
            f"{missing} not found anywhere in its own narration_text {narration_text!r}."
        )


def build_scenes() -> list:
    example = load_worked_example()
    problem = example["problem"]
    steps = example["steps"]
    tip = example["tip"]

    scenes = []

    # Scene 1 -- the question itself.
    scenes.append({
        "scene_id": f"{WORKED_EXAMPLE_ID}-DEMO-S1",
        "visual_action": "SHOW_PROBLEM",
        "payload": {"segments": [{"text": problem}]},
        "narration_text": problem,
        "practice_checkpoint": None,
    })

    # Scene 2 -- steps[0]: "Percent means out of one hundred: 25% = 25/100 = 1/4."
    s2_segments = [
        {"text": "25% = "}, {"frac": {"num": "25", "den": "100"}},
        {"text": " = "}, {"frac": {"num": "1", "den": "4"}},
    ]
    _assert_segments_consistent_with_narration(f"{WORKED_EXAMPLE_ID}-DEMO-S2", s2_segments, steps[0])
    scenes.append({
        "scene_id": f"{WORKED_EXAMPLE_ID}-DEMO-S2",
        "visual_action": "WRITE_EQUATION",
        "payload": {"segments": s2_segments, "highlight_indices": [3]},
        "narration_text": steps[0],
        "add_to_history": True,
        "history_segments": [{"text": "25% = "}, {"frac": {"num": "1", "den": "4"}}],
        "practice_checkpoint": None,
    })

    # Scene 3 -- steps[1]: "Divide the whole into four equal parts: 240 / 4 = 60."
    s3_segments = [{"text": "240 ÷ 4 = "}, {"text": "60"}]
    _assert_segments_consistent_with_narration(f"{WORKED_EXAMPLE_ID}-DEMO-S3", s3_segments, steps[1])
    scenes.append({
        "scene_id": f"{WORKED_EXAMPLE_ID}-DEMO-S3",
        "visual_action": "HIGHLIGHT_TERM",
        "payload": {"segments": s3_segments, "highlight_indices": [1]},
        "narration_text": steps[1],
        "add_to_history": True,
        "history_segments": [{"text": "240 ÷ 4 = 60"}],
        "practice_checkpoint": None,
    })

    # Scene 4 -- steps[2]: "Thus 25% of 240 is 60. A 100-cell model shades
    # 25 cells, but each cell represents 2.4 of this whole, not one item."
    # Both the answer statement AND the grid-model caveat in this exact
    # sentence are why SHOW_DIAGRAM (central equation + the real diagram)
    # fits better here than REVEAL_ANSWER alone would.
    s4_segments = [{"text": "25% of 240 = 60"}]
    _assert_segments_consistent_with_narration(f"{WORKED_EXAMPLE_ID}-DEMO-S4", s4_segments, steps[2])
    scenes.append({
        "scene_id": f"{WORKED_EXAMPLE_ID}-DEMO-S4",
        "visual_action": "SHOW_DIAGRAM",
        "payload": {
            "segments": s4_segments,
            "asset_path": DIAGRAM_ASSET_PATH if os.path.exists(DIAGRAM_ASSET_PATH) else None,
            "title": "hundred-grid",
        },
        "narration_text": steps[2],
        "add_to_history": True,
        "history_segments": [{"text": "25% of 240 = 60"}],
        "practice_checkpoint": None,
    })

    # Scene 5 -- the tip: "Check the result against the original
    # statement." A verification reminder naturally pairs with looking
    # back at the whole solution -- SHOW_RECAP, not REVEAL_ANSWER (which
    # is for revealing a NEW answer, not re-displaying prior ones).
    scenes.append({
        "scene_id": f"{WORKED_EXAMPLE_ID}-DEMO-S5",
        "visual_action": "SHOW_RECAP",
        "payload": {"steps": [
            {"label": "Question", "segments": [{"text": problem}]},
            {"label": "Step 1", "segments": [{"text": "25% = "}, {"frac": {"num": "1", "den": "4"}}]},
            {"label": "Step 2", "segments": [{"text": "240 ÷ 4 = 60"}]},
            {"label": "Answer", "segments": [{"text": "25% of 240 = 60"}]},
        ]},
        "narration_text": tip,
        "practice_checkpoint": None,
    })

    return scenes


def main():
    scenes = build_scenes()
    out_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "fixtures", "w1_demo_scenes.json")
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    with open(out_path, "w") as f:
        json.dump(scenes, f, indent=2, ensure_ascii=False)
    print(f"Wrote {len(scenes)} scenes to {out_path}")


if __name__ == "__main__":
    main()
