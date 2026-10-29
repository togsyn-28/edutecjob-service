#!/usr/bin/env python3
"""
SSC MTS (Multi-Tasking Staff) exam preparation course -- real Staff
Selection Commission Non-Technical recruitment syllabus. One of the 22
"Preparation" subjects the founder flagged as "very very very minimal",
now getting genuine topic-by-topic content to the same accuracy standard
already used for cbse_math_course.py.

SUBJECT="SSC_MTS" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("SSC MTS") and StudyNoteService.java's ASPIRANT_GATED_SUBJECTS
set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real SSC MTS pattern (90 questions, two sessions: Session I Numerical 20
+ Reasoning 20, no negative marking; Session II General Awareness 25 +
English 25, -1 per wrong answer) already verified in ExamCatalog.java's
COMPETITIVE_EXAM_PATTERNS entry for "SSC_MTS". Topic lists below
researched live (2026-10-24) against:
- https://satheessc.iitk.ac.in/sathee-ssc/ssc-exams/ssc-mts/ssc-details/syllabus-of-exam
  (explicitly official-notification-based; page itself 403'd on direct
  fetch, list captured from its search-indexed content)
- https://store.pw.live/blogs/ssc-exams/ssc-mts-syllabus
Deliberately NARROWER than SSC CGL/CHSL/CPO -- the real Numerical and
Mathematical Ability syllabus stays at Class 10 arithmetic + basic
geometry level with NO algebra, trigonometry, mensuration-of-solids or
data interpretation, matching MTS's own stated non-technical, lower-cadre
scope. Not padded to match the fuller exams' topic count.
"""

SUBJECT = "SSC_MTS"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Numerical and Mathematical Ability", [
        "Integers and Whole Numbers, with a full worked example",
        "LCM and HCF, with a full worked example",
        "Decimals and Fractions, with a full worked example",
        "BODMAS and Order of Operations, with a full worked example",
        "Percentage, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Profit, Loss and Discount, with a full worked example",
        "Simple Interest, with a full worked example",
        "Averages, with a full worked example",
        "Basic Geometry: Area and Perimeter, with a full worked example",
        "Time and Distance, with a full worked example",
        "Time and Work, with a full worked example",
        "Lines and Angles, with a full worked example",
        "Simple Graphs and Data Reading, with a full worked example",
        "Squares and Square Roots, with a full worked example",
    ]),
    ("Reasoning Ability and Problem Solving", [
        "Alphanumeric Series, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Analogies, with a full worked example",
        "Classification: Similarities and Differences, with a full worked example",
        "Direction Sense, with a full worked example",
        "Jumbled Sequence Arrangement, with a full worked example",
        "Non-Verbal Reasoning: Diagram-Based Problems, with a full worked example",
        "Age, Calendar and Clock Problems, with a full worked example",
    ]),
    ("General Awareness", [
        "Indian Polity and the Constitution, with real-world examples",
        "Indian History and Culture, with real-world examples",
        "Indian Economy: Basic Concepts, with real-world examples",
        "Indian and World Geography, with real-world examples",
        "General Science: Everyday Discoveries, with real-world examples",
        "Awards, Honours and Books, with real-world examples",
        "Current Affairs: Last Six to Eight Months, with real-world examples",
    ]),
    ("English Language and Comprehension", [
        "Vocabulary: Synonyms, Antonyms and Spelling, with a full worked example",
        "Grammar: Parts of Speech and Tenses, with a full worked example",
        "Subject-Verb Agreement, with a full worked example",
        "Error Spotting, with a full worked example",
        "Fill in the Blanks, with a full worked example",
        "Reading Comprehension: Simple Paragraphs, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"ssc-mts-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (SSC MTS exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
