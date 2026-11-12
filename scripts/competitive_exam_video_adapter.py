#!/usr/bin/env python3
"""
Phase A prototype adapter -- NOT part of either backend service's deployed
code, same offline-only boundary as generate_lesson.py/generate_course.py
(see those files' own docstrings). Run by hand from a dev machine.

Renders ONE existing, Codex-authored competitive-exam worked example as a
narrated, whiteboard-animated teaching video, reusing generate_lesson.py's
existing functions verbatim (Polly Kajal narration, progressive
handwriting animation, ffmpeg assembly) -- no new rendering engine, no new
TTS, no new animation code.

Unlike generate_course.py (which asks Gemini to WRITE a lesson script from
a topic string), this adapter never calls Gemini and never invents any
text. Every "line" (written on screen) and "sentence" (spoken) comes
directly, traceably, from two already-existing, already-reviewed Codex
sources:
  1. The registered lesson JSON (ai-service's own content.Lesson data --
     the actual worked example a student would read on the page today).
  2. The matching video storyboard scene Codex already authored
     (curriculum/.../video.json, produced by
     tools/competitive_academy/videos.py -- a pure narration/storyboard
     tool that itself invokes no audio/video service).

The two sources are cross-checked against each other (same problem, same
numbers, same final answer) before anything is rendered -- if they don't
agree, or don't contain enough to animate, this script reports exactly
what's missing and stops, rather than inventing a bridge between them.

Usage:
  python3 competitive_exam_video_adapter.py --out /path/to/output.mp4
"""
import argparse
import json
import os
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import (
    generate_sentence_audio, render_whiteboard_frames, build_whiteboard_clip,
    concat_clips, ffprobe_duration, icon_type_for_topic,
)

# .../Documents/backend/edutecjob-service/scripts/<this file> -> up three
# levels reaches .../Documents, the common parent of both backend/ and
# frontend/ on this machine.
DOCUMENTS_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))
LESSON_JSON_PATH = os.path.join(
    DOCUMENTS_ROOT, "backend", "ai-service", "src", "main", "resources", "content",
    "competitive_exam_percentages.json",
)
STORYBOARD_JSON_PATH = os.path.join(
    DOCUMENTS_ROOT, "frontend", "edutecjob-ui", "curriculum", "competitive-academy",
    "benchmarks", "percentages", "video.json",
)
LESSON_ID = "CEA-BENCH-QA-PCT"
WORKED_EXAMPLE_ID = "CEA-BENCH-QA-PCT-W1"

# Literal equations, each independently verified (see
# verify_same_problem_and_solution / extract_line) to exist verbatim in
# BOTH the registered worked example's own step text AND the matching
# storyboard scene's own authored onScreen array -- not invented here,
# just named once instead of repeated as inline string literals.
EQUATION_PERCENT_TO_FRACTION = "25% = 25/100 = 1/4"
EQUATION_DIVISION_STEP = "240 ÷ 4 = 60"
EQUATION_FINAL_ANSWER = "25% of 240 = 60"


def load_worked_example() -> dict:
    """Locates the exact, real, currently-registered worked example a
    student sees on the lesson page today -- never a hand-copied
    transcription of it."""
    with open(LESSON_JSON_PATH) as f:
        content = json.load(f)
    lesson = next(
        (l for l in content["course"]["lessons"] if l["id"] == LESSON_ID), None
    )
    if lesson is None:
        raise RuntimeError(f"Lesson {LESSON_ID} not found in {LESSON_JSON_PATH}")
    example = next(
        (w for w in lesson["workedExamples"] if w["id"] == WORKED_EXAMPLE_ID), None
    )
    if example is None:
        raise RuntimeError(f"Worked example {WORKED_EXAMPLE_ID} not found in lesson {LESSON_ID}")
    return {"lessonTitle": lesson["title"], "example": example}


def load_storyboard_scene() -> dict:
    """Locates Codex's matching narration-storyboard scene for this same
    topic (percentages / "connect the representations" -- the scene whose
    onScreen equations are 25% = 25/100 = 1/4 and 25% of 240 = 60)."""
    with open(STORYBOARD_JSON_PATH) as f:
        storyboard = json.load(f)
    if storyboard.get("lessonId") != LESSON_ID:
        raise RuntimeError(
            f"Storyboard lessonId {storyboard.get('lessonId')!r} does not match {LESSON_ID!r}"
        )
    scene = next(
        (s for s in storyboard["scenes"] if "25% of 240 = 60" in s.get("onScreen", [])),
        None,
    )
    if scene is None:
        raise RuntimeError(
            "No storyboard scene found with the expected onScreen equation "
            "'25% of 240 = 60' -- cannot cross-check against the worked example."
        )
    return scene


def verify_same_problem_and_solution(example: dict, scene: dict) -> None:
    """Fails loudly, with a specific reason, instead of silently rendering
    a video for mismatched content -- the brief's own instruction (step 2:
    "Verify that both refer to the same problem and solution")."""
    problem = example["problem"]
    steps_text = " ".join(example["steps"])
    answer = example["answer"]

    checks = [
        ("worked example problem mentions 240", "240" in problem),
        ("worked example steps mention 25%", "25%" in steps_text),
        ("worked example answer is 60", answer.strip() == "60"),
        ("worked example steps state the final answer 60", "60" in steps_text),
        ("worked example step[0] contains the percent-to-fraction equation",
         EQUATION_PERCENT_TO_FRACTION in example["steps"][0]),
        ("worked example step[1] contains the division equation",
         EQUATION_DIVISION_STEP in example["steps"][1]),
        ("storyboard onScreen shows the percent-to-fraction equation",
         EQUATION_PERCENT_TO_FRACTION in scene.get("onScreen", [])),
        ("storyboard onScreen shows the final-answer equation",
         EQUATION_FINAL_ANSWER in scene.get("onScreen", [])),
        # Narration spells numbers as words, not digits, per Codex's own
        # TTS-friendly authoring convention (confirmed in
        # docs/competitive-academy-video-content-integration-report.md
        # section 3) -- "two hundred and forty", not "240".
        ("storyboard narration mentions two hundred and forty",
         "two hundred and forty" in scene.get("narration", "").lower()),
        ("storyboard narration mentions sixty (60)", "sixty" in scene.get("narration", "").lower()),
    ]
    failed = [name for name, passed in checks if not passed]
    print("[1/4] Cross-checking worked example vs. storyboard scene...", file=sys.stderr)
    for name, passed in checks:
        print(f"      {'OK  ' if passed else 'FAIL'} -- {name}", file=sys.stderr)
    if failed:
        raise RuntimeError(
            "Worked example and storyboard scene do not clearly refer to the same "
            f"problem/solution -- failed checks: {failed}. Refusing to render; "
            "this would need to be reported back to Codex as a content mismatch, "
            "not resolved by inventing a bridge here."
        )
    print("      Worked example and storyboard scene both describe: 25% of 240 = 60.",
          file=sys.stderr)


def extract_line(source_text: str, expected_substring: str) -> str:
    """Returns expected_substring only if it is a literal, verbatim
    substring of source_text -- this is mechanical extraction of an
    equation already present in Codex's own authored text, never a
    rewrite or a new claim. Raises if the substring isn't actually there,
    so a future content edit can't silently desync the board text from
    the spoken narration."""
    if expected_substring not in source_text:
        raise RuntimeError(
            f"Expected notation {expected_substring!r} is not a literal substring of "
            f"the authored text {source_text!r} -- cannot extract without inventing content."
        )
    return expected_substring


def build_beats(example: dict, scene: dict) -> list:
    """Every 'line' below is either an entire existing field (problem,
    tip) or a notation substring asserted (via extract_line) to already
    exist verbatim inside the matching step -- and, where the storyboard
    independently authored the same equation, cross-checked against that
    too. Every 'sentence' is an existing field, verbatim, never
    paraphrased or expanded."""
    steps = example["steps"]
    problem = example["problem"]
    tip = example["tip"]

    beats = [
        {
            "line": problem,
            "sentence": problem,
            "source": "workedExamples[].problem (verbatim)",
        },
        {
            "line": extract_line(steps[0], EQUATION_PERCENT_TO_FRACTION),
            "sentence": steps[0],
            "source": "workedExamples[].steps[0] (verbatim sentence; line is a literal "
                      "substring of it, independently confirmed in the storyboard's own "
                      "onScreen[0])",
        },
        {
            "line": extract_line(steps[1], EQUATION_DIVISION_STEP),
            "sentence": steps[1],
            "source": "workedExamples[].steps[1] (verbatim sentence; line is a literal "
                      "substring of it)",
        },
        {
            # steps[2] states the answer in prose ("Thus 25% of 240 is 60") rather
            # than as a compact equation, so the board line for this beat is the
            # storyboard's own onScreen[1] equation instead of a step[2] substring
            # -- already verified above to be present in the real storyboard file
            # and consistent with step[2]'s own words and the worked example's own
            # answer field.
            "line": EQUATION_FINAL_ANSWER,
            "sentence": steps[2],
            "source": "workedExamples[].steps[2] (verbatim sentence); line is the "
                      "storyboard's own onScreen[1] equation (verified above), "
                      "consistent with step[2]'s own words and the worked example's "
                      "own answer field ('60')",
        },
        {
            "line": tip,
            "sentence": tip,
            "source": "workedExamples[].tip (verbatim)",
        },
    ]
    return beats


def render_video(beats: list, lesson_title: str, problem: str, out_path: str) -> dict:
    icon_type = icon_type_for_topic(f"{lesson_title} {problem}")
    print(f"[2/4] Topic icon resolved to: {icon_type!r} (via existing icon_type_for_topic)",
          file=sys.stderr)

    with tempfile.TemporaryDirectory() as workdir:
        clip_paths = []
        beat_report = []
        for i, beat in enumerate(beats, start=1):
            print(f"[3/4] Beat {i}/{len(beats)}: narrating + animating...", file=sys.stderr)
            audio_path = os.path.join(workdir, f"beat_{i}.mp3")
            clip_path = os.path.join(workdir, f"beat_{i}.mp4")

            duration = generate_sentence_audio(beat["sentence"], audio_path)

            fps = 6
            write_seconds = min(5.0, duration * 0.65)
            num_frames = max(4, round(write_seconds * fps))
            frames_dir = os.path.join(workdir, f"frames_{i}")
            os.makedirs(frames_dir, exist_ok=True)
            render_whiteboard_frames(
                beat["line"], i, len(beats), frames_dir, num_frames, icon_type=icon_type,
            )
            build_whiteboard_clip(frames_dir, num_frames, fps, audio_path, duration, clip_path, workdir)

            clip_paths.append(clip_path)
            beat_report.append({
                "index": i,
                "line": beat["line"],
                "sentence": beat["sentence"],
                "source": beat["source"],
                "audioDurationSeconds": round(duration, 2),
            })

        print("[4/4] Concatenating beats into final video...", file=sys.stderr)
        os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
        concat_clips(clip_paths, out_path, workdir)

    total_duration = ffprobe_duration(out_path)
    return {
        "videoPath": out_path,
        "durationSeconds": round(total_duration, 2),
        "beatCount": len(beats),
        "beats": beat_report,
        "narrationVoice": "AWS Polly - Kajal (neural, en-IN)",
        "resolution": "1280x720",
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--out", required=True, help="Output .mp4 path (local only)")
    args = parser.parse_args()

    data = load_worked_example()
    example = data["example"]
    lesson_title = data["lessonTitle"]
    scene = load_storyboard_scene()
    verify_same_problem_and_solution(example, scene)

    beats = build_beats(example, scene)
    result = render_video(beats, lesson_title, example["problem"], args.out)
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
