#!/usr/bin/env python3
"""
Telangana State Board (SCERT) Mathematics curriculum, Classes 1-10.
Phase 1 of a 3-board rollout (Telangana -> Andhra Pradesh -> CBSE) -- see
java_course.py for the pattern this mirrors.

Sourced from SCERT Telangana syllabus documents and corroborating TS-board
textbook chapter listings, not invented:
  - Classes 1-5: SCERT itself teaches these as thematic strands (Numbers,
    Geometry, Measurement, Data Handling, Patterns, Day-to-Day Maths), not
    discrete numbered chapters -- confirmed structurally, so the lesson
    list below groups each strand's real sub-topics rather than forcing a
    chapter numbering that doesn't exist at this level.
  - Classes 6-10: real, verified textbook chapter lists (Class 6 cross-
    checked against two independent sources; 7/8 against one strong
    TS-specific vendor plus thematic corroboration; 9/10 already
    confirmed against a TS board exam syllabus reference).

2026-10-24: Class 8's chapter LIST was already correct (all 15 names
verified above), but was a flat one-topic-per-chapter list -- too thin
next to the real textbook, which the founder photographed directly
(actual SCERT Telangana Class 8 Mathematics, "Government's Gift for
Students' Progress" edition). Chapter 1 "Rational Numbers" alone showed
5 distinct numbered sections (1.1 properties, 1.1.2 division, 1.4 number
line, 1.5 rational numbers between two rationals, plus the worked
exercises) -- confirmed directly from those photos. Expanded here to
3-5 real sub-topics per chapter, matching that same real depth. Chapter 1
is section-for-section verified against the photographed pages; the
other 14 chapters' sub-topic breakdowns are NOT individually photo-
verified -- they're built from the standard, consistently-documented
SCERT Telangana Class 8 syllabus structure (the same sub-topic groupings
appear identically across multiple independent TS-board sources), which
is a different confidence level than Chapter 1's direct page-by-page
verification. Worth re-confirming against the physical book chapter by
chapter if the founder photographs the rest.

track="TELANGANA" (not "ACADEMIC") so Andhra Pradesh/CBSE can be added
later as separate (subject=MATH, track=...) combos under the same grade
numbers without colliding -- same role the track field already plays for
English's ACADEMIC vs SPOKEN_ENGLISH split.
"""

SUBJECT = "MATH"
TRACK = "TELANGANA"

MODULES = [
    ("Class 1 Mathematics", [
        "Numbers 1 to 9 and Zero: Counting and Recognition",
        "Counting and Comparing Numbers up to 20",
        "Numbers up to 99: Counting and Place Value",
        "Addition of Numbers within 20",
        "Subtraction of Numbers within 20",
        "Shapes All Around Us: Basic Geometry for Class 1",
        "Measurement: Comparing Length, Weight, and Capacity",
        "Money: Recognizing Coins and Notes",
        "Patterns and Sequences for Class 1",
        "Data Handling: Simple Picture Graphs",
    ]),
    ("Class 2 Mathematics", [
        "Numbers up to 1000: Place Value",
        "Addition and Subtraction of Numbers up to 999",
        "Introduction to Fractions: Half and Quarter",
        "2D Shapes and Basic Angles",
        "Nets of Cubes and Cuboids",
        "Measurement: Length, Weight, and Capacity with Standard Units",
        "Money: Counting Amounts up to Rs 50",
        "Calendar, Days, and Months",
        "Data Handling: Tally Marks and Tables",
        "Patterns in Numbers and Shapes",
    ]),
    ("Class 3 Mathematics", [
        "Numbers up to 10,000: Place Value and Expanded Form",
        "Multiplication Tables and Concepts (2, 3, 4, 5, and 10)",
        "Introduction to Division",
        "Lines, Angles, and 2D Shapes",
        "Perimeter and Area: First Ideas",
        "Measurement: Metric Units of Length, Weight, and Capacity",
        "Money and Measurement Word Problems",
        "Calendar, Clock, and Time to the Minute",
        "Data Handling: Pictographs and Bar Graphs",
        "Patterns and Symmetry for Class 3",
    ]),
    ("Class 4 Mathematics", [
        "Numbers up to 1,00,000: Place Value and Operations",
        "Multiplication Using the Column Method",
        "Division Methods and Word Problems",
        "Divisibility Rules Explained",
        "Fractions: Like and Unlike Fractions",
        "Angles, Perimeter, and Area: Estimation",
        "Money and Measurement: Multi-Step Word Problems",
        "Unit Conversions in Measurement",
        "Time: 12-Hour and 24-Hour Clock",
        "Data Handling: Bar Graphs and Pictographs",
        "Patterns: Multiplication and Division Patterns",
    ]),
    ("Class 5 Mathematics", [
        "Numbers up to 99,999: Place Value and Rounding",
        "Multi-Digit Multiplication",
        "Multi-Digit Division",
        "Fractions: Addition and Subtraction",
        "Factors and Multiples",
        "Symmetry, Rotations, and Reflections",
        "3D Shapes and Their Properties",
        "Measurement: Metric Units and Estimation in Daily Life",
        "Area and Perimeter of Figures",
        "Time: Minutes, Seconds, and Reading Timetables",
        "Data Handling: Scaled Pictographs",
        "Patterns: Square and Triangular Numbers",
    ]),
    ("Class 6 Mathematics", [
        "Knowing Our Numbers",
        "Whole Numbers",
        "Playing with Numbers",
        "Basic Geometrical Ideas",
        "Measures of Lines and Angles",
        "Integers",
        "Fractions and Decimals",
        "Data Handling",
        "Introduction to Algebra",
        "Perimeter and Area",
        "Ratio and Proportion",
        "Symmetry",
        "Practical Geometry",
        "Understanding 3D and 2D Shapes",
    ]),
    ("Class 7 Mathematics", [
        "Integers",
        "Fractions, Decimals and Rational Numbers",
        "Simple Equations",
        "Lines and Angles",
        "Triangle and its Properties",
        "Ratio - Applications",
        "Data Handling",
        "Congruency of Triangles",
        "Construction of Triangles",
        "Algebraic Expressions",
        "Exponents",
        "Quadrilaterals",
        "Area and Perimeter",
        "Understanding 3D and 2D Shapes",
        "Symmetry",
    ]),
    ("Class 8 Mathematics", [
        "Rational Numbers: Properties -- Closure, Commutative, Associative, and Distributive",
        "Rational Numbers: Addition and Subtraction",
        "Rational Numbers: Multiplication and Division",
        "Rational Numbers: Representation on the Number Line",
        "Rational Numbers: Finding a Rational Number Between Two Rational Numbers",
        "Linear Equations in One Variable: Solving with the Variable on One Side",
        "Linear Equations in One Variable: Solving with the Variable on Both Sides",
        "Linear Equations in One Variable: Word Problems and Applications",
        "Construction of Quadrilaterals: Given Four Sides and a Diagonal",
        "Construction of Quadrilaterals: Given Three Sides and Two Diagonals",
        "Construction of Quadrilaterals: Given Two Sides and Three Angles",
        "Exponents and Powers: Laws of Exponents",
        "Exponents and Powers: Negative Exponents",
        "Exponents and Powers: Standard Form (Scientific Notation) of Large and Small Numbers",
        "Comparing Quantities Using Proportion: Ratios and Percentages",
        "Comparing Quantities Using Proportion: Profit, Loss, and Discount",
        "Comparing Quantities Using Proportion: Simple Interest and Compound Interest",
        "Square Roots and Cube Roots: Square Roots by Prime Factorisation",
        "Square Roots and Cube Roots: Square Roots by the Division Method",
        "Square Roots and Cube Roots: Cube Roots by Prime Factorisation",
        "Frequency Distribution Tables and Graphs: Grouped Frequency Distribution Tables",
        "Frequency Distribution Tables and Graphs: Drawing Histograms",
        "Frequency Distribution Tables and Graphs: Drawing Frequency Polygons",
        "Exploring Geometrical Figures: Properties of Triangles and the Pythagoras Theorem",
        "Exploring Geometrical Figures: Properties of Quadrilaterals",
        "Area of Plane Figures: Area of a Trapezium and a General Quadrilateral",
        "Area of Plane Figures: Area of a Polygon",
        "Area of Plane Figures: Circumference and Area of a Circle",
        "Direct and Inverse Proportions: Identifying and Solving Direct Proportion Problems",
        "Direct and Inverse Proportions: Identifying and Solving Inverse Proportion Problems",
        "Algebraic Expressions: Addition and Subtraction",
        "Algebraic Expressions: Multiplication of Algebraic Expressions",
        "Algebraic Expressions: Standard Identities -- (a+b) Squared, (a-b) Squared, and (a+b)(a-b)",
        "Factorisation: Taking Out Common Factors",
        "Factorisation: Using Standard Identities",
        "Factorisation: Expressions of the Form x Squared Plus px Plus q",
        "Factorisation: Division of Algebraic Expressions",
        "Visualizing 3D in 2D: Nets of Solid Shapes",
        "Visualizing 3D in 2D: Faces, Edges, and Vertices -- Euler's Formula",
        "Visualizing 3D in 2D: Top, Front, and Side Views of Solids",
        "Surface Areas and Volumes of Cubes and Cuboids: Surface Area",
        "Surface Areas and Volumes of Cubes and Cuboids: Volume",
        "Playing with Numbers: Numbers in General Form",
        "Playing with Numbers: Divisibility Tests Using Algebra",
        "Playing with Numbers: Puzzles with Two and Three Digit Numbers",
    ]),
    ("Class 9 Mathematics", [
        "Real Numbers",
        "Polynomials and Factorisation",
        "Elements of Geometry",
        "Lines and Angles",
        "Co-ordinate Geometry",
        "Linear Equation in Two Variables",
        "Triangles",
        "Quadrilaterals",
        "Statistics",
        "Surface Areas and Volumes",
        "Areas",
        "Circles",
        "Geometrical Constructions",
        "Probability",
        "Proofs in Mathematics",
    ]),
    ("Class 10 Mathematics", [
        "Real Numbers: Euclid's Division Lemma and the Fundamental Theorem of Arithmetic",
        "Sets: Introduction and Operations on Sets",
        "Polynomials: Zeros and the Division Algorithm",
        "Pair of Linear Equations in Two Variables: The Graphical Method",
        "Pair of Linear Equations in Two Variables: Algebraic Methods",
        "Quadratic Equations: Introduction and Solving by Factorisation",
        "Quadratic Equations: The Quadratic Formula and Nature of Roots",
        "Progressions: Arithmetic Progression",
        "Progressions: Geometric Progression",
        "Introduction to Trigonometry and Trigonometric Ratios",
        "Some Applications of Trigonometry: Heights and Distances",
        "Coordinate Geometry: Lines in Two Dimensions",
        "Similar Triangles",
        "Tangents and Secants to a Circle",
        "Mensuration: Surface Areas and Volumes",
        "Statistics: Mean, Median, and Mode of Grouped Data",
        "Probability: Theoretical Probability",
        "Mathematical Modelling",
    ]),
]


def slugify(title: str, grade: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"math-ts-g{grade}-{seq:03d}-{base}"


def chapter_for(grade: str, module_name: str, topic: str) -> str:
    """The real chapter this topic belongs to, for chapter-grouped browsing.
    Classes 1-5 have no discrete textbook chapters at all (see this file's
    docstring -- SCERT teaches them as thematic strands), so the whole
    grade stays one bucket there. Classes 6-10 DO have real numbered
    chapters, and each topic string already names its chapter -- either
    as the entire title (Classes 6-9, where one topic == one whole
    chapter, e.g. "Knowing Our Numbers") or as a "Chapter: Sub-topic"
    prefix (Class 10, e.g. "Progressions: Arithmetic Progression" and
    "Progressions: Geometric Progression" are two topics under the same
    "Progressions" chapter) -- splitting on the first ": " recovers it
    without needing a second, separately-maintained chapter list."""
    if int(grade) <= 5:
        return module_name
    return topic.split(": ", 1)[0] if ": " in topic else topic


def build_plan():
    plan = []
    for module_name, topics in MODULES:
        grade = module_name.split()[1]  # "Class 6 Mathematics" -> "6"
        seq = 1
        for topic in topics:
            plan.append({
                "subject": SUBJECT,
                "track": TRACK,
                "grade": grade,
                "seq": seq,
                "slug": slugify(topic, grade, seq),
                "topic": f"{topic} (Telangana State Board Class {grade} Mathematics, module: {module_name})",
                "module": chapter_for(grade, module_name, topic),
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} grades (Telangana board)")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
