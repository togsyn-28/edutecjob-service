#!/usr/bin/env python3
"""
Postal IP LDCE (Inspector Posts Promotion) exam preparation course --
real India Post Limited Departmental Competitive Examination syllabus
for promotion to the cadre of Inspector Posts (IP). One of the 22
"Preparation" subjects the founder flagged as "very very very minimal",
now getting genuine topic-by-topic content to the same accuracy standard
already used for cbse_math_course.py.

SUBJECT="POSTAL_IP_LDCE" matches ExamCatalog.java's
COMPETITIVE_EXAM_LABELS entry ("Inspector Posts LDCE (IP)") and
StudyNoteService.java's ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP"
(not "EXAM_GUIDE"). A distinct, higher cadre from POSTAL_LDCE (which is
for promotion to Postal/Sorting Assistant) -- this is the separate LDCE
for promotion to Inspector Posts.

Real pattern, as revised for the 2026 cycle: 2 MCQ papers modeled here
(Paper I: 125 questions/250 marks/150 min -- postal legislation and
operations; Paper III: 150 questions/300 marks/180 min -- administrative/
financial/service rules plus General Ability), combined into one 275-
question/330-minute sitting, already verified in ExamCatalog.java's
COMPETITIVE_EXAM_PATTERNS entry for "POSTAL_IP_LDCE". Paper II (Noting,
Drafting, draft charge sheet -- written/descriptive, 50 marks) is NOT
modeled, same MCQ-only scoping used for POSTAL_LDCE's own excluded
papers.

Topic lists below researched live (2026-10-24) against an indexed
snippet of the official indiapost.gov.in Inspector Posts syllabus PDF
(direct fetch blocked by the site's WAF, confirmed via both WebFetch and
curl -- so this is an indexed-snippet reconstruction, not a full
official-PDF read) cross-checked against an older Department of Posts/
CEPT copy and a coaching site citing a revised syllabus dated 22.08.2025
(order no. 7-14/2011-SPN-II). Sources partially conflict on ONE point:
an older DoP/CEPT document places the CCS Pension Rules under Paper I
instead of Paper III -- the newer, more commonly cited 2025-revision
source places it under Paper III (used below), but this specific
paper-assignment could not be independently confirmed against the
official PDF itself -- flagged here per this repo's existing honesty
standard, same category of gap ExamCatalog.java already notes elsewhere.

Deliberately narrow and specific -- this is a genuinely small,
specialized administrative/legislative syllabus, not padded to match the
larger SSC/Banking-style exams' topic counts.
"""

SUBJECT = "POSTAL_IP_LDCE"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Postal Operations and Legislation (Paper I)", [
        "Post Office Savings Bank Manual Volumes I, II and III, Read with Savings Bank Orders, with real-world examples",
        "Postal Life Insurance and Rural Postal Life Insurance (PLI/RPLI), with real-world examples",
        "The IT Modernisation Project and India Post Payments Bank, with real-world examples",
        "The Post Office Act 2023 and Post Office Rules 2024, with real-world examples",
        "The Government Savings Bank Act 1873, with real-world examples",
        "The Prevention of Money Laundering Act 2002, with real-world examples",
        "Postal Manual Volume III, with real-world examples",
        "Gramin Dak Sevak Conduct and Engagement Rules 2020, with real-world examples",
    ]),
    ("Administration, Financial Rules and General Ability (Paper III)", [
        "Postal Manual Volume II: Appeals, Personal Matters and Security Deposits, with real-world examples",
        "Postal Manual Volume II: Forged and Defaced Stamps, with real-world examples",
        "Postal Manual Volume III and Volume VIII, with real-world examples",
        "Central Civil Services (Conduct and Appeal) Rules, with real-world examples",
        "The Constitution of India, with real-world examples",
        "The Central Administrative Tribunal Act 1985, with real-world examples",
        "The Revenue Recovery Act 1890, with real-world examples",
        "The Prevention of Corruption Act 1988, with real-world examples",
        "The Right to Information Act and Rules, with real-world examples",
        "The General Provident Fund (Central Service) Rules 1960, with real-world examples",
        "CCS (Pension) Rules 2021 and CCS (Commutation of Pension) Rules 1981, with real-world examples",
        "The Purchase Manual and Procurement Procedures, with real-world examples",
        "General Ability: Reasoning, with a full worked example",
        "General Ability: English, with a full worked example",
        "General Ability: General Knowledge, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"postal-ip-ldce-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (Postal IP LDCE exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
