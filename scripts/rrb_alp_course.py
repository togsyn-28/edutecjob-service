#!/usr/bin/env python3
"""
RRB ALP (Assistant Loco Pilot, CBT 1) exam preparation course -- real
Railway Recruitment Board Computer Based Test 1 syllabus. One of the 22
"Preparation" subjects the founder flagged as "very very very minimal",
now getting genuine topic-by-topic content to the same accuracy standard
already used for cbse_math_course.py.

SUBJECT="RRB_ALP" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("RRB ALP (CBT 1)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real RRB ALP CBT 1 pattern (75 questions, 60 minutes -- Mathematics 20,
General Science 20, General Intelligence and Reasoning 25, General
Awareness and Current Affairs 10) already verified in ExamCatalog.java's
COMPETITIVE_EXAM_PATTERNS entry for "RRB_ALP" -- that entry already flags
that sources disagree on whether a more recent cycle dropped General
Awareness from CBT 1 entirely (one source's revised split only summed to
65, not 75); this file keeps the General Awareness module for the same
reason ExamCatalog.java does (the longer-standing, broadly-agreed
4-section pattern), with the same caveat carried forward. Topic lists
below researched live (2026-10-24) against:
- https://competitivecracker.com/blog/rrb-alp-syllabus-2026
- https://www.adda247.com (RRB ALP syllabus)
- https://www.pw.live (RRB ALP syllabus)
"""

SUBJECT = "RRB_ALP"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Mathematics", [
        "Number System and BODMAS, with a full worked example",
        "Decimals and Fractions, with a full worked example",
        "HCF and LCM, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Percentage, with a full worked example",
        "Profit and Loss, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Time and Work, with a full worked example",
        "Pipes and Cisterns, with a full worked example",
        "Time and Distance, with a full worked example",
        "Mensuration, with a full worked example",
        "Algebra, with a full worked example",
        "Geometry and Trigonometry, with a full worked example",
        "Statistics, with a full worked example",
        "Calendar and Clock Problems, with a full worked example",
        "Age-Based Problems, with a full worked example",
        "Square Roots, with a full worked example",
    ]),
    ("General Intelligence and Reasoning", [
        "Analogies, with a full worked example",
        "Alphabet and Number Series, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Relationships and Blood Relations, with a full worked example",
        "Venn Diagrams, with a full worked example",
        "Syllogism, with a full worked example",
        "Classification, with a full worked example",
        "Direction Sense, with a full worked example",
        "Data Interpretation, with a full worked example",
        "Statement and Conclusion, with a full worked example",
        "Mathematical Operations, with a full worked example",
        "Decision Making, with a full worked example",
    ]),
    ("General Science", [
        "Motion and Force, with real-world examples",
        "Electricity, with real-world examples",
        "Heat and Light, with real-world examples",
        "Acids and Bases, with real-world examples",
        "Chemical Reactions, with real-world examples",
        "Human Body Systems, with real-world examples",
        "Nutrition and Diseases, with real-world examples",
        "Environment, with real-world examples",
    ]),
    ("General Awareness and Current Affairs", [
        "Current Affairs: National and International, with real-world examples",
        "Static GK, with real-world examples",
        "Indian History, Polity and Geography, with real-world examples",
        "Indian Economy, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"rrb-alp-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (RRB ALP CBT 1 exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
