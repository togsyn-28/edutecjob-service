#!/usr/bin/env python3
"""
SSC CPO (Central Police Organisation) Sub-Inspector exam preparation
course -- real Staff Selection Commission Paper 1 syllabus. One of the 22
"Preparation" subjects the founder flagged as "very very very minimal",
now getting genuine topic-by-topic content to the same accuracy standard
already used for cbse_math_course.py.

SUBJECT="SSC_CPO" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("SSC CPO (Paper 1)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real SSC CPO Paper 1 pattern (200 questions, 120 minutes, 4 sections of
50 each, -0.25 per wrong answer) already verified in ExamCatalog.java's
COMPETITIVE_EXAM_PATTERNS entry for "SSC_CPO" (that entry also notes one
source claims a 2026 revision to 100Q/60min, not independently
corroborated -- this file keeps the same long-standing pattern
ExamCatalog.java uses). Topic lists below researched live (2026-10-24)
against:
- https://www.pw.live/ssc/exams/ssc-cpo-syllabus
- https://competition.careers360.com/articles/ssc-cpo-syllabus
- https://www.mahendras.org/blogs/ssc-cpo-syllabus
- https://www.oliveboard.in/blog/ssc-cpo-syllabus
"""

SUBJECT = "SSC_CPO"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("General Intelligence and Reasoning", [
        "Verbal Reasoning: Analogies and Classification, with a full worked example",
        "Syllogism, with a full worked example",
        "Linear and Circular Seating Arrangement, with a full worked example",
        "Double Lineup and Scheduling Puzzles, with a full worked example",
        "Input-Output, with a full worked example",
        "Blood Relations, with a full worked example",
        "Directions and Distances, with a full worked example",
        "Ordering and Ranking, with a full worked example",
        "Data Sufficiency, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Arithmetical Reasoning and Number Series, with a full worked example",
        "Mirror Images and Paper Folding, with a full worked example",
        "Spatial Visualization, with a full worked example",
    ]),
    ("General Knowledge and General Awareness", [
        "Current Affairs: National and International, with real-world examples",
        "Awards, Honours and Books, with real-world examples",
        "Sports and Entertainment, with real-world examples",
        "Important Dates and Obituaries, with real-world examples",
        "Scientific Research and Developments, with real-world examples",
        "India and Neighbouring Countries: History and Culture, with real-world examples",
        "Indian and World Geography, with real-world examples",
        "Indian Polity and the Constitution, with real-world examples",
    ]),
    ("Quantitative Aptitude", [
        "Percentage, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Data Interpretation, with a full worked example",
        "Mensuration and Geometry, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Problems on Ages, with a full worked example",
        "Profit and Loss, with a full worked example",
        "Number Series, with a full worked example",
        "Speed, Distance and Time, with a full worked example",
        "Time and Work, with a full worked example",
        "Number System, with a full worked example",
        "Quadratic Equations, with a full worked example",
    ]),
    ("English Comprehension", [
        "Reading Comprehension, with a full worked example",
        "Grammar and Usage, with a full worked example",
        "Vocabulary: Synonyms and Antonyms, with a full worked example",
        "Active and Passive Voice, with a full worked example",
        "Para Jumbles, with a full worked example",
        "Fill in the Blanks, with a full worked example",
        "Error Correction, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"ssc-cpo-examprep-{seq:03d}-{base}"


def build_plan():
    plan = []
    seq = 1
    for module_name, topics in MODULES:
        for topic in topics:
            plan.append({
                "subject": SUBJECT,
                "track": TRACK,
                "grade": GRADE,
                "seq": seq,
                "slug": slugify(topic, seq),
                "topic": f"{topic} (SSC CPO Paper 1 exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
