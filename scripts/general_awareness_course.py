#!/usr/bin/env python3
"""
General Awareness / Static GK course -- the shared GK backbone tested
across SSC, Railways (RRB NTPC/ALP), Police/Constable exams (SI Constable,
Delhi Police Constable, SSC GD Constable), and Postal exams -- distinct
from general_studies_course.py (India History/Polity/Geography/Economy
depth, specifically for UPSC/TSPSC Group exams) and banking_course.py's
Banking & Financial Awareness module (banking-specific terms/schemes).
This is the broader static-GK + current-affairs-method + general-science
content most SSC/Railways/Police-style exams actually test, which neither
of those two covers.

subject="GENERAL_AWARENESS" is new. track="EXAM_PREP" (not "SHORTCUTS")
since this is subject-matter content, not a speed-trick technique.

Real, standard SSC/Railways/Police GK syllabus topic areas -- not
invented.
"""

SUBJECT = "GENERAL_AWARENESS"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Static GK Fundamentals", [
        "Indian National Symbols: Flag, Emblem, Anthem, and National Song, with real-world examples",
        "Important Days and Dates Observed in India and the World, with real-world examples",
        "Awards and Honours: Padma Awards, Nobel Prize, and Bharat Ratna, with real-world examples",
        "Sports General Knowledge: Major Tournaments, Trophies, and Terminology, with real-world examples",
        "Books and Authors: Important Indian and International Works, with real-world examples",
        "Notable Firsts in India: Science, Sports, and Politics, with real-world examples",
    ]),
    ("Current Affairs Essentials", [
        "How to Prepare Current Affairs for Competitive Exams, with real-world examples",
        "Government Schemes and Policies: A Year-Round Preparation Approach, with real-world examples",
        "International Organizations: UN, WHO, IMF, and Their Roles, with real-world examples",
        "Science and Technology in the News: Key Concepts Explained Simply, with real-world examples",
        "Important Summits and Conferences: India and the World, with real-world examples",
    ]),
    ("General Science for Competitive Exams", [
        "Physics Basics for General Awareness: Units, Forces, and Energy, with real-world examples",
        "Chemistry Basics for General Awareness: Elements and Compounds, with real-world examples",
        "Biology Basics for General Awareness: The Human Body and Common Diseases, with real-world examples",
        "Environmental Science: Ecosystems, Pollution, and Conservation, with real-world examples",
        "Space and Defence General Knowledge: ISRO, DRDO, and Recent Missions, with real-world examples",
    ]),
    ("Indian Economy and Finance Basics", [
        "Basic Economic Concepts: GDP, Inflation, and Fiscal Policy, with real-world examples",
        "Indian Financial System: Stock Markets and Regulatory Bodies, with real-world examples",
        "Government Budget: Key Terms and the Budget Process, with real-world examples",
        "International Trade Basics for Competitive Exams, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"general-awareness-{seq:03d}-{base}"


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
                "topic": f"{topic} (General Awareness for SSC/Railways/Police competitive exams, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
