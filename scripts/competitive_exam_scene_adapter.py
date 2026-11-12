#!/usr/bin/env python3
"""
Phase 5 structured content adapter -- NOT part of either backend service's
deployed code, same offline-only posture as every other file in this
directory. Run by hand from a dev machine.

Takes a list of approved "teaching scenes" (see TeachingScene below) and
renders them into one MP4, reusing:
  - teaching_actions.py's 12 visual actions for animation,
  - generate_lesson.py's EXISTING, unmodified generate_sentence_audio()
    (AWS Polly) and build_whiteboard_clip()/concat_clips()/
    ffprobe_duration() for narration + ffmpeg assembly.

This module is content-agnostic by construction -- it contains no
mathematics, no worked example, no narration text of its own, and no
reference to Percentages or any other specific topic. It only knows the
shape of a TeachingScene and how to turn one into a rendered clip. Any
educational content fed through it (narration, expressions, prompts) is
supplied entirely by the caller.

TeachingScene (the Phase 5 structured contract):
    scene_id            str, required, unique within the sequence
    visual_action        str, required, one of teaching_actions.ACTIONS
    payload               dict, required, the action's own expected fields
                          (see teaching_actions.py's per-action docstrings)
    narration_text        str, required, spoken verbatim via Polly
    add_to_history         bool, optional (default False) -- if True,
                          history_segments is appended to the running
                          "previous steps" strip shown in later scenes
    history_segments       list, required if add_to_history is True
    practice_checkpoint     dict, optional, informational metadata only
                          (e.g. {"linksToGuidedPracticeId": "..."}) --
                          never interpreted by the renderer, just carried
                          through into the render report for traceability
    icon_type              str, optional, passed to teaching_actions
"""
import json
import os
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import generate_sentence_audio, build_whiteboard_clip, concat_clips, ffprobe_duration
from teaching_actions import render_frame

REQUIRED_SCENE_FIELDS = ["scene_id", "visual_action", "payload", "narration_text"]


class MissingContentError(Exception):
    """Raised when a scene (or the sequence as a whole) doesn't have
    enough approved content to render -- caught by the caller and
    reported back, per this round's explicit instruction: 'If the
    required content or narration is unavailable, report the missing
    fields and wait for the approved teaching package.' This module never
    fabricates a placeholder value to paper over a gap."""

    def __init__(self, scene_id: str, missing_fields: list):
        self.scene_id = scene_id
        self.missing_fields = missing_fields
        super().__init__(f"Scene {scene_id!r} is missing required field(s): {missing_fields}")


def validate_scene(scene: dict) -> None:
    missing = [f for f in REQUIRED_SCENE_FIELDS if not scene.get(f)]
    if missing:
        raise MissingContentError(scene.get("scene_id", "<unknown>"), missing)
    if scene.get("add_to_history") and not scene.get("history_segments"):
        raise MissingContentError(scene["scene_id"], ["history_segments (required when add_to_history is true)"])


def validate_sequence(scenes: list) -> None:
    if not scenes:
        raise MissingContentError("<sequence>", ["at least one scene"])
    seen_ids = set()
    for scene in scenes:
        validate_scene(scene)
        if scene["scene_id"] in seen_ids:
            raise ValueError(f"Duplicate scene_id: {scene['scene_id']!r}")
        seen_ids.add(scene["scene_id"])


def render_scene(scene: dict, workdir: str, history: list, fps: int = 6) -> dict:
    """Renders one validated scene to its own short clip. Animation
    duration is tied to that scene's own MEASURED Polly audio duration
    (ffprobe_duration, inside generate_sentence_audio), not a guess --
    same synchronization discipline Phase A already established."""
    audio_path = os.path.join(workdir, f"{scene['scene_id']}.mp3")
    clip_path = os.path.join(workdir, f"{scene['scene_id']}.mp4")

    duration = generate_sentence_audio(scene["narration_text"], audio_path)

    anim_seconds = min(5.0, duration * 0.65)
    num_frames = max(4, round(anim_seconds * fps))
    frames_dir = os.path.join(workdir, f"frames_{scene['scene_id']}")
    os.makedirs(frames_dir, exist_ok=True)
    for i in range(1, num_frames + 1):
        progress = i / num_frames
        frame = render_frame(
            scene["visual_action"], scene["payload"], progress,
            history=history, icon_type=scene.get("icon_type"),
        )
        frame.save(os.path.join(frames_dir, f"frame_{i:04d}.png"))

    build_whiteboard_clip(frames_dir, num_frames, fps, audio_path, duration, clip_path, workdir)

    return {
        "sceneId": scene["scene_id"],
        "visualAction": scene["visual_action"],
        "narrationText": scene["narration_text"],
        "audioDurationSeconds": round(duration, 2),
        "clipPath": clip_path,
        "practiceCheckpoint": scene.get("practice_checkpoint"),
    }


def render_scene_sequence(scenes: list, out_path: str, fps: int = 6) -> dict:
    """Renders a full, ordered list of TeachingScenes into one MP4.
    Raises MissingContentError immediately (before any Polly/ffmpeg cost)
    if any scene is incomplete -- the whole sequence is validated up
    front, not discovered mid-render."""
    validate_sequence(scenes)

    with tempfile.TemporaryDirectory() as workdir:
        history = []
        clip_paths = []
        scene_reports = []
        for scene in scenes:
            report = render_scene(scene, workdir, history, fps=fps)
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
    parser = argparse.ArgumentParser(
        description="Render a TeachingScene sequence (JSON file: a list of scenes, see module docstring) into one MP4."
    )
    parser.add_argument("--scenes", required=True, help="Path to a JSON file containing a list of TeachingScene objects")
    parser.add_argument("--out", required=True, help="Output .mp4 path (local only)")
    args = parser.parse_args()

    with open(args.scenes) as f:
        scenes = json.load(f)

    try:
        result = render_scene_sequence(scenes, args.out)
    except MissingContentError as e:
        print(json.dumps({"error": "missing_content", "sceneId": e.scene_id, "missingFields": e.missing_fields}, indent=2))
        sys.exit(1)

    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
