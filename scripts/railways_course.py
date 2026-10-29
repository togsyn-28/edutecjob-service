#!/usr/bin/env python3
"""
Railways (RRB Group D) exam preparation course -- real Railway
Recruitment Board Group D Computer Based Test syllabus. One of the 22
"Preparation" subjects the founder flagged as "very very very minimal",
now getting genuine topic-by-topic content to the same accuracy standard
already used for cbse_math_course.py.

SUBJECT="RAILWAYS" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("Railways (RRB Group D)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE"). RRB
runs several distinct exams (Group D, NTPC, ALP, JE, ...); Group D is
used here as the representative "Railways" pattern, same scoping choice
ExamCatalog.java already makes for this subject code (see separate
RRB_NTPC/RRB_ALP files for those exams' own syllabi).

Real RRB Group D CBT pattern (100 questions, 90 minutes, 4 sections --
Reasoning 30, Mathematics 25, General Science 25, General Awareness and
Current Affairs 20) already verified in ExamCatalog.java's
COMPETITIVE_EXAM_PATTERNS entry for "RAILWAYS". Topic lists below
researched live (2026-10-24) against:
- https://www.adda247.com/jobs/rrb-rrc-group-d-syllabus
- https://www.pw.live/railway/exams/rrb-group-d-general-awareness-syllabus
No official RRB notification PDF was directly fetchable during this
research; findings are cross-corroborated across multiple independent
coaching/exam-prep sources rather than a single official PDF -- flagged
here per this repo's existing honesty standard (see ExamCatalog.java's
own disputed-pattern comments).
"""

SUBJECT = "RAILWAYS"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("General Intelligence and Reasoning", [
        "Analogies, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Blood Relations, with a full worked example",
        "Syllogism, with a full worked example",
        "Puzzles and Seating Arrangement, with a full worked example",
        "Classification, with a full worked example",
        "Direction Sense, with a full worked example",
        "Mirror Images and Embedded Images, with a full worked example",
        "Non-Verbal Series, with a full worked example",
    ]),
    ("Mathematics", [
        "Number System and Simplification, with a full worked example",
        "HCF and LCM, with a full worked example",
        "Decimals and Fractions, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Percentage, with a full worked example",
        "Profit and Loss, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Time and Work, with a full worked example",
        "Time and Distance, with a full worked example",
        "Mensuration, with a full worked example",
        "Elementary Algebra, with a full worked example",
        "Calendar and Clock Problems, with a full worked example",
        "Age Calculations, with a full worked example",
        "Pipes and Cisterns, with a full worked example",
        "Data Interpretation, with a full worked example",
    ]),
    ("General Science", [
        "Motion and Force, with real-world examples",
        "Electricity and Magnetism, with real-world examples",
        "Heat and Light, with real-world examples",
        "Acids, Bases and Salts, with real-world examples",
        "Chemical Reactions and Equations, with real-world examples",
        "Human Body Systems, with real-world examples",
        "Nutrition and Diseases, with real-world examples",
        "Environment and Ecology, with real-world examples",
    ]),
    ("General Awareness and Current Affairs", [
        "Indian History and the Freedom Struggle, with real-world examples",
        "Indian Polity and the Constitution, with real-world examples",
        "Indian and World Geography, with real-world examples",
        "Indian Economy, with real-world examples",
        "Science and Technology: Space Programs, with real-world examples",
        "Sports and Awards, with real-world examples",
        "Government Welfare Schemes, with real-world examples",
        "Railways and the Railway Budget, with real-world examples",
        "Current Affairs: National and International, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"railways-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (RRB Group D exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
