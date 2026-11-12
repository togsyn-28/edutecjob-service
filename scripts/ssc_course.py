#!/usr/bin/env python3
"""
SSC CGL Tier 1 exam preparation course -- real Staff Selection Commission
Combined Graduate Level syllabus. One of the 22 "Preparation" subjects
the founder flagged as "very very very minimal" (a single hardcoded
exam-guide overview from generate_exam_guides.py, TRACK="EXAM_GUIDE"),
now getting genuine topic-by-topic content to the same accuracy standard
already used for cbse_math_course.py -- real, cross-checked section/topic
names, not invented.

SUBJECT="SSC" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS entry
("SSC (CGL/CHSL)") and StudyNoteService.java's ASPIRANT_GATED_SUBJECTS
set. TRACK="EXAM_PREP" (not "EXAM_GUIDE") since this is genuine
subject-matter content, not a single overview paragraph.

Real SSC CGL Tier 1 pattern (100 questions, 60 minutes, 4 sections of 25
each) already verified in this repo's ExamCatalog.java
COMPETITIVE_EXAM_PATTERNS entry for "SSC". The section-wise topic lists
below were researched live (2026-10-24) against:
- https://www.testbook.com/ssc-cgl-exam/syllabus
- https://competition.careers360.com/articles/ssc-cgl-syllabus-2026
- https://store.pw.live/blogs/ssc-exams/ssc-cgl-syllabus
Real exam carries -0.50 negative marking per wrong answer -- not modeled
anywhere in this app's mock-test catalog, a pre-existing simplification
(see ExamCatalog.java's own documented scope).
"""

SUBJECT = "SSC"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("General Intelligence and Reasoning", [
        "Semantic and Symbolic Analogy, with a full worked example",
        "Semantic and Symbolic Classification (Odd One Out), with a full worked example",
        "Coding-Decoding: Letter, Number and Symbol Codes, with a full worked example",
        "Number and Alphabet Series Completion, with a full worked example",
        "Syllogism and Venn Diagrams, with a full worked example",
        "Statement and Conclusion Based Reasoning, with a full worked example",
        "Blood Relations and Family Tree Puzzles, with a full worked example",
        "Direction Sense and Distance Problems, with a full worked example",
        "Word Building and Word Formation, with a full worked example",
        "Space Visualisation and Non-Verbal Series, with a full worked example",
        "Embedded Figures and Pattern Folding/Unfolding, with a full worked example",
        "Mirror Images and Water Images, with a full worked example",
        "Punched Hole and Figure Pattern Problems, with a full worked example",
        "Mathematical Operations and Symbol Substitution, with a full worked example",
        "Address Matching and Date-City Matching, with a full worked example",
    ]),
    ("Quantitative Aptitude", [
        "Number System and Simplification, with a full worked example",
        "HCF and LCM, with a full worked example",
        "Percentage: Concepts and Shortcuts, with a full worked example",
        "Ratio, Proportion and Partnership Business, with a full worked example",
        "Averages, with a full worked example",
        "Profit, Loss and Discount, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Mixture and Alligation, with a full worked example",
        "Time and Work, with a full worked example",
        "Time, Speed and Distance, with a full worked example",
        "Basic Algebraic Identities and Elementary Surds, with a full worked example",
        "Graphs of Linear Equations, with a full worked example",
        "Triangles and Their Centers: Similarity and Congruence, with a full worked example",
        "Circles: Chords, Tangents and Common Tangents, with a full worked example",
        "Regular Polygons and Mensuration of Plane Figures, with a full worked example",
        "Mensuration of Solids: Prism, Cone, Cylinder, Sphere and Pyramid, with a full worked example",
        "Trigonometric Ratios and Standard Identities, with a full worked example",
        "Heights and Distances, with a full worked example",
        "Data Interpretation: Bar, Pie and Histogram Charts, with a full worked example",
    ]),
    ("English Comprehension", [
        "Error Spotting and Sentence Correction, with a full worked example",
        "Sentence Improvement, with a full worked example",
        "Active and Passive Voice Conversion, with a full worked example",
        "Direct and Indirect Speech Conversion, with a full worked example",
        "Fill in the Blanks, with a full worked example",
        "One Word Substitution, with a full worked example",
        "Cloze Test, with a full worked example",
        "Sentence Rearrangement (Para Jumbles), with a full worked example",
        "Synonyms and Antonyms, with a full worked example",
        "Spelling Correction, with a full worked example",
        "Idioms and Phrases, with a full worked example",
        "Reading Comprehension, with a full worked example",
    ]),
    ("General Awareness", [
        "India and Neighbouring Countries: History, Culture and Geography, with real-world examples",
        "Indian Polity and the Constitution, with real-world examples",
        "Indian Economy: Basic Concepts and the Current Scene, with real-world examples",
        "Static GK: Books, Authors and Awards, with real-world examples",
        "Science and Technology: Current Developments, with real-world examples",
        "Indian and World Geography, with real-world examples",
        "Important Days, Events and Government Schemes, with real-world examples",
        "Sports: Tournaments, Trophies and Personalities, with real-world examples",
        "People in the News and Portfolio of Ministers, with real-world examples",
        "Current Affairs: National and International, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"ssc-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (SSC CGL Tier 1 exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
