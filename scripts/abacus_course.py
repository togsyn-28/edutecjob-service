#!/usr/bin/env python3
"""
Full syllabus-style Abacus curriculum -- technique/instruction videos,
complementing (not replacing) the existing interactive soroban practice
tool at /dashboard/abacus (AbacusComponent -- bead-by-bead practice and
timed speed drills, no instructional content of its own). Structured by
skill level (L1-L5), not school grade -- abacus training progresses by
ability, same convention as grade="ALL" for IT topics, just more levels.
"""

SUBJECT = "ABACUS"
TRACK = "FUNDAMENTALS"

LEVEL_TOPICS = {
    "L1": [
        "What is an Abacus? History and the Soroban Explained",
        "Understanding Abacus Beads: the Heaven Bead and Earth Beads",
        "Place Value on the Abacus: Ones, Tens, and Hundreds",
        "Forming Single-Digit Numbers on the Abacus",
        "Forming Two-Digit Numbers on the Abacus",
        "Forming Three-Digit and Larger Numbers on the Abacus",
        "Abacus Finger Technique: Thumb and Index Finger Movements",
        "Abacus Posture and Setup for Effective Practice",
    ],
    "L2": [
        "Simple Addition on the Abacus: Adding Without Carrying",
        "Simple Subtraction on the Abacus: Subtracting Without Borrowing",
        "Small Friend Numbers in Addition: Using Complements of 5",
        "Small Friend Numbers in Subtraction",
        "Practicing Addition Combinations on the Abacus",
        "Practicing Subtraction Combinations on the Abacus",
        "Column Addition on the Abacus",
        "Common Beginner Mistakes on the Abacus and How to Fix Them",
    ],
    "L3": [
        "Big Friend Numbers in Addition: Using Complements of 10",
        "Big Friend Numbers in Subtraction",
        "Carrying Over in Abacus Addition",
        "Borrowing in Abacus Subtraction",
        "Combining Small and Big Friends in Addition",
        "Combining Small and Big Friends in Subtraction",
        "Speed Building Techniques for Addition and Subtraction",
        "Abacus Practice Drills: Three-Digit Addition and Subtraction",
    ],
    "L4": [
        "Introduction to Multiplication on the Abacus",
        "Single-Digit Multiplication on the Abacus",
        "Two-Digit by One-Digit Multiplication on the Abacus",
        "Introduction to Division on the Abacus",
        "Simple Division on the Abacus",
        "Multiplication Tables Practice on the Abacus",
        "Common Mistakes in Abacus Multiplication and Division",
        "Abacus Practice Drills: Multiplication and Division",
    ],
    "L5": [
        "What is Anzan? Visualizing the Abacus in Your Mind",
        "Transitioning from the Physical Abacus to Mental Calculation",
        "Mental Addition Techniques Using Abacus Visualization",
        "Mental Subtraction Techniques Using Abacus Visualization",
        "Building Calculation Speed Through Mental Abacus Practice",
        "Flash Card Practice for Mental Abacus",
        "Daily Practice Routine for Mental Math Mastery",
        "Abacus and Mental Math: Benefits for Brain Development",
    ],
}


def slugify(title: str, level: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"abacus-{level.lower()}-{seq:03d}-{base}"


def build_plan():
    plan = []
    for level, topics in LEVEL_TOPICS.items():
        seq = 1
        for topic in topics:
            plan.append({
                "subject": SUBJECT,
                "track": TRACK,
                "grade": level,
                "seq": seq,
                "slug": slugify(topic, level, seq),
                "topic": topic,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(LEVEL_TOPICS)} levels")
    for level in LEVEL_TOPICS:
        print(f"  {level}: {len(LEVEL_TOPICS[level])} lessons")
