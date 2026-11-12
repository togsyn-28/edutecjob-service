#!/usr/bin/env python3
"""
RRB NTPC (CBT 1) exam preparation course -- real Railway Recruitment
Board Non-Technical Popular Categories Computer Based Test 1 syllabus.
One of the 22 "Preparation" subjects the founder flagged as "very very
very minimal", now getting genuine topic-by-topic content to the same
accuracy standard already used for cbse_math_course.py.

SUBJECT="RRB_NTPC" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("RRB NTPC (CBT 1)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real RRB NTPC CBT 1 pattern (100 questions, 90 minutes -- General
Awareness 40, Mathematics 30, General Intelligence and Reasoning 30)
already verified in ExamCatalog.java's COMPETITIVE_EXAM_PATTERNS entry
for "RRB_NTPC". Topic lists below researched live (2026-10-24) against:
- https://unacademy.com/content/railway-exam/notification/rrb-ntpc/syllabus
- https://www.pw.live/railway/exams/rrb-ntpc-syllabus
No official RRB notification PDF was directly fetchable during this
research; findings are cross-corroborated across multiple independent
coaching/exam-prep sources, same honesty standard already used in this
repo's ExamCatalog.java comments.
"""

SUBJECT = "RRB_NTPC"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Mathematics", [
        "Number System, with a full worked example",
        "Decimals and Fractions, with a full worked example",
        "LCM and HCF, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Percentage, with a full worked example",
        "Mensuration, with a full worked example",
        "Time and Work, with a full worked example",
        "Time and Distance, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Profit and Loss, with a full worked example",
        "Elementary Algebra, with a full worked example",
        "Geometry and Trigonometry, with a full worked example",
        "Elementary Statistics, with a full worked example",
    ]),
    ("General Intelligence and Reasoning", [
        "Analogy, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Blood Relations, with a full worked example",
        "Puzzles and Seating Arrangement, with a full worked example",
        "Syllogism, with a full worked example",
        "Classification, with a full worked example",
        "Direction Sense, with a full worked example",
        "Statement and Conclusion, with a full worked example",
        "Decision Making, with a full worked example",
        "Map and Graph Interpretation, with a full worked example",
        "Data Sufficiency, with a full worked example",
    ]),
    ("General Awareness", [
        "Current Affairs: National and International, with real-world examples",
        "Indian Arts, Culture and Literature, with real-world examples",
        "General Science up to Class 10, with real-world examples",
        "Indian History and the Freedom Struggle, with real-world examples",
        "Physical, Social and Economic Geography, with real-world examples",
        "Indian Polity and Governance, with real-world examples",
        "Science and Technology: Space and Nuclear Programs, with real-world examples",
        "Global Organizations and Environment, with real-world examples",
        "Computer Basics and Abbreviations, with real-world examples",
        "Indian Economy, with real-world examples",
        "Government Welfare Programs, with real-world examples",
        "Sports and Games, with real-world examples",
        "Flora and Fauna, with real-world examples",
        "Public Sector Undertakings (PSUs), with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"rrb-ntpc-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (RRB NTPC CBT 1 exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
