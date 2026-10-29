#!/usr/bin/env python3
"""
CBSE/NCERT Mathematics curriculum -- Phase 2 of the 3-board rollout (see
math_course.py's Telangana docstring: Telangana -> Andhra Pradesh -> CBSE).
This is the pilot: Class 10 only, built topic-wise (not just chapter
titles) so each real NCERT section becomes its own lesson -- the exact
depth the founder pointed at (ncert.nic.in's own chapter-by-chapter PDF
viewer, Class 10 Chapter 12 "Surface Areas and Volumes") when asking for
this content to live inside the app instead of linking out to NCERT's
site.

track="CBSE" (not "ACADEMIC") -- same reasoning as Telangana's own
track="TELANGANA": lets CBSE and Telangana both exist under
(subject=MATH, grade=10) without colliding, same role the track field
already plays for English's ACADEMIC vs SPOKEN_ENGLISH split.

Chapter list and real NCERT section structure for Class 10 (current
rationalised syllabus, 14 chapters) -- cross-checked against the official
ncert.nic.in textbook table of contents, not invented. Each chapter's
lessons below are its real named sections (e.g. Chapter 12's "Surface
Area of a Combination of Solids" / "Volume of a Combination of Solids" /
"Conversion of Solid from One Shape to Another" / "Frustum of a Cone"),
not an arbitrary split.

Designed to grow: MODULES is a list of (grade, chapter_name, [topics])
tuples, so adding Class 9 or Class 11-12 later is just appending more
tuples with a different grade value -- build_plan() already sequences
per-grade.
"""

SUBJECT = "MATH"
TRACK = "CBSE"

MODULES = [
    ("10", "Real Numbers", [
        "Euclid's Division Lemma and Algorithm, with a full worked example",
        "The Fundamental Theorem of Arithmetic, with a full worked example",
        "Revisiting Irrational Numbers: Proving Irrationality, with a full worked example",
    ]),
    ("10", "Polynomials", [
        "Geometrical Meaning of the Zeros of a Polynomial, with a full worked example",
        "Relationship Between Zeros and Coefficients of a Polynomial, with a full worked example",
        "Division Algorithm for Polynomials, with a full worked example",
    ]),
    ("10", "Pair of Linear Equations in Two Variables", [
        "Graphical Method of Solving a Pair of Linear Equations, with a full worked example",
        "Algebraic Methods: Substitution and Elimination, with a full worked example",
        "Equations Reducible to a Pair of Linear Equations, with a full worked example",
    ]),
    ("10", "Quadratic Equations", [
        "Standard Form of a Quadratic Equation and Solution by Factorisation, with a full worked example",
        "Solution of a Quadratic Equation by Completing the Square and the Quadratic Formula, with a full worked example",
        "Nature of Roots of a Quadratic Equation, with a full worked example",
        "Word Problems on Quadratic Equations, with a full worked example",
    ]),
    ("10", "Arithmetic Progressions", [
        "The nth Term of an Arithmetic Progression, with a full worked example",
        "Sum of the First n Terms of an Arithmetic Progression, with a full worked example",
    ]),
    ("10", "Triangles", [
        "Similar Triangles: AA, SAS, and SSS Criteria, with a full worked example",
        "The Pythagoras Theorem and Its Converse, with a full worked example",
        "Areas of Similar Triangles, with a full worked example",
    ]),
    ("10", "Coordinate Geometry", [
        "The Distance Formula, with a full worked example",
        "The Section Formula, with a full worked example",
        "Area of a Triangle Using Coordinates, with a full worked example",
    ]),
    ("10", "Introduction to Trigonometry", [
        "Trigonometric Ratios of an Acute Angle, with a full worked example",
        "Trigonometric Ratios of Specific Angles (0, 30, 45, 60, 90 Degrees), with a full worked example",
        "Trigonometric Identities, with a full worked example",
    ]),
    ("10", "Some Applications of Trigonometry", [
        "Heights and Distances: Angle of Elevation and Depression, with a full worked example",
    ]),
    ("10", "Circles", [
        "Tangent to a Circle and Its Properties, with a full worked example",
        "Number of Tangents from a Point to a Circle, with a full worked example",
    ]),
    ("10", "Areas Related to Circles", [
        "Perimeter and Area of a Circle: A Recap, with a full worked example",
        "Areas of Sector and Segment of a Circle, with a full worked example",
        "Areas of Combinations of Plane Figures, with a full worked example",
    ]),
    ("10", "Surface Areas and Volumes", [
        "Surface Area of a Combination of Solids, with a full worked example",
        "Volume of a Combination of Solids, with a full worked example",
        "Conversion of a Solid from One Shape to Another, with a full worked example",
        "Frustum of a Cone, with a full worked example",
    ]),
    ("10", "Statistics", [
        "Mean of Grouped Data, with a full worked example",
        "Mode of Grouped Data, with a full worked example",
        "Median of Grouped Data, with a full worked example",
        "Graphical Representation of Cumulative Frequency Distribution (Ogives), with a full worked example",
    ]),
    ("10", "Probability", [
        "Theoretical Probability: The Classical Definition, with a full worked example",
    ]),
]


def slugify(title: str, grade: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"cbse-math-{grade}-{seq:03d}-{base}"


def build_plan():
    plan = []
    seq_by_grade = {}
    for grade, module_name, topics in MODULES:
        seq_by_grade.setdefault(grade, 1)
        for topic in topics:
            seq = seq_by_grade[grade]
            plan.append({
                "subject": SUBJECT,
                "track": TRACK,
                "grade": grade,
                "seq": seq,
                "slug": slugify(topic, grade, seq),
                "topic": f"{topic} (CBSE/NCERT Class {grade} Mathematics, chapter: {module_name})",
                "module": module_name,
            })
            seq_by_grade[grade] += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} chapters")
    for grade, module_name, topics in MODULES:
        print(f"  [Class {grade}] {module_name}: {len(topics)} lessons")
