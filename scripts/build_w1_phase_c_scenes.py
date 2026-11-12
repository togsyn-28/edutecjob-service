#!/usr/bin/env python3
"""
Phase C content builder -- the one file in this round specific to this
exact approved teaching package (Percentages W1, gold-standard Phase C
prototype). Kept separate from the generic renderer/adapter/action
modules, same discipline as Phase B's build_w1_demo_scenes.py.

Every narration_text value below is copied verbatim from the approved
Phase C content package supplied directly in this round's prompt -- not
loaded from any registered curriculum file (this content does not exist
in curriculum/ and this script does not write it there, per "do not
modify the original curriculum"). Nothing here is reworded, shortened,
expanded, or invented; stage/weight breakdowns and on-screen expression
structuring are rendering decisions only (how/when approved text and
approved mathematics are displayed), not new educational content.

Scene 5 (practice) is modeled as three separate clips -- 5a (before,
narrated), 5b (the silent countdown), 5c (after, narrated) -- since one
scene mixing silent and narrated audio isn't representable as a single
Polly call; the approved content itself already describes three distinct
narration states ("before", silent countdown, "after").
"""
import json
import os

OUT_PATH = os.path.join(os.path.dirname(os.path.abspath(__file__)), "fixtures", "w1_phase_c_scenes.json")

PCT_1_4 = [{"text": "25% = "}, {"frac": {"num": "1", "den": "4"}}]


def scene_1():
    narration = (
        "Let's solve a common competitive-exam question: Find twenty-five percent of two hundred and forty.\n\n"
        "Before calculating, let's understand what twenty-five percent means.\n\n"
        "Percent means out of one hundred.\n\n"
        "So twenty-five percent means twenty-five parts out of every one hundred.\n\n"
        "If we divide one hundred into four equal groups, each group contains twenty-five.\n\n"
        "That means twenty-five percent is exactly one-fourth."
    )
    grid = dict(rows=10, cols=10, highlighted=25, group_rows=2, group_cols=2)
    return {
        "scene_id": "W1-PHASE-C-S1",
        "narration_text": narration,
        "icon_type": "grid",
        "stages": [
            {"visual_action": "SHOW_PROBLEM", "weight": 16,
             "payload": {"segments": [{"text": "Find 25% of 240."}]}},
            {"visual_action": "SHOW_PERCENT_GRID", "weight": 14,
             "payload": dict(grid, phase="appear")},
            {"visual_action": "SHOW_PERCENT_GRID", "weight": 11,
             "payload": dict(grid, phase="shade")},
            {"visual_action": "SHOW_PERCENT_GRID", "weight": 13,
             "payload": dict(grid, phase="group")},
            {"visual_action": "SHOW_PERCENT_GRID", "weight": 7,
             "payload": dict(grid, phase="highlight_and_transform", transform_segments=PCT_1_4)},
        ],
        "add_to_history": True,
        "history_segments": [{"text": "Find 25% of 240."}],
    }


def scene_2():
    narration = (
        "Now let's calculate twenty-five percent of two hundred and forty.\n\n"
        "First, convert twenty-five percent into a fraction.\n\n"
        "Twenty-five percent means twenty-five divided by one hundred.\n\n"
        "Next, simplify the fraction.\n\n"
        "Both twenty-five and one hundred are divisible by twenty-five.\n\n"
        "So the fraction becomes one-fourth.\n\n"
        "Now multiply two hundred and forty by one-fourth.\n\n"
        "Multiplying by one-fourth is the same as dividing by four.\n\n"
        "Two hundred and forty divided by four equals sixty.\n\n"
        "Therefore, twenty-five percent of two hundred and forty is sixty."
    )
    lines = [
        {"segments": [{"text": "25% of 240"}]},
        {"segments": [{"text": "= "}, {"frac": {"num": "25", "den": "100"}}, {"mul": True}, {"text": " 240"}],
         "highlight_indices": [1]},
        {"segments": [{"text": "= "}, {"frac": {"num": "1", "den": "4"}}, {"mul": True}, {"text": " 240"}]},
        {"segments": [{"text": "= "}, {"frac": {"num": "240", "den": "4"}}], "highlight_indices": [1]},
        {"segments": [{"text": "= 60"}]},
    ]
    return {
        "scene_id": "W1-PHASE-C-S2",
        "narration_text": narration,
        "icon_type": "grid",
        "stages": [
            {"visual_action": "WRITE_EQUATION_SEQUENCE", "weight": 10,
             "payload": {"lines": lines, "visible_lines": 1, "reveal_line_index": 0}},
            {"visual_action": "WRITE_EQUATION_SEQUENCE", "weight": 14,
             "payload": {"lines": lines, "visible_lines": 2, "reveal_line_index": 1}},
            {"visual_action": "WRITE_EQUATION_SEQUENCE", "weight": 18,
             "payload": {"lines": lines, "visible_lines": 3, "reveal_line_index": 2}},
            {"visual_action": "WRITE_EQUATION_SEQUENCE", "weight": 18,
             "payload": {"lines": lines, "visible_lines": 4, "reveal_line_index": 3}},
            {"visual_action": "WRITE_EQUATION_SEQUENCE", "weight": 9,
             "payload": {"lines": lines, "visible_lines": 5, "reveal_line_index": 4}},
            {"visual_action": "WRITE_EQUATION_SEQUENCE", "weight": 10,
             "payload": {"lines": lines, "visible_lines": 5, "final_line_boxed": True}},
        ],
        "add_to_history": True,
        "history_segments": [{"text": "25% of 240 = 60"}],
    }


def scene_3():
    narration = (
        "Now here's the faster method for competitive exams.\n\n"
        "Whenever you see twenty-five percent, immediately think one-fourth.\n\n"
        "So instead of writing the complete percentage formula, simply divide the number by four.\n\n"
        "Two hundred and forty divided by four equals sixty.\n\n"
        "This shortcut saves calculation time, especially when solving multiple-choice questions."
    )
    return {
        "scene_id": "W1-PHASE-C-S3",
        "narration_text": narration,
        "icon_type": "grid",
        "badge": "shortcut",
        "stages": [
            {"visual_action": "WRITE_EQUATION", "weight": 8,
             "payload": {"segments": PCT_1_4}},
            {"visual_action": "HIGHLIGHT_TERM", "weight": 8,
             "payload": {"segments": PCT_1_4, "highlight_indices": [1]}},
            {"visual_action": "TRANSFORM_EQUATION", "weight": 13,
             "payload": {"from_segments": [{"text": "Find 25% of 240."}],
                         "to_segments": [{"text": "240 ÷ 4"}]}},
            {"visual_action": "REVEAL_ANSWER", "weight": 9,
             "payload": {"segments": [{"text": "240 ÷ 4 = 60"}]}},
            # WRITE_EQUATION_SEQUENCE, not SHOW_RECAP, for this comparison --
            # SHOW_RECAP draws its own "RECAP" heading at a fixed position
            # that collided with the shortcut badge banner (caught
            # visually while spot-checking; see the Phase C report).
            # WRITE_EQUATION_SEQUENCE has no heading of its own, so it
            # coexists cleanly with the persistent badge.
            {"visual_action": "WRITE_EQUATION_SEQUENCE", "weight": 10,
             "payload": {"lines": [
                 {"segments": [{"text": "Detailed:  "}, {"frac": {"num": "25", "den": "100"}}, {"mul": True}, {"text": " 240 = 60"}]},
                 {"segments": [{"text": "Shortcut:  240 ÷ 4 = 60"}]},
             ], "visible_lines": 2}},
        ],
        # No add_to_history here: Scene 2 already contributed "25% of 240
        # = 60" to the running history -- this scene revisits the same
        # already-established fact (as a shortcut), it doesn't derive a
        # new one, so it shouldn't re-stamp a duplicate entry into the
        # strip. (An earlier version did add it here and in Scene 4 too,
        # producing three identical "25% of 240 = 60" entries once all
        # three had played -- caught visually, not by a test; see the
        # Phase C report.)
    }


def scene_4():
    narration = (
        "Here's one mistake to avoid.\n\n"
        "Some students see twenty-five percent and divide the number directly by twenty-five.\n\n"
        "But twenty-five percent does not mean one divided by twenty-five.\n\n"
        "It means twenty-five divided by one hundred, which simplifies to one-fourth.\n\n"
        "So for this question, divide two hundred and forty by four, not by twenty-five."
    )
    return {
        "scene_id": "W1-PHASE-C-S4",
        "narration_text": narration,
        "icon_type": "grid",
        "badge": "mistake",
        "stages": [
            {"visual_action": "WRITE_EQUATION", "weight": 5,
             "payload": {"segments": [{"text": "Find 25% of 240."}]}},
            {"visual_action": "SHOW_MISTAKE_VS_CORRECT", "weight": 12,
             "payload": {"incorrect": {"segments": [{"text": "240 ÷ 25"}]}}},
            {"visual_action": "WRITE_EQUATION", "weight": 21,
             "payload": {"segments": [{"text": "25% = "}, {"frac": {"num": "25", "den": "100"}},
                                       {"text": " = "}, {"frac": {"num": "1", "den": "4"}}]}},
            {"visual_action": "SHOW_MISTAKE_VS_CORRECT", "weight": 14,
             "payload": {"incorrect": {"segments": [{"text": "240 ÷ 25"}]},
                         "correct": {"segments": [{"text": "240 ÷ 4 = 60"}]}}},
        ],
        # No add_to_history -- same reasoning as Scene 3 (see its comment):
        # this scene reinforces Scene 2's already-recorded answer rather
        # than deriving a new one.
    }


def scene_5a():
    narration = (
        "Now let's try a similar question.\n\n"
        "Find twenty-five percent of three hundred and sixty.\n\n"
        "Remember the shortcut: twenty-five percent equals one-fourth.\n\n"
        "Pause the video and try solving it yourself."
    )
    return {
        "scene_id": "W1-PHASE-C-S5A",
        "narration_text": narration,
        "icon_type": "grid",
        "stages": [
            {"visual_action": "SHOW_PROBLEM", "weight": 15,
             "payload": {"segments": [{"text": "Find 25% of 360."}]}},
            {"visual_action": "WRITE_EQUATION", "weight": 7,
             "payload": {"segments": PCT_1_4}},
            {"visual_action": "SHOW_PROBLEM", "weight": 8,
             "payload": {"segments": [{"text": "Find 25% of 360."}]}},
        ],
    }


def scene_5b_countdown():
    return {
        "scene_id": "W1-PHASE-C-S5B",
        "silent": True,
        "duration_seconds": 5,
        "icon_type": None,
        # Wrapped as a single-stage "stages" list (same device used in
        # scene_6) specifically to force the "frames span the full
        # duration" code path -- without it, Phase B's default "animate
        # quickly, then hold the last frame" behavior (min(5.0, duration
        # * 0.65) = 3.25s of 5s) would make the countdown finish and
        # freeze on "1" early instead of counting 5-4-3-2-1 at one
        # second each across the real 5 seconds (caught before render by
        # checking framesSpanFullDuration in the adapter's own report).
        "stages": [
            {"visual_action": "SHOW_COUNTDOWN", "weight": 1,
             "payload": {"segments": [{"text": "Find 25% of 360."}], "seconds": 5}},
        ],
    }


def scene_5c():
    narration = (
        "Let's check the answer.\n\n"
        "Since twenty-five percent equals one-fourth, divide three hundred and sixty by four.\n\n"
        "Three hundred and sixty divided by four equals ninety.\n\n"
        "So the correct answer is ninety."
    )
    return {
        "scene_id": "W1-PHASE-C-S5C",
        "narration_text": narration,
        "icon_type": "grid",
        "stages": [
            {"visual_action": "WRITE_EQUATION", "weight": 4,
             "payload": {"segments": PCT_1_4}},
            {"visual_action": "TRANSFORM_EQUATION", "weight": 12,
             "payload": {"from_segments": [{"text": "Find 25% of 360."}],
                         "to_segments": [{"text": "360 ÷ 4"}]}},
            {"visual_action": "HIGHLIGHT_TERM", "weight": 9,
             "payload": {"segments": [{"text": "360 ÷ 4 = "}, {"text": "90"}], "highlight_indices": [1]}},
            {"visual_action": "REVEAL_ANSWER", "weight": 6,
             "payload": {"segments": [{"text": "25% of 360 = 90"}]}},
        ],
        "add_to_history": True,
        "history_segments": [{"text": "25% of 360 = 90"}],
    }


def scene_6():
    narration = (
        "Let's recap.\n\n"
        "Twenty-five percent is the same as one-fourth.\n\n"
        "To find twenty-five percent of a number, divide that number by four.\n\n"
        "We found twenty-five percent of two hundred and forty is sixty.\n\n"
        "And twenty-five percent of three hundred and sixty is ninety.\n\n"
        "Remember this shortcut for your next competitive exam."
    )
    return {
        "scene_id": "W1-PHASE-C-S6",
        "narration_text": narration,
        "icon_type": "grid",
        "stages": [  # single stage, weight irrelevant -- just forces the
                      # "span the full duration" frame-count path so
                      # SHOW_RECAP's own progressive reveal plays out
                      # across the whole narration instead of Phase B's
                      # default short write-then-hold window.
            {"visual_action": "SHOW_RECAP", "weight": 1,
             "payload": {"steps": [
                 {"label": "Rule", "segments": PCT_1_4},
                 {"label": "Example 1", "segments": [{"text": "25% of 240 = 60"}]},
                 {"label": "Example 2", "segments": [{"text": "25% of 360 = 90"}]},
             ]}},
        ],
    }


def build_scenes() -> list:
    return [scene_1(), scene_2(), scene_3(), scene_4(), scene_5a(), scene_5b_countdown(), scene_5c(), scene_6()]


def main():
    scenes = build_scenes()
    os.makedirs(os.path.dirname(OUT_PATH), exist_ok=True)
    with open(OUT_PATH, "w") as f:
        json.dump(scenes, f, indent=2, ensure_ascii=False)
    print(f"Wrote {len(scenes)} scenes/clips to {OUT_PATH}")


if __name__ == "__main__":
    main()
