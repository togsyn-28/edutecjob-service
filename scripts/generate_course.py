#!/usr/bin/env python3
"""
Generic driver for any syllabus-style course module (java_course.py,
angular_course.py, kafka_course.py, aws_course.py, ...) -- each just
defines MODULES + build_plan(); this handles the actual generation via
generate_lesson.py's pipeline. Resumable -- skips any slug whose .mp4
already exists in --out-dir.

Usage:
  GEMINI_API_KEY=... python3 generate_course.py --course angular_course --out-dir /tmp/angular_course
"""
import argparse
import importlib
import json
import os
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import (
    generate_script, generate_narration_audio, generate_sentence_audio,
    render_slide_image, build_slide_clip,
    render_whiteboard_frames, build_whiteboard_clip, concat_clips, ffprobe_duration,
    render_scene_slide, icon_type_for_topic, finger_number_for_multiply_by_9,
)

# Subjects where a slide should look like someone solving the problem on a
# whiteboard (progressive handwriting + pen/hand icon) rather than static
# text -- ONLY actual problem-solving content (math/reasoning/shortcut
# technique application), per the user's explicit 2026-10-20 instruction
# that the pen/handwriting animation should be reserved for that, not used
# for conversational content. Code slides (isCode=True) still use the
# existing dark code-panel rendering even within these subjects, since
# "whiteboard" doesn't apply to source code. VEDIC_MATH included -- it's
# genuine step-by-step arithmetic problem-solving, same category as MATH/
# REASONING/IMO/NSO, not conversational content like SPOKEN_ENGLISH.
# BANKING and GENERAL_STUDIES included too -- each is a MIX of genuine
# problem-solving (Banking's Data Interpretation/Quant slides) and pure
# factual/conceptual content (History, Polity, Banking Awareness) --
# the per-slide isWorkedExample routing already built for this exact
# situation (see generate_one() below) handles the split automatically:
# only the actual worked-example slides get the pen, everything else
# falls through to the scene card.
WHITEBOARD_SUBJECTS = {"MATH", "REASONING", "ENGLISH", "IMO", "NSO", "VEDIC_MATH", "BANKING", "GENERAL_STUDIES"}

# Subjects that are conversational/performance content, not problem-solving
# -- these get the colorful icon-led "scene" card (render_scene_slide)
# instead of the whiteboard animation, aimed at being more visually
# engaging for young/government-school students than plain written text.
SCENE_SUBJECTS = {"SPOKEN_ENGLISH", "PUBLIC_SPEAKING"}


def generate_one(item: dict, out_path: str) -> dict:
    whiteboard = item["subject"] in WHITEBOARD_SUBJECTS
    scene = item["subject"] in SCENE_SUBJECTS
    # Both whiteboard and scene slides show a fixed topic icon now (see
    # ICON_CENTER_X/Y in generate_lesson.py) -- only the plain dark-card
    # path (everything else) has no icon area.
    icon_type = icon_type_for_topic(f"{item.get('module', '')} {item['topic']}") if (whiteboard or scene) else None
    with tempfile.TemporaryDirectory() as workdir:
        script = generate_script(item["topic"], item["grade"])
        slides = script["slides"]
        print(f"      Title: {script['title']} -- {len(slides)} slides", file=sys.stderr)

        # Tracks the most recently seen "9 x N" multiplier across the WHOLE
        # lesson, not just the current beat -- in practice Gemini states
        # "Example 1: 9 x 4" on an intro/heading slide, then the actual
        # worked-example steps that follow just say "Finger Number 4"
        # without restating "9 x 4". Carrying the number forward (updated
        # whenever a fresh "9 x N" is seen anywhere) means the animation
        # still shows on the right slide instead of never triggering. Only
        # tracked for the specific finger-counting topics (not every
        # VEDIC_MATH lesson) -- otherwise an unrelated technique that
        # happens to mention "9 x 4" somewhere would wrongly trigger a
        # finger-fold animation that has nothing to do with that lesson.
        is_finger_trick_topic = item["subject"] == "VEDIC_MATH" and "finger" in item["topic"].lower()
        current_finger_n = None

        clip_paths = []
        for i, slide in enumerate(slides, start=1):
            is_code = slide.get("isCode", False)
            is_worked_example = slide.get("isWorkedExample", False)
            beats = slide["beats"]

            if is_finger_trick_topic:
                for beat in beats:
                    seen_n = finger_number_for_multiply_by_9(beat["line"])
                    if seen_n is not None:
                        current_finger_n = seen_n

            # 2026-10-20: handwriting is ONLY for a slide genuinely
            # solving a problem step by step -- a concept/intro/real-life
            # slide within a "whiteboard" subject (MATH, VEDIC_MATH, etc.)
            # now falls through to the same colorful scene card as
            # SPOKEN_ENGLISH/PUBLIC_SPEAKING, not pen-writing, per the
            # user's explicit clarification that the two shouldn't be
            # conflated at the subject level.
            use_whiteboard = whiteboard and is_worked_example and not is_code
            use_scene = (scene or (whiteboard and not is_worked_example)) and not is_code

            if use_whiteboard:
                # Per-BEAT, not per-slide: each beat's "line" is written
                # while ITS OWN "sentence" is spoken, timed to that
                # sentence's own measured audio duration -- not a guessed
                # fraction of one long block's total length. The model
                # emits beats already paired (see generate_script), so
                # there's no line-count-vs-sentence-count mismatch to
                # patch around here anymore.
                for j, beat in enumerate(beats, start=1):
                    audio_path = os.path.join(workdir, f"slide_{i}_beat_{j}.mp3")
                    clip_path = os.path.join(workdir, f"slide_{i}_beat_{j}.mp4")
                    duration = generate_sentence_audio(beat["sentence"], audio_path)

                    # Animated finger-fold diagram instead of the static
                    # icon -- uses the running current_finger_n (see
                    # above), not a per-beat parse of this exact line,
                    # since the worked-example step beats themselves
                    # ("Bend Finger 4 Down") don't restate "9 x 4".
                    finger_n = current_finger_n if is_finger_trick_topic else None

                    frames_dir = os.path.join(workdir, f"frames_{i}_{j}")
                    os.makedirs(frames_dir, exist_ok=True)
                    fps = 6
                    write_seconds = min(5.0, duration * 0.65)
                    num_frames = max(4, round(write_seconds * fps))
                    render_whiteboard_frames(beat["line"], i, len(slides), frames_dir, num_frames,
                                              icon_type=icon_type, finger_fold_n=finger_n)
                    build_whiteboard_clip(frames_dir, num_frames, fps, audio_path, duration, clip_path, workdir)
                    clip_paths.append(clip_path)
            elif use_scene:
                # Per-BEAT colorful card, same short-burst rhythm as the
                # whiteboard path -- see render_scene_slide.
                for j, beat in enumerate(beats, start=1):
                    audio_path = os.path.join(workdir, f"slide_{i}_beat_{j}.mp3")
                    clip_path = os.path.join(workdir, f"slide_{i}_beat_{j}.mp4")
                    duration = generate_sentence_audio(beat["sentence"], audio_path)

                    png_path = os.path.join(workdir, f"slide_{i}_beat_{j}.png")
                    render_scene_slide(beat["line"], icon_type, i, len(slides), png_path)
                    build_slide_clip(png_path, audio_path, clip_path)
                    clip_paths.append(clip_path)
            else:
                # Code slides (always exactly 1 beat, see generate_script)
                # and every other subject use the original dark-card path,
                # unchanged -- that format shows one static caption card
                # for the whole slide rather than progressively "writing"
                # anything, so the beat-level sync fix doesn't apply there
                # the same way.
                caption = "\n".join(b["line"] for b in beats)
                narration = " ".join(b["sentence"] for b in beats)
                audio_path = os.path.join(workdir, f"slide_{i}.mp3")
                clip_path = os.path.join(workdir, f"slide_{i}.mp4")
                duration = generate_narration_audio(narration, audio_path)
                png_path = os.path.join(workdir, f"slide_{i}.png")
                render_slide_image(caption, i, len(slides), png_path, is_code=is_code)
                build_slide_clip(png_path, audio_path, clip_path)
                clip_paths.append(clip_path)

        os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
        concat_clips(clip_paths, out_path, workdir)
        duration = round(ffprobe_duration(out_path))

        return {
            "subject": item["subject"], "track": item["track"], "grade": item["grade"],
            "sequence_no": item["seq"], "title": script["title"],
            "video_path": out_path, "duration_seconds": duration,
            "module": item.get("module"),
        }


def main():
    if not os.environ.get("GEMINI_API_KEY"):
        print("ERROR: GEMINI_API_KEY environment variable is required", file=sys.stderr)
        sys.exit(1)

    parser = argparse.ArgumentParser()
    parser.add_argument("--course", required=True, help="Module name, e.g. angular_course")
    parser.add_argument("--out-dir", required=True)
    args = parser.parse_args()
    os.makedirs(args.out_dir, exist_ok=True)

    course_module = importlib.import_module(args.course)
    plan = course_module.build_plan()

    manifest_path = os.path.join(args.out_dir, "manifest.json")
    manifest = []
    if os.path.exists(manifest_path):
        with open(manifest_path) as f:
            manifest = json.load(f)
    done_slugs = {os.path.splitext(os.path.basename(m["video_path"]))[0] for m in manifest}

    for i, item in enumerate(plan, start=1):
        if item["slug"] in done_slugs:
            print(f"[{i}/{len(plan)}] SKIP (already done): {item['slug']}", file=sys.stderr)
            continue
        out_path = os.path.join(args.out_dir, f"{item['slug']}.mp4")
        print(f"[{i}/{len(plan)}] Generating: {item['slug']}", file=sys.stderr)
        try:
            result = generate_one(item, out_path)
        except Exception as e:
            print(f"      FAILED: {e}", file=sys.stderr)
            continue
        manifest.append(result)
        with open(manifest_path, "w") as f:
            json.dump(manifest, f, indent=2)
        print(f"      OK: {result['title']} ({result['duration_seconds']}s)", file=sys.stderr)

    print(f"\nDone. {len(manifest)}/{len(plan)} lessons in manifest: {manifest_path}", file=sys.stderr)


if __name__ == "__main__":
    main()
