#!/usr/bin/env python3
"""
Group 2 (TSPSC/APPSC) exam preparation course -- real Telangana/Andhra
Pradesh State Public Service Commission Group 2 Paper I recruitment
syllabus. One of the 22 "Preparation" subjects the founder flagged as
"very very very minimal", now getting genuine topic-by-topic content to
the same accuracy standard already used for cbse_math_course.py.

SUBJECT="GROUP_2" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("Group 2 (TSPSC/APPSC)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE"). This
repo already has a general_studies_course.py covering shared GS content
reused across UPSC Prelims and TSPSC Group 1/2 -- this file gives
GROUP_2 its OWN full real syllabus per this task's explicit instruction.
Group 2's full selection process actually runs 4 separate papers
(Paper I General Studies, Paper II History/Polity/Society of Telangana,
Paper III Economy/Development of Telangana, Paper IV Telangana Movement/
State Formation); only Paper I is modeled here as the representative
pattern, same scoping choice ExamCatalog.java already makes for this
subject.

Real TSPSC Group 2 Paper I pattern (150 questions, 150 minutes --
General Studies and Current Affairs 75, General Aptitude 75) already
verified in ExamCatalog.java's COMPETITIVE_EXAM_PATTERNS entry for
"GROUP_2". The 10 real syllabus areas below (8 General Studies/Current
Affairs + 2 General Abilities) were researched live (2026-10-24)
against:
- https://www.adda247.com (TSPSC Group 2 syllabus)
- https://www.mysarkarinaukri.com (TSPSC Group 2 syllabus)
Group 2's own list differs from Group 1's in two real, verified ways:
Group 2 explicitly names a basic-English/Class-10-level component in its
General Abilities section (not found in any Group 1 source checked), and
Group 2's polity/governance content is folded into the broader history/
heritage line rather than listed as two separate items the way Group 1's
list names "Governance and Public Policy" and "Indian Constitution and
Polity" separately -- kept as genuinely distinct from group_1_course.py
rather than copy-pasted.
"""

SUBJECT = "GROUP_2"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Current Affairs: Regional, National and International", [
        "National Current Events, with real-world examples",
        "International Current Events, with real-world examples",
        "Telangana-Specific Current Events, with real-world examples",
    ]),
    ("International Relations and Events", [
        "India's Foreign Policy and Bilateral Relations, with real-world examples",
        "International Organizations and Global Summits, with real-world examples",
    ]),
    ("General Science: Achievements in Science and Technology", [
        "India's Scientific and Technological Achievements, with real-world examples",
        "Science and Technology in Current Affairs, with real-world examples",
    ]),
    ("World, Indian and Telangana Geography", [
        "World Geography: Physical Features, with real-world examples",
        "Indian Geography: Physical and Economic Features, with real-world examples",
        "Telangana Geography: Districts, Rivers and Resources, with real-world examples",
    ]),
    ("Environmental Issues and Disaster Management", [
        "Environmental Issues and Climate Change, with real-world examples",
        "Disaster Management: Prevention and Response Strategies, with real-world examples",
    ]),
    ("Indian History and Cultural Heritage", [
        "Ancient and Medieval Indian History, with real-world examples",
        "Modern Indian History and the Freedom Struggle, with real-world examples",
    ]),
    ("Telangana State: Heritage, Society, Culture and Policies", [
        "Telangana's Historical Dynasties and the Telangana Movement, with real-world examples",
        "Telangana Society, Culture, Arts and Literature, with real-world examples",
        "Telangana Government Policies and Welfare Schemes, with real-world examples",
    ]),
    ("Social Inclusion and Rights Issues", [
        "Gender, Caste and Tribal Rights Issues, with real-world examples",
        "Inclusive Policies and Reservation, with real-world examples",
    ]),
    ("General Abilities: Logical Reasoning and Data Interpretation", [
        "Logical Reasoning: Analogies and Classification, with a full worked example",
        "Analytical Ability and Data Interpretation, with a full worked example",
    ]),
    ("General Abilities: Basic English", [
        "Basic Grammar and Vocabulary (Class 10 Level), with a full worked example",
        "Reading Comprehension (Class 10 Level), with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"group2-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (TSPSC/APPSC Group 2 Paper I exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
