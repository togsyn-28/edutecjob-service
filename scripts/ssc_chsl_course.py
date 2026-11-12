#!/usr/bin/env python3
"""
SSC CHSL Tier 1 exam preparation course -- real Staff Selection Commission
Combined Higher Secondary Level syllabus. One of the 22 "Preparation"
subjects the founder flagged as "very very very minimal" (a single
hardcoded exam-guide overview from generate_exam_guides.py,
TRACK="EXAM_GUIDE"), now getting genuine topic-by-topic content to the
same accuracy standard already used for cbse_math_course.py.

SUBJECT="SSC_CHSL" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS
entry ("SSC CHSL") and StudyNoteService.java's ASPIRANT_GATED_SUBJECTS
set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real SSC CHSL Tier 1 pattern (100 questions, 60 minutes, 4 sections of 25
each) already verified in this repo's ExamCatalog.java
COMPETITIVE_EXAM_PATTERNS entry for "SSC_CHSL". Section-wise topic lists
below were researched live (2026-10-24) against:
- https://store.pw.live/blogs/ssc-exams/ssc-chsl-syllabus (most detailed,
  closely mirrors the official SSC wording)
- https://competition.careers360.com/articles/ssc-chsl-syllabus
- https://www.mahendras.org/blogs/ssc-chsl-syllabus-tier-1-and-tier-2
CHSL's Quantitative Aptitude syllabus groups topics slightly differently
from SSC CGL's (Number Systems / Fundamental Arithmetic / Algebra /
Geometry / Mensuration / Trigonometry / Statistical Charts) -- kept as
found rather than forced into CGL's grouping. CHSL also has a Tier 2
descriptive/typing-skill stage, not modeled here since it isn't an MCQ
syllabus (same "only the MCQ-gradable paper" scoping already used
elsewhere in this app's exam catalog).
"""

SUBJECT = "SSC_CHSL"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("General Intelligence", [
        "Semantic, Symbolic and Figural Analogy, with a full worked example",
        "Semantic, Symbolic and Figural Classification, with a full worked example",
        "Symbolic Operations and Trends, with a full worked example",
        "Space and Direction Orientation, with a full worked example",
        "Venn Diagrams and Drawing Inferences, with a full worked example",
        "Punched Hole and Pattern Folding/Unfolding, with a full worked example",
        "Semantic and Figural Series, with a full worked example",
        "Number Series Completion, with a full worked example",
        "Embedded Figures, with a full worked example",
        "Critical Thinking and Problem Solving, with a full worked example",
        "Emotional and Social Intelligence, with a full worked example",
        "Word Building, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Numerical Operations, with a full worked example",
    ]),
    ("Quantitative Aptitude", [
        "Number Systems: Whole Numbers, Decimals and Fractions, with a full worked example",
        "Percentage: Concepts and Shortcuts, with a full worked example",
        "Ratio, Proportion and Square Roots, with a full worked example",
        "Averages, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Profit, Loss and Discount, with a full worked example",
        "Partnership and Mixture-Alligation, with a full worked example",
        "Time and Distance, and Time and Work, with a full worked example",
        "Basic Algebraic Identities and Elementary Surds, with a full worked example",
        "Graphs of Linear Equations, with a full worked example",
        "Triangles: Congruence, Similarity and Centers, with a full worked example",
        "Circles: Chords, Tangents and Common Tangents, with a full worked example",
        "Regular Polygons, with a full worked example",
        "Mensuration: Prism, Cone, Cylinder, Sphere and Pyramid, with a full worked example",
        "Trigonometric Ratios and Heights and Distances, with a full worked example",
        "Statistical Charts: Histogram, Frequency Polygon, Bar and Pie Diagram, with a full worked example",
    ]),
    ("English Language", [
        "Spot the Error, with a full worked example",
        "Fill in the Blanks, with a full worked example",
        "Synonyms and Homonyms, with a full worked example",
        "Antonyms, with a full worked example",
        "Spelling and Misspelt Words, with a full worked example",
        "Idioms and Phrases, with a full worked example",
        "One Word Substitution, with a full worked example",
        "Improvement of Sentences, with a full worked example",
        "Active and Passive Voice, with a full worked example",
        "Direct and Indirect Narration, with a full worked example",
        "Shuffling of Sentence Parts, with a full worked example",
        "Shuffling of Sentences in a Passage, with a full worked example",
        "Cloze Passage, with a full worked example",
        "Comprehension Passage, with a full worked example",
    ]),
    ("General Awareness", [
        "India and Neighbouring Countries, with real-world examples",
        "Current Events of National and International Importance, with real-world examples",
        "Everyday Science and Scientific Research, with real-world examples",
        "Indian History and Culture, with real-world examples",
        "Indian and World Geography, with real-world examples",
        "Indian Polity and Governance, with real-world examples",
        "Indian Economy and General Policy, with real-world examples",
        "Static GK and Government Schemes, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"ssc-chsl-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (SSC CHSL Tier 1 exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
