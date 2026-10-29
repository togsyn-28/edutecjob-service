#!/usr/bin/env python3
"""
One-off prototype #2: colorful procedural illustrations (picked per-slide
from a fixed, hand-drawn icon vocabulary -- NOT AI image generation, which
needs billing the user hasn't enabled; see generate_lesson.py's Polly
notes for the equivalent voice decision) + Amazon Polly realistic voice,
replacing the whiteboard-handwriting visual entirely for this subject.

Same topic as prototype_polly_lesson.py, so this is a direct side-by-side
comparison: same script, same voice, only the visual changed (icons
instead of handwriting).

Icon choice per slide is a small free-tier Gemini TEXT call (same model
already used for script/notes generation all session, zero marginal
cost) picking from a CONSTRAINED vocabulary -- this keeps content
relevance (the model decides what fits) while keeping rendering fully
procedural/free (we only ever draw icons we've actually implemented,
never a hallucinated one).

Usage:
  GEMINI_API_KEY=... python3 prototype_illustrated_lesson.py
"""
import json
import math
import os
import re
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import (
    generate_script, build_slide_clip, concat_clips, ffprobe_duration,
    GEMINI_API_KEY, TEXT_MODEL,
)

POLLY_VOICE_ID = "Kajal"
POLLY_ENGINE = "generative"
POLLY_REGION = "us-east-1"

TOPIC = ("Error Spotting: Subject-Verb Agreement Rule Checklist, with a full worked example "
         "(SSC/Banking competitive exam preparation, module: Grammar & Error Spotting)")
GRADE = "ALL"
OUT_PATH = "/Users/apple/Documents/backend/edutecjob-service/generated_videos/prototype_illustrated_english_001.mp4"

SLIDE_SIZE = (1280, 720)
BG_PALETTE = [
    (255, 247, 230), (230, 244, 255), (255, 235, 238),
    (235, 250, 235), (245, 235, 255), (255, 243, 224),
]

ICON_VOCAB = [
    "person-male", "person-female", "group-people", "book-stack",
    "speech-bubble", "checkmark", "cross", "question-mark",
    "lightbulb", "pencil-paper", "clock", "star",
]

total_chars = 0


def gemini_text_request(prompt: str, max_retries: int = 5) -> str:
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{TEXT_MODEL}:generateContent?key={GEMINI_API_KEY}"
    body = {"contents": [{"parts": [{"text": prompt}]}]}
    for attempt in range(1, max_retries + 1):
        req = urllib.request.Request(
            url, data=json.dumps(body).encode("utf-8"),
            headers={"Content-Type": "application/json"}, method="POST")
        try:
            with urllib.request.urlopen(req, timeout=60) as resp:
                data = json.loads(resp.read().decode("utf-8"))
                return data["candidates"][0]["content"]["parts"][0]["text"]
        except urllib.error.HTTPError as e:
            if e.code != 429 or attempt == max_retries:
                raise
            time.sleep(10)
    raise RuntimeError("unreachable")


def choose_icons(narration: str) -> list:
    prompt = (
        "You are picking simple icons to illustrate one slide of an educational video about "
        "English grammar for competitive exam students. Available icons (pick 1 to 3, most "
        f"relevant first): {', '.join(ICON_VOCAB)}.\n\n"
        f'Slide narration: "{narration}"\n\n'
        "Reply with ONLY a JSON array of icon names from the list above, nothing else. "
        'Example: ["checkmark", "cross"]'
    )
    try:
        raw = gemini_text_request(prompt).strip()
        raw = re.sub(r"^```(json)?|```$", "", raw.strip(), flags=re.MULTILINE).strip()
        icons = json.loads(raw)
        icons = [i for i in icons if i in ICON_VOCAB]
        return icons[:3] if icons else ["speech-bubble"]
    except Exception:
        return ["speech-bubble"]


def _ssml_escape(s: str) -> str:
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def generate_slide_audio_polly(narration: str, audio_path: str) -> float:
    global total_chars
    parts = re.split(r"(?<=[.!?])\s+", narration.strip())
    escaped = [_ssml_escape(p) for p in parts if p]
    body = ' <break time="450ms"/> '.join(escaped)
    ssml = f'<speak>{body} <break time="500ms"/></speak>'
    total_chars += len(narration)

    max_retries = 6
    for attempt in range(1, max_retries + 1):
        result = subprocess.run(
            ["aws", "polly", "synthesize-speech",
             "--region", POLLY_REGION, "--engine", POLLY_ENGINE,
             "--voice-id", POLLY_VOICE_ID, "--text-type", "ssml",
             "--text", ssml, "--output-format", "mp3", audio_path],
            capture_output=True, text=True,
        )
        if result.returncode == 0:
            return ffprobe_duration(audio_path)
        stderr = result.stderr.strip()
        if "Throttling" in stderr or "TooManyRequests" in stderr or "ServiceUnavailable" in stderr:
            delay = 3 * attempt
            print(f"      Throttled (attempt {attempt}/{max_retries}), waiting {delay}s...", file=sys.stderr)
            time.sleep(delay)
            continue
        raise RuntimeError(f"Polly synthesize-speech failed: {stderr}")
    raise RuntimeError("Polly synthesize-speech: exhausted retries")


# ---------- Icon drawing primitives (all procedural, no external assets) ----------

def draw_person(draw, cx, base_y, skin, shirt, pants, female=False, scale=1.0):
    def s(v):
        return v * scale
    draw.rectangle([cx - s(22), base_y - s(120), cx - s(6), base_y], fill=pants)
    draw.rectangle([cx + s(6), base_y - s(120), cx + s(22), base_y], fill=pants)
    if female:
        draw.polygon([(cx - s(40), base_y - s(120)), (cx + s(40), base_y - s(120)),
                      (cx + s(55), base_y - s(210)), (cx - s(55), base_y - s(210))], fill=shirt)
    else:
        draw.rectangle([cx - s(38), base_y - s(220), cx + s(38), base_y - s(120)], fill=shirt)
    draw.rectangle([cx - s(55), base_y - s(210), cx - s(40), base_y - s(150)], fill=skin)
    draw.rectangle([cx + s(40), base_y - s(210), cx + s(55), base_y - s(150)], fill=skin)
    draw.ellipse([cx - s(32), base_y - s(290), cx + s(32), base_y - s(226)], fill=skin)
    if female:
        draw.ellipse([cx - s(36), base_y - s(296), cx + s(36), base_y - s(250)], fill=(90, 55, 40))
        draw.polygon([(cx - s(36), base_y - s(260)), (cx - s(44), base_y - s(190)), (cx - s(20), base_y - s(250))], fill=(90, 55, 40))
        draw.polygon([(cx + s(36), base_y - s(260)), (cx + s(44), base_y - s(190)), (cx + s(20), base_y - s(250))], fill=(90, 55, 40))
    else:
        draw.ellipse([cx - s(34), base_y - s(296), cx + s(34), base_y - s(262)], fill=(40, 30, 25))


def draw_group_people(draw, cx, base_y):
    draw_person(draw, cx - 110, base_y, (250, 210, 170), (37, 99, 235), (30, 41, 59), False, 0.65)
    draw_person(draw, cx, base_y, (235, 190, 150), (219, 39, 119), (55, 48, 163), True, 0.7)
    draw_person(draw, cx + 110, base_y, (250, 210, 170), (16, 185, 129), (30, 41, 59), False, 0.65)


def draw_book_stack(draw, cx, base_y, colors=((16, 185, 129), (234, 179, 8), (239, 68, 68))):
    y = base_y
    for c in colors:
        draw.rectangle([cx - 90, y - 28, cx + 90, y], fill=c, outline=(60, 60, 60), width=3)
        y -= 34


def draw_speech_bubble(draw, cx, cy, text, font):
    w, h = 420, 190
    box = [cx - w // 2, cy - h // 2, cx + w // 2, cy + h // 2]
    draw.rounded_rectangle(box, radius=24, fill=(255, 255, 255), outline=(37, 99, 235), width=5)
    draw.polygon([(cx - 30, cy + h // 2 - 2), (cx + 30, cy + h // 2 - 2), (cx - 10, cy + h // 2 + 40)],
                 fill=(255, 255, 255), outline=(37, 99, 235))
    _draw_wrapped_text(draw, text, box, font, (30, 41, 59))


def draw_checkmark(draw, cx, cy, size=90):
    draw.ellipse([cx - size, cy - size, cx + size, cy + size], fill=(220, 252, 231), outline=(16, 185, 129), width=6)
    draw.line([(cx - size * 0.45, cy), (cx - size * 0.1, cy + size * 0.4), (cx + size * 0.5, cy - size * 0.45)],
              fill=(16, 185, 129), width=14, joint="curve")


def draw_cross(draw, cx, cy, size=90):
    draw.ellipse([cx - size, cy - size, cx + size, cy + size], fill=(254, 226, 226), outline=(239, 68, 68), width=6)
    off = size * 0.45
    draw.line([(cx - off, cy - off), (cx + off, cy + off)], fill=(239, 68, 68), width=14)
    draw.line([(cx - off, cy + off), (cx + off, cy - off)], fill=(239, 68, 68), width=14)


def draw_question_mark(draw, cx, cy, font, size=100):
    draw.ellipse([cx - size, cy - size, cx + size, cy + size], fill=(254, 249, 195), outline=(234, 179, 8), width=6)
    bbox = draw.textbbox((0, 0), "?", font=font)
    tw, th = bbox[2] - bbox[0], bbox[3] - bbox[1]
    draw.text((cx - tw / 2, cy - th / 2 - bbox[1]), "?", font=font, fill=(161, 98, 7))


def draw_lightbulb(draw, cx, cy):
    draw.ellipse([cx - 55, cy - 80, cx + 55, cy + 30], fill=(254, 249, 195), outline=(217, 119, 6), width=6)
    draw.rectangle([cx - 22, cy + 25, cx + 22, cy + 55], fill=(161, 161, 170), outline=(82, 82, 91), width=3)
    for ang in (-60, 0, 60):
        rad = math.radians(ang - 90)
        x2, y2 = cx + 90 * math.cos(rad), cy - 25 + 90 * math.sin(rad)
        x1, y1 = cx + 65 * math.cos(rad), cy - 25 + 65 * math.sin(rad)
        draw.line([(x1, y1), (x2, y2)], fill=(234, 179, 8), width=6)


def draw_pencil_paper(draw, cx, cy):
    draw.rectangle([cx - 70, cy - 90, cx + 70, cy + 90], fill=(255, 255, 255), outline=(100, 116, 139), width=4)
    for i in range(4):
        y = cy - 55 + i * 30
        draw.line([(cx - 45, y), (cx + 45, y)], fill=(203, 213, 225), width=4)
    draw.polygon([(cx + 30, cy - 120), (cx + 110, cy - 40), (cx + 90, cy - 20), (cx + 10, cy - 100)],
                 fill=(250, 204, 21), outline=(120, 53, 15), width=3)
    draw.polygon([(cx + 90, cy - 20), (cx + 70, cy), (cx + 60, cy - 10), (cx + 80, cy - 30)], fill=(71, 85, 105))


def draw_clock(draw, cx, cy, size=90):
    draw.ellipse([cx - size, cy - size, cx + size, cy + size], fill=(255, 255, 255), outline=(37, 99, 235), width=8)
    draw.line([(cx, cy), (cx, cy - size * 0.55)], fill=(30, 41, 59), width=8)
    draw.line([(cx, cy), (cx + size * 0.4, cy + size * 0.15)], fill=(30, 41, 59), width=8)
    draw.ellipse([cx - 8, cy - 8, cx + 8, cy + 8], fill=(30, 41, 59))


def draw_star(draw, cx, cy, size=90, color=(234, 179, 8)):
    pts = []
    for i in range(10):
        ang = math.radians(-90 + i * 36)
        r = size if i % 2 == 0 else size * 0.45
        pts.append((cx + r * math.cos(ang), cy + r * math.sin(ang)))
    draw.polygon(pts, fill=color, outline=(161, 98, 7))


def _draw_wrapped_text(draw, text, box, font, color):
    x0, y0, x1, y1 = box
    max_w = (x1 - x0) - 40
    words = text.split()
    lines, cur = [], ""
    for w in words:
        trial = (cur + " " + w).strip()
        bbox = draw.textbbox((0, 0), trial, font=font)
        if bbox[2] - bbox[0] > max_w and cur:
            lines.append(cur)
            cur = w
        else:
            cur = trial
    if cur:
        lines.append(cur)
    line_h = font.size + 10
    total_h = line_h * len(lines)
    y = y0 + ((y1 - y0) - total_h) / 2
    for line in lines:
        bbox = draw.textbbox((0, 0), line, font=font)
        lw = bbox[2] - bbox[0]
        draw.text((x0 + ((x1 - x0) - lw) / 2, y), line, font=font, fill=color)
        y += line_h


ICON_DRAWERS = {
    "person-male": lambda d, cx, cy: draw_person(d, cx, cy + 140, (250, 210, 170), (37, 99, 235), (30, 41, 59), False, 1.1),
    "person-female": lambda d, cx, cy: draw_person(d, cx, cy + 140, (235, 190, 150), (219, 39, 119), (55, 48, 163), True, 1.1),
    "group-people": lambda d, cx, cy: draw_group_people(d, cx, cy + 140),
    "book-stack": lambda d, cx, cy: draw_book_stack(d, cx, cy + 140),
    "checkmark": lambda d, cx, cy: draw_checkmark(d, cx, cy),
    "cross": lambda d, cx, cy: draw_cross(d, cx, cy),
    "lightbulb": lambda d, cx, cy: draw_lightbulb(d, cx, cy),
    "pencil-paper": lambda d, cx, cy: draw_pencil_paper(d, cx, cy),
    "clock": lambda d, cx, cy: draw_clock(d, cx, cy),
    "star": lambda d, cx, cy: draw_star(d, cx, cy),
}


def render_illustrated_slide(icons: list, caption: str, index: int, total: int, png_path: str) -> None:
    from PIL import Image, ImageDraw, ImageFont

    img = Image.new("RGB", SLIDE_SIZE, BG_PALETTE[index % len(BG_PALETTE)])
    draw = ImageDraw.Draw(img)

    caption_font = ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", 42)
    bubble_font = ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", 26)
    progress_font = ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", 22)

    # Top caption bar -- clean static printed text, not handwritten/animated,
    # just enough to anchor the rule/phrase being illustrated.
    draw.rectangle([0, 0, SLIDE_SIZE[0], 110], fill=(30, 41, 59))
    cap_bbox = draw.textbbox((0, 0), caption, font=caption_font)
    cap_w = cap_bbox[2] - cap_bbox[0]
    if cap_w > SLIDE_SIZE[0] - 80:
        caption_font = ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", 30)
        cap_bbox = draw.textbbox((0, 0), caption, font=caption_font)
        cap_w = cap_bbox[2] - cap_bbox[0]
    draw.text(((SLIDE_SIZE[0] - cap_w) / 2, 55 - (cap_bbox[3] - cap_bbox[1]) / 2 - cap_bbox[1]),
               caption, font=caption_font, fill=(255, 255, 255))

    # Ground strip for grounded icons (people/books)
    draw.rectangle([0, SLIDE_SIZE[1] - 100, SLIDE_SIZE[0], SLIDE_SIZE[1]], fill=(214, 240, 214))

    n = len(icons)
    cy = 420
    spacing = SLIDE_SIZE[0] // (n + 1)
    for idx, icon in enumerate(icons, start=1):
        cx = spacing * idx
        if icon == "speech-bubble":
            draw_speech_bubble(draw, cx, cy, caption, bubble_font)
        elif icon == "question-mark":
            q_font = ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", 90)
            draw_question_mark(draw, cx, cy, q_font)
        elif icon in ICON_DRAWERS:
            ICON_DRAWERS[icon](draw, cx, cy)

    progress = f"{index} / {total}"
    draw.text((SLIDE_SIZE[0] - 90, SLIDE_SIZE[1] - 34), progress, font=progress_font, fill=(100, 116, 139))

    img.save(png_path)


def main():
    if not GEMINI_API_KEY:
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
            narration = " ".join(b["sentence"] for b in beats)
            caption = beats[0]["line"].split("\n")[0].strip()

            print(f"[2/3] Slide {i}/{len(slides)}: choosing icons + Polly narration + rendering...", file=sys.stderr)
            icons = choose_icons(narration)
            print(f"      icons: {icons}", file=sys.stderr)

            audio_path = os.path.join(workdir, f"slide_{i}.mp3")
            png_path = os.path.join(workdir, f"slide_{i}.png")
            clip_path = os.path.join(workdir, f"clip_{i}.mp4")

            duration = generate_slide_audio_polly(narration, audio_path)
            render_illustrated_slide(icons, caption, i, len(slides), png_path)
            build_slide_clip(png_path, audio_path, clip_path)
            clip_paths.append(clip_path)

        print("[3/3] Concatenating into final video...", file=sys.stderr)
        os.makedirs(os.path.dirname(os.path.abspath(OUT_PATH)), exist_ok=True)
        concat_clips(clip_paths, OUT_PATH, workdir)
        actual_duration = ffprobe_duration(OUT_PATH)

        print(f"\nDone: {OUT_PATH} ({actual_duration:.1f}s)", file=sys.stderr)
        print(f"Total characters sent to Polly: {total_chars}", file=sys.stderr)
        cost_generative = total_chars / 1_000_000 * 30
        print(f"Approx Polly cost (Generative, $30/M chars): ${cost_generative:.4f}", file=sys.stderr)
        print("Icon selection used the free-tier Gemini text model -- $0 additional cost.", file=sys.stderr)


if __name__ == "__main__":
    main()
