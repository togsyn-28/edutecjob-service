#!/usr/bin/env python3
"""
IBPS PO (Probationary Officer, Prelims) exam preparation course -- real
Institute of Banking Personnel Selection PO Preliminary recruitment
syllabus. One of the 22 "Preparation" subjects the founder flagged as
"very very very minimal", now getting genuine topic-by-topic content to
the same accuracy standard already used for cbse_math_course.py.

SUBJECT="IBPS_PO" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("IBPS PO (Prelims)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE"). This
repo already has a banking_course.py for the generic clerk-level
"BANKING" subject (Banking & Financial Awareness, Computer Awareness,
DI-focused Quant, English), deliberately excluding generic Reasoning/
English content covered by the separate reasoning_course.py/
english_prep_course.py shared files. This IBPS_PO file instead gives the
FULL real Officer-level Prelims syllabus for all 3 of its sections, per
this task's explicit instruction (same full-section approach the task
spec itself uses as its own example for SSC).

Real IBPS PO Prelims pattern (100 questions, 60 minutes -- English 30,
Quantitative Aptitude 35, Reasoning Ability 35, -0.25 per wrong answer)
already verified in ExamCatalog.java's COMPETITIVE_EXAM_PATTERNS entry
for "IBPS_PO". Topic lists below researched live (2026-10-24) against:
- https://www.mahendras.org/blogs/ibps-po-2026-syllabus-prelims-mains-complete-subject-wise-topics-weightage-exam-pattern-and-preparation-strategy
- https://www.practicemock.com/blog/ibps-po-syllabus-2026/amp/
- https://www.bankersadda.com/ibps-po-exam-pattern-2025/
- https://edutap.in/ibps-po/syllabus/
Note: the section-wise question-count split disagrees slightly across
sources (most agree on Quant 35/Reasoning 35/English 30; one 2025
bankersadda page states Quant 30/Reasoning 40/English 30) -- this file
keeps ExamCatalog.java's 35/35/30 split for consistency with this
platform's mock-test pattern. Doesn't affect the topic lists below.
"""

SUBJECT = "IBPS_PO"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Reasoning Ability", [
        "Linear Seating Arrangement: Single and Double Row, with a full worked example",
        "Circular and Square/Rectangular Seating Arrangement, with a full worked example",
        "Floor-and-Flat Based Puzzles, with a full worked example",
        "Box-Based Puzzles, with a full worked example",
        "Day/Month/Year Scheduling Puzzles, with a full worked example",
        "Syllogism: Statement and Conclusion, with a full worked example",
        "Inequalities: Direct and Coded, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Blood Relations, with a full worked example",
        "Direction and Distance Sense, with a full worked example",
        "Order and Ranking, with a full worked example",
        "Alphanumeric Series, with a full worked example",
        "Input-Output, with a full worked example",
        "Data Sufficiency, with a full worked example",
    ]),
    ("Quantitative Aptitude", [
        "Simplification and Approximation, with a full worked example",
        "Number Series, with a full worked example",
        "Quadratic Equations, with a full worked example",
        "Data Interpretation: Tables and Bar Graphs, with a full worked example",
        "Data Interpretation: Line Graphs and Pie Charts, with a full worked example",
        "Data Interpretation: Caselets, with a full worked example",
        "Data Sufficiency, with a full worked example",
        "Ratio, Proportion and Percentage, with a full worked example",
        "Profit, Loss and Discount, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Time, Speed and Distance, with a full worked example",
        "Time and Work, with a full worked example",
        "Mixtures and Alligations, with a full worked example",
        "Surds and Indices, with a full worked example",
        "Permutation, Combination and Probability, with a full worked example",
    ]),
    ("English Language", [
        "Reading Comprehension, with a full worked example",
        "Cloze Test, with a full worked example",
        "Error Detection and Spotting Errors, with a full worked example",
        "Sentence Improvement, with a full worked example",
        "Para Jumbles, with a full worked example",
        "Fill in the Blanks, with a full worked example",
        "Word Swap and Word Rearrangement, with a full worked example",
        "Vocabulary: Synonyms, Antonyms, Idioms and Phrases, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"ibps-po-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (IBPS PO Prelims exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
