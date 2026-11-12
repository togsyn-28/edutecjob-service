#!/usr/bin/env python3
"""
Delhi Police Constable exam preparation course -- real SSC-conducted
Delhi Police Constable (Executive) Computer Based Examination syllabus.
One of the 22 "Preparation" subjects the founder flagged as "very very
very minimal", now getting genuine topic-by-topic content to the same
accuracy standard already used for cbse_math_course.py.

SUBJECT="DELHI_POLICE_CONSTABLE" matches ExamCatalog.java's
COMPETITIVE_EXAM_LABELS entry ("Delhi Police Constable") and
StudyNoteService.java's ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP"
(not "EXAM_GUIDE").

Real Delhi Police Constable pattern (100 questions, 90 minutes --
General Knowledge and Current Affairs 50, Reasoning 25, Numerical
Ability 15, Computer Awareness 10, -0.25 per wrong answer) already
verified in ExamCatalog.java's COMPETITIVE_EXAM_PATTERNS entry for
"DELHI_POLICE_CONSTABLE". Topic lists below researched live (2026-10-24)
against:
- https://www.pw.live/ssc/exams/delhi-police-constable-syllabus
- https://competition.careers360.com (Delhi Police Constable syllabus)
- https://www.oliveboard.in/blog/delhi-police-constable-syllabus
- https://www.aglasem.com (Delhi Police Constable syllabus)
Multiple sources note the official syllabus PDF for the current
recruitment cycle had not yet been released at the time of this
research; the topic lists below are carried over from the most recent
prior notification cycle, consistent with how these aggregator sources
themselves present the syllabus.
"""

SUBJECT = "DELHI_POLICE_CONSTABLE"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("General Knowledge and Current Affairs", [
        "Indian History, with real-world examples",
        "Sports: Tournaments and Personalities, with real-world examples",
        "Events of National and International Importance, with real-world examples",
        "Indian Culture, with real-world examples",
        "Indian and World Geography, with real-world examples",
        "Indian Economy, with real-world examples",
        "Indian Polity and the Constitution, with real-world examples",
        "Science and Technology: Scientific Research, with real-world examples",
    ]),
    ("Reasoning", [
        "Analogies, with a full worked example",
        "Similarities and Differences, with a full worked example",
        "Spatial Visualisation and Orientation, with a full worked example",
        "Visual Memory, with a full worked example",
        "Discrimination and Observation, with a full worked example",
        "Relationship Concepts, with a full worked example",
        "Arithmetical Reasoning and Number Series, with a full worked example",
        "Figural Classification, with a full worked example",
        "Non-Verbal Series, with a full worked example",
        "Coding-Decoding, with a full worked example",
    ]),
    ("Numerical Ability", [
        "Number System and Computation, with a full worked example",
        "Decimals and Fractions, with a full worked example",
        "Fundamental Arithmetic Operations, with a full worked example",
        "Percentage, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Averages, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Profit and Loss, with a full worked example",
        "Mensuration, with a full worked example",
        "Time and Distance, with a full worked example",
        "Time and Work, with a full worked example",
    ]),
    ("Computer Awareness", [
        "Computer Fundamentals and Hardware, with real-world examples",
        "Word Processing with MS Word, with real-world examples",
        "Spreadsheets with MS Excel, with real-world examples",
        "Communication and Email, with real-world examples",
        "Internet and the World Wide Web, with real-world examples",
        "Web Browsers and Web Browsing Software, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"delhi-police-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (Delhi Police Constable exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
