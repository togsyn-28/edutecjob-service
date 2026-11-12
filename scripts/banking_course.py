#!/usr/bin/env python3
"""
Banking exam preparation course -- real IBPS/SBI PO & Clerk syllabus areas
NOT already covered by the shared Reasoning/English Shortcuts courses
(reasoning_course.py, english_prep_course.py already cover general
competitive-exam reasoning/English, reused across SSC/Banking/Railways
alike) -- this is specifically what's UNIQUE to banking exams: Banking &
Financial Awareness, Computer Awareness, and the Data-Interpretation-heavy
flavor of Quantitative Aptitude banking exams emphasize more than SSC.

subject="BANKING" reuses the ExamCatalog subCategory code already used
for the Mock Tests pattern -- same exam, same code, learning content and
exam pattern line up under one identity. track="EXAM_PREP" (not
"SHORTCUTS") since this is genuine subject-matter content (what IS a
repo rate), not a speed-trick technique.

Real, standard IBPS/SBI syllabus topic names -- not invented.
"""

SUBJECT = "BANKING"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Banking and Financial Awareness", [
        "RBI: Structure, Functions and Monetary Policy Tools, with real-world examples",
        "Types of Banks in India and Their Roles, with real-world examples",
        "Banking Terminology Explained: NPA, CRR, SLR, and Repo Rate, with real-world examples",
        "Government Banking Schemes: PMJDY, PMMY, and Others, with real-world examples",
        "Negotiable Instruments: Cheques, Demand Drafts, and Promissory Notes, with real-world examples",
        "Digital Banking Explained: UPI, NEFT, RTGS, and IMPS, with real-world examples",
    ]),
    ("Computer Awareness for Banking Exams", [
        "Computer Fundamentals: Hardware, Software, and Generations of Computers, with real-world examples",
        "Internet, Networking, and Cyber Security Basics for Banking Exams, with real-world examples",
        "Number Systems and Common Computer Abbreviations for Banking Exams, with real-world examples",
        "Database and Operating System Basics for Banking Exams, with real-world examples",
    ]),
    ("Quantitative Aptitude for Banking (Data Interpretation Focus)", [
        "Data Interpretation: Reading Tables, Bar Graphs and Line Graphs, with a full worked example",
        "Data Interpretation: Pie Charts and Caselets, with a full worked example",
        "Simplification and Approximation Shortcuts for Banking Exams, with a full worked example",
        "Quadratic Equations and Number Series for Banking Exams, with a full worked example",
        "Data Sufficiency for Banking Exams, with a full worked example",
    ]),
    ("English for Banking Exams", [
        "Reading Comprehension Strategies for Banking Exams, with a full worked example",
        "Cloze Test and Fill in the Blanks Techniques for Banking Exams, with a full worked example",
        "Para Jumbles and Sentence Rearrangement for Banking Exams, with a full worked example",
        "Error Spotting and Sentence Correction for Banking Exams, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"banking-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (Banking exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
