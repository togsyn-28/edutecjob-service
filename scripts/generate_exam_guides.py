#!/usr/bin/env python3
"""
Generates a single written exam-guide note per competitive exam, per
language (ENGLISH, HINDI, TELUGU) -- syllabus breakdown, real pattern
(question count/duration/sections), and prep strategy. Reuses the SAME
study_notes table/pipeline built for Reasoning/English shortcut notes
(generate_study_notes.py): subject=exam code, track="EXAM_GUIDE",
grade="ALL", sequenceNo=1 -- one overview note per exam per language,
not tied to any video lesson.

The exam list below must stay in sync with ExamCatalog.java's
COMPETITIVE_EXAM_LABELS -- it's a plain Python mirror of that Java map's
keys/labels (not imported, since this runs standalone outside the Java
build), not a new source of truth.

Usage:
  GEMINI_API_KEY=... python3 generate_exam_guides.py
"""
import json
import os
import subprocess
import sys
import tempfile
import urllib.error
import urllib.request

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import icon_type_for_topic, _draw_topic_icon

GEMINI_API_KEY = os.environ.get("GEMINI_API_KEY", "")
TEXT_MODEL = "gemini-flash-lite-latest"

BUCKET = "edutecjob-storage-614817375350-ap-south-1-an"
DIAGRAM_SIZE = (500, 420)

DB_HOST = "techdb.cjwg6cawaxvs.ap-south-1.rds.amazonaws.com"
DB_PASS = "Tyghbn$2026"
SSH_KEY = "/Users/apple/Documents/keycloak-key.pem"
SSH_HOST = "ubuntu@13.205.247.100"

TRACK = "EXAM_GUIDE"
GRADE = "ALL"

# subject code -> (display label, real exam context) -- mirrors
# ExamCatalog.java's COMPETITIVE_EXAM_LABELS/COMPETITIVE_EXAM_CONTEXT.
EXAMS = [
    ("SI_CONSTABLE", "SI/Constable (TSLPRB)", "an Indian state police Sub-Inspector/Constable Preliminary Written Test (TSLPRB pattern): 200 questions, 200 marks, 2 hours -- Arithmetic Ability, Test of Reasoning, General Studies"),
    ("BANKING", "Banking (IBPS/SBI pattern)", "an IBPS/SBI-pattern Bank Clerk Preliminary recruitment exam: 100 questions, 60 minutes -- Reasoning Ability, English Language, Quantitative Aptitude"),
    ("GROUP_1", "Group 1 (TSPSC/APPSC)", "a TSPSC/APPSC Group-1 Preliminary recruitment exam: 150 questions, 150 minutes -- General Studies, General Aptitude"),
    ("GROUP_2", "Group 2 (TSPSC/APPSC)", "a TSPSC/APPSC Group-2 Paper I recruitment exam: 150 questions, 150 minutes -- General Studies and Current Affairs, General Aptitude"),
    ("RAILWAYS", "Railways (RRB Group D)", "an RRB Group D Computer Based Test: 100 questions, 90 minutes -- Reasoning, Mathematics, General Science, General Awareness"),
    ("SSC", "SSC (CGL/CHSL)", "an SSC CGL Tier 1-pattern recruitment exam: 100 questions, 60 minutes -- Reasoning, English Language, Quantitative Aptitude, General Awareness"),
    ("SSC_CHSL", "SSC CHSL", "an SSC CHSL Tier 1-pattern recruitment exam: 100 questions, 60 minutes -- Reasoning, General Awareness, Quantitative Aptitude, English Language"),
    ("POSTAL_LDCE", "Postal LDCE (PA/SA Promotion)", "an India Post Limited Departmental Competitive Examination (LDCE) Paper I for promotion of Gramin Dak Sevaks to Postal Assistant/Sorting Assistant: 100 marks, 120 minutes -- Postal Department Knowledge, General Aptitude"),
    ("POSTAL_IP_LDCE", "Inspector Posts LDCE (IP)", "an India Post LDCE for promotion to Inspector Posts: Paper I (125 questions, 150 min, postal operations/legislation) + Paper III (150 questions, 180 min, administration/general ability)"),
    ("UPSC_PRELIMS", "UPSC Civil Services Prelims", "the UPSC Civil Services Preliminary Examination, General Studies Paper I: 100 questions, 200 marks, 120 minutes, covering history, geography, polity, economy, environment, science, and current affairs"),
    ("RRB_NTPC", "RRB NTPC (CBT 1)", "an RRB NTPC Computer Based Test 1: 100 questions, 90 minutes -- General Awareness, Mathematics, General Intelligence and Reasoning"),
    ("RRB_ALP", "RRB ALP (CBT 1)", "an RRB ALP (Assistant Loco Pilot) Computer Based Test 1: 75 questions, 60 minutes -- Mathematics, General Science, General Intelligence and Reasoning, General Awareness"),
    ("SSC_MTS", "SSC MTS", "an SSC MTS (Multi-Tasking Staff) exam: 90 questions across two sessions -- Numerical and Mathematical Ability, Reasoning Ability and Problem Solving, General Awareness, English Language"),
    ("SSC_GD_CONSTABLE", "SSC GD Constable", "an SSC GD Constable exam (shared across CRPF/BSF/CISF/SSB/ITBP/Assam Rifles/SSF/Delhi Police): 80 questions, 60 minutes -- General Intelligence and Reasoning, General Knowledge and Awareness, Elementary Mathematics, English/Hindi"),
    ("RBI_ASSISTANT", "RBI Assistant (Prelims)", "a Reserve Bank of India Assistant Preliminary exam: 100 questions, 60 minutes -- English Language, Reasoning, Numerical Ability"),
    ("LIC_AAO", "LIC AAO (Prelims)", "a LIC AAO (Assistant Administrative Officer) Preliminary exam, Generalist post: 100 questions, 60 minutes -- Reasoning Ability, Quantitative Aptitude, English Language"),
    ("CTET", "CTET (Paper I)", "the Central Teacher Eligibility Test, Paper I, for teachers of Classes 1-5: 150 questions, 150 minutes -- Child Development and Pedagogy, Language I, Language II, Mathematics, Environmental Studies"),
    ("DELHI_POLICE_CONSTABLE", "Delhi Police Constable", "a Delhi Police Constable Computer Based Examination: 100 questions, 90 minutes -- General Knowledge and Current Affairs, Reasoning, Numerical Ability, Computer Awareness"),
    ("IBPS_PO", "IBPS PO (Prelims)", "an IBPS PO (Probationary Officer) Preliminary exam: 100 questions, 60 minutes -- English Language, Quantitative Aptitude, Reasoning Ability"),
    ("SBI_PO", "SBI PO (Prelims)", "a State Bank of India PO (Probationary Officer) Preliminary exam: 100 questions, 60 minutes -- English Language, Quantitative Aptitude, Reasoning Ability"),
    ("SSC_CPO", "SSC CPO (Paper 1)", "an SSC CPO (Central Police Organisation) Sub-Inspector exam, Paper 1: 200 questions, 120 minutes -- General Intelligence and Reasoning, General Knowledge, Quantitative Aptitude, English Comprehension"),
    ("NDA", "NDA Written Exam", "the UPSC National Defence Academy written exam (before the SSB interview): Mathematics (120 questions, 150 min) and General Ability Test (150 questions, 150 min)"),
    ("CDS", "CDS Written Exam", "the UPSC Combined Defence Services written exam for IMA/INA/AFA entry (before the SSB interview): English, General Knowledge, and Elementary Mathematics papers, 100 marks/120 minutes each"),
]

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


def generate_guide(label: str, exam_context: str, language_name: str, script_instruction: str) -> str:
    prompt = (
        f"Write a concise exam-guide note in {language_name}{script_instruction} for a candidate preparing for "
        f"{exam_context}. "
        "Format it like a real printed exam-guide page, using this EXACT lightweight markup so it can be "
        "rendered with real headings, bold text, and bullet lists (not plain undifferentiated text): "
        "a line starting with '## ' is a section heading; text wrapped in '**double asterisks**' is bold; a line "
        "starting with '- ' is a bullet list item. "
        "Use '## ' headings for EVERY section below, in this order: "
        "1) '## Overview' -- a one-line overview of who conducts this exam and what job/post it leads to. "
        "2) '## Exam Pattern' -- the exact pattern: total questions, total duration, and the section-by-section "
        "question breakdown (use the numbers given above exactly, don't invent different ones) as a '- ' bullet "
        "per section, with the section name and its numbers in **bold** at the start of that bullet. "
        "3) '## What Each Section Covers' -- one '- ' bullet per section, 1-2 sentences on what topics it "
        "actually covers, with the section name in **bold** at the start of that bullet. "
        "4) '## Preparation Strategy' -- a short, practical preparation strategy: how to allocate study time "
        "across sections, and the single most important tip for scoring well on this specific exam, in **bold**. "
        "Keep it genuinely concise -- a candidate should be able to read this in 2-3 minutes. "
        "Do not use any markdown symbols other than '## ' for headings, '**..**' for bold, and '- ' for bullet "
        "list items -- no '#', no '*' bullet points, no tables. "
        f"Write ENTIRELY in {language_name}{script_instruction}."
    )
    return gemini_request(prompt).strip()


def sql_escape(s: str) -> str:
    return s.replace("'", "''")


def psql(sql: str) -> str:
    # See generate_study_notes.py's psql() for why this goes over stdin,
    # not an embedded `-c "..."` shell string.
    result = subprocess.run(
        ["ssh", "-i", SSH_KEY, "-o", "StrictHostKeyChecking=no", SSH_HOST,
         f"PGPASSWORD='{DB_PASS}' psql -h {DB_HOST} -U postgres -d postgres -t -A"],
        input=sql, capture_output=True, text=True, check=True,
    )
    return result.stdout.strip()


def note_exists(subject: str, language: str) -> bool:
    out = psql(
        f"SELECT id FROM study_notes WHERE subject='{subject}' AND track='{TRACK}' "
        f"AND grade='{GRADE}' AND sequence_no=1 AND language='{language}'"
    )
    return bool(out)


def insert_note(subject: str, title: str, language: str, content: str, image_s3_key: str = None) -> None:
    image_sql = f"'{sql_escape(image_s3_key)}'" if image_s3_key else "NULL"
    sql = (
        "INSERT INTO study_notes (subject, track, grade, title, sequence_no, language, content, image_s3_key, status) VALUES "
        f"('{subject}', '{TRACK}', '{GRADE}', '{sql_escape(title)}', 1, '{language}', "
        f"'{sql_escape(content)}', {image_sql}, 'READY')"
    )
    psql(sql)


def update_note_content(subject: str, language: str, content: str) -> None:
    psql(
        f"UPDATE study_notes SET content='{sql_escape(content)}' WHERE subject='{subject}' AND track='{TRACK}' "
        f"AND grade='{GRADE}' AND sequence_no=1 AND language='{language}'"
    )


def update_image_key(subject: str, image_s3_key: str) -> None:
    psql(
        f"UPDATE study_notes SET image_s3_key='{sql_escape(image_s3_key)}' WHERE subject='{subject}' "
        f"AND track='{TRACK}' AND grade='{GRADE}' AND sequence_no=1"
    )


def generate_guide_diagram(label: str, out_path: str) -> None:
    """Same icon-per-topic B&W diagram as generate_study_notes.py -- these
    overview notes never had one at all, unlike the deeper course notes."""
    from PIL import Image, ImageDraw
    img = Image.new("RGB", DIAGRAM_SIZE, (255, 255, 255))
    draw = ImageDraw.Draw(img)
    cx, cy = DIAGRAM_SIZE[0] // 2, DIAGRAM_SIZE[1] // 2
    _draw_topic_icon(draw, icon_type_for_topic(label), cx, cy, 300)
    img.convert("L").convert("RGB").save(out_path)


def upload_diagram(local_path: str, s3_key: str) -> None:
    """scp to EC2, then `aws s3 cp` FROM EC2 -- this dev machine's local AWS
    CLI identity has no S3 write permission (see generate_study_notes.py)."""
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


def main():
    import argparse
    if not GEMINI_API_KEY:
        print("ERROR: GEMINI_API_KEY environment variable is required", file=sys.stderr)
        sys.exit(1)

    parser = argparse.ArgumentParser()
    parser.add_argument("--force-text", action="store_true",
                         help="Re-run the content prompt and overwrite existing rows' text.")
    args = parser.parse_args()

    total = len(EXAMS) * len(LANGUAGES)
    done = 0
    with tempfile.TemporaryDirectory() as workdir:
        for subject, label, exam_context in EXAMS:
            # One diagram per EXAM (not per language) -- generated/uploaded
            # once here, reused for all 3 language rows, and backfilled onto
            # any row an earlier run already inserted without one.
            image_s3_key = f"study-note-images/{subject.lower()}/{TRACK.lower()}/grade-{GRADE.lower()}/{subject.lower()}.png"
            try:
                diagram_path = os.path.join(workdir, f"{subject.lower()}.png")
                generate_guide_diagram(label, diagram_path)
                upload_diagram(diagram_path, image_s3_key)
            except Exception as e:
                print(f"      Diagram FAILED for {subject}: {e}", file=sys.stderr)
                image_s3_key = None

            for language_code, language_name, script_instruction in LANGUAGES:
                done += 1
                exists = note_exists(subject, language_code)
                if exists and not args.force_text:
                    print(f"[{done}/{total}] SKIP (exists): {subject} [{language_code}]", file=sys.stderr)
                    if image_s3_key:
                        update_image_key(subject, image_s3_key)
                    continue
                verb = "Regenerating" if exists else "Generating"
                print(f"[{done}/{total}] {verb}: {subject} [{language_code}]", file=sys.stderr)
                try:
                    content = generate_guide(label, exam_context, language_name, script_instruction)
                    if exists:
                        update_note_content(subject, language_code, content)
                        if image_s3_key:
                            update_image_key(subject, image_s3_key)
                    else:
                        insert_note(subject, f"{label}: Exam Guide", language_code, content, image_s3_key)
                except Exception as e:
                    print(f"      FAILED: {e}", file=sys.stderr)
                    continue

    print(f"\nDone. {total} (exam, language) combinations processed.", file=sys.stderr)


if __name__ == "__main__":
    main()
