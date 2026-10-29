#!/usr/bin/env python3
"""
SI/Constable (TSLPRB) exam preparation course -- real Telangana State
Level Police Recruitment Board Sub-Inspector/Constable Preliminary
Written Test syllabus. One of the 22 "Preparation" subjects the founder
flagged as "very very very minimal", now getting genuine topic-by-topic
content to the same accuracy standard already used for
cbse_math_course.py.

SUBJECT="SI_CONSTABLE" matches ExamCatalog.java's
COMPETITIVE_EXAM_LABELS entry ("SI/Constable (TSLPRB)") and
StudyNoteService.java's ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP"
(not "EXAM_GUIDE").

Real TSLPRB Preliminary pattern (200 questions, 200 marks, 2 hours --
Arithmetic Ability 50, Test of Reasoning 50, General Studies 100)
already verified in ExamCatalog.java's COMPETITIVE_EXAM_PATTERNS entry
for "SI_CONSTABLE". Topic lists below researched live (2026-10-24)
against:
- https://www.freshersnow.com (Telangana Police SI/Constable syllabus)
- https://www.notification24.in (TSLPRB syllabus)
- https://www.agrijob.in (TSLPRB syllabus)

Deliberately kept to a SINGLE General Studies module rather than a
separate "Telangana-specific GK" module: the sources checked do NOT
separately enumerate Telangana-specific history/culture/geography/
government-schemes as distinct line items the way, say,
general_studies_course.py's GS_TELANGANA track does for the Group 1/
Group 2 exams -- the only Telangana-named item found in TSLPRB's own
General Studies list is "Telangana Movement and Formation of Telangana
State" (with its three named phases), which is included as one explicit
sub-topic below. Inventing a parallel Telangana-specific module with
history/culture/geography sub-topics not found in any source would not
meet this project's "real, not invented" standard -- this exam's real
syllabus genuinely stays narrower on that dimension than Group 1/Group 2,
which is why this file has fewer total topics than the SSC/Banking-style
exams. Worth re-verifying directly against tslprb.in if that site becomes
reachable.
"""

SUBJECT = "SI_CONSTABLE"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Arithmetic Ability", [
        "Number System, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Average and Percentage, with a full worked example",
        "Profit and Loss, with a full worked example",
        "Time and Work, and Work and Wages, with a full worked example",
        "Time and Distance, with a full worked example",
        "Clocks and Calendars, with a full worked example",
        "Partnership, with a full worked example",
        "Mensuration, with a full worked example",
    ]),
    ("Test of Reasoning", [
        "Verbal Reasoning: Analogies, with a full worked example",
        "Non-Verbal Reasoning, with a full worked example",
        "Similarities and Differences, with a full worked example",
        "Spatial Visualization and Orientation, with a full worked example",
        "Problem Solving and Analysis, with a full worked example",
        "Judgment and Decision-Making, with a full worked example",
        "Visual Memory, with a full worked example",
    ]),
    ("General Studies", [
        "General Science: Recent Developments, with real-world examples",
        "Environmental Protection and Everyday Observation, with real-world examples",
        "Current Events: National and International, with real-world examples",
        "History of India and the Indian National Movement, with real-world examples",
        "Principles of Geography and the Geography of India, with real-world examples",
        "Indian Polity: The Political System, with real-world examples",
        "Indian Economy: Rural Development, Planning and Reforms, with real-world examples",
        "The Telangana Movement and Formation of Telangana State, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"si-constable-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (SI/Constable TSLPRB Prelims exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
