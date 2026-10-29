#!/usr/bin/env python3
"""
Quantitative Aptitude course -- the shared Quant/Numerical Ability
syllabus tested across almost every competitive exam (SSC, Railways,
Banking, Police/Constable, Postal, Defence) -- distinct from
banking_course.py's Quant module (which is Data-Interpretation-focused,
the specific slant Banking exams weight heavily) and from vedic_math_course
.py (speed-calculation tricks, not full syllabus coverage). This is the
standard arithmetic-through-basic-geometry syllabus nearly every
Tier-1/Tier-2 competitive exam quant section actually tests.

subject="QUANTITATIVE_APTITUDE" is new. track="EXAM_PREP".

Real, standard SSC/Railways/Banking quant syllabus topic names -- not
invented.
"""

SUBJECT = "QUANTITATIVE_APTITUDE"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Arithmetic Foundations", [
        "Number System: Divisibility Rules and Properties, with a full worked example",
        "HCF and LCM: Concepts and Shortcut Methods, with a full worked example",
        "Percentage: Concepts and Quick Calculation Methods, with a full worked example",
        "Profit, Loss and Discount, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Ratio, Proportion and Partnership, with a full worked example",
    ]),
    ("Time, Speed, Distance and Work", [
        "Time and Distance: Concepts and Shortcut Methods, with a full worked example",
        "Boats and Streams, with a full worked example",
        "Time and Work: Concepts and Shortcut Methods, with a full worked example",
        "Pipes and Cisterns, with a full worked example",
    ]),
    ("Algebra and Averages", [
        "Average: Concepts and Shortcut Methods, with a full worked example",
        "Mixture and Alligation, with a full worked example",
        "Linear Equations for Competitive Exams, with a full worked example",
        "Quadratic Equations for Competitive Exams, with a full worked example",
        "Age-Based Problems, with a full worked example",
    ]),
    ("Geometry and Mensuration", [
        "Basic Geometry: Lines, Angles and Triangles for Competitive Exams, with a full worked example",
        "Mensuration: Area and Perimeter of 2D Shapes, with a full worked example",
        "Mensuration: Volume and Surface Area of 3D Shapes, with a full worked example",
        "Trigonometry Basics for Competitive Exams, with a full worked example",
        "Coordinate Geometry Basics for Competitive Exams, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"quant-aptitude-{seq:03d}-{base}"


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
                "topic": f"{topic} (Quantitative Aptitude for SSC/Railways/Banking/Police competitive exams, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
