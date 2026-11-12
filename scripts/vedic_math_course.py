#!/usr/bin/env python3
"""
Vedic Mathematics "Smart Calculation" video course -- fast mental-math
techniques drawn from Bharati Krishna Tirthaji's 16 Sutras (and sub-
sutras) of Vedic Mathematics, Grades 1-10. Distinct from math_course.py
(Telangana board concept teaching) and olympiad_math_course.py (Olympiad
MCQ speed tricks) the same way those two are distinct from each other --
this teaches genuine, named Vedic Math techniques (Nikhilam, Urdhva-
Tiryagbhyam, Ekadhikena Purvena, etc.), not generic "smart methods" or
Olympiad-pattern tricks.

subject="VEDIC_MATH" is new (also added to ai-service's ACADEMIC_SUBJECTS
for mock-test practice -- see ExamCatalog.java). track="SHORTCUTS" mirrors
REASONING/ENGLISH/IMO's shortcut tracks.

Grade-appropriate scope, same backbone as olympiad_math_course.py (Grade
1 basics -> Grade 10 algebra-adjacent): early grades get single-digit/
near-base tricks only usable with small numbers a Class 1-4 student
already works with; later grades extend the SAME named sutras to larger
numbers and algebraic identities, rather than inventing grade-specific
techniques that aren't real Vedic Math. Sutra names and what each one
actually does are real and well-documented (not invented) -- the specific
example numbers and grade placement are this platform's own curriculum
design within that real technique scope, same honest category as the
Reasoning/English/IMO Shortcuts topic lists.
"""

SUBJECT = "VEDIC_MATH"
TRACK = "SHORTCUTS"

MODULES = [
    ("Grade 1 Vedic Maths", [
        "Finger Counting and Number Bonds to 10, with a full worked example",
        "Quick Doubles and Near-Doubles Addition Tricks, with a full worked example",
        "Counting On and Counting Back Shortcuts for Subtraction, with a full worked example",
        "Making 10 Strategy for Fast Addition, with a full worked example",
    ]),
    ("Grade 2 Vedic Maths", [
        "Adding and Subtracting Near Multiples of 10, with a full worked example",
        "Finger Trick for Multiplying by 9, with a full worked example",
        "Skip Counting Shortcuts for the 2, 5, and 10 Times Tables, with a full worked example",
        "Quick Checks Using Even and Odd Number Patterns, with a full worked example",
    ]),
    ("Grade 3 Vedic Maths", [
        # Each of Grade 3's 4 real sutras expanded into a genuine small ->
        # large -> applied progression, instead of one topic per sutra --
        # same technique, graduated difficulty, not invented filler.
        "Ekadhikena Purvena: Squaring Two-Digit Numbers Ending in 5, with a full worked example",
        "Ekadhikena Purvena: Squaring Three-Digit Numbers Ending in 5, with a full worked example",
        "Ekadhikena Purvena: Word Problems Using the Squaring-Numbers-Ending-in-5 Trick, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Subtracting a Number From 100, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Subtracting a Number From 1000, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Word Problems Using Subtraction From a Power of 10, with a full worked example",
        "Finger Trick for Multiplying by 9: Single-Digit Numbers, with a full worked example",
        "Finger Trick for Multiplying by 9: Extended to Two-Digit Multiples of 10, with a full worked example",
        "Finger Trick for Multiplying by 9: Extended to Any Two-Digit Number, with a full worked example",
        "Antyayoreva: Quick Multiplication of Two-Digit Numbers With the Same Tens Digit, with a full worked example",
        "Antyayoreva: Word Problems Using the Last-Digits-Sum-to-10 Trick, with a full worked example",
        # 2026-10-26: appended (never reordered/inserted mid-list -- the
        # first 11 topics above keep their exact seq numbers so already-
        # generated notes stay matched to the same rows) after direct
        # feedback asking for far more Grade 3 topics ("push higher,
        # toward 50"). Real Grade 3 Vedic Math tops out around here
        # without inventing filler -- these are genuine new sub-skills
        # (complements, recognizing when a trick applies, checking table
        # answers) plus concrete numeric practice pages, which is how a
        # real textbook presents repeated worked examples, NOT the same
        # topic duplicated with a trivially swapped number (e.g. the
        # finger trick's "9 x 2" vs "9 x 3" is the identical 2-step
        # procedure with zero added difficulty, so that one stays at the
        # 3 topics the technique actually supports, not stretched further).
        "Ekadhikena Purvena: Practice -- Square of 15, with a full worked example",
        "Ekadhikena Purvena: Practice -- Square of 25, with a full worked example",
        "Ekadhikena Purvena: Practice -- Square of 45, with a full worked example",
        "Ekadhikena Purvena: Practice -- Square of 65, with a full worked example",
        "Ekadhikena Purvena: Practice -- Square of 75, with a full worked example",
        "Ekadhikena Purvena: Practice -- Square of 85, with a full worked example",
        "Ekadhikena Purvena: Practice -- Square of 95, with a full worked example",
        "Ekadhikena Purvena: Squaring Four-Digit Numbers Ending in 5, with a full worked example",
        "Ekadhikena Purvena: Using the Trick to Check Your Multiplication Table for 5s and 15s, with a full worked example",
        "Ekadhikena Purvena: Mixed Practice Quiz, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Finding the Ten's Complement of a Single Digit, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Finding the Hundred's Complement of a Two-Digit Number, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Finding the Thousand's Complement of a Three-Digit Number, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Practice -- 100 Minus 37, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Practice -- 100 Minus 64, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Practice -- 1000 Minus 258, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Practice -- 1000 Minus 625, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Money Word Problems Using Subtraction From 100, with a full worked example",
        "Nikhilam Navatashcaramam Dashatah: Mixed Practice Quiz, with a full worked example",
        "Finger Trick for Multiplying by 9: Using the Trick to Check Your 9 Times Table Answers, with a full worked example",
        "Finger Trick for Multiplying by 9: Word Problems, with a full worked example",
        "Finger Trick for Multiplying by 9: Mixed Practice Quiz, with a full worked example",
        "Antyayoreva: Recognizing When the Trick Applies, with a full worked example",
        "Antyayoreva: Extended to Larger Two-Digit Numbers With the Same Tens Digit Above 50, with a full worked example",
        "Antyayoreva: Mixed Practice Quiz, with a full worked example",
    ]),
    ("Grade 4 Vedic Maths", [
        "Nikhilam Multiplication Near a Base of 10, with a full worked example",
        "Multiplying Any Two-Digit Number by 11, with a full worked example",
        "Urdhva-Tiryagbhyam Introduction: Vertically and Crosswise for 2-Digit Multiplication, with a full worked example",
        "Duplex Method (Dwandwa Yoga) for Squaring Two-Digit Numbers, with a full worked example",
    ]),
    ("Grade 5 Vedic Maths", [
        "Nikhilam Multiplication Near a Base of 100, with a full worked example",
        "Urdhva-Tiryagbhyam for 3-Digit by 2-Digit Multiplication, with a full worked example",
        "Paravartya Yojayet: Quick Division by Numbers Near 10, with a full worked example",
        "Ekadhikena Purvena for Fractions: Quick Decimal Conversion of 1/19-Type Fractions, with a full worked example",
    ]),
    ("Grade 6 Vedic Maths", [
        "Nikhilam Multiplication With Numbers Above the Base, with a full worked example",
        "Urdhva-Tiryagbhyam for 3-Digit by 3-Digit Multiplication, with a full worked example",
        "Yavadunam Tavadunikritya: Squaring Numbers Close to a Base, with a full worked example",
        "Vedic Shortcut for Quick Percentage Calculation, with a full worked example",
    ]),
    ("Grade 7 Vedic Maths", [
        "Paravartya Yojayet for Algebraic Division, with a full worked example",
        "Anurupyena: Proportionality Shortcut for Multiplication Near a Convenient Base, with a full worked example",
        "Vedic Approach to Quick LCM and HCF for Larger Numbers, with a full worked example",
        "Sankalana-Vyavakalanabhyam: Simultaneous Equations by Addition and Subtraction, with a full worked example",
    ]),
    ("Grade 8 Vedic Maths", [
        "Yavadunam for Cubing Numbers Close to a Base, with a full worked example",
        "Urdhva-Tiryagbhyam for Multiplying Algebraic Binomials, with a full worked example",
        "Vedic Shortcut for Quick Square Roots of Perfect Squares, with a full worked example",
        "Vilokanam: Solving by Mere Observation for Simple Equations, with a full worked example",
    ]),
    ("Grade 9 Vedic Maths", [
        "Paravartya Yojayet for Solving Linear Equations Quickly, with a full worked example",
        "Vedic Shortcut for Quick Factorization of Quadratic Expressions, with a full worked example",
        "Gunita Samuccayah: Quick Verification of Multiplication Using Digit Sums, with a full worked example",
        "Nikhilam Extended to Algebraic Expressions Near a Base, with a full worked example",
    ]),
    ("Grade 10 Vedic Maths", [
        "Vedic Approach to Solving Quadratic Equations Quickly, with a full worked example",
        "Urdhva-Tiryagbhyam for 3-Term Polynomial Multiplication, with a full worked example",
        "Vedic Shortcut for Quick Trigonometric Ratio Estimation at Common Angles, with a full worked example",
        "Digit-Sum (Navashesh) Divisibility Checks for 3, 9, and 11, with a full worked example",
    ]),
]


def slugify(title: str, grade: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"vedic-math-shortcuts-g{grade}-{seq:03d}-{base}"


def chapter_for(module_name: str, topic: str) -> str:
    """Real Vedic Math sutra chapter this topic belongs to, for chapter-
    grouped browsing -- same "Chapter: Sub-topic" convention as
    math_course.py's chapter_for. Grades where a single sutra was
    expanded into a small -> large -> applied progression (so far, only
    Grade 3) write their topics as "Sutra Name: Sub-topic"; splitting on
    the first ": " groups those back under one named chapter instead of
    listing all of them flat under the grade. Grades with exactly one
    topic per sutra have no ": " and fall back to the whole module --
    nothing to group yet."""
    return topic.split(": ", 1)[0] if ": " in topic else module_name


def build_plan():
    plan = []
    for module_name, topics in MODULES:
        grade = module_name.split()[1]  # "Grade 5 Vedic Maths" -> "5"
        seq = 1
        for topic in topics:
            plan.append({
                "subject": SUBJECT,
                "track": TRACK,
                "grade": grade,
                "seq": seq,
                "slug": slugify(topic, grade, seq),
                "topic": f"{topic} (Vedic Mathematics technique, Grade {grade}, module: {module_name})",
                "module": chapter_for(module_name, topic),
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
