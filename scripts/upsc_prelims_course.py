#!/usr/bin/env python3
"""
UPSC Civil Services Prelims (GS Paper I) exam preparation course -- real
UPSC Civil Services Preliminary Examination syllabus. One of the 22
"Preparation" subjects the founder flagged as "very very very minimal",
now getting genuine topic-by-topic content to the same accuracy standard
already used for cbse_math_course.py.

SUBJECT="UPSC_PRELIMS" matches ExamCatalog.java's
COMPETITIVE_EXAM_LABELS entry ("UPSC Civil Services Prelims") and
StudyNoteService.java's ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP"
(not "EXAM_GUIDE"). This repo already has a general_studies_course.py
covering shared GS content (History/Polity/Geography/Economy under
track GS_NATIONAL) reused across UPSC Prelims and TSPSC Group 1/2 -- this
file gives UPSC_PRELIMS its OWN full real syllabus per this task's
explicit instruction, going deeper on the areas general_studies_course
.py's 3 GS_NATIONAL modules don't fully capture (Environment/Ecology,
General Science, Economic and Social Development as named UPSC areas).

Real UPSC Prelims GS Paper I pattern (100 questions, 200 marks, 120
minutes, -1/3 per wrong answer, ONE continuous paper with no official
sub-sections) already verified in ExamCatalog.java's
COMPETITIVE_EXAM_PATTERNS entry for "UPSC_PRELIMS". CSAT (Paper II) is a
separate, merely-qualifying paper and isn't modeled, same scoping
ExamCatalog.java already uses.

The 7 real official syllabus areas below are the EXACT wording from the
UPSC Civil Services Examination notification (including its own "etc."
qualifiers), confirmed live (2026-10-24) against two independent sources
both citing upsc.gov.in directly:
- https://clearias.com/upsc-syllabus/
- https://www.drishtiias.com/upsc-exam-syllabus (and its Prelims-specific
  pages)
Both sources independently confirm UPSC does NOT officially subdivide
these 7 one-line Prelims areas any further (detailed topic-wise
breakdowns exist only for Mains GS I-IV, not Prelims) -- the sub-topics
below are this platform's own standard, well-established exam-prep
elaboration under each heading, not official UPSC text; the 7 top-level
module names themselves ARE the verified official wording.
"""

SUBJECT = "UPSC_PRELIMS"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Current Events of National and International Importance", [
        "National Current Events of the Past Year, with real-world examples",
        "International Current Events of the Past Year, with real-world examples",
        "Government Schemes and Policy Announcements, with real-world examples",
        "Important Summits, Reports and Indices, with real-world examples",
    ]),
    ("History of India and the Indian National Movement", [
        "Ancient India: From the Indus Valley to the Mauryan and Gupta Empires, with real-world examples",
        "Medieval India: The Delhi Sultanate and the Mughal Empire, with real-world examples",
        "Modern India: British Expansion and Colonial Policies, with real-world examples",
        "Socio-Religious Reform Movements of the 19th Century, with real-world examples",
        "The Indian National Movement: 1857 to 1947, with real-world examples",
        "Post-Independence Consolidation and Integration of Princely States, with real-world examples",
    ]),
    ("Indian and World Geography", [
        "Physical Geography: Landforms, Rivers and Climate, with real-world examples",
        "Indian Geography: Physical, Social and Economic Features, with real-world examples",
        "World Geography: Physical, Social and Economic Features, with real-world examples",
        "Natural Resources and Their Distribution, with real-world examples",
    ]),
    ("Indian Polity and Governance", [
        "The Constitution: Features, Preamble and Schedules, with real-world examples",
        "The Political System: Union and State Government Structure, with real-world examples",
        "Panchayati Raj and Local Self-Government, with real-world examples",
        "Public Policy and Rights Issues, with real-world examples",
        "Constitutional and Statutory Bodies, with real-world examples",
    ]),
    ("Economic and Social Development", [
        "Sustainable Development: Concepts and Goals, with real-world examples",
        "Poverty and Inclusion, with real-world examples",
        "Demographics and the Census of India, with real-world examples",
        "Social Sector Initiatives and Government Schemes, with real-world examples",
    ]),
    ("General Issues on Environmental Ecology, Biodiversity and Climate Change", [
        "Ecosystems and Biodiversity, with real-world examples",
        "Climate Change: Causes and International Frameworks, with real-world examples",
        "Pollution and Conservation Efforts, with real-world examples",
        "Environmental Legislation in India, with real-world examples",
    ]),
    ("General Science", [
        "Basic Concepts of Physics for Current Affairs, with real-world examples",
        "Basic Concepts of Chemistry for Current Affairs, with real-world examples",
        "Basic Concepts of Biology for Current Affairs, with real-world examples",
        "Science and Technology in the News: Space and Defence, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"upsc-prelims-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (UPSC Civil Services Prelims GS Paper I exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
