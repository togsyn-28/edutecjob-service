#!/usr/bin/env python3
"""
Phase C scene orchestration -- extends (does not modify)
competitive_exam_scene_adapter.py with two capabilities Phase B's single-
action-per-scene model didn't need yet:

1. Multi-stage scenes: one narration clip whose visuals move through
   several distinct phases (e.g. one 25-second scene that shows the
   question, THEN an empty grid, THEN shades it, THEN groups it, THEN
   morphs into an equation) -- each stage gets a share of the scene's
   total frames proportional to its own "weight" (an approximate time
   share; see render_scene_phase_c's docstring for exactly how).
2. Silent scenes: a fixed-duration clip with no narration at all (the
   5-second practice countdown, which the approved content explicitly
   requires to be silent) -- a generated silent audio track, not a Polly
   call.

Reuses, unmodified: generate_lesson.generate_sentence_audio (Polly),
build_whiteboard_clip/concat_clips/ffprobe_duration (ffmpeg assembly),
and competitive_exam_scene_adapter.MissingContentError. Also reuses
teaching_actions.draw_badge_banner so any stage/scene can carry the
gold "SHORTCUT" / red "COMMON MISTAKE" banner regardless of which visual
action is driving its own content -- the banner and the content are
orthogonal concerns, same way the history strip already is in Phase B.

This module remains fully generic -- no Percentages-specific content
anywhere in it.
"""
import json
import os
import subprocess
import sys
import tempfile

from PIL import ImageDraw

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import generate_sentence_audio, build_whiteboard_clip, concat_clips, ffprobe_duration
from teaching_actions import ACTIONS as BASE_ACTIONS, draw_badge_banner
from teaching_actions_phase_c import PHASE_C_ACTIONS
from competitive_exam_scene_adapter import MissingContentError

ALL_ACTIONS = {**BASE_ACTIONS, **PHASE_C_ACTIONS}


def render_frame_combined(action: str, payload: dict, progress: float, history=None,
                           icon_type=None, badge: str = None, badge_label: str = None):
    if action not in ALL_ACTIONS:
        raise ValueError(f"Unknown visual action {action!r} -- supported: {sorted(ALL_ACTIONS)}")
    img = ALL_ACTIONS[action](payload, progress, history=history, icon_type=icon_type)
    if badge:
        draw_badge_banner(ImageDraw.Draw(img), badge, badge_label)
    return img


def generate_silent_audio(duration_seconds: float, out_path: str) -> None:
    """A fixed-length silent AAC track -- used for scenes the approved
    content explicitly requires to have no narration (the practice
    countdown: "Keep the countdown silent"). Sample rate/codec matched to
    what build_whiteboard_clip's own ffmpeg mux step expects; the final
    clip's own video/audio codec is always re-encoded consistently by
    build_whiteboard_clip regardless of this file's exact format, so
    cross-scene concatenation (which operates on already-assembled,
    uniformly-encoded clips) is unaffected."""
    subprocess.run([
        "ffmpeg", "-y", "-f", "lavfi", "-i", "anullsrc=r=24000:cl=mono",
        "-t", str(duration_seconds), "-c:a", "aac", "-b:a", "192k", out_path,
    ], check=True, capture_output=True)


def _stage_frame_ranges(stages: list, num_frames: int) -> list:
    """Splits num_frames across stages proportional to each stage's own
    'weight' (an approximate relative time share, e.g. a word count for
    the narration segment that stage corresponds to -- see this round's
    report for why word-count weighting is a documented approximation,
    not a measured per-word timing)."""
    weights = [max(1, s.get("weight", 1)) for s in stages]
    total = sum(weights)
    ranges = []
    cursor = 0
    for i, w in enumerate(weights):
        end = num_frames if i == len(stages) - 1 else cursor + round(num_frames * w / total)
        end = max(cursor + 1, min(num_frames, end))
        ranges.append((cursor, end))
        cursor = end
    return ranges


def validate_scene_phase_c(scene: dict) -> None:
    required = ["scene_id"]
    if scene.get("silent"):
        required += ["duration_seconds"]
    else:
        required += ["narration_text"]
    if not scene.get("stages"):
        required += ["visual_action", "payload"]
    missing = [f for f in required if not scene.get(f) and scene.get(f) != 0]
    if missing:
        raise MissingContentError(scene.get("scene_id", "<unknown>"), missing)
    if scene.get("stages"):
        for i, stage in enumerate(scene["stages"]):
            stage_missing = [f for f in ("visual_action", "payload") if not stage.get(f)]
            if stage_missing:
                raise MissingContentError(f"{scene['scene_id']}.stages[{i}]", stage_missing)
    if scene.get("add_to_history") and not scene.get("history_segments"):
        raise MissingContentError(scene["scene_id"], ["history_segments (required when add_to_history is true)"])


def render_scene_phase_c(scene: dict, workdir: str, history: list, fps: int = 6) -> dict:
    scene_id = scene["scene_id"]

    if scene.get("silent"):
        duration = scene["duration_seconds"]
        audio_path = os.path.join(workdir, f"{scene_id}.aac")
        generate_silent_audio(duration, audio_path)
    else:
        audio_path = os.path.join(workdir, f"{scene_id}.mp3")
        duration = generate_sentence_audio(scene["narration_text"], audio_path)

    stages = scene.get("stages")
    badge = scene.get("badge")
    badge_label = scene.get("badge_label")
    frames_dir = os.path.join(workdir, f"frames_{scene_id}")
    os.makedirs(frames_dir, exist_ok=True)

    if stages:
        # A multi-stage scene's visuals span the WHOLE measured duration
        # (no separate "write then hold" split) -- every stage already
        # accounts for its own share of the runtime.
        num_frames = max(len(stages) * 2, round(duration * fps))
        ranges = _stage_frame_ranges(stages, num_frames)
        frame_no = 1
        for stage, (start, end) in zip(stages, ranges):
            stage_badge = stage.get("badge", badge)
            stage_badge_label = stage.get("badge_label", badge_label)
            for i in range(start, end):
                stage_progress = (i - start + 1) / max(1, end - start)
                img = render_frame_combined(
                    stage["visual_action"], stage["payload"], stage_progress,
                    history=history, icon_type=stage.get("icon_type", scene.get("icon_type")),
                    badge=stage_badge, badge_label=stage_badge_label,
                )
                img.save(os.path.join(frames_dir, f"frame_{frame_no:04d}.png"))
                frame_no += 1
        write_span_covers_full_duration = True
    else:
        anim_seconds = min(5.0, duration * 0.65)
        num_frames = max(4, round(anim_seconds * fps))
        for i in range(1, num_frames + 1):
            progress = i / num_frames
            img = render_frame_combined(
                scene["visual_action"], scene["payload"], progress,
                history=history, icon_type=scene.get("icon_type"), badge=badge, badge_label=badge_label,
            )
            img.save(os.path.join(frames_dir, f"frame_{i:04d}.png"))
        write_span_covers_full_duration = False

    clip_path = os.path.join(workdir, f"{scene_id}.mp4")
    build_whiteboard_clip(frames_dir, num_frames, fps, audio_path, duration, clip_path, workdir)

    return {
        "sceneId": scene_id,
        "silent": bool(scene.get("silent")),
        "narrationText": scene.get("narration_text"),
        "durationSeconds": round(duration, 2),
        "stageCount": len(stages) if stages else None,
        "framesSpanFullDuration": write_span_covers_full_duration,
        "clipPath": clip_path,
    }


def render_scene_sequence_phase_c(scenes: list, out_path: str, fps: int = 6) -> dict:
    for scene in scenes:
        validate_scene_phase_c(scene)
    seen = set()
    for scene in scenes:
        if scene["scene_id"] in seen:
            raise ValueError(f"Duplicate scene_id: {scene['scene_id']!r}")
        seen.add(scene["scene_id"])

    with tempfile.TemporaryDirectory() as workdir:
        history = []
        clip_paths = []
        scene_reports = []
        for scene in scenes:
            report = render_scene_phase_c(scene, workdir, history, fps=fps)
            scene_reports.append(report)
            clip_paths.append(report["clipPath"])
            if scene.get("add_to_history"):
                history.append(scene["history_segments"])

        os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
        concat_clips(clip_paths, out_path, workdir)

    total_duration = ffprobe_duration(out_path)
    return {
        "videoPath": out_path,
        "durationSeconds": round(total_duration, 2),
        "sceneCount": len(scenes),
        "scenes": scene_reports,
        "narrationVoice": "AWS Polly - Kajal (neural, en-IN)",
        "resolution": "1280x720",
    }


def main():
    import argparse
    parser = argparse.ArgumentParser(description="Render a Phase C TeachingScene sequence (with multi-stage/silent support) into one MP4.")
    parser.add_argument("--scenes", required=True)
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    with open(args.scenes) as f:
        scenes = json.load(f)

    try:
        result = render_scene_sequence_phase_c(scenes, args.out)
    except MissingContentError as e:
        print(json.dumps({"error": "missing_content", "sceneId": e.scene_id, "missingFields": e.missing_fields}, indent=2))
        sys.exit(1)

    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
