#!/usr/bin/env python3
"""
LIC AAO (Assistant Administrative Officer, Prelims, Generalist post)
exam preparation course -- real Life Insurance Corporation of India AAO
Preliminary recruitment syllabus. One of the 22 "Preparation" subjects
the founder flagged as "very very very minimal", now getting genuine
topic-by-topic content to the same accuracy standard already used for
cbse_math_course.py.

SUBJECT="LIC_AAO" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("LIC AAO (Prelims)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real LIC AAO Prelims pattern (100 questions, 60 minutes, 20 minutes per
section -- Reasoning Ability 35, Quantitative Aptitude 35, English
Language 30 qualifying-only, no negative marking for the Generalist
post track) already verified in ExamCatalog.java's
COMPETITIVE_EXAM_PATTERNS entry for "LIC_AAO". Topic lists below
researched live (2026-10-24) against:
- https://www.mahendras.org/blogs/lic-aao-2026-27-exam-pattern-and-syllabus
- https://www.adda247.com/jobs/lic-aao-ae-syllabus-exam-pattern
- https://prepp.in/lic-aao-exam/syllabus
- https://www.ixambee.com/exams/lic-aao-syllabus
Real differentiator from IBPS/SBI/RBI prelims: adda247.com and
ixambee.com both flag that LIC AAO's Quantitative Aptitude syllabus adds
degree-level topics (Algebra, Trigonometry, Set Theory) not seen in
clerk/assistant-level banking prelims -- kept as separate topics below
rather than folded into the standard clerk-level Quant list.
"""

SUBJECT = "LIC_AAO"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Reasoning Ability", [
        "Floor-Based and Box-Based Puzzles, with a full worked example",
        "Scheduling Puzzles, with a full worked example",
        "Seating Arrangement, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Blood Relations, with a full worked example",
        "Syllogism, with a full worked example",
        "Order and Ranking, with a full worked example",
        "Inequalities, with a full worked example",
        "Data Sufficiency, with a full worked example",
        "Machine Input-Output, with a full worked example",
    ]),
    ("Quantitative Aptitude", [
        "Percentage, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Time and Work, with a full worked example",
        "Speed, Distance and Time, with a full worked example",
        "Profit and Loss, with a full worked example",
        "Data Interpretation, with a full worked example",
        "Simplification and Approximation, with a full worked example",
        "Number Series, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Mensuration, with a full worked example",
        "Probability, with a full worked example",
        "Basic Algebra (Degree-Level), with a full worked example",
        "Trigonometry (Degree-Level), with a full worked example",
        "Set Theory, with a full worked example",
    ]),
    ("English Language (Qualifying Only)", [
        "Reading Comprehension, with a full worked example",
        "Vocabulary: Synonyms and Antonyms, with a full worked example",
        "Sentence Rearrangement, with a full worked example",
        "Fill in the Blanks, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"lic-aao-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (LIC AAO Prelims exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
