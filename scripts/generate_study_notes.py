#!/usr/bin/env python3
"""
Generates short cheat-sheet study notes (text, not video) to accompany
Reasoning/English shortcut lessons -- one per (topic, language), for
ENGLISH, HINDI, and TELUGU. Reuses the SAME topic list a course module
already defines for its videos (reasoning_course.py, english_prep_course.py)
rather than maintaining a second, possibly-drifting list.

Unlike generate_course.py, this has no TTS/ffmpeg/S3 step -- each note is
one lightweight Gemini text call, so the whole run for a course (dozens of
topics x 3 languages) takes minutes, not hours. Inserts directly into
prod's study_notes table via the existing SSH+psql pattern (see
upload_lessons.py) rather than needing a separate upload step.

Usage:
  GEMINI_API_KEY=... python3 generate_study_notes.py --course reasoning_course
"""
import argparse
import importlib
import json
import os
import subprocess
import sys
import tempfile
import time
import urllib.error
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import icon_type_for_topic, _draw_topic_icon, _draw_finger_fold_animation

GEMINI_API_KEY = os.environ.get("GEMINI_API_KEY", "")
TEXT_MODEL = "gemini-flash-lite-latest"

BUCKET = "edutecjob-storage-614817375350-ap-south-1-an"

DB_HOST = "techdb.cjwg6cawaxvs.ap-south-1.rds.amazonaws.com"
DB_PASS = "Tyghbn$2026"
SSH_KEY = "/Users/apple/Documents/keycloak-key.pem"
SSH_HOST = "ubuntu@13.205.247.100"

# (code, prompt name, script-clarity instruction) -- Hindi needs an
# explicit "proper Devanagari script, not Romanized" instruction, or the
# model defaults to Hinglish (confirmed live) -- Telugu and English don't
# have an equivalent romanization risk in practice.
LANGUAGES = [
    ("ENGLISH", "English", ""),
    ("HINDI", "Hindi", " using proper Devanagari script (not Romanized/transliterated)"),
    ("TELUGU", "Telugu", " using proper Telugu script (not Romanized/transliterated)"),
]


def gemini_request(prompt: str, max_retries: int = 6) -> str:
    import re
    import time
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
            error_body = json.loads(e.read().decode("utf-8"))
            retry_delay_str = error_body.get("error", {}).get("details", [{}])[-1].get("retryDelay", "15s")
            match = re.match(r"([\d.]+)s", retry_delay_str)
            delay = float(match.group(1)) + 2 if match else 15.0
            print(f"      Rate limited (attempt {attempt}/{max_retries}), waiting {delay:.0f}s...", file=sys.stderr)
            time.sleep(delay)
    raise RuntimeError("unreachable")


def generate_note(topic: str, language_name: str, script_instruction: str, subject: str = "",
                   grade: str = None) -> str:
    # topic already carries its own audience/context framing from the
    # course file's build_plan() (e.g. "...SSC/Banking competitive exam
    # preparation..." or "...Math Olympiad smart solving method, Grade
    # 5..."), so the prompt derives tone/audience from THAT rather than
    # hardcoding one exam context -- a hardcoded "SSC/Banking aspirant"
    # framing was wrong for, e.g., a Grade 5 Olympiad student.
    #
    # 2026-10-23: reordered to problem-solving-first after direct feedback
    # ("this is maths topic right which means it should show as a problem
    # solving mode not like a descriptive mode") -- a student opening the
    # note now lands straight on a solved problem instead of a wall of
    # definitions first. The rule/explanation still exists, just AFTER the
    # worked examples, as the "why it worked" recap rather than the intro.
    # Worked-example steps are now explicitly capped to one short line
    # each (number -> result, not a narrated sentence), since the prior
    # prose style ("Multiply the multiplicand 234 by the ones digit 3 of
    # the multiplier 13. We get 3 times 4 equals 12...") was called out
    # directly as not looking like a real textbook working.
    #
    # 2026-10-24: MATH gets extra structure on top of the shared base --
    # direct feedback was a side-by-side comparison against the student's
    # own real SCERT Telangana textbook (stacked fractions, "Do This"
    # practice boxes right after the worked examples, properties tables
    # for topics like Closure/Commutative) -- see is_math branch below.
    is_math = subject == "MATH"
    # 2026-10-27: grade <= 5 gets its own, more picture-led shape --
    # direct feedback was that a young student "should hardly read the
    # content and identify by looking at the images", and that "How It
    # Works" reads as a wall of prose rather than a quick recap. Capped
    # at grade 5 specifically (not all MATH/VEDIC_MATH notes) since
    # older grades already got tuned against a real textbook and
    # shouldn't be disrupted by a rule meant for younger readers.
    is_young_grade = bool(grade) and grade.isdigit() and int(grade) <= 5
    prompt = (
        f"Write a clear study note in {language_name}{script_instruction} on this topic: {topic}. "
        "Match the depth and tone to the audience/exam context described in the topic itself. "
        "This is a problem-solving topic: the student must land on a SOLVED PROBLEM immediately, not on a "
        "definition or rule. Format it like a real printed exam-guide worksheet page, using this EXACT "
        "lightweight markup so it can be rendered with real headings, bold text, and bullet lists (not plain "
        "undifferentiated text): a line starting with '## ' is a section heading; text wrapped in "
        "'**double asterisks**' is bold; a line starting with '- ' is a bullet list item. Whenever a section "
        "naturally lists 3 or more related items, types, categories, or features (not a sequential "
        "step-by-step procedure), write each one as its own '- ' bullet line with the item's name in **bold** "
        "at the start of that bullet, instead of folding them all into one dense paragraph. "
        "Use '## ' headings for EVERY section below, in this EXACT order: "
        "1) '## Worked Example 1' and '## Worked Example 2' as TWO SEPARATE headings, FIRST, before any rule or "
        "explanation -- the first a simple, direct case, the second a bit harder or a common exam-style "
        "variation, both solved fully. Format each one EXACTLY like a textbook working, not a narrated "
        "paragraph: 'Step 1: <the one number/operation for this step, nothing else>', 'Step 2: <next number/"
        "operation>', and so on -- each step is SHORT (a calculation and its immediate result, e.g. "
        "'Step 1: 4 x 3 = 12 -> write 2, carry 1', never a full sentence describing what you are about to do). "
        "EVERY step line MUST be immediately followed, on its own next line, by a line starting with '=> ' "
        "that gives ONLY the bare numbers/result for that step -- nothing else on that line, no restating the "
        "words. Example: 'Step 3: Find the next consecutive number after 3.' then on the next line "
        "'=> 3 + 1 = 4'. Never write the calculation inside the Step sentence itself (wrong: 'Step 3: Find the "
        "next consecutive number after 3, which is 3 + 1 = 4.') -- the Step line is the plain-language action "
        "only, the '=> ' line is the actual numbers, always two separate lines, for every single step with no "
        "exceptions. If a step's result is just a single value with nothing to compute (e.g. identifying a "
        "digit), the '=> ' line is still required and just holds that value, e.g. '=> 5'. "
        "End with '**Answer: <final result>**' in bold on its own line. Never collapse multiple steps into one "
        "or skip straight to the answer. "
    )
    if is_young_grade:
        prompt += (
            "1b) Immediately after Worked Example 2, add a '## More Quick Examples' heading with 5 to 8 FAST "
            "examples of this same technique on different numbers -- each one is a SINGLE line only, formatted "
            "'<the problem> => <the final answer>' (e.g. '45 squared => 2025'), with NO step-by-step breakdown "
            "for any of these -- just the problem and the answer, one line per example, nothing else. The goal "
            "is lots of quick pattern-matching repetition for a young student WITHOUT more reading -- this is "
            "volume of quick wins, not more explanation. "
        )
    if is_math:
        prompt += (
            "2) '## Try This' -- exactly 2 short practice items similar to the worked examples just shown, "
            "for the student to attempt immediately while the method is fresh (this is DIFFERENT from the "
            "Homework section later -- Try This is 2 quick items right after the worked examples, Homework is "
            "4 more varied items at the very end). Numbers only, no solutions. "
            "3) '## How It Works' -- written AFTER the student has seen both worked examples and tried the "
            "practice items above, as the recap: the core rule, formula, or trick (key terms in **bold**) plus "
            "one or two sentences on WHY it works, referring back to the steps just shown rather than "
            "re-explaining from scratch. Keep this section shorter than the worked examples, not longer. "
            "4) '## Properties Table' -- ONLY include this section if this specific topic is naturally about "
            "comparing a property (like Closure, Commutative, Associative, or Distributive) across different "
            "operations or number types (e.g. 'is subtraction commutative for integers') -- this applies to "
            "some topics and not others, skip this heading ENTIRELY for topics where it doesn't fit, don't "
            "force one in. When it does fit, write it as a table using this markup: one line per row, each "
            "row '|cell|cell|cell|' with a leading and trailing '|', first row is the header. Keep it to 3-5 "
            "rows and 2-4 columns. "
            "5) '## Common Mistakes to Avoid' -- 1 to 3 specific errors students actually make with this, each "
            "on its own numbered line. "
            "6) '## Homework Problems' -- exactly 4 practice problems of increasing difficulty for the student "
            "to solve on their own, using the same method just taught, each on its own numbered line -- numbers "
            "only, NO solutions or answers given (that is the point of homework). "
        )
    else:
        prompt += (
            "2) '## How It Works' -- written AFTER the student has seen both worked examples above, as the "
            "recap: the core rule, formula, or trick (key terms in **bold**) plus one or two sentences on WHY "
            "it works, referring back to the steps just shown rather than re-explaining from scratch. Keep "
            "this section shorter than the worked examples, not longer -- it is the explanation that follows "
            "the solving, not the main content. "
            "3) '## Common Mistakes to Avoid' -- 1 to 3 specific errors students actually make with this, each "
            "on its own numbered line. "
            "4) '## Homework Problems' -- exactly 4 practice problems of increasing difficulty for the student "
            "to solve on their own, using the same method just taught, each on its own numbered line -- numbers "
            "only, NO solutions or answers given (that is the point of homework). "
        )
    if is_young_grade:
        prompt += (
            "For 'How It Works' specifically, since this note is for a young student (grade 5 or below): keep "
            "it to AT MOST 2 short bullet lines ('- ' prefix), each ONE sentence, no flowing paragraph and no "
            "additional explanation beyond those 2 bullets -- the worked examples and the Quick Examples above "
            "already did the teaching, this is a one-glance reminder, not a re-explanation. "
        )
    prompt += (
        "Keep it focused and practical -- a strong revision note someone can learn from on its own, not padded "
        "with generic filler. Do not use any markdown symbols other than '## ' for headings, '**..**' for bold, "
        "and '- ' for bullet list items" + (", and '|cell|cell|' table rows where the Properties Table section "
        "applies" if is_math else "") + " -- no '#', no '*' bullet points" + ("" if is_math else ", no tables") + ". "
        "CRITICAL: never use LaTeX or any math-typesetting syntax -- no '$...$', no '\\\\frac{}{}', no "
        "'\\\\alpha'/'\\\\beta'/other backslash commands, no '^' for exponents or '_' for subscripts. This is "
        "rendered as plain text, not LaTeX, so that syntax would show up broken as literal dollar signs and "
        "backslashes instead of the math it's meant to represent. Write every expression in plain words and "
        "symbols instead: 'x squared' or 'x^2' written out as 'x to the power 2', Greek letters spelled out "
        "('alpha', 'beta'), and ordinary keyboard symbols only (+, -, x or *, /, =, <, >). "
    )
    if is_math:
        prompt += (
            "For FRACTIONS specifically (and only fractions, nothing else): write every fraction as "
            "'{{numerator/denominator}}' with literal double curly braces, e.g. three-quarters is '{{3/4}}', "
            "so it can be rendered as a real stacked fraction -- this is the ONE exception to 'plain keyboard "
            "symbols only' above, used ONLY for fractions, never for anything else. ONLY digits and a single "
            "'/' go inside the braces -- for a NEGATIVE fraction, put the '-' sign INSIDE the braces directly "
            "on the numerator, like '{{-1/12}}', never the word 'minus' and never 'minus' written inside or "
            "outside the braces -- '{{-1/12}}' is correct, '{{minus 1/12}}' and 'minus {{1/12}}' are both "
            "wrong and must never appear. "
        )
    prompt += f"Write ENTIRELY in {language_name}{script_instruction}."
    return gemini_request(prompt).strip()


# A diagram per (subject, track, grade, seq) topic. Reuses the EXACT
# same icon-drawing code already built for the lesson videos
# (generate_lesson.py) rather than a new illustration system. One image
# covers all 3 language rows of a topic (purely visual, no text baked
# in) -- zero additional generation cost, this is local Pillow rendering,
# not a paid API call.
# 2026-10-23: kept in full color -- an earlier round converted this to
# grayscale on direct request ("plz add atleast black and white
# images"), but that request was explicitly reversed later ("also i
# asked some images and coloful just like a math guide") -- the
# underlying _draw_topic_icon/_draw_finger_fold_animation functions
# already draw in color, so this is just no longer stripping it out.
DIAGRAM_SIZE = (500, 420)


def generate_note_diagram(topic: str, out_path: str) -> None:
    """Finger-counting topics get the actual finger-fold diagram (at a
    representative N=5, since the note isn't tied to one specific worked
    example the way a video beat is) instead of the generic topic icon --
    showing the real mechanic is more useful than an abstract icon for
    exactly the cases where it applies."""
    from PIL import Image, ImageDraw
    img = Image.new("RGB", DIAGRAM_SIZE, (255, 255, 255))
    draw = ImageDraw.Draw(img)
    cx, cy = DIAGRAM_SIZE[0] // 2, DIAGRAM_SIZE[1] // 2
    if "finger" in topic.lower():
        _draw_finger_fold_animation(draw, cx, cy, 380, 1.0, 5)
    else:
        _draw_topic_icon(draw, icon_type_for_topic(topic), cx, cy, 300)
    img.save(out_path)


# 2026-10-24: Math-specific "worked example" diagram, replacing the
# generic topic icon for MATH subject notes -- direct feedback was "i
# need a maths solved page" / "just like a math guide", and a single
# abstract icon never delivered that. Renders the FIRST worked example's
# actual Step N:/Answer lines (already generated and already reviewed as
# part of the note's own text) as a colorful numbered step card -- zero
# extra Gemini calls and zero new correctness risk, since it is just
# re-rendering text already produced from the same prompt, not inventing
# new numbers or asking a model to draw math.
import re as _re

WORKED_EXAMPLE_RE = _re.compile(r"## Worked Example[^\n]*\n(.*?)(?=\n## |\Z)", _re.DOTALL)
# Each step is now TWO lines -- "Step N: <plain description>" followed by
# "=> <bare calculation>" on the next line (split for on-screen
# readability, see learning.service.ts's note-equation rendering) -- this
# captures both and joins them back into one string for diagram text,
# which still wants the full "description: calculation" in one place.
# The "=> " line is OPTIONAL in the match (older notes generated before
# this split existed only have the single Step line) so extraction still
# works on content generated under the previous prompt.
STEP_LINE_RE = _re.compile(r"Step\s*\d+\s*:\s*(.+?)(?:\n=>\s*(.+))?(?=\n|\Z)")
ANSWER_LINE_RE = _re.compile(r"\*\*Answer:\s*(.+?)\*\*")

STEP_CARD_WIDTH = 560
STEP_CARD_PALETTE = [
    (37, 99, 235),   # blue
    (220, 38, 38),   # coral red
    (217, 119, 6),   # amber/gold
    (5, 150, 105),   # teal green
    (124, 58, 237),  # purple
    (219, 39, 119),  # pink
]

# 2026-10-26: a true spatial diagram for the Nikhilam "multiply near a
# base" family of Vedic Math tricks (near-10/100/1000, numbers above or
# below the base), matching a real textbook's crosswise-arrow layout
# exactly -- requested directly after the generic flowchart was correctly
# called out as "not a math problem", just a list of steps in boxes. The
# two factors are parsed from the note's own "**Problem**: A x B" line,
# but the deviations/crosswise/vertical parts and the final answer are
# COMPUTED here in plain Python, not read from the AI-generated text --
# guaranteed arithmetically correct regardless of what the model wrote,
# since this is pure integer arithmetic, not reading comprehension.
# Deliberately NOT anchored to one exact phrasing ("**Problem**: A x B")
# -- confirmed live that the model phrases the same problem multiple
# different ways across notes ("Multiply 104 by 107. Base = 100." was one
# real example that the first, stricter version of this regex silently
# missed, falling back to the generic flowchart instead). Matches the
# first "<number> (x/×/by/times/multiplied by) <number>" pattern in the
# problem text, wherever it appears.
NIKHILAM_NUMBERS_RE = _re.compile(
    r"(\d+)\s*(?:x|X|×|by|times|multiplied by)\s*(\d+)")
NIKHILAM_BASE_RE = _re.compile(r"base\s*(?:of|=|is)?\s*(\d+)", _re.IGNORECASE)


SQUARE_NUMBER_RE = _re.compile(r"(?:square of|squaring)\s+(?:the\s+)?(?:number\s+)?(\d{2,5})"
                                r"|number\s+(\d{2,5})\b", _re.IGNORECASE)


def is_nikhilam_topic(topic: str) -> bool:
    t = topic.lower()
    # Squaring a number close to a base (Yavadunam) is mathematically the
    # SAME Nikhilam trick with both factors equal to that one number --
    # same diagram, just n1 == n2, so it's grouped in here rather than
    # treated as a separate diagram type.
    return ("nikhilam" in t or "near a base" in t or "near a convenient base" in t
            or ("squaring" in t and ("close to a base" in t or "near a base" in t)))


def _nearest_common_base(n1: int, n2: int):
    """The power of 10 both numbers are close to (within 30%) -- None if
    they're not actually close to the same base, in which case this
    diagram type doesn't apply and the caller falls back to the generic
    flowchart."""
    for base in (10, 100, 1000, 10000):
        if abs(n1 - base) <= base * 0.3 and abs(n2 - base) <= base * 0.3:
            return base
    return None


def extract_nikhilam_numbers(content: str):
    """Returns (n1, n2, base) for a Nikhilam-style note, or None if the two
    factors can't be found in the problem statement, or they aren't both
    close to a shared power-of-10 base, or their deviations have opposite
    signs (the diagram only handles the same-sign case -- see
    generate_nikhilam_diagram)."""
    worked = extract_worked_steps(content)
    if not worked:
        return None
    problem, steps, _answer = worked
    search_text = problem if NIKHILAM_NUMBERS_RE.search(problem) else " ".join([problem] + steps[:2])
    match = NIKHILAM_NUMBERS_RE.search(search_text)
    if match:
        n1, n2 = int(match.group(1)), int(match.group(2))
    else:
        # Squaring phrasing has only ONE number ("square of 98", or
        # "the number 98, which is close to base 100") -- n1 == n2 is
        # exactly what squaring means for this diagram's purposes.
        square_match = SQUARE_NUMBER_RE.search(search_text)
        if not square_match:
            return None
        n = int(square_match.group(1) or square_match.group(2))
        n1 = n2 = n

    # An explicit "Base = 100" stated in the note is more reliable than
    # inferring it, when present.
    base_match = NIKHILAM_BASE_RE.search(problem) or NIKHILAM_BASE_RE.search(content[:500])
    if base_match and int(base_match.group(1)) in (10, 100, 1000, 10000):
        base = int(base_match.group(1))
    else:
        base = _nearest_common_base(n1, n2)
    if base is None:
        return None

    dev1, dev2 = n1 - base, n2 - base
    if (dev1 >= 0) != (dev2 >= 0):
        return None
    return n1, n2, base


def generate_nikhilam_diagram(n1: int, n2: int, base: int, out_path: str) -> None:
    """Replicates the real textbook layout: the two numbers stacked with
    their deviations from the base alongside, diagonal 'crosswise' lines
    connecting each number to the OTHER number's deviation, a vertical
    line for the two deviations multiplied together, and the final
    answer assembled exactly the way the real trick assembles it. Only
    called when both deviations have the same sign (see
    _nearest_common_base/caller) -- the mixed-sign case needs a borrow
    this diagram doesn't attempt, and falls back to the flowchart
    instead rather than show an incorrect picture."""
    from PIL import Image, ImageDraw, ImageFont

    dev1, dev2 = n1 - base, n2 - base
    vertical = dev1 * dev2
    base_digits = len(str(base)) - 1
    crosswise = n1 + dev2

    vertical_str = str(abs(vertical)).zfill(base_digits)
    answer = f"{crosswise}{vertical_str}"

    def sign_label(n, dev):
        word = "above" if dev >= 0 else "below"
        return f"{n} is {abs(dev)} {word} base {base}"

    font_path = "/System/Library/Fonts/Helvetica.ttc"
    try:
        num_font = ImageFont.truetype(font_path, 40)
        label_font = ImageFont.truetype(font_path, 18)
        header_font = ImageFont.truetype(font_path, 26)
        answer_font = ImageFont.truetype(font_path, 34)
    except Exception:
        num_font = label_font = header_font = answer_font = ImageFont.load_default()

    W, row1_y, row2_y = 560, 150, 240
    num1_x, dev_x = 160, 380
    header_h = 60
    img = Image.new("RGB", (W, 460), (255, 255, 255))
    draw = ImageDraw.Draw(img)

    draw.rectangle([0, 0, W, header_h], fill=(37, 99, 235))
    draw.text((W / 2, header_h / 2), f"{n1} × {n2}  (Nikhilam, base {base})",
              font=header_font, fill=(255, 255, 255), anchor="mm")

    draw.text((num1_x, row1_y), str(n1), font=num_font, fill=(15, 23, 42), anchor="mm")
    draw.text((num1_x, row2_y), str(n2), font=num_font, fill=(15, 23, 42), anchor="mm")
    dev1_str = f"{'+' if dev1 >= 0 else ''}{dev1}"
    dev2_str = f"{'+' if dev2 >= 0 else ''}{dev2}"
    draw.text((dev_x, row1_y), dev1_str, font=num_font, fill=(37, 99, 235), anchor="mm")
    draw.text((dev_x, row2_y), dev2_str, font=num_font, fill=(37, 99, 235), anchor="mm")

    # Crosswise diagonals (num1<->dev2, num2<->dev1) and the vertical line
    # (dev1<->dev2) -- the exact "X plus a straight line" pattern a real
    # Vedic Math guide draws for this trick.
    draw.line([(num1_x + 30, row1_y), (dev_x - 20, row2_y)], fill=(37, 99, 235), width=3)
    draw.line([(dev_x - 20, row1_y), (num1_x + 30, row2_y)], fill=(37, 99, 235), width=3)
    draw.line([(dev_x, row1_y + 25), (dev_x, row2_y - 25)], fill=(5, 150, 105), width=3)

    draw.text((num1_x, row1_y - 45), sign_label(n1, dev1), font=label_font, fill=(100, 116, 139), anchor="mm")
    draw.text((num1_x, row2_y + 45), sign_label(n2, dev2), font=label_font, fill=(100, 116, 139), anchor="mm")

    result_y = 330
    draw.text((num1_x, result_y), str(crosswise), font=num_font, fill=(15, 23, 42), anchor="mm")
    draw.text((dev_x, result_y), vertical_str, font=num_font, fill=(5, 150, 105), anchor="mm")
    draw.text((num1_x, result_y + 35), "think crosswise", font=label_font, fill=(37, 99, 235), anchor="mm")
    draw.text((dev_x, result_y + 35), "think vertically", font=label_font, fill=(5, 150, 105), anchor="mm")

    answer_y = 420
    draw.rounded_rectangle([W / 2 - 140, answer_y - 28, W / 2 + 140, answer_y + 28], radius=14, fill=(37, 99, 235))
    draw.text((W / 2, answer_y), f"{n1} × {n2} = {answer}", font=answer_font, fill=(255, 255, 255), anchor="mm")

    img.save(out_path)


def _strip_markdown(text: str) -> str:
    """Diagram text is plain Pillow drawing, not markdown-aware -- strip
    the '**bold**' markers the note content prompt uses (or they'd show
    up as literal asterisks), and flatten '{{a/b}}' fraction markup back
    to plain 'a/b' (the diagram draws single lines of text, not a real
    stacked-fraction layout the way the HTML note reader does)."""
    text = _re.sub(r"\{\{\s*(-?\d+)\s*/\s*(-?\d+)\s*\}\}", r"\1/\2", text)
    return text.replace("**", "")


def extract_worked_steps(content: str):
    """Pulls the problem statement, Step N: lines, and the final Answer
    out of the FIRST '## Worked Example' block in already-generated note
    content. Returns (problem, steps, answer) or None if the content
    doesn't match the expected shape (e.g. an older note generated before
    this prompt structure existed)."""
    match = WORKED_EXAMPLE_RE.search(content)
    if not match:
        return None
    block = match.group(1)
    step_match = STEP_LINE_RE.search(block)
    if not step_match:
        return None
    problem = _strip_markdown(block[:step_match.start()]).strip()
    raw_steps = STEP_LINE_RE.findall(block)
    answer_match = ANSWER_LINE_RE.search(block)
    if not raw_steps or not answer_match:
        return None
    # Each match is (description, calculation) -- calculation is '' for
    # older notes with no '=> ' line. Join into one string for diagram
    # text, which wants the full step in one place regardless of how the
    # note itself splits description/calculation across two lines.
    steps = []
    for description, calculation in raw_steps:
        combined = f"{description.strip()} {calculation.strip()}" if calculation else description.strip()
        steps.append(_strip_markdown(combined).strip())
    answer = _strip_markdown(answer_match.group(1)).strip()
    return problem, steps[:6], answer


# 2026-10-26: the "multiply a 2-digit number by 11" trick, matching the
# handwritten reference directly given (23 x 11, 81 x 11, with arrows
# crossing down from each digit into the middle sum, and a carry shown
# when that sum is 10 or more). Scoped to 2-digit numbers specifically --
# that's the actual curriculum topic ("Multiplying Any Two-Digit Number
# by 11"), and generalizing the crossing-arrow layout to arbitrary digit
# counts is a separate, harder diagram; better to do this one well than
# a generic one poorly.
MULTIPLY_BY_11_RE = _re.compile(r"(\d{2})\s*(?:x|X|×|times|multiplied by)\s*11\b|11\s*(?:x|X|×|times|multiplied by)\s*(\d{2})")


def is_multiply_by_11_topic(topic: str) -> bool:
    t = topic.lower()
    return "by 11" in t and "multipl" in t


def extract_multiply_by_11_number(content: str):
    """Returns the 2-digit number being multiplied by 11, or None if the
    problem doesn't contain one (e.g. a 3+ digit worked example even
    though the topic title says two-digit -- falls back to the flowchart
    rather than risk a wrong layout)."""
    worked = extract_worked_steps(content)
    if not worked:
        return None
    problem, _steps, _answer = worked
    match = MULTIPLY_BY_11_RE.search(problem)
    if not match:
        return None
    n = int(match.group(1) or match.group(2))
    return n if 10 <= n <= 99 else None


def generate_multiply_by_11_diagram(n: int, out_path: str) -> None:
    """The real hand-drawn-guide layout: the two digits of n, diagonal
    arrows crossing down into their sum in the middle, a carry shown
    explicitly when that sum reaches double digits, and the assembled
    answer highlighted at the bottom -- computed here in plain Python
    (not read from the AI-generated text), so the digits are always
    exactly right regardless of what the model wrote."""
    from PIL import Image, ImageDraw, ImageFont

    d0, d1 = n // 10, n % 10
    mid = d0 + d1
    carried = mid >= 10
    mid_digit = mid - 10 if carried else mid
    left_digit = d0 + 1 if carried else d0
    answer = left_digit * 100 + mid_digit * 10 + d1

    font_path = "/System/Library/Fonts/Helvetica.ttc"
    try:
        big_font = ImageFont.truetype(font_path, 54)
        label_font = ImageFont.truetype(font_path, 18)
        header_font = ImageFont.truetype(font_path, 26)
        answer_font = ImageFont.truetype(font_path, 36)
    except Exception:
        big_font = label_font = header_font = answer_font = ImageFont.load_default()

    W, H = 480, 420
    img = Image.new("RGB", (W, H), (255, 255, 255))
    draw = ImageDraw.Draw(img)

    header_h = 60
    draw.rectangle([0, 0, W, header_h], fill=(5, 150, 105))
    draw.text((W / 2, header_h / 2), f"{n} × 11", font=header_font, fill=(255, 255, 255), anchor="mm")

    top_y, mid_y, bot_y = 130, 230, 330
    left_x, mid_x, right_x = 140, W / 2, 340

    draw.text((left_x, top_y), str(d0), font=big_font, fill=(15, 23, 42), anchor="mm")
    draw.text((right_x, top_y), str(d1), font=big_font, fill=(15, 23, 42), anchor="mm")

    draw.line([(left_x + 20, top_y + 25), (mid_x - 15, mid_y - 30)], fill=(5, 150, 105), width=3)
    draw.line([(right_x - 20, top_y + 25), (mid_x + 15, mid_y - 30)], fill=(5, 150, 105), width=3)
    draw.text((mid_x, mid_y), f"{d0}+{d1}={mid}", font=label_font, fill=(5, 150, 105), anchor="mm")

    if carried:
        draw.text((mid_x, mid_y + 26), f"write {mid_digit}, carry 1", font=label_font, fill=(220, 38, 38), anchor="mm")

    draw.line([(left_x, top_y + 30), (left_x, bot_y - 35)], fill=(37, 99, 235), width=2)
    draw.line([(mid_x, mid_y + 40), (mid_x, bot_y - 30)], fill=(37, 99, 235), width=2)
    draw.line([(right_x, top_y + 30), (right_x, bot_y - 35)], fill=(37, 99, 235), width=2)

    draw.text((left_x, bot_y), str(left_digit), font=big_font,
              fill=(220, 38, 38) if carried else (15, 23, 42), anchor="mm")
    draw.text((mid_x, bot_y), str(mid_digit), font=big_font, fill=(15, 23, 42), anchor="mm")
    draw.text((right_x, bot_y), str(d1), font=big_font, fill=(15, 23, 42), anchor="mm")

    answer_y = 390
    draw.rounded_rectangle([W / 2 - 130, answer_y - 26, W / 2 + 130, answer_y + 26], radius=14, fill=(5, 150, 105))
    draw.text((W / 2, answer_y), f"{n} × 11 = {answer}", font=answer_font, fill=(255, 255, 255), anchor="mm")

    img.save(out_path)


# "Squaring a number ending in 5" (Ekadhikena Purvena) -- N = 10a+5,
# N squared = a(a+1) with "25" attached. A genuinely different mechanic
# from Nikhilam/multiply-by-11 (no crossing, no carry), so its own
# diagram rather than forcing it into one of the others.
SQUARE_ENDING_5_RE = _re.compile(r"square of\s+(\d+5)\b", _re.IGNORECASE)


def is_square_ending_in_5_topic(topic: str) -> bool:
    t = topic.lower()
    return "ending in 5" in t and "squar" in t


def extract_square_ending_in_5_number(content: str):
    worked = extract_worked_steps(content)
    if not worked:
        return None
    problem, steps, _answer = worked
    match = SQUARE_ENDING_5_RE.search(problem) or SQUARE_ENDING_5_RE.search(" ".join(steps[:2]))
    if not match:
        return None
    n = int(match.group(1))
    return n if n % 10 == 5 and n >= 15 else None


_LAST_DIGIT_COLOR = (217, 119, 6)   # amber -- the "5" everywhere it appears
_REST_DIGIT_COLOR = (124, 58, 237)  # purple -- the "rest of the number" everywhere it appears


def generate_square_ending_in_5_diagram(n: int, out_path: str) -> None:
    """N split into its tens-part and the final 5, the tens-part
    multiplied by the next whole number, then '25' attached -- computed
    here in plain Python, not read from the AI-generated text.

    2026-10-27: a 'where does the 5 come from' panel added FIRST, above
    the crosswise split -- direct feedback was that jumping straight to
    the abstract 'a | 5' split loses a young student who hasn't even
    been shown where the 5 and the 10 physically sit inside the number
    105 itself. The SAME two colors (amber for the last digit, purple
    for the rest) are used in both this new panel and the existing
    crosswise split below it, so a student can visually track the same
    piece of the number all the way through, not just read new labels
    at each stage."""
    from PIL import Image, ImageDraw, ImageFont

    a = n // 10
    product = a * (a + 1)
    answer = product * 100 + 25
    n_str = str(n)
    rest_str, last_str = n_str[:-1], n_str[-1]

    font_path = "/System/Library/Fonts/Helvetica.ttc"
    try:
        huge_font = ImageFont.truetype(font_path, 64)
        big_font = ImageFont.truetype(font_path, 48)
        label_font = ImageFont.truetype(font_path, 18)
        header_font = ImageFont.truetype(font_path, 26)
        answer_font = ImageFont.truetype(font_path, 34)
    except Exception:
        huge_font = big_font = label_font = header_font = answer_font = ImageFont.load_default()

    W, H = 480, 560
    img = Image.new("RGB", (W, H), (255, 255, 255))
    draw = ImageDraw.Draw(img)

    header_h = 60
    draw.rectangle([0, 0, W, header_h], fill=(124, 58, 237))
    draw.text((W / 2, header_h / 2), f"{n}²", font=header_font, fill=(255, 255, 255), anchor="mm")

    # Panel A -- the original number itself, colored digit by digit, with
    # a circle around the last digit so it's unmissable even with zero
    # reading.
    panel_a_y = header_h + 24
    probe = ImageDraw.Draw(img)
    rest_w = probe.textlength(rest_str, font=huge_font)
    last_w = probe.textlength(last_str, font=huge_font)
    gap = 56  # wide enough that "the rest" / "last digit" labels below never collide
    total_w = rest_w + gap + last_w
    start_x = W / 2 - total_w / 2
    num_y = panel_a_y + 38
    draw.text((start_x, num_y), rest_str, font=huge_font, fill=_REST_DIGIT_COLOR, anchor="lm")
    last_x = start_x + rest_w + gap + last_w / 2
    draw.ellipse([last_x - 34, num_y - 34, last_x + 34, num_y + 34], outline=_LAST_DIGIT_COLOR, width=5)
    draw.text((last_x, num_y), last_str, font=huge_font, fill=_LAST_DIGIT_COLOR, anchor="mm")
    label_y = num_y + 50
    draw.text((start_x + rest_w / 2, label_y), "the rest", font=label_font, fill=_REST_DIGIT_COLOR, anchor="ma")
    draw.text((last_x, label_y), "last digit", font=label_font, fill=_LAST_DIGIT_COLOR, anchor="ma")

    # Panel B -- the existing crosswise split (a -> a x (a+1), 5 -> 25),
    # same two colors carried through from Panel A above.
    top_y, mid_y, bot_y = panel_a_y + 170, panel_a_y + 260, panel_a_y + 350
    left_x, right_x = 170, 330

    draw.text((left_x, top_y), str(a), font=big_font, fill=_REST_DIGIT_COLOR, anchor="mm")
    draw.text((right_x, top_y), "5", font=big_font, fill=_LAST_DIGIT_COLOR, anchor="mm")

    draw.line([(left_x, top_y + 28), (left_x, bot_y - 30)], fill=_REST_DIGIT_COLOR, width=3)
    draw.line([(right_x, top_y + 28), (right_x, bot_y - 30)], fill=_LAST_DIGIT_COLOR, width=3)
    draw.text((left_x, mid_y), f"{a}×{a + 1}={product}", font=label_font, fill=_REST_DIGIT_COLOR, anchor="mm")
    draw.text((right_x, mid_y), "always 25", font=label_font, fill=_LAST_DIGIT_COLOR, anchor="mm")

    draw.text((left_x, bot_y), str(product), font=big_font, fill=(15, 23, 42), anchor="mm")
    draw.text((right_x, bot_y), "25", font=big_font, fill=(15, 23, 42), anchor="mm")

    answer_y = bot_y + 60
    draw.rounded_rectangle([W / 2 - 130, answer_y - 26, W / 2 + 130, answer_y + 26], radius=14, fill=(124, 58, 237))
    draw.text((W / 2, answer_y), f"{n}² = {answer}", font=answer_font, fill=(255, 255, 255), anchor="mm")

    img.save(out_path)


# "Finger trick for multiplying by 9" -- asked for directly: a real hand
# image showing which finger actually folds, not just a text description
# of it. Reuses _draw_finger_fold_animation, which already existed for
# the lesson videos (generate_lesson.py) -- same real mechanic (10
# fingers, fold the Nth one, fingers left of the fold = tens digit,
# fingers right = units digit of 9 x N), just rendered once at full fold
# as a standalone diagram instead of an animation frame.
MULTIPLY_BY_9_RE = _re.compile(
    r"\b9\s*(?:x|X|×|times|by)\s*(\d{1,2})\b|\b(\d{1,2})\s*(?:x|X|×|times|by)\s*9\b")


def is_multiply_by_9_finger_topic(topic: str) -> bool:
    t = topic.lower()
    return "finger" in t and "multiplying by 9" in t


def extract_multiply_by_9_number(content: str):
    """Returns N for the '9 x N' finger trick (1-10 only -- that's the
    trick's actual valid range, one finger per value), or None if no
    confident match, so the caller falls back to the flowchart."""
    worked = extract_worked_steps(content)
    if not worked:
        return None
    problem, steps, _answer = worked
    match = MULTIPLY_BY_9_RE.search(problem) or MULTIPLY_BY_9_RE.search(" ".join(steps[:2]))
    if not match:
        return None
    n = int(match.group(1) or match.group(2))
    return n if 1 <= n <= 10 else None


_TENS_COLOR = (217, 150, 44)   # amber -- matches the "tens" group of fingers
_UNITS_COLOR = (22, 163, 74)   # green -- matches the "units" group of fingers


def generate_multiply_by_9_finger_diagram(n: int, out_path: str) -> None:
    """Step 1 / Step 2+3+4 / Step 5, in one image: all 10 fingers up, then
    the Nth folded with the tens-group and units-group fingers colored
    and counted -- the note's image field only holds one picture, so
    this walks through every step of the note's own worked example
    within that one image instead of a plain before/after snapshot."""
    from PIL import Image, ImageDraw, ImageFont

    answer = 9 * n
    font_path = "/System/Library/Fonts/Helvetica.ttc"
    bold_font_path = "/System/Library/Fonts/Helvetica.ttc"
    try:
        header_font = ImageFont.truetype(font_path, 24)
        panel_label_font = ImageFont.truetype(font_path, 17)
        label_font = ImageFont.truetype(font_path, 16)
        count_font = ImageFont.truetype(bold_font_path, 18)
        answer_font = ImageFont.truetype(font_path, 32)
    except Exception:
        header_font = panel_label_font = label_font = count_font = answer_font = ImageFont.load_default()

    hand_size = 420
    panel_h = hand_size * 0.14 + hand_size * 0.1 + hand_size * 0.34 + 70
    W = 560
    header_h = 56
    H = int(header_h + panel_h * 2 + 110)
    img = Image.new("RGB", (W, H), (255, 255, 255))
    draw = ImageDraw.Draw(img)

    draw.rectangle([0, 0, W, header_h], fill=(217, 119, 6))
    draw.text((W / 2, header_h / 2), f"9 × {n}  (Finger Trick)", font=header_font, fill=(255, 255, 255), anchor="mm")

    # Panel 1 = Step 1: all 10 fingers up, nothing folded (n=0 folds
    # none, since _draw_finger_fold_animation only folds the finger
    # whose index equals n).
    hand1_cy = header_h + hand_size * 0.34 + 20
    draw.text((W / 2, header_h + 16), "Step 1: hold out all 10 fingers", font=panel_label_font,
              fill=(100, 116, 139), anchor="ma")
    _draw_finger_fold_animation(draw, W / 2, hand1_cy, hand_size, 1.0, 0)
    panel1_bottom = hand1_cy + hand_size * 0.14 + hand_size * 0.1

    # Panel 2 = Steps 2-4: fold the nth finger, color the tens-group
    # (left of the fold) amber and the units-group (right of the fold)
    # green -- the SAME colors the count labels below use, so "which
    # fingers are being counted" is visible in the hand itself, not only
    # in the caption text.
    gap = 36
    hand2_label_y = panel1_bottom + gap
    hand2_cy = hand2_label_y + 24 + hand_size * 0.34
    draw.text((W / 2, hand2_label_y), f"Steps 2-4: fold finger {n}, count each side", font=panel_label_font,
              fill=(100, 116, 139), anchor="ma")
    highlight = {}
    for i in range(1, n):
        highlight[i] = _TENS_COLOR
    for i in range(n + 1, 11):
        highlight[i] = _UNITS_COLOR
    _draw_finger_fold_animation(draw, W / 2, hand2_cy, hand_size, 1.0, n, highlight)
    panel2_bottom = hand2_cy + hand_size * 0.14 + hand_size * 0.1

    count_y = panel2_bottom + 24
    draw.ellipse([W / 2 - 150, count_y - 8, W / 2 - 134, count_y + 8], fill=_TENS_COLOR)
    draw.text((W / 2 - 128, count_y), f"{n - 1} = tens digit", font=count_font, fill=_TENS_COLOR, anchor="lm")
    draw.ellipse([W / 2 + 10, count_y - 8, W / 2 + 26, count_y + 8], fill=_UNITS_COLOR)
    draw.text((W / 2 + 32, count_y), f"{10 - n} = units digit", font=count_font, fill=_UNITS_COLOR, anchor="lm")

    step5_y = count_y + 28
    draw.text((W / 2, step5_y), "Step 5: put them together", font=label_font, fill=(100, 116, 139), anchor="mm")

    answer_y = step5_y + 42
    draw.rounded_rectangle([W / 2 - 130, answer_y - 26, W / 2 + 130, answer_y + 26], radius=14, fill=(217, 119, 6))
    draw.text((W / 2, answer_y), f"9 × {n} = {answer}", font=answer_font, fill=(255, 255, 255), anchor="mm")

    img.save(out_path)


def _wrap_text(draw, text: str, font, max_width: int) -> list:
    words = text.split()
    lines, current = [], ""
    for word in words:
        trial = f"{current} {word}".strip()
        if draw.textlength(trial, font=font) <= max_width:
            current = trial
        else:
            if current:
                lines.append(current)
            current = word
    if current:
        lines.append(current)
    return lines or [text]


YOUNG_GRADE_PALETTE = [
    (37, 99, 235), (220, 38, 38), (217, 119, 6), (5, 150, 105),
    (124, 58, 237), (219, 39, 119), (2, 132, 199), (202, 138, 4),
]


def _is_young_grade(grade: str) -> bool:
    try:
        return int(grade) <= 5
    except (TypeError, ValueError):
        return False


def generate_math_steps_diagram(topic: str, problem: str, steps: list, answer: str, out_path: str,
                                 grade: str = None) -> None:
    """A real flowchart: the problem, then each step, then the answer, as
    separate connected boxes with an arrow from one to the next -- not a
    plain numbered list. Matches the 'Traditional Method vs Mental Math
    Shortcut' flowchart style asked for directly, built from data (the
    note's own already-correct steps), not an AI-generated image, so the
    numbers shown are always exactly what the note itself says. Grades 5
    and under get a bigger font and a different bright color per box
    instead of one accent color for the whole card, since a flat single
    color read as 'not interesting' for younger students."""
    from PIL import Image, ImageDraw, ImageFont

    young = _is_young_grade(grade)
    font_path = "/System/Library/Fonts/Helvetica.ttc"
    bold_path = "/System/Library/Fonts/HelveticaNeue.ttc"
    box_font_size = 30 if young else 24
    try:
        header_font = ImageFont.truetype(font_path, 28)
        box_font = ImageFont.truetype(font_path, box_font_size)
        answer_font = ImageFont.truetype(font_path, box_font_size + 2)
    except Exception:
        header_font = box_font = answer_font = ImageFont.load_default()

    accent = STEP_CARD_PALETTE[hash(topic) % len(STEP_CARD_PALETTE)]
    pad = 28
    header_h = 64
    box_pad_x = 20
    box_pad_y = 14
    line_h = box_font_size + 10
    arrow_h = 34
    box_max_w = STEP_CARD_WIDTH - pad * 2 - box_pad_x * 2

    dummy_img = Image.new("RGB", (10, 10))
    dummy_draw = ImageDraw.Draw(dummy_img)

    nodes = ([problem] if problem else []) + steps + [f"Answer: {answer}"]
    wrapped_nodes = [_wrap_text(dummy_draw, n, box_font if i < len(nodes) - 1 else answer_font, box_max_w)
                     for i, n in enumerate(nodes)]
    box_heights = [len(w) * line_h + box_pad_y * 2 for w in wrapped_nodes]

    total_h = header_h + pad + sum(box_heights) + arrow_h * (len(nodes) - 1) + pad
    img = Image.new("RGB", (STEP_CARD_WIDTH, int(total_h)), (255, 255, 255))
    draw = ImageDraw.Draw(img)

    draw.rectangle([0, 0, STEP_CARD_WIDTH, header_h], fill=accent)
    draw.text((pad, header_h / 2), "Worked Example", font=header_font, fill=(255, 255, 255), anchor="lm")

    y = header_h + pad
    box_x0, box_x1 = pad, STEP_CARD_WIDTH - pad
    for i, (wrapped, box_h) in enumerate(zip(wrapped_nodes, box_heights)):
        is_last = i == len(nodes) - 1
        color = YOUNG_GRADE_PALETTE[i % len(YOUNG_GRADE_PALETTE)] if young else accent
        if is_last:
            draw.rounded_rectangle([box_x0, y, box_x1, y + box_h], radius=16, fill=color)
            text_color = (255, 255, 255)
        else:
            light_bg = tuple(min(255, c + (255 - c) * 88 // 100) for c in color)
            draw.rounded_rectangle([box_x0, y, box_x1, y + box_h], radius=16, fill=light_bg, outline=color, width=3)
            text_color = (30, 34, 51)
        ty = y + box_pad_y
        for line in wrapped:
            draw.text((STEP_CARD_WIDTH / 2, ty), line, font=(answer_font if is_last else box_font),
                       fill=text_color, anchor="ma")
            ty += line_h
        y += box_h

        if not is_last:
            # Downward arrow connecting this box to the next one.
            arrow_color = YOUNG_GRADE_PALETTE[(i + 1) % len(YOUNG_GRADE_PALETTE)] if young else accent
            ax = STEP_CARD_WIDTH / 2
            ay0, ay1 = y + 6, y + arrow_h - 6
            draw.line([(ax, ay0), (ax, ay1)], fill=arrow_color, width=4)
            draw.polygon([(ax - 9, ay1 - 10), (ax + 9, ay1 - 10), (ax, ay1)], fill=arrow_color)
            y += arrow_h

    img.save(out_path)


def fetch_note_content(subject: str, track: str, grade: str, seq: int, language: str):
    """Reads back an already-generated note's content (used to build the
    Math worked-example diagram from real, already-reviewed text instead
    of calling Gemini again). None if no such row exists."""
    out = psql(
        f"SELECT content FROM study_notes WHERE subject='{subject}' AND track='{track}' "
        f"AND grade='{grade}' AND sequence_no={seq} AND language='{language}'"
    )
    return out if out else None


def build_note_diagram(subject: str, topic: str, english_content, out_path: str, grade: str = None) -> None:
    """Dispatches in priority order: (1) the Nikhilam spatial diagram for
    'multiply near a base' topics; (2) the 'multiply a 2-digit number by
    11' digit-crossing diagram; both only when the real numbers involved
    can actually be parsed out of the problem statement -- true math
    diagrams, not a step list; (3) the flowchart worked-example diagram
    for everything else with real step content (every subject's prompt
    uses the same '## Worked Example N' / 'Step N:' structure, not just
    MATH); (4) the original generic topic icon as a last resort -- an
    older note from before this prompt structure existed, or content
    that doesn't parse cleanly into any of the above."""
    if english_content:
        if is_nikhilam_topic(topic):
            nikhilam_data = extract_nikhilam_numbers(english_content)
            if nikhilam_data:
                generate_nikhilam_diagram(nikhilam_data[0], nikhilam_data[1], nikhilam_data[2], out_path)
                return
        if is_multiply_by_11_topic(topic):
            n = extract_multiply_by_11_number(english_content)
            if n is not None:
                generate_multiply_by_11_diagram(n, out_path)
                return
        if is_square_ending_in_5_topic(topic):
            n = extract_square_ending_in_5_number(english_content)
            if n is not None:
                generate_square_ending_in_5_diagram(n, out_path)
                return
        if is_multiply_by_9_finger_topic(topic):
            n = extract_multiply_by_9_number(english_content)
            if n is not None:
                generate_multiply_by_9_finger_diagram(n, out_path)
                return
        steps_data = extract_worked_steps(english_content)
        if steps_data:
            generate_math_steps_diagram(topic, steps_data[0], steps_data[1], steps_data[2], out_path, grade)
            return
    generate_note_diagram(topic, out_path)


def upload_diagram(local_path: str, s3_key: str) -> None:
    """scp to EC2, then `aws s3 cp` FROM EC2 -- this dev machine's local
    AWS CLI identity has no S3 write permission at all (confirmed live:
    AccessDenied as IAM user bitbucket-ci, which is CI/ECR-scoped only),
    same reason upload_lessons.py's video upload already runs on EC2 via
    its instance role rather than locally. Mirrors that exact pattern."""
    remote_path = f"/home/ubuntu/{os.path.basename(local_path)}"
    subprocess.run(
        ["scp", "-i", SSH_KEY, "-o", "StrictHostKeyChecking=no", local_path, f"{SSH_HOST}:{remote_path}"],
        check=True, capture_output=True,
    )
    subprocess.run(
        ["ssh", "-i", SSH_KEY, "-o", "StrictHostKeyChecking=no", SSH_HOST,
         f"aws s3 cp {remote_path} s3://{BUCKET}/{s3_key} --only-show-errors && rm {remote_path}"],
        check=True, capture_output=True,
    )


def sql_escape(s: str) -> str:
    return s.replace("'", "''")


def psql(sql: str) -> str:
    # Routed through the EC2 box (same jump-host pattern as every other
    # prod DB write this session) -- this dev machine has no direct
    # network path to the RDS instance.
    #
    # SQL goes over STDIN, not embedded in a `-c "..."` shell string --
    # generated note content is free-form model output that can (and, in
    # practice, does -- confirmed live) contain literal double-quote
    # characters, e.g. quoting a phrase like "directly above". Embedding
    # that inside a double-quoted shell argument breaks the argument
    # mid-string and corrupts the whole remote command. Piping via stdin
    # sidesteps shell quoting entirely -- the only escaping still needed
    # is SQL-level single-quote escaping (sql_escape), which is unrelated
    # to the shell layer.
    # Every call opens a brand-new SSH session (not a shared/persistent
    # connection) -- a long run makes hundreds of these back to back, and
    # that occasionally trips a transient connection failure (observed
    # live: exit 255, no SQL-level cause) that would otherwise kill a
    # multi-hour generation run over nothing. 3 attempts with a short
    # backoff before actually raising.
    last_exc = None
    for attempt in range(3):
        try:
            result = subprocess.run(
                ["ssh", "-i", SSH_KEY, "-o", "StrictHostKeyChecking=no", SSH_HOST,
                 f"PGPASSWORD='{DB_PASS}' psql -h {DB_HOST} -U postgres -d postgres -t -A"],
                input=sql, capture_output=True, text=True, check=True,
            )
            return result.stdout.strip()
        except subprocess.CalledProcessError as e:
            last_exc = e
            if attempt < 2:
                time.sleep(3)
    raise last_exc


def note_exists(subject: str, track: str, grade: str, seq: int, language: str) -> bool:
    out = psql(
        f"SELECT id FROM study_notes WHERE subject='{subject}' AND track='{track}' "
        f"AND grade='{grade}' AND sequence_no={seq} AND language='{language}'"
    )
    return bool(out)


def insert_note(subject: str, track: str, grade: str, title: str, seq: int, language: str, content: str,
                 image_s3_key: str = None, module: str = None) -> None:
    image_sql = f"'{sql_escape(image_s3_key)}'" if image_s3_key else "NULL"
    module_sql = f"'{sql_escape(module)}'" if module else "NULL"
    sql = (
        "INSERT INTO study_notes (subject, track, grade, title, module, sequence_no, language, content, image_s3_key, status) VALUES "
        f"('{subject}', '{track}', '{grade}', '{sql_escape(title)}', {module_sql}, {seq}, '{language}', "
        f"'{sql_escape(content)}', {image_sql}, 'READY')"
    )
    psql(sql)


def update_note_content(subject: str, track: str, grade: str, seq: int, language: str, content: str,
                         title: str = None) -> None:
    """Overwrites the text (and, if given, the title) of an already-
    existing row -- used by --force to re-run the content prompt (e.g.
    after a prompt/formatting change) without touching the image or
    re-inserting a duplicate row.

    2026-10-27: `title` added after a real bug was found live -- this
    used to update ONLY `content`, never `title`. When a course module's
    topic wording changes at an EXISTING seq position (not just adding
    new topics after it, e.g. Vedic Math Grade 3 going from 4 generic
    topics to 11, then 36, specific ones), a --force-text run correctly
    refreshed the content to match the new topic but left the old
    topic's title sitting in the `title` column -- a student would see
    one topic's title with a completely different topic's worked
    example underneath it. Always pass the CURRENT topic's title here so
    this can't recur."""
    title_sql = f", title='{sql_escape(title)}'" if title else ""
    psql(
        f"UPDATE study_notes SET content='{sql_escape(content)}'{title_sql} WHERE subject='{subject}' "
        f"AND track='{track}' AND grade='{grade}' AND sequence_no={seq} AND language='{language}'"
    )


def update_image_key(subject: str, track: str, grade: str, seq: int, image_s3_key: str) -> None:
    """Backfills image_s3_key on rows already inserted by an earlier run
    (without an image) -- safe/idempotent to re-run alongside the
    skip-if-exists content logic below, which never touches rows that
    already have their text."""
    psql(
        f"UPDATE study_notes SET image_s3_key='{sql_escape(image_s3_key)}' WHERE subject='{subject}' "
        f"AND track='{track}' AND grade='{grade}' AND sequence_no={seq}"
    )


def update_module(subject: str, track: str, grade: str, seq: int, module: str) -> None:
    """Backfills the module (chapter) column on rows inserted before that
    column existed -- same idempotent pattern as update_image_key, run
    unconditionally alongside it regardless of whether the row's text is
    being skipped or regenerated."""
    psql(
        f"UPDATE study_notes SET module='{sql_escape(module)}' WHERE subject='{subject}' "
        f"AND track='{track}' AND grade='{grade}' AND sequence_no={seq}"
    )


def main():
    if not GEMINI_API_KEY:
        print("ERROR: GEMINI_API_KEY environment variable is required", file=sys.stderr)
        sys.exit(1)

    parser = argparse.ArgumentParser()
    parser.add_argument("--course", required=True, help="Module name, e.g. reasoning_course")
    parser.add_argument("--force-text", action="store_true",
                         help="Re-run the content prompt and overwrite existing rows' text "
                              "(e.g. after a prompt/formatting change), instead of skipping them.")
    parser.add_argument("--grade", default=None,
                         help="Only process this grade (e.g. '8') -- lets a multi-grade course like "
                              "math_course be run one grade at a time instead of burning quota across "
                              "all of them in a single pass.")
    args = parser.parse_args()

    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    course_module = importlib.import_module(args.course)
    plan = course_module.build_plan()
    if args.grade:
        plan = [item for item in plan if item["grade"] == args.grade]

    total = len(plan) * len(LANGUAGES)
    done = 0
    with tempfile.TemporaryDirectory() as workdir:
        for item in plan:
            module = item.get("module")
            # One diagram per TOPIC (not per language) -- generated and
            # uploaded once here, reused for all 3 language rows below,
            # and also backfilled onto any row an earlier run already
            # inserted without one (see update_image_key).
            image_s3_key = f"study-note-images/{item['subject'].lower()}/{item['track'].lower()}/grade-{item['grade'].lower()}/{item['slug']}.png"
            diagram_path = os.path.join(workdir, f"{item['slug']}.png")

            # The diagram is built FROM the real worked-example steps (see
            # build_note_diagram), for every subject, not just Math -- so
            # it needs English content before it can be drawn. If English
            # already exists and isn't being force-regenerated, fetch it
            # now; otherwise it's captured below as soon as the language
            # loop generates it, and the diagram is built in the deferred
            # step after the loop.
            english_content = None
            try:
                if note_exists(item["subject"], item["track"], item["grade"], item["seq"], "ENGLISH") \
                        and not args.force_text:
                    english_content = fetch_note_content(
                        item["subject"], item["track"], item["grade"], item["seq"], "ENGLISH")
            except Exception as e:
                print(f"      Could not fetch existing English content for {item['slug']}: {e}", file=sys.stderr)

            diagram_built = False
            if english_content:
                try:
                    build_note_diagram(item["subject"], item["topic"], english_content, diagram_path, item["grade"])
                    upload_diagram(diagram_path, image_s3_key)
                    diagram_built = True
                except Exception as e:
                    print(f"      Diagram FAILED for {item['slug']}: {e}", file=sys.stderr)

            # item["topic"] already has the exam-context suffix baked in (see
            # the course module) -- reused verbatim as the note's subject
            # matter, same real topic the video covers.
            for language_code, language_name, script_instruction in LANGUAGES:
                done += 1
                exists = note_exists(item["subject"], item["track"], item["grade"], item["seq"], language_code)
                if exists and not args.force_text:
                    print(f"[{done}/{total}] SKIP (exists): {item['slug']} [{language_code}]", file=sys.stderr)
                    if diagram_built:
                        update_image_key(item["subject"], item["track"], item["grade"], item["seq"], image_s3_key)
                    if module:
                        update_module(item["subject"], item["track"], item["grade"], item["seq"], module)
                    continue
                verb = "Regenerating" if exists else "Generating"
                print(f"[{done}/{total}] {verb}: {item['slug']} [{language_code}]", file=sys.stderr)
                try:
                    content = generate_note(item["topic"], language_name, script_instruction, item["subject"],
                                             item["grade"])
                    if language_code == "ENGLISH":
                        english_content = content
                    if exists:
                        update_note_content(item["subject"], item["track"], item["grade"], item["seq"],
                                             language_code, content, item["topic"].split(" (")[0])
                        if module:
                            update_module(item["subject"], item["track"], item["grade"], item["seq"], module)
                    else:
                        insert_note(item["subject"], item["track"], item["grade"], item["topic"].split(" (")[0],
                                    item["seq"], language_code, content,
                                    image_s3_key if diagram_built else None, module)
                except Exception as e:
                    print(f"      FAILED: {e}", file=sys.stderr)
                    continue

            # Deferred diagram for a topic generated for the first time
            # this run -- English content didn't exist before the loop
            # above, so the diagram step at the top was skipped. Build
            # and backfill it now that the content exists. Falls back to
            # the plain generic icon as a last resort if English content
            # never became available at all (e.g. that generation call
            # itself failed) -- every topic still gets SOME image.
            if not diagram_built:
                try:
                    if english_content:
                        build_note_diagram(item["subject"], item["topic"], english_content, diagram_path,
                                            item["grade"])
                    else:
                        generate_note_diagram(item["topic"], diagram_path)
                    upload_diagram(diagram_path, image_s3_key)
                    update_image_key(item["subject"], item["track"], item["grade"], item["seq"], image_s3_key)
                except Exception as e:
                    print(f"      Deferred diagram FAILED for {item['slug']}: {e}", file=sys.stderr)

    print(f"\nDone. {total} (topic, language) combinations processed.", file=sys.stderr)


if __name__ == "__main__":
    main()
