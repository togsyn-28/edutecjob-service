#!/usr/bin/env python3
"""
Math Olympiad "Smart Solving Methods" video course -- shortcut/trick-based
problem-solving for SOF IMO-style competitive Olympiad questions, Grades
1-10. Distinct from math_course.py (Telangana board concept teaching) the
same way reasoning_course.py's SHORTCUTS track is distinct from general
Math -- this teaches speed tricks for Olympiad-pattern MCQs specifically,
not curriculum concepts from scratch.

subject="IMO" reuses the subject code the frontend's Learning section
already presents under "Math Olympiad (IMO)" (see learning-browse.ts's
SUBJECT_PRESENTATION) -- no frontend change needed to surface this.
track="SHORTCUTS" mirrors REASONING/ENGLISH's shortcut tracks.

Grade 5 was the initial pilot (2026-10-16), validated and now expanded to
all 10 grades. Each grade's topics are the "shortcut/smart-method" angle
on that grade's REAL standard-curriculum syllabus areas -- the same
grade-appropriate topic backbone math_course.py already uses for
Telangana board concept teaching (Grade 1 numbers/shapes -> Grade 10
quadratics/trigonometry/circles), reframed as Olympiad-style speed tricks
rather than from-scratch concept teaching, matching how real SOF IMO prep
material is structured (tests the same grade's curriculum, MCQ/speed
format). Not SOF's own published per-topic syllabus (SOF doesn't publish
one at this granularity -- only the overall pattern/question-count by
grade band, already modeled in ExamCatalog.java's OLYMPIAD_PATTERNS) --
this is this project's own curriculum design within that real grade-level
topic scope, same honest category as the Reasoning/English Shortcuts
topic lists.
"""

SUBJECT = "IMO"
TRACK = "SHORTCUTS"

MODULES = [
    ("Grade 1 Math Olympiad", [
        "Quick Addition and Subtraction Tricks Using Number Bonds, with a full worked example",
        "Fast Counting and Number Comparison Shortcuts, with a full worked example",
        "Shape and Pattern Recognition Smart Tricks, with a full worked example",
        "Simple Logical Reasoning Tricks for Olympiad Picture Puzzles, with a full worked example",
    ]),
    ("Grade 2 Math Olympiad", [
        "Quick Addition and Subtraction Tricks for Numbers up to 999, with a full worked example",
        "Multiplication Table Shortcut Tricks for 2, 5, and 10, with a full worked example",
        "Measurement and Money Quick Calculation Tricks, with a full worked example",
        "Pattern Completion Smart Tricks for Olympiad Questions, with a full worked example",
    ]),
    ("Grade 3 Math Olympiad", [
        "Speed Multiplication Tricks for 2-Digit and 3-Digit Numbers, with a full worked example",
        "Quick Division Shortcut Methods, with a full worked example",
        "Geometry Shape and Angle Spotting Tricks, with a full worked example",
        "Time and Money Word Problem Shortcuts, with a full worked example",
    ]),
    ("Grade 4 Math Olympiad", [
        "Factors and Multiples Quick-Find Tricks, with a full worked example",
        "Fraction Comparison and Simplification Shortcuts, with a full worked example",
        "Perimeter and Area Quick Calculation Tricks, with a full worked example",
        "Data Handling and Bar Graph Reading Smart Tricks, with a full worked example",
    ]),
    ("Grade 5 Math Olympiad", [
        "Speed Multiplication and Division Tricks for Olympiad Problems, with a full worked example",
        "LCM and HCF Shortcut Methods for Olympiad Questions, with a full worked example",
        "Number Series and Pattern-Spotting Smart Tricks, with a full worked example",
        "Quick Geometry Angle and Shape Tricks for Olympiad Problems, with a full worked example",
    ]),
    ("Grade 6 Math Olympiad", [
        "Integer Operation Speed Tricks, with a full worked example",
        "Fraction and Decimal Conversion Shortcuts, with a full worked example",
        "Ratio and Proportion Quick-Solve Tricks, with a full worked example",
        "Perimeter, Area, and Basic Algebra Shortcut Methods, with a full worked example",
    ]),
    ("Grade 7 Math Olympiad", [
        "Rational Number Operation Shortcuts, with a full worked example",
        "Exponents and Powers Speed Tricks, with a full worked example",
        "Algebraic Expression Simplification Shortcuts, with a full worked example",
        "Triangle and Line Angle-Finding Tricks, with a full worked example",
    ]),
    ("Grade 8 Math Olympiad", [
        "Square, Square Root, and Cube Shortcut Tricks, with a full worked example",
        "Algebraic Identity Speed-Application Tricks, with a full worked example",
        "Mensuration Quick Formula Tricks for Surface Area and Volume, with a full worked example",
        "Linear Equation Quick-Solve Shortcuts, with a full worked example",
    ]),
    ("Grade 9 Math Olympiad", [
        "Number System and Rationalization Shortcuts, with a full worked example",
        "Polynomial Factorization Speed Tricks, with a full worked example",
        "Coordinate Geometry Quick-Plot Tricks, with a full worked example",
        "Triangle Congruence and Similarity Shortcut Methods, with a full worked example",
    ]),
    ("Grade 10 Math Olympiad", [
        "Quadratic Equation Quick-Solve Tricks, with a full worked example",
        "Trigonometric Ratio Speed Tricks, with a full worked example",
        "Arithmetic Progression Shortcut Formulas, with a full worked example",
        "Circle Theorem and Tangent Quick Tricks, with a full worked example",
    ]),
]


def slugify(title: str, grade: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"imo-shortcuts-g{grade}-{seq:03d}-{base}"


def build_plan():
    plan = []
    for module_name, topics in MODULES:
        grade = module_name.split()[1]  # "Grade 5 Math Olympiad" -> "5"
        seq = 1
        for topic in topics:
            plan.append({
                "subject": SUBJECT,
                "track": TRACK,
                "grade": grade,
                "seq": seq,
                "slug": slugify(topic, grade, seq),
                "topic": f"{topic} (Math Olympiad smart solving method, Grade {grade}, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
