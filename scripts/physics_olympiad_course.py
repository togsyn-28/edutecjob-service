#!/usr/bin/env python3
"""
Physics Olympiad "Smart Solving Methods" video course -- shortcut/trick-
based problem-solving for SOF NSO-style Science Olympiad questions, Grades
1-10, scoped to the physics strand specifically. Same pattern as
olympiad_math_course.py (see that file's docstring for the full
reasoning): each grade's topics are the real, grade-appropriate physics/
physical-science curriculum areas (NCERT/CBSE Science syllabus), reframed
as Olympiad-style speed tricks rather than from-scratch concept teaching.

Honest grade-scoping note: "Physics" isn't really a separable subject
until roughly Grade 6 in Indian school curricula -- Grades 1-5 Science
Olympiad content is general EVS/Science (light, magnets, simple machines,
materials), not distinguishable "physics" yet. Grades 1-5 below use the
real physics-ADJACENT topics that genuinely exist at those grades; true
physics (motion, force, electricity, light/optics with real formulas)
starts at Grade 6.

subject="NSO" reuses the subject code the frontend's Learning section
already presents under "Science Olympiad (NSO)" (see learning-browse.ts's
SUBJECT_PRESENTATION) -- no frontend change needed. track="PHYSICS_
SHORTCUTS" (not just "SHORTCUTS") so this never collides on sequence_no
with any future Chemistry/Biology NSO shortcuts course sharing the same
subject -- same role TRACK already plays elsewhere (e.g. MATH's
"TELANGANA" vs a future "ANDHRA_PRADESH").
"""

SUBJECT = "NSO"
TRACK = "PHYSICS_SHORTCUTS"

MODULES = [
    ("Grade 1 Physics Olympiad", [
        "Light and Shadow Quick Observation Tricks, with a full worked example",
        "Magnet Attraction and Repulsion Smart Tricks, with a full worked example",
        "Push and Pull: Simple Force Identification Tricks, with a full worked example",
        "Sound and Hearing Quick Fact Tricks, with a full worked example",
    ]),
    ("Grade 2 Physics Olympiad", [
        "Properties of Materials: Hard, Soft, and Flexible Quick Tricks, with a full worked example",
        "Simple Machines Around Us: Lever and Wheel Smart Tricks, with a full worked example",
        "Heat and Temperature Quick Observation Tricks, with a full worked example",
        "Floating and Sinking Smart Prediction Tricks, with a full worked example",
    ]),
    ("Grade 3 Physics Olympiad", [
        "Force and Motion: Quick Identification Tricks, with a full worked example",
        "Light: Transparent, Translucent, and Opaque Quick Tricks, with a full worked example",
        "Simple Machines: Pulleys and Inclined Planes Smart Tricks, with a full worked example",
        "Magnetism: Poles and Compass Quick Tricks, with a full worked example",
    ]),
    ("Grade 4 Physics Olympiad", [
        "Electric Circuits: Quick Conductor and Insulator Tricks, with a full worked example",
        "Friction: Quick Identification and Reduction Tricks, with a full worked example",
        "Sound: Pitch and Loudness Quick Tricks, with a full worked example",
        "Shadows and Light Sources: Quick Prediction Tricks, with a full worked example",
    ]),
    ("Grade 5 Physics Olympiad", [
        "Work, Force, and Energy: Quick Identification Tricks, with a full worked example",
        "Simple Circuits and Switches: Quick Troubleshooting Tricks, with a full worked example",
        "Reflection of Light: Quick Mirror Image Tricks, with a full worked example",
        "Natural Resources and Energy Sources Quick Fact Tricks, with a full worked example",
    ]),
    ("Grade 6 Physics Olympiad", [
        "Motion and Measurement: Speed Calculation Shortcuts, with a full worked example",
        "Electric Current and Circuits: Quick Diagram-Reading Tricks, with a full worked example",
        "Light, Shadows, and Reflections: Quick Ray-Diagram Tricks, with a full worked example",
        "Simple Machines and Mechanical Advantage Shortcuts, with a full worked example",
    ]),
    ("Grade 7 Physics Olympiad", [
        "Heat Transfer: Quick Conduction, Convection, and Radiation Tricks, with a full worked example",
        "Electric Current Effects: Quick Calculation Tricks, with a full worked example",
        "Motion and Time: Speed-Distance-Time Shortcut Formulas, with a full worked example",
        "Light: Reflection and Image Formation Quick Tricks, with a full worked example",
    ]),
    ("Grade 8 Physics Olympiad", [
        "Force and Pressure: Quick Calculation Shortcuts, with a full worked example",
        "Friction: Quick Factor-Identification Tricks, with a full worked example",
        "Sound: Frequency and Amplitude Quick Calculation Tricks, with a full worked example",
        "Chemical Effects of Electric Current: Quick Fact Tricks, with a full worked example",
    ]),
    ("Grade 9 Physics Olympiad", [
        "Motion: Speed, Velocity, and Acceleration Quick Formula Tricks, with a full worked example",
        "Force and Laws of Motion: Quick Application Tricks, with a full worked example",
        "Gravitation: Quick Formula and Calculation Shortcuts, with a full worked example",
        "Work, Energy, and Power: Quick Calculation Shortcuts, with a full worked example",
    ]),
    ("Grade 10 Physics Olympiad", [
        "Light: Refraction and Lens Formula Quick Tricks, with a full worked example",
        "Electricity: Ohm's Law and Circuit Quick-Solve Tricks, with a full worked example",
        "Magnetic Effects of Electric Current: Quick Right-Hand Rule Tricks, with a full worked example",
        "Sources of Energy: Quick Fact and Comparison Tricks, with a full worked example",
    ]),
]


def slugify(title: str, grade: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"nso-physics-g{grade}-{seq:03d}-{base}"


def build_plan():
    plan = []
    for module_name, topics in MODULES:
        grade = module_name.split()[1]  # "Grade 6 Physics Olympiad" -> "6"
        seq = 1
        for topic in topics:
            plan.append({
                "subject": SUBJECT,
                "track": TRACK,
                "grade": grade,
                "seq": seq,
                "slug": slugify(topic, grade, seq),
                "topic": f"{topic} (Physics Olympiad smart solving method, Grade {grade}, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
