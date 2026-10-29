#!/usr/bin/env python3
"""
Generates the full 105-lesson Java curriculum (see java_course.py) via
generate_lesson.py's pipeline. Resumable like generate_batch.py -- skips
any slug whose .mp4 already exists in --out-dir, so a crash/quota-limit
partway through doesn't require starting over.

Usage:
  GEMINI_API_KEY=... python3 generate_java_course.py --out-dir /tmp/java_course
"""
import argparse
import json
import os
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import generate_script, generate_narration_audio, render_slide_image, build_slide_clip, concat_clips, ffprobe_duration
from java_course import build_plan


def generate_one(item: dict, out_path: str) -> dict:
    with tempfile.TemporaryDirectory() as workdir:
        script = generate_script(item["topic"], item["grade"])
        slides = script["slides"]
        print(f"      Title: {script['title']} -- {len(slides)} slides", file=sys.stderr)

        clip_paths = []
        for i, slide in enumerate(slides, start=1):
            audio_path = os.path.join(workdir, f"slide_{i}.aiff")
            png_path = os.path.join(workdir, f"slide_{i}.png")
            clip_path = os.path.join(workdir, f"clip_{i}.mp4")
            generate_narration_audio(slide["narration"], audio_path)
            render_slide_image(slide["caption"], i, len(slides), png_path)
            build_slide_clip(png_path, audio_path, clip_path)
            clip_paths.append(clip_path)

        os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
        concat_clips(clip_paths, out_path, workdir)
        duration = round(ffprobe_duration(out_path))

        return {
            "subject": item["subject"], "track": item["track"], "grade": item["grade"],
            "sequence_no": item["seq"], "title": script["title"],
            "video_path": out_path, "duration_seconds": duration,
        }


def main():
    if not os.environ.get("GEMINI_API_KEY"):
        print("ERROR: GEMINI_API_KEY environment variable is required", file=sys.stderr)
        sys.exit(1)

    parser = argparse.ArgumentParser()
    parser.add_argument("--out-dir", required=True)
    args = parser.parse_args()
    os.makedirs(args.out_dir, exist_ok=True)

    plan = build_plan()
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
