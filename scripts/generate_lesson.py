#!/usr/bin/env python3
"""
Offline lesson-video generator -- NOT deployed anywhere, run by hand from a
dev machine. See /Users/apple/.claude/plans/scalable-fluttering-quokka.md
("Learning (Spoken English) - Phase 1") for why this is offline rather than
an in-app generation flow: the production boxes are memory-constrained
(ai-service -Xmx150m, edutecjob-service -Xmx450m), and ffmpeg/TTS work has no
business running inside either of them for a shared, generate-once catalog.

Pipeline per lesson:
  1. Gemini (text) writes a structured script: title + ordered slides, each
     with a short caption (shown on screen) and a narration line (spoken).
  2. AWS Polly's Kajal neural voice (en-IN) narrates each slide's narration
     line, one Polly call per sentence (see POLLY_VOICE_ID below). NOT
     Gemini TTS -- its free tier caps out at just 10 requests/DAY (confirmed
     live against this project's key, burned through it generating a single
     lesson), a non-starter for building any real library. NOT macOS `say`
     either anymore -- genuinely robotic quality; Polly is a real neural
     voice running on this project's existing AWS account. Gemini still
     writes every word it speaks.
  3. Each slide's caption is rendered onto a simple background image
     (Pillow -- no AI image generation, just text on a styled background).
  4. ffmpeg combines each (image, audio) pair into a short clip, sized to
     that slide's actual narration length, then concatenates all clips into
     one MP4.

Output: a single local .mp4 file plus its duration in seconds, printed as
JSON on the last line of stdout so the caller (a shell loop, or you by hand)
can pick up both without parsing logs.

Usage:
  GEMINI_API_KEY=... python3 generate_lesson.py \\
      --subject SPOKEN_ENGLISH --track SPOKEN_ENGLISH --grade 6 \\
      --topic "Greetings and Introductions -- how to greet people, introduce
               yourself, and ask someone's name in everyday spoken English" \\
      --out /tmp/lessons/grade6-greetings.mp4
"""
import argparse
import json
import math
import os
import re
import subprocess
import sys
import tempfile
import time
from typing import Optional
import urllib.error
import urllib.request
from xml.sax.saxutils import escape as xml_escape

GEMINI_API_KEY = os.environ.get("GEMINI_API_KEY", "")
TEXT_MODEL = "gemini-flash-lite-latest"  # same model id already proven in prod for mock tests

# 2026-10-20: switched narration from macOS's free local `say` (voice
# Rishi, en_IN) to AWS Polly's Kajal -- a genuine neural en-IN voice,
# confirmed via `aws polly describe-voices --language-code en-IN` to be
# the ONLY neural-tier Indian-English voice Polly offers (Raveena/Aditi
# exist but are older "standard" tier, same robotic quality class as
# `say`). Runs on this project's EXISTING AWS account/CLI credentials
# (already used for ECR/S3/RDS) -- no new billing account needed, unlike
# Google Cloud TTS. Kajal is female; Rishi was male -- Polly has no
# neural-tier Indian male voice at all, so this is a real, deliberate
# trade (quality over keeping the narrator's gender) rather than an
# oversight. $16 per 1M billed characters after any free-tier allowance
# on this account -- a ~10-minute lesson (~1600-2000 words) is roughly
# 10,000 characters, so a few hundred lessons is a few million
# characters total, not a large one-time cost for a shared catalog
# that's generated once and watched by every student.
POLLY_VOICE_ID = "Kajal"
POLLY_ENGINE = "neural"

SLIDE_SIZE = (1280, 720)
SLIDE_BG = (15, 23, 42)       # matches the app's dark surface color
SLIDE_ACCENT = (37, 99, 235)  # matches the app's primary blue
SLIDE_TEXT = (255, 255, 255)

WHITEBOARD_BG = (252, 252, 250)
WHITEBOARD_INK = (25, 55, 150)   # blue marker, not plain black -- reads as "whiteboard" not "printed page"


def gemini_request(model: str, body: dict, max_retries: int = 6) -> dict:
    """Only used for script generation now (narration moved to local `say`,
    see generate_narration_audio). Kept with retry/backoff regardless --
    the free tier's text-model quota is generous but not infinite, and
    honoring the exact retryDelay Google's error body supplies is cheap
    insurance against a transient 429 here too."""
    url = f"https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={GEMINI_API_KEY}"
    for attempt in range(1, max_retries + 1):
        req = urllib.request.Request(
            url, data=json.dumps(body).encode("utf-8"),
            headers={"Content-Type": "application/json"}, method="POST")
        try:
            with urllib.request.urlopen(req, timeout=90) as resp:
                return json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as e:
            if e.code != 429 or attempt == max_retries:
                raise
            error_body = json.loads(e.read().decode("utf-8"))
            retry_delay_str = error_body.get("error", {}).get("details", [{}])[-1].get("retryDelay", "15s")
            match = re.match(r"([\d.]+)s", retry_delay_str)
            delay = float(match.group(1)) + 2 if match else 15.0  # +2s buffer past what Google asks for
            print(f"      Rate limited (attempt {attempt}/{max_retries}), waiting {delay:.0f}s...", file=sys.stderr)
            time.sleep(delay)
    raise RuntimeError("unreachable")


def generate_script(topic: str, grade: str) -> dict:
    """Asks Gemini for a structured lesson: title + ordered slides, each
    with a short on-screen caption and a spoken narration line. Generic
    across subjects -- originally written for the Spoken English pilot
    only (hardcoded "spoken-English lesson" framing), generalized when
    this started covering IT topics/Math/competitive-exam prep/Olympiad/
    Abacus too. Only a plain numeric grade ("6") gets the "Grade N
    student" framing -- anything else (grade="ALL" for ungraded IT
    content, grade="L1".."L5" for Abacus skill levels) would read as
    nonsense literally interpolated ("a Grade L1 student"), so those fall
    back to a generic audience instead."""
    audience = f"a Grade {grade} student" if grade.isdigit() else "a student"
    # Target AT LEAST 10 minutes of narration (~1600-2000+ words at a
    # natural ~150-160 wpm speaking rate): 16-20 slides x 90-130 words of
    # narration each, with buffer above the 10-minute floor rather than
    # landing right at it. The original 4-6 slides / 1-3 sentences produced
    # ~1-2 minute videos; a first revision to 10-14 slides / 4-6 sentences
    # still only reached ~5-10 min, short of the actual "at least 10 min"
    # requirement -- this is the second, stricter pass.
    prompt = (
        f"Write a detailed, lecture-style lesson for {audience} on this topic: {topic}\n\n"
        "You are the teacher here, not just a transcriber -- use real judgment about what keeps "
        f"{audience} genuinely engaged and learning, the way a good teacher paces a real lesson, "
        "rather than mechanically writing out every single word that gets spoken. The specific "
        "rule below exists to stop you from either extreme (a wall of text with no narration, or "
        "narration with nothing ever written down) -- apply it like a teacher would, not like a "
        "rigid formula.\n\n"
        "This needs to run AT LEAST 10 minutes as a video -- like a real, thorough course "
        "lecture covering the topic properly, not a quick summary. Break it into 16-20 slides, "
        "each covering one distinct sub-point in depth (more, smaller scenes rather than fewer, "
        "denser ones).\n\n"
        "Each slide is a list of \"beats\": one short thing written on the whiteboard (\"line\") "
        "together with what's said while it's on screen (\"sentence\"). How many beats a slide "
        "needs, and how long each \"sentence\" is, depends on what KIND of content that slide is:\n\n"
        "- EXPLAINING A CONCEPT (a definition, why something is true, context, a real-life "
        "example): write the key term, definition, or formula ONCE as a short \"line\", then let "
        "\"sentence\" be the FULL explanation for it -- several sentences of real teaching, "
        "examples, and elaboration, the way a teacher writes one heading on the board and then "
        "actually talks for a while about it, not a new line for every sentence. A concept slide "
        "like this typically needs only 1-3 beats.\n"
        "- WORKING THROUGH A PROBLEM STEP BY STEP (an actual calculation, equation manipulation, "
        "or numeric example): write EACH individual step as its own short \"line\" -- the specific "
        "number or operation for just that step -- paired with ONE sentence explaining just that "
        "step, so the writing and the explanation of that exact step happen together. A "
        "problem-solving slide like this typically needs 4-8 beats, one per step.\n\n"
        "Decide which mode fits each slide based on its actual content, not a fixed ratio across "
        "the whole lesson -- a lesson will naturally have both kinds of slides.\n\n"
        "For example, a concept slide might have ONE beat: {\"line\": \"Power Rule\\nd/dx(x^n) = n "
        "times x^(n-1)\", \"sentence\": \"The power rule lets us differentiate any power of x -- "
        "formally, the derivative with respect to x of x to the n equals n times x to the n minus "
        "one. This works for any real number n, including negative numbers and fractions, and it's "
        "one of the most useful shortcuts in all of calculus because it turns a slow limit "
        "calculation into simple arithmetic.\"} -- one written formula, a real multi-sentence "
        "explanation. A problem-solving slide working through 5 cubed times x to the fifth would "
        "instead have several short beats, one per step, each with its own one-sentence "
        "explanation of just that step.\n\n"
        "If this topic is a programming/coding question and a slide is best explained with an "
        "actual code snippet, that slide should have exactly ONE beat: \"line\" holds the real, "
        "correct, compilable code (use \\n for line breaks, plain indentation with spaces, no "
        "markdown code fences) and \"sentence\" holds the full walkthrough explanation of what the "
        "code does (multiple sentences, same as a concept beat); set that slide's \"isCode\" to "
        "true.\n\n"
        "- \"isCode\": true only for a code slide (see above), false for every other slide "
        "(including plain-English explanation slides about code)\n"
        "- \"isWorkedExample\": true only for a WORKING-THROUGH-A-PROBLEM-STEP-BY-STEP slide (see "
        "above) -- an actual numeric calculation or equation being solved with real numbers, step "
        "by step. False for every other slide (concept explanations, definitions, real-life "
        "context, intros/outros) even if the topic itself is mathematical -- a slide merely "
        "TALKING ABOUT a method, or setting up why it matters, is not itself solving anything.\n\n"
        "Two more requirements for the lesson as a whole, not just one slide:\n"
        "1. If this topic involves solving problems (math, arithmetic, reasoning, aptitude, "
        "finance, etc.), you MUST work through at least 2 full example problems completely, "
        "step by step, with the actual numbers and calculations shown on screen (as beats) and "
        "narrated out loud -- not just the method in the abstract and not just the final answer. "
        "Give each major step its own slide if the solution has several stages.\n"
        "2. Include at least one dedicated slide explaining a specific, concrete real-life "
        "situation where this exact concept is actually used -- something a student would "
        "recognize from daily life (shopping, travel, sports, cooking, construction, money, "
        "games, etc.), not a vague reference to 'real life' without a real example.\n\n"
        "Respond with ONLY a JSON object, no markdown formatting, no prose before or after, "
        "matching this exact schema:\n"
        "{\"title\": \"...\", \"slides\": [{\"isCode\": false, \"isWorkedExample\": false, \"beats\": "
        "[{\"line\": \"...\", \"sentence\": \"...\"}]}]}"
    )
    body = {
        "contents": [{"parts": [{"text": prompt}]}],
        "generationConfig": {
            "responseMimeType": "application/json",
            "responseSchema": {
                "type": "OBJECT",
                "properties": {
                    "title": {"type": "STRING"},
                    "slides": {
                        "type": "ARRAY",
                        "items": {
                            "type": "OBJECT",
                            "properties": {
                                "isCode": {"type": "BOOLEAN"},
                                "isWorkedExample": {"type": "BOOLEAN"},
                                "beats": {
                                    "type": "ARRAY",
                                    "items": {
                                        "type": "OBJECT",
                                        "properties": {
                                            "line": {"type": "STRING"},
                                            "sentence": {"type": "STRING"},
                                        },
                                        "required": ["line", "sentence"],
                                    },
                                },
                            },
                            "required": ["isCode", "isWorkedExample", "beats"],
                        },
                    },
                },
                "required": ["title", "slides"],
            },
        },
    }
    resp = gemini_request(TEXT_MODEL, body)
    text = resp["candidates"][0]["content"]["parts"][0]["text"]
    return json.loads(text)


def _synthesize_ssml_mp3(ssml: str, out_path: str, max_retries: int = 6) -> None:
    """One Polly neural call per SSML block. Deliberately ONE call per
    narration block (not one per sentence) -- an earlier prototype
    (prototype_polly_lesson.py) found that many small calls trips this
    account's Polly throttling, since the account only recently got Polly
    access (default, un-requested-increase TPS quota). Pacing between
    sentences still happens via embedded SSML <break> tags within that
    one request (see _ssml_for_sentences below), not separate calls.

    Retries with the same throttling-aware backoff the prototype proved
    out (longer, linear backoff keyed off "Throttling"/"TooManyRequests"
    in the error, not blind exponential) -- also covers this project's
    repeated local network instability talking to AWS this session, so an
    hours-long batch regeneration run doesn't die on one blip."""
    last_error = None
    for attempt in range(1, max_retries + 1):
        result = subprocess.run([
            "aws", "polly", "synthesize-speech",
            "--output-format", "mp3",
            "--voice-id", POLLY_VOICE_ID,
            "--engine", POLLY_ENGINE,
            "--text-type", "ssml",
            "--text", ssml,
            out_path,
        ], capture_output=True, text=True)
        if result.returncode == 0:
            return
        stderr = result.stderr.strip()
        last_error = stderr
        if "Throttling" in stderr or "TooManyRequests" in stderr or "ServiceUnavailable" in stderr:
            wait = 3 * attempt
            print(f"      Polly throttled (attempt {attempt}/{max_retries}), waiting {wait}s... "
                  f"[{stderr[:200]}]", file=sys.stderr)
        else:
            wait = 2 ** min(attempt, 5)
            print(f"      Polly synthesis failed (attempt {attempt}/{max_retries}): "
                  f"{stderr[:200]} -- retrying in {wait}s", file=sys.stderr)
        time.sleep(wait)
    raise RuntimeError(f"Polly synthesize-speech: exhausted retries -- {last_error}")


def _ssml_for_sentences(text: str, pause_ms: int, trailing_pause_ms: int = None) -> str:
    """Splits text at sentence boundaries and rejoins as one SSML <speak>
    block with a <break> after each sentence -- same pacing intent as the
    old `say`-era [[slnc N]] pauses, just expressed as real SSML since
    Polly has no `say`-style inline escape syntax. trailing_pause_ms
    (defaults to pause_ms if not given) controls the break after the
    VERY LAST sentence specifically, since callers want that one
    different from the inter-sentence pauses (or none at all)."""
    sentences = [s for s in re.split(r"(?<=[.!?])\s+", text.strip()) if s]
    if trailing_pause_ms is None:
        trailing_pause_ms = pause_ms
    parts = []
    for idx, sentence in enumerate(sentences):
        parts.append(xml_escape(sentence))
        pause = trailing_pause_ms if idx == len(sentences) - 1 else pause_ms
        if pause:
            parts.append(f'<break time="{pause}ms"/>')
    return f"<speak>{' '.join(parts)}</speak>"


# Safety margin under Polly's 3000-billed-character synchronous request
# cap -- a lesson script's blocks (90-130 words/slide per generate_script's
# own target) never realistically approach this, but a rare oversized
# concept beat falls back to per-sentence chunking + ffmpeg concat instead
# of a hard failure mid-batch.
MAX_SSML_TEXT_CHARS = 2800


def _synthesize_long_text_mp3(text: str, audio_path: str, pause_ms: int, trailing_pause_ms: int) -> None:
    """Fallback for text too long for one SSML request -- chunks at
    sentence boundaries into multiple Polly calls, concatenated via
    ffmpeg. Only hit for unusually long blocks; see MAX_SSML_TEXT_CHARS."""
    sentences = [s for s in re.split(r"(?<=[.!?])\s+", text.strip()) if s]
    workdir = os.path.dirname(audio_path)
    parts = []
    for idx, sentence in enumerate(sentences):
        pause = trailing_pause_ms if idx == len(sentences) - 1 else pause_ms
        part_path = os.path.join(workdir, f"{os.path.basename(audio_path)}.part{idx}.mp3")
        ssml = f"<speak>{xml_escape(sentence)}"
        if pause:
            ssml += f'<break time="{pause}ms"/>'
        ssml += "</speak>"
        _synthesize_ssml_mp3(ssml, part_path)
        parts.append(part_path)
    list_path = os.path.join(workdir, f"concat_{os.path.basename(audio_path)}.txt")
    with open(list_path, "w") as f:
        for p in parts:
            f.write(f"file '{p}'\n")
    subprocess.run([
        "ffmpeg", "-y", "-f", "concat", "-safe", "0", "-i", list_path,
        "-c", "copy", audio_path,
    ], check=True, capture_output=True)


def generate_narration_audio(text: str, audio_path: str) -> float:
    """Narrates one slide's full text (all its beats' sentences joined)
    via AWS Polly's Kajal neural voice (en-IN) -- one Polly call for the
    whole block, with a 550ms SSML <break> after each sentence boundary
    (not after the very last one -- same as the old `say`-based pacing)
    so it reads as someone pausing to let a point land rather than
    rushed, flat TTS. Returns duration in seconds via ffprobe."""
    if len(text) > MAX_SSML_TEXT_CHARS:
        _synthesize_long_text_mp3(text, audio_path, pause_ms=550, trailing_pause_ms=0)
    else:
        ssml = _ssml_for_sentences(text, pause_ms=550, trailing_pause_ms=0)
        _synthesize_ssml_mp3(ssml, audio_path)
    return ffprobe_duration(audio_path)


def generate_sentence_audio(sentence: str, audio_path: str) -> float:
    """Narrates ONE beat's sentence (not a whole multi-sentence block)
    via one Polly call. Used by the whiteboard pipeline so each beat's
    on-screen duration is tied to the EXACT measured duration of its own
    audio -- not a guessed fraction of some much longer block's total
    duration. Earlier versions asked Gemini for one caption block plus
    one narration block and tried to make their line/sentence counts
    match after the fact, which an LLM is bad at (counting and keeping
    two independently-generated texts in sync); asking for pre-paired
    {line, sentence} beats directly (see generate_script) fixed that at
    the source instead of patching around it here.

    A "beat" isn't always literally one sentence -- concept beats
    intentionally hold several sentences of real explanation under one
    written line (see generate_script's concept-vs-problem-solving
    distinction), so this still injects a pause after each internal
    sentence boundary (450ms), plus a slightly longer one (400ms) after
    the very last sentence -- otherwise a 3-4 sentence concept beat would
    read as one rushed run-on block."""
    if len(sentence) > MAX_SSML_TEXT_CHARS:
        _synthesize_long_text_mp3(sentence, audio_path, pause_ms=450, trailing_pause_ms=400)
    else:
        ssml = _ssml_for_sentences(sentence, pause_ms=450, trailing_pause_ms=400)
        _synthesize_ssml_mp3(ssml, audio_path)
    return ffprobe_duration(audio_path)


def render_slide_image(caption: str, index: int, total: int, png_path: str, is_code: bool = False) -> None:
    """Simple text-on-background slide -- no AI image generation, just a
    styled caption card, consistent across every lesson. Code slides (the
    programming-interview-question lessons) get a distinct rendering path:
    monospace, left-aligned, preserving the model's own line breaks --
    running code through the prose path's centered word-wrap would
    scramble indentation and make it unreadable."""
    from PIL import Image, ImageDraw, ImageFont

    img = Image.new("RGB", SLIDE_SIZE, SLIDE_BG)
    draw = ImageDraw.Draw(img)

    # Accent bar across the top, matches the app's primary color.
    draw.rectangle([0, 0, SLIDE_SIZE[0], 10], fill=SLIDE_ACCENT)

    small_font_path = "/System/Library/Fonts/Helvetica.ttc"
    try:
        small_font = ImageFont.truetype(small_font_path, 28)
    except OSError:
        small_font = ImageFont.load_default()

    if is_code:
        # A code-editor-like panel: dark card, monospace, left-aligned,
        # preserving the model's own \n line breaks instead of re-wrapping.
        mono_path = "/System/Library/Fonts/Monaco.ttf" if os.path.exists("/System/Library/Fonts/Monaco.ttf") else "/System/Library/Fonts/Menlo.ttc"
        try:
            code_font = ImageFont.truetype(mono_path, 32)
        except OSError:
            code_font = ImageFont.load_default()

        raw_lines = caption.split("\n")
        # Long single lines (no \n from the model) still need wrapping, just
        # on code's own terms -- break on whitespace, indent continuations.
        lines = []
        for raw_line in raw_lines:
            if draw.textlength(raw_line, font=code_font) <= SLIDE_SIZE[0] - 120:
                lines.append(raw_line)
                continue
            words, current = raw_line.split(" "), ""
            for word in words:
                trial = (current + " " + word).strip()
                if draw.textlength(trial, font=code_font) > SLIDE_SIZE[0] - 120:
                    lines.append(current)
                    current = "    " + word
                else:
                    current = trial
            if current:
                lines.append(current)

        line_height = 42
        panel_padding = 30
        panel_top = max(60, (SLIDE_SIZE[1] - len(lines) * line_height) // 2 - panel_padding)
        panel_bottom = min(SLIDE_SIZE[1] - 60, panel_top + len(lines) * line_height + panel_padding * 2)
        draw.rounded_rectangle(
            [60, panel_top, SLIDE_SIZE[0] - 60, panel_bottom],
            radius=12, fill=(30, 41, 59),
        )

        y = panel_top + panel_padding
        for line in lines:
            draw.text((60 + panel_padding, y), line, font=code_font, fill=(226, 232, 240))
            y += line_height
    else:
        font_path = "/System/Library/Fonts/Helvetica.ttc"
        try:
            font = ImageFont.truetype(font_path, 56)
        except OSError:
            font = ImageFont.load_default()

        # Wrap caption text to fit the slide width.
        words = caption.split()
        lines, current = [], ""
        for word in words:
            trial = (current + " " + word).strip()
            if draw.textlength(trial, font=font) > SLIDE_SIZE[0] - 160:
                lines.append(current)
                current = word
            else:
                current = trial
        if current:
            lines.append(current)

        line_height = 72
        total_height = line_height * len(lines)
        y = (SLIDE_SIZE[1] - total_height) // 2
        for line in lines:
            w = draw.textlength(line, font=font)
            x = (SLIDE_SIZE[0] - w) // 2
            draw.text((x, y), line, font=font, fill=SLIDE_TEXT)
            y += line_height

    draw.text((40, SLIDE_SIZE[1] - 50), f"{index} / {total}", font=small_font, fill=(148, 163, 184))

    img.save(png_path)


# 2026-10-20: topic-relevant icon shown fixed in the right-hand third of
# every whiteboard frame -- added after the user flagged that frames were
# mostly empty whitespace (text crammed to the left, nothing else on
# screen). Deliberately simple flat LINE icons (circles/rects/lines), not
# an attempt at a realistic illustration -- that's a different, much safer
# bar than the pen/hand icon's earlier struggle (see _paste_hand_icon):
# viewers have no strong expectation of exactly what a "simple travel
# icon" looks like the way they do a human hand, so this doesn't carry
# the same risk of reading as obviously wrong.
ICON_SIZE = 230
ICON_CENTER_X = SLIDE_SIZE[0] - 60 - ICON_SIZE // 2
ICON_CENTER_Y = SLIDE_SIZE[1] // 2


def _draw_icon_speech_bubble(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    w, h = s, round(s * 0.68)
    x0, y0 = cx - w // 2, cy - h // 2 - 10
    draw.rounded_rectangle([x0, y0, x0 + w, y0 + h], radius=24, outline=color, width=7)
    draw.polygon([(cx - 36, y0 + h), (cx - 10, y0 + h + 36), (cx + 14, y0 + h)], fill=color)
    for dx in (-36, 0, 36):
        draw.ellipse([cx + dx - 8, cy - 18, cx + dx + 8, cy - 2], fill=color)


def _draw_icon_people(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    for dx, r in ((-s * 0.18, s * 0.17), (s * 0.18, s * 0.17)):
        head_cy = cy - s * 0.22
        draw.ellipse([cx + dx - r, head_cy - r, cx + dx + r, head_cy + r], outline=color, width=7)
        body_top = head_cy + r + 6
        draw.arc([cx + dx - r * 1.7, body_top, cx + dx + r * 1.7, body_top + r * 3.2],
                  start=180, end=360, fill=color, width=7)


def _draw_icon_plane(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    draw.line([cx - s * 0.42, cy, cx + s * 0.42, cy], fill=color, width=8)
    draw.polygon([(cx + s * 0.42, cy), (cx + s * 0.22, cy - s * 0.12), (cx + s * 0.22, cy + s * 0.12)],
                 fill=color)
    draw.polygon([(cx - s * 0.02, cy - s * 0.04), (cx - s * 0.26, cy - s * 0.28), (cx - s * 0.1, cy - s * 0.04)],
                 fill=color)
    draw.polygon([(cx - s * 0.02, cy + s * 0.04), (cx - s * 0.26, cy + s * 0.28), (cx - s * 0.1, cy + s * 0.04)],
                 fill=color)


def _draw_icon_bag(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    w, h = s * 0.55, s * 0.5
    x0, y0 = cx - w / 2, cy - h / 2 + s * 0.08
    draw.rounded_rectangle([x0, y0, x0 + w, y0 + h], radius=10, outline=color, width=7)
    draw.arc([cx - w * 0.3, y0 - h * 0.5, cx + w * 0.3, y0 + h * 0.2], start=180, end=360,
              fill=color, width=7)


def _draw_icon_phone(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    w, h = s * 0.32, s * 0.6
    x0, y0 = cx - w / 2, cy - h / 2
    draw.rounded_rectangle([x0, y0, x0 + w, y0 + h], radius=18, outline=color, width=7)
    draw.line([cx - w * 0.15, y0 + h - 18, cx + w * 0.15, y0 + h - 18], fill=color, width=5)


def _draw_icon_food(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    r = s * 0.28
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], outline=color, width=7)
    fx = cx - r - 34
    draw.line([fx, cy - r - 10, fx, cy + r + 10], fill=color, width=6)
    for off in (-14, 0, 14):
        draw.line([fx + off, cy - r - 10, fx + off, cy - r + 36], fill=color, width=5)
    kx = cx + r + 34
    draw.line([kx, cy - r - 10, kx, cy + r + 10], fill=color, width=6)


def _draw_icon_briefcase(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    w, h = s * 0.62, s * 0.42
    x0, y0 = cx - w / 2, cy - h / 2 + s * 0.06
    draw.rounded_rectangle([x0, y0, x0 + w, y0 + h], radius=10, outline=color, width=7)
    draw.rounded_rectangle([cx - w * 0.16, y0 - h * 0.35, cx + w * 0.16, y0 + 6], radius=6,
                            outline=color, width=6)
    draw.line([x0, cy + s * 0.02, x0 + w, cy + s * 0.02], fill=color, width=5)


def _draw_icon_map_pin(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    r = s * 0.22
    top = cy - s * 0.3
    draw.ellipse([cx - r, top - r, cx + r, top + r], outline=color, width=7)
    draw.ellipse([cx - r * 0.35, top - r * 0.35, cx + r * 0.35, top + r * 0.35], fill=color)
    draw.polygon([(cx - r * 0.85, top + r * 0.6), (cx + r * 0.85, top + r * 0.6), (cx, cy + s * 0.32)],
                 outline=color, width=7)


def _draw_icon_envelope(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    w, h = s * 0.6, s * 0.42
    x0, y0 = cx - w / 2, cy - h / 2
    draw.rounded_rectangle([x0, y0, x0 + w, y0 + h], radius=8, outline=color, width=7)
    draw.line([x0, y0, cx, cy + h * 0.1], fill=color, width=6)
    draw.line([x0 + w, y0, cx, cy + h * 0.1], fill=color, width=6)


def _draw_icon_medical(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    r = s * 0.32
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], outline=color, width=7)
    draw.line([cx, cy - r * 0.5, cx, cy + r * 0.5], fill=color, width=9)
    draw.line([cx - r * 0.5, cy, cx + r * 0.5, cy], fill=color, width=9)


def _draw_icon_clock(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    r = s * 0.32
    draw.ellipse([cx - r, cy - r, cx + r, cy + r], outline=color, width=7)
    draw.line([cx, cy, cx, cy - r * 0.6], fill=color, width=6)
    draw.line([cx, cy, cx + r * 0.4, cy + r * 0.25], fill=color, width=6)


def _draw_icon_book(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    w, h = s * 0.56, s * 0.42
    x0, y0 = cx - w / 2, cy - h / 2
    draw.rounded_rectangle([x0, y0, x0 + w, y0 + h], radius=8, outline=color, width=7)
    draw.line([cx, y0, cx, y0 + h], fill=color, width=6)
    for yo in (h * 0.3, h * 0.6):
        draw.line([x0 + 14, y0 + yo, cx - 10, y0 + yo], fill=color, width=4)
        draw.line([cx + 10, y0 + yo, x0 + w - 14, y0 + yo], fill=color, width=4)


def _draw_icon_fingers(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    palm_w, palm_h = s * 0.4, s * 0.3
    palm_top = cy + s * 0.05
    draw.rounded_rectangle([cx - palm_w / 2, palm_top, cx + palm_w / 2, palm_top + palm_h],
                            radius=14, outline=color, width=6)
    finger_h = s * 0.3
    for dx in (-0.14, -0.047, 0.047, 0.14):
        fx = cx + dx * s
        draw.rounded_rectangle([fx - 11, palm_top - finger_h, fx + 11, palm_top + 8], radius=10,
                                outline=color, width=5)
    draw.rounded_rectangle([cx - palm_w / 2 - 26, palm_top + palm_h * 0.25,
                             cx - palm_w / 2 + 8, palm_top + palm_h * 0.25 + s * 0.16],
                            radius=10, outline=color, width=5)


def _draw_icon_grid(draw, cx: int, cy: int, s: int, color=WHITEBOARD_INK) -> None:
    half = s * 0.26
    draw.rectangle([cx - half, cy - half, cx + half, cy + half], outline=color, width=6)
    draw.line([cx - half, cy, cx + half, cy], fill=color, width=5)
    draw.line([cx, cy - half, cx, cy + half], fill=color, width=5)
    draw.line([cx - half, cy - half, cx + half, cy + half], fill=color, width=3)
    draw.line([cx - half, cy + half, cx + half, cy - half], fill=color, width=3)


_TOPIC_ICONS = {
    "plane": (_draw_icon_plane, ("travel", "airport", "flight", "hotel", "taxi")),
    "bag": (_draw_icon_bag, ("shop", "bargain", "market")),
    "phone": (_draw_icon_phone, ("phone", "call")),
    "food": (_draw_icon_food, ("restaurant", "food", "order", "eat")),
    "briefcase": (_draw_icon_briefcase, ("interview", "job", "workplace", "professional email",
                                         "polity", "constitution", "government", "governance",
                                         "economy", "scheme", "awareness", "rbi", "monetary",
                                         "budget", "trade", "organization", "finance", "economic")),
    "map_pin": (_draw_icon_map_pin, ("direction", "geography", "district", "river", "telangana")),
    "envelope": (_draw_icon_envelope, ("email", "post office", "banking")),
    "medical": (_draw_icon_medical, ("doctor", "emergency", "health", "biology", "disease", "human body")),
    "people": (_draw_icon_people, ("family", "relationship", "introduc", "small talk", "compliment")),
    "clock": (_draw_icon_clock, ("routine", "number", "date", "time", "current affairs",
                                 "distance", "speed", "boat", "stream", "pipe", "cistern")),
    "book": (_draw_icon_book, ("idiom", "pronunciation", "filler", "connector", "vocabulary",
                               "history", "ancient", "medieval", "freedom", "movement", "culture",
                               "heritage", "award", "sport", "space", "defence", "symbol",
                               "chemistry", "environmental", "science and technology", "summit")),
    "fingers": (_draw_icon_fingers, ("finger", "counting")),
    "grid": (_draw_icon_grid, ("multipl", "crisscross", "urdhva", "nikhilam", "square", "cube",
                               "divi", "equation", "fraction", "percentage", "sutra", "duplex",
                               "factoriz", "trigonometric", "polynomial", "digit-sum", "digit sum",
                               "computer", "data", "internet", "network", "cyber", "database",
                               "operating system", "profit", "loss", "discount", "interest",
                               "ratio", "proportion", "average", "mixture", "alligation",
                               "age-based", "mensuration", "coordinate geometry", "hcf", "lcm",
                               "number system")),
}


def icon_type_for_topic(text: str) -> str:
    """Keyword match against a lesson's topic+module text -> icon type key.
    Falls back to "speech_bubble" (generic, fits any spoken-language
    content) when nothing matches -- always resolves to something
    rather than leaving the icon area blank."""
    lowered = text.lower()
    for icon_key, (_, keywords) in _TOPIC_ICONS.items():
        if any(kw in lowered for kw in keywords):
            return icon_key
    return "speech_bubble"


def _draw_topic_icon(draw, icon_type: str, cx: int, cy: int, size: int, color=WHITEBOARD_INK) -> None:
    fn = _TOPIC_ICONS.get(icon_type, (_draw_icon_speech_bubble, ()))[0]
    fn(draw, cx, cy, size, color=color)


# 2026-10-20: colorful icon-led static card for conversational subjects
# (Spoken English, Public Speaking) -- the user explicitly asked that the
# whiteboard "handwriting" animation be reserved for actual
# problem-solving content only, and wanted something "very interesting"
# for the content that doesn't fit that (especially for government-school
# students, who may have less exposure to English and lean more on visual
# cues). Warm background + a large colored icon badge, distinct from both
# the dark technical-card style and the plain whiteboard style.
SCENE_BG = (255, 250, 240)
SCENE_PALETTE = [
    (37, 99, 235),   # blue
    (220, 38, 38),   # coral red
    (217, 119, 6),   # amber/gold
    (5, 150, 105),   # teal green
    (124, 58, 237),  # purple
    (219, 39, 119),  # pink
]


def _scene_accent_for_icon(icon_type: str) -> tuple:
    # Stable per icon type (not random per beat) -- every beat in a given
    # lesson that shares a topic icon also shares its accent color, so a
    # single lesson doesn't flicker through unrelated colors.
    return SCENE_PALETTE[hash(icon_type) % len(SCENE_PALETTE)]


def render_scene_slide(caption: str, icon_type: str, index: int, total: int, png_path: str) -> None:
    """One colorful card per beat: a large icon in a colored circle badge,
    with the beat's line in big, bold, friendly text below it. No
    animation -- built straight into a clip via the existing
    build_slide_clip, same as the plain dark-card path, just a different
    visual style aimed at young/lower-English-exposure learners rather
    than developers or exam-prep content."""
    from PIL import Image, ImageDraw, ImageFont

    img = Image.new("RGB", SLIDE_SIZE, SCENE_BG)
    draw = ImageDraw.Draw(img)
    accent = _scene_accent_for_icon(icon_type)

    badge_r = 150
    badge_cx, badge_cy = SLIDE_SIZE[0] // 2, 210
    draw.ellipse([badge_cx - badge_r, badge_cy - badge_r, badge_cx + badge_r, badge_cy + badge_r], fill=accent)
    _draw_topic_icon(draw, icon_type, badge_cx, badge_cy, round(badge_r * 1.3), color=(255, 255, 255))

    font_path = "/System/Library/Fonts/Helvetica.ttc"
    try:
        font = ImageFont.truetype(font_path, 54)
    except OSError:
        font = ImageFont.load_default()
    small_font_path = font_path
    try:
        small_font = ImageFont.truetype(small_font_path, 28)
    except OSError:
        small_font = ImageFont.load_default()

    # Respects the model's own \n breaks as hard line breaks, same as the
    # dark-card/whiteboard renderers -- see their comments for why.
    lines = []
    for raw_line in caption.split("\n"):
        words = raw_line.split()
        if not words:
            lines.append("")
            continue
        current = ""
        for word in words:
            trial = (current + " " + word).strip()
            if draw.textlength(trial, font=font) > SLIDE_SIZE[0] - 180:
                lines.append(current)
                current = word
            else:
                current = trial
        if current:
            lines.append(current)

    line_height = 68
    text_top = badge_cy + badge_r + 50
    for line in lines:
        w = draw.textlength(line, font=font)
        x = (SLIDE_SIZE[0] - w) // 2
        draw.text((x, text_top), line, font=font, fill=WHITEBOARD_INK)
        text_top += line_height

    draw.text((40, SLIDE_SIZE[1] - 50), f"{index} / {total}", font=small_font, fill=(150, 130, 110))
    img.save(png_path)


# 2026-10-20: the "multiply by 9" Vedic finger trick specifically asked
# for an animated hand with a finger actually folding down, not just a
# static icon -- aimed at Grade 1-5 students who need to SEE the physical
# motion, not just read an explanation of it. Deterministic and
# number-driven (see finger_number_for_multiply_by_9 below), same
# guaranteed-correct principle as every other diagram here -- never drawn
# unless the exact multiplier is confidently parsed from the beat's own
# text, otherwise the caller falls back to the plain static icon instead
# of risking an animated diagram with the WRONG finger folded.
_MULTIPLY_BY_9_PATTERN = __import__("re").compile(r"\b9\s*[×x]\s*(\d{1,2})\b")


def finger_number_for_multiply_by_9(text: str) -> Optional[int]:
    """Extracts N from a beat's own line text for the "9 x N" finger
    trick (e.g. "9 x 3 = 27") -- returns None (no animation, caller falls
    back to the static icon) if no confident "9 x N" pattern is found, or
    N is out of the trick's valid 1-10 range."""
    match = _MULTIPLY_BY_9_PATTERN.search(text)
    if not match:
        return None
    n = int(match.group(1))
    return n if 1 <= n <= 10 else None


_HAND_SKIN = (240, 196, 150)
_HAND_OUTLINE = (139, 90, 43)

# Relative (length, width) of each finger type vs. the middle finger --
# real hand proportions, not 10 identical bars, so this actually reads as
# a hand rather than a picket fence. Keyed by finger NAME so the same
# spec drives both hands regardless of left/right ordering below.
_FINGER_SPEC = {
    "pinky":  (0.62, 0.86),
    "ring":   (0.86, 0.96),
    "middle": (1.00, 1.00),
    "index":  (0.84, 0.96),
    "thumb":  (0.50, 1.35),
}
# Left hand reads pinky->thumb left to right, right hand mirrors it
# (thumb->pinky) so the two thumbs sit adjacent in the middle -- the way
# this trick is actually demonstrated (both hands held up, palms facing
# the viewer, thumbs together), not two identical rows.
_LEFT_HAND_ORDER = ["pinky", "ring", "middle", "index", "thumb"]
_RIGHT_HAND_ORDER = ["thumb", "index", "middle", "ring", "pinky"]


def _draw_finger_fold_animation(draw, cx: int, cy: int, size: int, progress: float, n: int,
                                 highlight: dict = None) -> None:
    """Two hands, five digits each, numbered 1-10 left to right (left
    pinky=1 ... left thumb=5, right thumb=6 ... right pinky=10) -- the
    nth digit visibly folds down as `progress` advances (0.0 start, 1.0
    fully folded; n=0 folds nothing, used for a 'before' panel). Matches
    the real trick: digits to the LEFT of the fold = tens digit, digits
    to the RIGHT = units digit of 9 x n.

    `highlight`, if given, maps 1-based digit index -> RGB fill color,
    overriding the default skin tone for that one digit (used to color
    the tens-group/units-group fingers so the diagram visualizes the
    counting step, not just the fold)."""
    highlight = highlight or {}
    finger_w = size * 0.08
    gap = size * 0.016
    hand_gap = size * 0.09
    max_finger_h = size * 0.34
    palm_h = size * 0.13
    palm_pad = size * 0.016

    row_w = 5 * finger_w + 4 * gap
    palm_w = row_w + 2 * palm_pad
    total_w = 2 * palm_w + hand_gap
    start_x = cx - total_w / 2
    palm_top_y = cy + size * 0.14
    palm_bottom_y = palm_top_y + palm_h

    fold_amount = min(1.0, progress * 1.7)  # finishes folding before the narration beat ends

    idx = 0  # 1-based digit index across both hands, left to right
    for hand_i, (order, hand_x0) in enumerate((
        (_LEFT_HAND_ORDER, start_x),
        (_RIGHT_HAND_ORDER, start_x + palm_w + hand_gap),
    )):
        wrist_inset = palm_w * 0.1
        draw.polygon(
            [(hand_x0, palm_top_y), (hand_x0 + palm_w, palm_top_y),
             (hand_x0 + palm_w - wrist_inset, palm_bottom_y), (hand_x0 + wrist_inset, palm_bottom_y)],
            outline=_HAND_OUTLINE, fill=_HAND_SKIN, width=4,
        )

        row_x0 = hand_x0 + palm_pad
        for slot, finger in enumerate(order):
            idx += 1
            length_frac, width_frac = _FINGER_SPEC[finger]
            fw = finger_w * width_frac
            fx = row_x0 + slot * (finger_w + gap) + finger_w / 2
            is_folded = idx == n
            fill = SLIDE_ACCENT if is_folded else highlight.get(idx, _HAND_SKIN)

            if finger == "thumb":
                # Shorter, wider, attached lower on the palm, leaning
                # toward the OTHER hand -- a slanted quad instead of a
                # vertical capsule is what actually makes it read as a
                # thumb rather than a fifth identical finger.
                attach_y = palm_top_y + palm_h * 0.6
                h = max_finger_h * length_frac * (1 - fold_amount * 0.75) if is_folded else max_finger_h * length_frac
                lean = fw * (0.9 if hand_i == 0 else -0.9)
                tip_x = fx + lean
                draw.polygon(
                    [(fx - fw / 2, attach_y), (fx + fw / 2, attach_y),
                     (tip_x + fw / 2.2, attach_y - h), (tip_x - fw / 2.2, attach_y - h)],
                    outline=_HAND_OUTLINE, fill=fill, width=4,
                )
                draw.ellipse(
                    [tip_x - fw / 2.2, attach_y - h - fw / 2.2, tip_x + fw / 2.2, attach_y - h + fw / 2.2],
                    outline=_HAND_OUTLINE, fill=fill, width=4,
                )
                continue

            h = max_finger_h * length_frac * (1 - fold_amount * 0.8) if is_folded else max_finger_h * length_frac
            top_y = palm_top_y - h
            draw.rounded_rectangle(
                [fx - fw / 2, top_y, fx + fw / 2, palm_top_y + 6],
                radius=fw / 2, outline=_HAND_OUTLINE, width=4, fill=fill,
            )
            if not is_folded:
                # Knuckle crease + fingernail -- only drawn upright, since a
                # folded finger is flattened down and these would just
                # clutter the fold.
                knuckle_y = top_y + h * 0.42
                draw.line([fx - fw / 2 + 3, knuckle_y, fx + fw / 2 - 3, knuckle_y],
                          fill=_HAND_OUTLINE, width=2)
                nail_h = h * 0.2
                draw.rounded_rectangle(
                    [fx - fw * 0.26, top_y + 5, fx + fw * 0.26, top_y + 5 + nail_h],
                    radius=fw * 0.2, outline=_HAND_OUTLINE, width=2,
                )


def render_whiteboard_frames(caption: str, index: int, total: int, frames_dir: str, num_frames: int,
                              icon_type: str = "speech_bubble", finger_fold_n: Optional[int] = None) -> None:
    """Renders a short 'handwriting' animation for one slide: the caption
    text appears progressively, as if being written on a whiteboard, with
    a simple pen+hand icon tracking the current writing position, plus a
    fixed topic-relevant icon in the right third of frame (see
    icon_type_for_topic). Used for MATH problem-solving slides
    specifically (see generate_course.py's `whiteboard` flag) -- the user
    asked for "someone solving the problem" visually, not just static
    text.

    finger_fold_n, when set, replaces the static topic icon with the
    animated finger-fold diagram for that exact multiplier (see
    _draw_finger_fold_animation) -- only passed by the caller when
    finger_number_for_multiply_by_9() confidently parsed a real number
    from this exact beat's own text."""
    from PIL import Image, ImageDraw, ImageFont

    # MarkerFelt, not Helvetica -- a clean print font made the revealed
    # text look like a cursor uncovering pre-existing typed text rather
    # than something actually being written, no matter how good the pen
    # icon was. MarkerFelt is a real macOS system font (bold, legible,
    # genuinely reads as marker-on-whiteboard), not a licensing risk like
    # the earlier hand-asset search.
    font_path = "/System/Library/Fonts/MarkerFelt.ttc"
    try:
        font = ImageFont.truetype(font_path, 50)
    except OSError:
        font = ImageFont.load_default()
    small_font_path = "/System/Library/Fonts/Helvetica.ttc"
    try:
        small_font = ImageFont.truetype(small_font_path, 28)
    except OSError:
        small_font = ImageFont.load_default()

    probe_img = Image.new("RGB", SLIDE_SIZE, WHITEBOARD_BG)
    probe_draw = ImageDraw.Draw(probe_img)

    # Wrap once against the FULL caption so line breaks never shift
    # between frames as more text gets revealed. Respects the model's own
    # \n breaks as hard line breaks (e.g. "Power Rule" / the formula / a
    # key point each get their own line) -- caption.split() alone would
    # collapse those into one whitespace-separated stream and rewrap
    # purely by width, destroying the heading/formula/point structure the
    # prompt specifically asks for.
    lines = []
    for raw_line in caption.split("\n"):
        words = raw_line.split()
        if not words:
            lines.append("")
            continue
        current = ""
        # Wrap width leaves room for the fixed topic icon on the right
        # (see ICON_CENTER_X/ICON_SIZE) -- narrower than the full slide
        # width, not the near-full-width wrap this used before the icon
        # existed.
        text_max_width = ICON_CENTER_X - ICON_SIZE // 2 - 140
        for word in words:
            trial = (current + " " + word).strip()
            if probe_draw.textlength(trial, font=font) > text_max_width:
                lines.append(current)
                current = word
            else:
                current = trial
        if current:
            lines.append(current)

    line_height = 86  # extra headroom above the default font height so the hand/pen icon (see _draw_pen_icon) never reaches up into the line above it
    total_height = line_height * len(lines)
    top_y = max(90, (SLIDE_SIZE[1] - total_height) // 2)
    total_chars = max(1, sum(len(l) for l in lines))

    for frame_no in range(1, num_frames + 1):
        # Floating-point progress, not rounded to whole characters -- lets
        # the CURRENT character reveal via a left-to-right wipe instead of
        # popping in fully formed the instant its turn comes up. Not true
        # stroke-order tracing (that needs font glyph-outline extraction,
        # out of scope here), but a real step up from "the whole letter
        # just appears," which read as text spawning at a moving cursor
        # rather than something being written.
        progress_f = total_chars * (frame_no / num_frames)

        img = Image.new("RGB", SLIDE_SIZE, WHITEBOARD_BG)
        draw = ImageDraw.Draw(img)
        draw.rectangle([18, 18, SLIDE_SIZE[0] - 18, SLIDE_SIZE[1] - 18], outline=(190, 190, 190), width=6)
        if finger_fold_n is not None:
            _draw_finger_fold_animation(draw, ICON_CENTER_X, ICON_CENTER_Y, ICON_SIZE,
                                         frame_no / num_frames, finger_fold_n)
        else:
            _draw_topic_icon(draw, icon_type, ICON_CENTER_X, ICON_CENTER_Y, ICON_SIZE)

        remaining_f = progress_f
        pen_x, pen_y = 100, top_y
        for li, line in enumerate(lines):
            y = top_y + li * line_height
            if remaining_f <= 0:
                break
            full_chars = min(len(line), int(remaining_f))
            shown_full = line[:full_chars]
            if shown_full:
                draw.text((100, y), shown_full, font=font, fill=WHITEBOARD_INK)
            x_cursor = 100 + (draw.textlength(shown_full, font=font) if shown_full else 0)
            pen_x, pen_y = x_cursor, y

            consumed = full_chars
            if full_chars < len(line):
                partial_frac = remaining_f - full_chars
                if partial_frac > 0.05:
                    next_char = line[full_chars]
                    char_w = max(1, round(draw.textlength(next_char, font=font)))
                    temp = Image.new("RGBA", (char_w + 6, line_height), (0, 0, 0, 0))
                    ImageDraw.Draw(temp).text((0, 0), next_char, font=font, fill=WHITEBOARD_INK)
                    reveal_w = max(1, round(char_w * partial_frac))
                    cropped = temp.crop((0, 0, reveal_w, line_height))
                    img.paste(cropped, (round(x_cursor), y), cropped)
                    pen_x = x_cursor + reveal_w
                    pen_y = y
                    consumed += partial_frac
            remaining_f -= consumed

        # Small hand wobble while actively writing (not once the line is
        # finished and the pen is just holding position) -- a perfectly
        # smooth glide read as "a cursor sliding," not a hand forming
        # letters. Two combined sine waves at different frequencies give
        # an organic tremor instead of one obviously-repeating wave.
        if progress_f < total_chars:
            bob_y = 5 * math.sin(frame_no * 0.9) + 2 * math.sin(frame_no * 2.3 + 1.0)
            bob_x = 2 * math.sin(frame_no * 1.7 + 0.5)
        else:
            bob_y = bob_x = 0
        _paste_hand_icon(img, pen_x + bob_x, pen_y + 28 + bob_y)
        draw.text((40, SLIDE_SIZE[1] - 50), f"{index} / {total}", font=small_font, fill=(170, 170, 170))
        img.save(os.path.join(frames_dir, f"frame_{frame_no:04d}.png"))


_PEN_HAND_ASSET = None


def _paste_hand_icon(img, x: float, y: float, height: int = 160) -> None:
    """Pastes a real hand+pencil illustration so its pencil tip lands at
    (x, y) -- replaces an earlier run of purely-procedural Pillow shapes
    (circles, then oriented capsules, then a seamless fist silhouette)
    that went through several rounds with the user and never read as
    convincing; a real illustrated asset was the only thing that actually
    matched what they wanted.

    Source: assets/pen_hand.png, a cleaned/isolated crop (background and
    surrounding decorations removed, see the extraction done this session)
    of a vector illustration downloaded from Magnific (Freepik's current
    rebranded name) under its free tier, used with the user's explicit
    go-ahead. The free tier requires a visible "Designed by Magnific"
    credit with a link somewhere in the product -- that attribution still
    needs to be added to the app, not just here.

    Fixed orientation (no per-frame rotation) -- the asset's native tilt
    already reads as a natural writing grip and matches this pipeline's
    existing fixed tip-to-tail direction, so there is no rotation-anchor
    math to get right, unlike an earlier rotation-based design that was
    considered and dropped in favor of this simpler fixed-angle approach.
    """
    global _PEN_HAND_ASSET
    if _PEN_HAND_ASSET is None:
        from PIL import Image
        asset_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), "assets", "pen_hand.png")
        native = Image.open(asset_path).convert("RGBA")
        scale = height / native.height
        scaled = native.resize((max(1, round(native.width * scale)), height), Image.LANCZOS)
        # Pencil-tip pixel in the source asset (764x825 -- re-trimmed
        # after removing the blob backdrop, see the asset's own history),
        # found by locating the leftmost opaque pixel -- the tip is the
        # image's leftmost point since the pencil extends furthest left.
        nib_x, nib_y = 0 * scale, 109 * scale
        _PEN_HAND_ASSET = (scaled, nib_x, nib_y)

    scaled, nib_x, nib_y = _PEN_HAND_ASSET
    img.paste(scaled, (round(x - nib_x), round(y - nib_y)), scaled)


def build_whiteboard_clip(frames_dir: str, num_frames: int, fps: int, audio_path: str,
                           audio_duration: float, out_path: str, workdir: str) -> None:
    """Assembles the per-frame 'writing' animation into a clip matching
    the slide's actual narration length: the written frames play for
    num_frames/fps seconds, then the fully-written final frame holds
    static for the rest of the narration (same as a real teacher writing,
    then continuing to talk while it stays on the board)."""
    writing_video = os.path.join(workdir, f"writing_{os.path.basename(out_path)}.mp4")
    subprocess.run([
        "ffmpeg", "-y", "-framerate", str(fps),
        "-i", os.path.join(frames_dir, "frame_%04d.png"),
        "-c:v", "libx264", "-pix_fmt", "yuv420p", writing_video,
    ], check=True, capture_output=True)

    write_duration = num_frames / fps
    hold_duration = audio_duration - write_duration
    silent_video = writing_video
    if hold_duration > 0.05:
        last_frame = os.path.join(frames_dir, f"frame_{num_frames:04d}.png")
        hold_video = os.path.join(workdir, f"hold_{os.path.basename(out_path)}.mp4")
        subprocess.run([
            "ffmpeg", "-y", "-loop", "1", "-i", last_frame, "-t", f"{hold_duration:.3f}",
            "-c:v", "libx264", "-pix_fmt", "yuv420p", "-r", str(fps), hold_video,
        ], check=True, capture_output=True)
        silent_video = os.path.join(workdir, f"silent_{os.path.basename(out_path)}.mp4")
        concat_clips([writing_video, hold_video], silent_video, workdir)

    subprocess.run([
        "ffmpeg", "-y", "-i", silent_video, "-i", audio_path,
        "-c:v", "copy", "-c:a", "aac", "-b:a", "192k", "-shortest", out_path,
    ], check=True, capture_output=True)


def build_slide_clip(png_path: str, audio_path: str, out_path: str) -> None:
    subprocess.run([
        "ffmpeg", "-y", "-loop", "1", "-i", png_path, "-i", audio_path,
        "-c:v", "libx264", "-tune", "stillimage", "-c:a", "aac", "-b:a", "192k",
        "-pix_fmt", "yuv420p", "-shortest", out_path,
    ], check=True, capture_output=True)


def concat_clips(clip_paths: list, out_path: str, workdir: str) -> None:
    list_path = os.path.join(workdir, "concat_list.txt")
    with open(list_path, "w") as f:
        for p in clip_paths:
            f.write(f"file '{p}'\n")
    subprocess.run([
        "ffmpeg", "-y", "-f", "concat", "-safe", "0", "-i", list_path,
        "-c", "copy", out_path,
    ], check=True, capture_output=True)


def ffprobe_duration(path: str) -> float:
    result = subprocess.run([
        "ffprobe", "-v", "error", "-show_entries", "format=duration",
        "-of", "default=noprint_wrappers=1:nokey=1", path,
    ], check=True, capture_output=True, text=True)
    return float(result.stdout.strip())


def main():
    if not GEMINI_API_KEY:
        print("ERROR: GEMINI_API_KEY environment variable is required", file=sys.stderr)
        sys.exit(1)

    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--subject", required=True)
    parser.add_argument("--track", required=True)
    parser.add_argument("--grade", required=True)
    parser.add_argument("--topic", required=True, help="What this lesson should cover -- feeds the script prompt")
    parser.add_argument("--out", required=True, help="Output .mp4 path")
    args = parser.parse_args()

    with tempfile.TemporaryDirectory() as workdir:
        print(f"[1/4] Generating script for: {args.topic}", file=sys.stderr)
        script = generate_script(args.topic, args.grade)
        slides = script["slides"]
        print(f"      Title: {script['title']} -- {len(slides)} slides", file=sys.stderr)

        clip_paths = []
        total_duration = 0.0
        for i, slide in enumerate(slides, start=1):
            print(f"[2/4] Slide {i}/{len(slides)}: narrating + rendering...", file=sys.stderr)
            audio_path = os.path.join(workdir, f"slide_{i}.mp3")
            png_path = os.path.join(workdir, f"slide_{i}.png")
            clip_path = os.path.join(workdir, f"clip_{i}.mp4")

            beats = slide["beats"]
            caption = "\n".join(b["line"] for b in beats)
            narration = " ".join(b["sentence"] for b in beats)
            duration = generate_narration_audio(narration, audio_path)
            render_slide_image(caption, i, len(slides), png_path, is_code=slide.get("isCode", False))
            build_slide_clip(png_path, audio_path, clip_path)

            clip_paths.append(clip_path)
            total_duration += duration

        print("[3/4] Concatenating slides into final video...", file=sys.stderr)
        os.makedirs(os.path.dirname(os.path.abspath(args.out)), exist_ok=True)
        concat_clips(clip_paths, args.out, workdir)

        actual_duration = ffprobe_duration(args.out)
        print(f"[4/4] Done: {args.out} ({actual_duration:.1f}s)", file=sys.stderr)

        print(json.dumps({
            "title": script["title"],
            "subject": args.subject,
            "track": args.track,
            "grade": args.grade,
            "video_path": args.out,
            "duration_seconds": round(actual_duration),
        }))


if __name__ == "__main__":
    main()
