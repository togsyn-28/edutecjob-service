#!/usr/bin/env python3
"""
SBI PO (Probationary Officer, Prelims) exam preparation course -- real
State Bank of India PO Preliminary recruitment syllabus. One of the 22
"Preparation" subjects the founder flagged as "very very very minimal",
now getting genuine topic-by-topic content to the same accuracy standard
already used for cbse_math_course.py.

SUBJECT="SBI_PO" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("SBI PO (Prelims)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real SBI PO Prelims pattern (100 questions, 60 minutes, -0.25 per wrong
answer) is solid across sources; the exact section-wise question-count
SPLIT is genuinely disputed -- variants seen are 30/40/30, 30/35/35, and
40/30/30 (English/Quant/Reasoning ordering also varies). ExamCatalog
.java's own comment already flags this exact dispute and keeps 30/35/35
as its working assumption (English 30, Quantitative Aptitude 35,
Reasoning Ability 35) -- this file keeps that same split for consistency
with this platform's mock-test pattern. Topic lists below researched
live (2026-10-24) against:
- https://www.mahendras.org/blogs/sbi-po-syllabus-prelims-and-mains-subject-wise-detailed-topics
- https://bankopedia.co.in/banking-exams/sbi-po-syllabus-2026
- https://prepp.in/sbi-po-exam/syllabus
- https://www.pw.live/exams/bank-jobs/sbi-po-syllabus/
Real differentiator from IBPS PO: mahendras.org flags a recent shift in
SBI PO's English section toward contextual/usage-based questions over
pure grammar-rule testing -- reflected below as its own topic rather than
folded into generic error-spotting content.
"""

SUBJECT = "SBI_PO"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Reasoning Ability", [
        "Circular Seating Arrangement, with a full worked example",
        "Linear Seating Arrangement, with a full worked example",
        "Square and Rectangular Seating Arrangement, with a full worked example",
        "Floor-Based and Box-Based Puzzles, with a full worked example",
        "Scheduling Puzzles, with a full worked example",
        "Syllogism, with a full worked example",
        "Blood Relations, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Inequalities, with a full worked example",
        "Direction Sense, with a full worked example",
        "Order and Ranking, with a full worked example",
        "Alphanumeric Series, with a full worked example",
        "Input-Output, with a full worked example",
        "Data Sufficiency, with a full worked example",
    ]),
    ("Quantitative Aptitude", [
        "Data Interpretation: Table, Bar, Line and Pie Charts, with a full worked example",
        "Data Interpretation: Caselets, with a full worked example",
        "Number Series, with a full worked example",
        "Simplification and Approximation, with a full worked example",
        "Quadratic Equations, with a full worked example",
        "Data Sufficiency, with a full worked example",
        "Percentage, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Profit and Loss, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Time and Work, with a full worked example",
        "Time, Speed and Distance, with a full worked example",
    ]),
    ("English Language", [
        "Reading Comprehension, with a full worked example",
        "Cloze Test, with a full worked example",
        "Para Jumbles, with a full worked example",
        "Fill in the Blanks, with a full worked example",
        "Error Detection, with a full worked example",
        "Sentence Improvement, with a full worked example",
        "Contextual Vocabulary Usage, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"sbi-po-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (SBI PO Prelims exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
