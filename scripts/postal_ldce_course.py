#!/usr/bin/env python3
"""
Postal LDCE (PA/SA Promotion) exam preparation course -- real India Post
Limited Departmental Competitive Examination Paper I syllabus, for
promotion of Gramin Dak Sevaks to Postal Assistant/Sorting Assistant.
One of the 22 "Preparation" subjects the founder flagged as "very very
very minimal", now getting genuine topic-by-topic content to the same
accuracy standard already used for cbse_math_course.py.

SUBJECT="POSTAL_LDCE" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("Postal LDCE (PA/SA Promotion)") and StudyNoteService.java's
ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real pattern, Paper I only (100 marks, 120 minutes) -- this is the
INTERNAL promotion exam existing India Post staff take. The full LDCE has
3 papers; only Paper I is MCQ and modeled here, same scoping
ExamCatalog.java already uses (Paper II is a local-language essay/
translation paper, Paper III is a typing speed test -- neither is MCQ
content this platform's generator can honestly turn into lessons).

Topic list below researched live (2026-10-24) against a single source
that reproduces the Department of Posts' own 2019 Annexure C pattern/
syllabus circular:
- https://staffnews.in/2019/05/ (genuine official-text reproduction, not
  pure coaching-site guesswork)
No second independently-corroborating official copy was found during
this research -- flagged here per this repo's existing honesty standard,
same category of single-source gap already noted elsewhere in
ExamCatalog.java's comments. This source also confirms the 50/50 split
between Part A and Part B is the REAL split (not an estimate, correcting
the "estimate" caveat currently written into ExamCatalog.java's own
POSTAL_LDCE comment), each sub-itemized exactly as the circular states.

Deliberately narrow and specific -- this is a genuinely small,
specialized department-knowledge syllabus, not padded to match the
larger SSC/Banking-style exams' topic counts.
"""

SUBJECT = "POSTAL_LDCE"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Postal Department Knowledge", [
        "Post Office Guide Part I: Mail Services, Excluding Telegraphic Money Order, with real-world examples",
        "Post Office Guide Part II: Savings Bank and Certificates, Excluding British/Irish Postal Orders, with real-world examples",
        "Basic IT Terminologies and the Modernisation Project of the Department of Posts, with real-world examples",
        "Products and Services: Mails, Banking and Remittances, with real-world examples",
        "Products and Services: Insurance, Stamps and Business Post, with real-world examples",
        "Postal Manual Volume VI Part I and Updated Savings Bank Orders, with real-world examples",
        "Postal Manual Volume VI Part III, Chapters I-II, with real-world examples",
        "Postal Manual Volume VII and the Foreign Post Manual, with real-world examples",
    ]),
    ("General Aptitude", [
        "General Awareness: Indian Geography and Civics, with real-world examples",
        "General Awareness: Indian Culture and the Freedom Struggle, with real-world examples",
        "General Awareness: Ethics and Moral Studies, with real-world examples",
        "Basic Arithmetic: BODMAS and Percentage, with a full worked example",
        "Basic Arithmetic: Profit, Loss and Simple Interest, with a full worked example",
        "Basic Arithmetic: Average, Time and Work, and Time and Distance, with a full worked example",
        "Basic Arithmetic: The Unitary Method, with a full worked example",
        "Reasoning and Analytical Ability: Non-Verbal and Pictorial, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"postal-ldce-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (Postal LDCE Paper I exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
