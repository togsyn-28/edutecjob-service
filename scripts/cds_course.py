#!/usr/bin/env python3
"""
CDS (Combined Defence Services) Written Exam preparation course -- real
UPSC-conducted CDS written examination syllabus for IMA/INA/AFA entry
(the single screening-stage test before the SSB interview, not a tiered
Prelims). One of the 22 "Preparation" subjects the founder flagged as
"very very very minimal", now getting genuine topic-by-topic content to
the same accuracy standard already used for cbse_math_course.py.

SUBJECT="CDS" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS entry
("CDS Written Exam") and StudyNoteService.java's ASPIRANT_GATED_SUBJECTS
set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real CDS pattern used here: 3 papers (English, General Knowledge,
Elementary Mathematics), each 100 questions/100 marks/120 minutes,
already verified in ExamCatalog.java's COMPETITIVE_EXAM_PATTERNS entry
for "CDS" (that entry notes the exact question count per paper is
genuinely disputed across sources -- 100 vs 120 -- while the 100-marks/
2-hour-per-paper structure is solid; this file keeps the same 100-
question figure for consistency). OTA-only candidates sit just English +
GK; the fuller IMA/INA/AFA 3-paper version is modeled here, matching
ExamCatalog.java's scoping. Topic lists below researched live
(2026-10-24) against:
- https://www.oliveboard.in/blog/upsc-cds-syllabus
- https://iasexamportal.com/cds/syllabus (reproduces the official UPSC
  scheme-of-examination text closely)
Elementary Mathematics here is confirmed genuinely more basic
(Matriculation/Class 10 level) than NDA's Mathematics paper (Class 11-12
level, see nda_course.py) -- e.g. quadratic equations are restricted to
real roots only, and no calculus/vectors appear -- verified and kept
distinct rather than reusing NDA's math list.
"""

SUBJECT = "CDS"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("English", [
        "Reading Comprehension, with a full worked example",
        "Spotting Errors, with a full worked example",
        "Fill in the Blanks, with a full worked example",
        "Synonyms and Antonyms, with a full worked example",
        "Idioms and Phrases, with a full worked example",
        "Sentence Arrangement and Jumbled Sentences, with a full worked example",
        "Ordering of Words, with a full worked example",
        "Sentence Improvement and Correction, with a full worked example",
    ]),
    ("General Knowledge", [
        "Current Affairs, with real-world examples",
        "Indian History: Ancient, Medieval and Modern, with real-world examples",
        "The Indian Freedom Movement and Nationalism, with real-world examples",
        "Physical, Social and Economic Geography, with real-world examples",
        "Indian Polity and Governance, with real-world examples",
        "Economic and Social Development, with real-world examples",
        "Science and Technology, with real-world examples",
        "Environmental Ecology and Biodiversity, with real-world examples",
        "Defence and Security Issues, with real-world examples",
    ]),
    ("Elementary Mathematics", [
        "Number System and the Four Operations, with a full worked example",
        "Square Roots and Decimals, with a full worked example",
        "Percentage, Profit and Loss, with a full worked example",
        "Ratio, Proportion, and Simple and Compound Interest, with a full worked example",
        "Time and Work, and Time and Distance, with a full worked example",
        "HCF, LCM and Logarithms, with a full worked example",
        "Basic Algebraic Operations and Polynomials, with a full worked example",
        "The Remainder Theorem, with a full worked example",
        "Quadratic Equations with Real Roots, with a full worked example",
        "Simultaneous Linear Equations and Inequations, with a full worked example",
        "Set Notation and Laws of Indices, with a full worked example",
        "Trigonometric Ratios of Standard Angles, with a full worked example",
        "Trigonometric Identities, Heights and Distances, with a full worked example",
        "Lines, Angles and Triangle Congruence, with a full worked example",
        "Similarity, Parallelograms and Circles, with a full worked example",
        "Concurrency of Medians and Altitudes, and Loci, with a full worked example",
        "Mensuration: Areas of Plane Figures, with a full worked example",
        "Mensuration: Cuboids, Cones, Cylinders and Spheres, with a full worked example",
        "Statistics: Tabulation, Histograms and Frequency Polygons, with a full worked example",
        "Statistics: Measures of Central Tendency, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"cds-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (CDS Written Exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
