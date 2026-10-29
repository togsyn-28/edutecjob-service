#!/usr/bin/env python3
"""
Group 1 (TSPSC/APPSC) exam preparation course -- real Telangana/Andhra
Pradesh State Public Service Commission Group 1 Preliminary recruitment
syllabus. One of the 22 "Preparation" subjects the founder flagged as
"very very very minimal", now getting genuine topic-by-topic content to
the same accuracy standard already used for cbse_math_course.py.

SUBJECT="GROUP_1" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("Group 1 (TSPSC/APPSC)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE"). This
repo already has a general_studies_course.py covering shared GS content
(including a GS_TELANGANA track) reused across UPSC Prelims and TSPSC
Group 1/2 -- this file gives GROUP_1 its OWN full real syllabus per this
task's explicit instruction, with the real General Aptitude/Reasoning
paper that general_studies_course.py does NOT cover, plus the exact
13-area real TSPSC list (not an invented split).

Real TSPSC Group 1 Prelims pattern (150 questions, 150 minutes, a SINGLE
paper, qualifying only, no negative marking -- General Studies 75,
General Aptitude/arithmetic and reasoning 75) already verified in
ExamCatalog.java's COMPETITIVE_EXAM_PATTERNS entry for "GROUP_1". The 13
real syllabus areas below (12 General Studies + 1 General Aptitude) were
researched live (2026-10-24) against:
- https://www.adda247.com (TSPSC Group 1 syllabus)
- https://competition.careers360.com/articles/tspsc-group-1-syllabus
- https://www.sscadda.com (TSPSC Group 1 syllabus)
TSPSC has since been renamed TGPSC; tgpsc.gov.in is the current
authoritative source but wasn't directly reachable during this research
-- the list below is third-party-sourced, flagged here per this repo's
existing honesty standard.
"""

SUBJECT = "GROUP_1"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("History and Cultural Heritage of India", [
        "Ancient and Medieval Indian History, with real-world examples",
        "Modern Indian History and the Freedom Struggle, with real-world examples",
        "Indian Art, Architecture and Literature, with real-world examples",
    ]),
    ("Indian Constitution and Polity", [
        "Fundamental Rights, Duties and Directive Principles, with real-world examples",
        "Union and State Government Structure, with real-world examples",
        "Constitutional Bodies and Amendments, with real-world examples",
    ]),
    ("Governance and Public Policy", [
        "E-Governance Initiatives, with real-world examples",
        "Public Policy Formulation and Implementation, with real-world examples",
        "The Right to Information and Citizen Services, with real-world examples",
    ]),
    ("Policies of Telangana State", [
        "Telangana Government Schemes and Welfare Programs, with real-world examples",
        "Telangana Industrial and IT Policy, with real-world examples",
        "Telangana Agricultural and Irrigation Policy, with real-world examples",
    ]),
    ("Society, Culture, Heritage, Arts and Literature of Telangana", [
        "Telangana's Historical Dynasties: Kakatiyas, Qutb Shahis and Asaf Jahis, with real-world examples",
        "Telangana Folk Culture, Festivals and Arts, with real-world examples",
        "Telangana Literature and Literary Figures, with real-world examples",
    ]),
    ("Social Exclusion and Inclusive Policies", [
        "Gender, Caste and Tribal Rights Issues, with real-world examples",
        "Disability Rights and Inclusive Policies, with real-world examples",
        "Reservation Policy in India, with real-world examples",
    ]),
    ("Current Affairs: Regional, National and International", [
        "National Current Events, with real-world examples",
        "International Current Events, with real-world examples",
        "Telangana-Specific Current Events, with real-world examples",
    ]),
    ("International Relations and Events", [
        "India's Foreign Policy and Bilateral Relations, with real-world examples",
        "International Organizations and India's Role, with real-world examples",
    ]),
    ("General Science and Technology", [
        "India's Achievements in Science and Technology, with real-world examples",
        "Space Technology and ISRO Missions, with real-world examples",
    ]),
    ("Environmental Issues and Disaster Management", [
        "Environmental Issues and Climate Change, with real-world examples",
        "Disaster Management: Prevention and Response Strategies, with real-world examples",
    ]),
    ("Economic and Social Development of India", [
        "Indian Economy: Basic Concepts and Five-Year Plans, with real-world examples",
        "Economic Reforms and Social Development Indicators, with real-world examples",
    ]),
    ("Geography", [
        "World and Indian Geography, with real-world examples",
        "Telangana Geography: Districts, Rivers and Resources, with real-world examples",
    ]),
    ("General Aptitude: Logical Reasoning and Data Interpretation", [
        "Logical Reasoning: Analogies and Classification, with a full worked example",
        "Analytical Ability: Puzzles and Series, with a full worked example",
        "Data Interpretation: Tables and Graphs, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"group1-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (TSPSC/APPSC Group 1 Prelims exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
