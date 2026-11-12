#!/usr/bin/env python3
"""
General Studies course -- the shared syllabus backbone UPSC Prelims and
Telangana's TSPSC Group 1/2 exams both test (History, Polity, Geography,
Economy), PLUS Telangana-specific GS (History, Movement, Economy) that
Group exam aspirants specifically need and UPSC aspirants don't -- a real,
named distinction in how these exams are actually structured, not an
invented split.

subject="GENERAL_STUDIES" is new (not a 1:1 reuse of UPSC_PRELIMS/GROUP_1/
GROUP_2's ExamCatalog codes) since this ONE course genuinely serves all
three exams' overlapping GS portion at once, rather than being tied to
just one. track="GS_NATIONAL" vs "GS_TELANGANA" splits the national-India GS
modules from the Telangana-specific ones within the same subject, same
role the track field already plays for English's ACADEMIC vs
SPOKEN_ENGLISH split.

Real, standard UPSC/TSPSC GS syllabus topic names -- not invented.
"""

SUBJECT = "GENERAL_STUDIES"
GRADE = "ALL"

MODULES = [
    ("GS_NATIONAL", "Indian History", [
        "Ancient India: From the Indus Valley Civilization to the Mauryan Empire, with real-world examples",
        "Medieval India: The Delhi Sultanate and the Mughal Empire, with real-world examples",
        "Modern India: British Rule and Socio-Religious Reform Movements, with real-world examples",
        "The Indian Freedom Struggle: From 1857 to the Quit India Movement, with real-world examples",
        "Post-Independence India: Integration of Princely States and Nation Building, with real-world examples",
    ]),
    ("GS_NATIONAL", "Indian Polity and Governance", [
        "The Indian Constitution: Key Features, Preamble, and Schedules, with real-world examples",
        "Union and State Government Structure and Functions, with real-world examples",
        "Fundamental Rights, Fundamental Duties, and Directive Principles, with real-world examples",
        "Local Self-Government: Panchayati Raj and Urban Municipalities, with real-world examples",
        "Constitutional Bodies: Election Commission, CAG, and UPSC, with real-world examples",
    ]),
    ("GS_NATIONAL", "Indian Geography and Economy", [
        "Indian Geography: Physical Features, Rivers, and Climate, with real-world examples",
        "Indian Economy: Basic Concepts, Five-Year Plans, and Reforms, with real-world examples",
        "Indian Agriculture and Industry: Structure and Key Policies, with real-world examples",
        "Current Affairs for Competitive Exams: How to Prepare Effectively, with real-world examples",
    ]),
    ("GS_TELANGANA", "Telangana History and Culture", [
        "Ancient and Medieval Telangana: From the Kakatiyas to the Qutb Shahis, with real-world examples",
        "Telangana Under the Asaf Jahi Nizams, with real-world examples",
        "The Telangana Armed Struggle, 1946 to 1951, with real-world examples",
        "The Telangana Movement for Separate Statehood, 1969 to 2014, with real-world examples",
        "Formation of Telangana State: Key Milestones and Personalities, with real-world examples",
    ]),
    ("GS_TELANGANA", "Telangana Polity, Geography and Economy", [
        "Telangana State Government Structure and Administration, with real-world examples",
        "Telangana Geography: Districts, Rivers, and Natural Resources, with real-world examples",
        "Telangana Economy: Key Sectors and Government Schemes, with real-world examples",
        "Telangana Culture, Festivals, and Heritage, with real-world examples",
    ]),
]


def slugify(title: str, track: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"general-studies-{track.lower()}-{seq:03d}-{base}"


def build_plan():
    plan = []
    seq_by_track = {"GS_NATIONAL": 1, "GS_TELANGANA": 1}
    plan_ = []
    for track, module_name, topics in MODULES:
        for topic in topics:
            seq = seq_by_track[track]
            plan_.append({
                "subject": SUBJECT,
                "track": track,
                "grade": GRADE,
                "seq": seq,
                "slug": slugify(topic, track, seq),
                "topic": f"{topic} (General Studies for UPSC/TSPSC Group exams, module: {module_name})",
                "module": module_name,
            })
            seq_by_track[track] += 1
    return plan_


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for track, module_name, topics in MODULES:
        print(f"  [{track}] {module_name}: {len(topics)} lessons")
