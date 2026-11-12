#!/usr/bin/env python3
"""
NDA (National Defence Academy) Written Exam preparation course -- real
UPSC-conducted NDA written examination syllabus (the single
screening-stage test before the SSB interview, not a tiered Prelims).
One of the 22 "Preparation" subjects the founder flagged as "very very
very minimal", now getting genuine topic-by-topic content to the same
accuracy standard already used for cbse_math_course.py.

SUBJECT="NDA" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS entry
("NDA Written Exam") and StudyNoteService.java's ASPIRANT_GATED_SUBJECTS
set. TRACK="EXAM_PREP" (not "EXAM_GUIDE").

Real NDA pattern (2 papers -- Mathematics 120 questions/300 marks/150
min, General Ability Test 150 questions/600 marks/150 min, combined into
one modeled 270-question/300-minute sitting) already verified in
ExamCatalog.java's COMPETITIVE_EXAM_PATTERNS entry for "NDA". Topic
lists below researched live (2026-10-24) against:
- https://competition.careers360.com/articles/nda-syllabus-2026
- https://www.pw.live/examination-information-for-exam-pattern-nda
- https://store.pw.live/blogs/nda-exams/nda-syllabus
Official upsc.gov.in/indianarmy.nic.in syllabus PDFs weren't directly
fetchable during this research, but the Mathematics and GAT topic lists
agree closely across the 3 coaching sources checked and match
ExamCatalog.java's existing 120/150 question split. NDA's Mathematics
syllabus is Class 11-12 level (algebra, calculus, vectors, statistics) --
genuinely more advanced than CDS's Elementary Mathematics (see
cds_course.py), not the same depth, verified separately for each.
"""

SUBJECT = "NDA"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Mathematics", [
        "Sets, Relations and Venn Diagrams, with a full worked example",
        "De Morgan's Laws and Cartesian Products, with a full worked example",
        "Complex Numbers and Cube Roots of Unity, with a full worked example",
        "Binary and Decimal Number Systems, with a full worked example",
        "Arithmetic, Geometric and Harmonic Progressions, with a full worked example",
        "Quadratic Equations and Linear Inequalities, with a full worked example",
        "Permutations, Combinations and the Binomial Theorem, with a full worked example",
        "Logarithms, with a full worked example",
        "Matrices and Determinants, with a full worked example",
        "Trigonometric Ratios and Identities, with a full worked example",
        "Inverse Trigonometric Functions, with a full worked example",
        "Heights and Distances, with a full worked example",
        "Functions, Limits and Continuity, with a full worked example",
        "Differentiation and Applications: Maxima and Minima, with a full worked example",
        "Integration Methods and Definite Integrals, with a full worked example",
        "Differential Equations: Order, Degree and First-Order Solutions, with a full worked example",
        "Vector Algebra: Dot and Cross Products, with a full worked example",
        "Analytical Geometry of Lines and Circles, with a full worked example",
        "Analytical Geometry of Conic Sections: Parabola, Ellipse and Hyperbola, with a full worked example",
        "Three-Dimensional Geometry: Direction Cosines, Planes and Spheres, with a full worked example",
        "Statistics: Measures of Central Tendency, with a full worked example",
        "Probability: Classical and Conditional, and the Binomial Distribution, with a full worked example",
    ]),
    ("General Ability Test: English", [
        "Grammar and Usage, with a full worked example",
        "Vocabulary: Synonyms and Antonyms, with a full worked example",
        "Comprehension, with a full worked example",
        "Error Spotting, with a full worked example",
        "Sentence Ordering and Improvement, with a full worked example",
    ]),
    ("General Ability Test: General Knowledge", [
        "Physics: Matter, Heat, Light and Mechanics, with real-world examples",
        "Physics: Electricity, Magnetism and Everyday Devices, with real-world examples",
        "Chemistry: Gas Preparation, Oxidation and Reduction, with real-world examples",
        "Chemistry: Acids, Bases, Salts and Materials, with real-world examples",
        "General Science: Cells, Nutrition and Reproduction, with real-world examples",
        "General Science: Human Anatomy and the Solar System, with real-world examples",
        "History: The Renaissance and World Revolutions, with real-world examples",
        "History: The Indian Freedom Movement and the Constitution, with real-world examples",
        "History: Five-Year Plans, the United Nations and Panchsheel, with real-world examples",
        "Geography: Earth, Oceans and Atmosphere, with real-world examples",
        "Geography: Regional Geography of India, with real-world examples",
        "Geography: Earthquakes and Volcanoes, with real-world examples",
        "Current Affairs, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"nda-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (NDA Written Exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
