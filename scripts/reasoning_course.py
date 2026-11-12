#!/usr/bin/env python3
"""
Competitive-exam Quantitative Aptitude + Logical Reasoning SHORTCUTS course --
SSC/Banking-style speed techniques and tricks, not general concept teaching
(Math itself is covered separately, see math_course.py). Topics sourced from
real, commonly-taught SSC CGL/CHSL and Banking (IBPS/SBI) exam-prep
curricula (percentage/simplification/Vedic-math shortcuts, syllogism/
coding-decoding/seating-arrangement techniques) -- not invented, matching
this project's established standard of real-pattern sourcing (see
ExamCatalog.java, math_course.py).

track="SHORTCUTS" -- distinct from any future general-reasoning-concepts
track, since this is specifically exam-speed-technique content.
"""

SUBJECT = "REASONING"
TRACK = "SHORTCUTS"
GRADE = "ALL"  # exam-prep content, not grade-banded

MODULES = [
    ("Quantitative Aptitude Shortcuts", [
        "Fraction to Percentage Conversion Shortcut, with a full worked example",
        "Successive Percentage Change Shortcut (Profit then Loss, Price Increase then Decrease), with a full worked example",
        "BODMAS Simplification Speed Technique, with a full worked example",
        "Vedic Math Trick: Multiplying Any Two-Digit Number by 11, with a full worked example",
        "Vedic Math Trick: Multiplying Any Number by 99, 999, with a full worked example",
        "Speed Trick: Squaring Any Number Ending in 5, with a full worked example",
        "Speed Trick: Dividing Any Number by 5, 25, and 125, with a full worked example",
        "Profit and Loss: Quick Calculation Shortcut Using Percentage, with a full worked example",
        "Ratio and Proportion: Shortcut Technique for Partnership Problems, with a full worked example",
        "Time and Work: Shortcut Formula Using LCM Method, with a full worked example",
        "Time, Speed and Distance: Shortcut Conversion Technique (km/h to m/s), with a full worked example",
        "Average: Quick Calculation Shortcut for Consecutive Numbers, with a full worked example",
        "Number System: Divisibility Rule Shortcuts for 2, 3, 4, 6, 8, 9, 11, with a full worked example",
        "Simple Interest vs Compound Interest: Quick Comparison Shortcut, with a full worked example",
        "Data Interpretation: Quick Percentage and Ratio Reading Technique, with a full worked example",
    ]),
    ("Logical Reasoning Shortcuts", [
        "Syllogism: Venn Diagram Shortcut Method, with a full worked example",
        "Coding-Decoding: Letter Shifting Pattern Trick, with a full worked example",
        "Coding-Decoding: Number Coding Pattern Trick, with a full worked example",
        "Blood Relations: Family Tree Diagram Shortcut Technique, with a full worked example",
        "Seating Arrangement: Linear Arrangement Shortcut Strategy, with a full worked example",
        "Seating Arrangement: Circular Arrangement Shortcut Strategy, with a full worked example",
        "Number Series: Pattern Recognition Shortcut Technique, with a full worked example",
        "Inequality: Direct Elimination Shortcut Technique, with a full worked example",
        "Direction Sense: Shortcut Technique for Direction and Distance Problems, with a full worked example",
        "Puzzles: Shortcut Strategy for Floor-Based Puzzles, with a full worked example",
        "Analogy: Pattern-Matching Shortcut Technique, with a full worked example",
        "Alphabet Test: Quick Position-Finding Shortcut, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"reasoning-{seq:03d}-{base}"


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
                "topic": f"{topic} (SSC/Banking competitive exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
