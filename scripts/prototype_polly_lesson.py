#!/usr/bin/env python3
"""
One-off prototype: regenerate a SINGLE existing lesson with Amazon Polly
(Kajal, generative engine) instead of macOS `say`, keeping every other
part of the pipeline (script generation, whiteboard rendering, pacing)
identical to generate_course.py's whiteboard path -- so the only variable
being judged is voice realism, not a mix of unrelated changes.

Not wired into generate_course.py/generate_lesson.py yet -- this is a
throwaway comparison script. If Polly is adopted, the real integration
point is generate_sentence_audio() in generate_lesson.py.

Usage:
  GEMINI_API_KEY=... python3 prototype_polly_lesson.py
"""
import os
import re
import subprocess
import sys
import tempfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import (
    generate_script, render_whiteboard_frames, build_whiteboard_clip,
    concat_clips, ffprobe_duration,
)

POLLY_VOICE_ID = "Kajal"
POLLY_ENGINE = "generative"
POLLY_REGION = "us-east-1"

# Same topic as the lesson already live at /dashboard/learning/612 (English
# Shortcuts #1) -- reusing it so the comparison is directly apples-to-apples
# against what the user just watched, not a different topic.
TOPIC = ("Error Spotting: Subject-Verb Agreement Rule Checklist, with a full worked example "
         "(SSC/Banking competitive exam preparation, module: Grammar & Error Spotting)")
GRADE = "ALL"
OUT_PATH = "/Users/apple/Documents/backend/edutecjob-service/generated_videos/prototype_polly_english_001.mp4"

total_chars = 0


def _ssml_escape(s: str) -> str:
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def generate_sentence_audio_polly(sentence: str, audio_path: str) -> float:
    """Mirrors generate_lesson.py's generate_sentence_audio pacing (a short
    pause after each internal sentence boundary, a longer one at the very
    end) but via SSML <break> tags, since Polly has no `say`-style
    [[slnc N]] escape syntax.

    Retries on throttling -- the Generative engine's default per-account
    TPS quota is much lower than Standard/Neural, and this account just
    got Polly access today (default, un-requested-increase quota), so a
    tight loop of dozens of calls can trip it even though isolated test
    calls succeed."""
    global total_chars
    parts = re.split(r"(?<=[.!?])\s+", sentence.strip())
    escaped = [_ssml_escape(p) for p in parts if p]
    body = ' <break time="450ms"/> '.join(escaped)
    ssml = f'<speak>{body} <break time="400ms"/></speak>'
    total_chars += len(sentence)

    import time
    max_retries = 6
    for attempt in range(1, max_retries + 1):
        result = subprocess.run(
            ["aws", "polly", "synthesize-speech",
             "--region", POLLY_REGION,
             "--engine", POLLY_ENGINE,
             "--voice-id", POLLY_VOICE_ID,
             "--text-type", "ssml",
             "--text", ssml,
             "--output-format", "mp3",
             audio_path],
            capture_output=True, text=True,
        )
        if result.returncode == 0:
            return ffprobe_duration(audio_path)
        stderr = result.stderr.strip()
        if "Throttling" in stderr or "TooManyRequests" in stderr or "ServiceUnavailable" in stderr:
            delay = 3 * attempt
            print(f"      Throttled (attempt {attempt}/{max_retries}), waiting {delay}s... [{stderr[:200]}]", file=sys.stderr)
            time.sleep(delay)
            continue
        print(f"      Polly error: {stderr}", file=sys.stderr)
        raise RuntimeError(f"Polly synthesize-speech failed: {stderr}")
    raise RuntimeError("Polly synthesize-speech: exhausted retries on throttling")


def main():
    if not os.environ.get("GEMINI_API_KEY"):
        print("ERROR: GEMINI_API_KEY environment variable is required", file=sys.stderr)
        sys.exit(1)

    with tempfile.TemporaryDirectory() as workdir:
        print(f"[1/3] Generating script for: {TOPIC}", file=sys.stderr)
        script = generate_script(TOPIC, GRADE)
        slides = script["slides"]
        print(f"      Title: {script['title']} -- {len(slides)} slides", file=sys.stderr)

        clip_paths = []
        for i, slide in enumerate(slides, start=1):
            beats = slide["beats"]
            for j, beat in enumerate(beats, start=1):
                print(f"[2/3] Slide {i}/{len(slides)} beat {j}: Polly narration + whiteboard render...", file=sys.stderr)
                audio_path = os.path.join(workdir, f"slide_{i}_beat_{j}.mp3")
                clip_path = os.path.join(workdir, f"slide_{i}_beat_{j}.mp4")
                duration = generate_sentence_audio_polly(beat["sentence"], audio_path)

                frames_dir = os.path.join(workdir, f"frames_{i}_{j}")
                os.makedirs(frames_dir, exist_ok=True)
                fps = 6
                write_seconds = min(5.0, duration * 0.65)
                num_frames = max(4, round(write_seconds * fps))
                render_whiteboard_frames(beat["line"], i, len(slides), frames_dir, num_frames)
                build_whiteboard_clip(frames_dir, num_frames, fps, audio_path, duration, clip_path, workdir)
                clip_paths.append(clip_path)

        print("[3/3] Concatenating into final video...", file=sys.stderr)
        os.makedirs(os.path.dirname(os.path.abspath(OUT_PATH)), exist_ok=True)
        concat_clips(clip_paths, OUT_PATH, workdir)
        actual_duration = ffprobe_duration(OUT_PATH)

        print(f"\nDone: {OUT_PATH} ({actual_duration:.1f}s)", file=sys.stderr)
        print(f"Total characters sent to Polly: {total_chars}", file=sys.stderr)
        cost_generative = total_chars / 1_000_000 * 30
        print(f"Approx cost at Generative engine pricing ($30/M chars): ${cost_generative:.4f}", file=sys.stderr)


if __name__ == "__main__":
    main()
