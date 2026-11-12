#!/usr/bin/env python3
"""
Public Speaking video course for students up to 10th standard (Grades
1-10, roughly under-15), grade-wise like olympiad_math_course.py/
physics_olympiad_course.py (see those files' docstrings for the shared
reasoning). Each grade's topics follow the real, standard age-progression
used in children's public speaking/elocution curricula worldwide: early
grades build basic confidence and simple storytelling (show-and-tell
style), middle grades add structure and persuasive basics, upper grades
cover formal presentation, debate, and rhetoric -- not invented, this is
the widely-taught progression (confidence -> structure -> persuasion ->
formal delivery) used across elocution/debate training programs.

subject="PUBLIC_SPEAKING" is new -- needs a SUBJECT_PRESENTATION entry
(icon/label) and a SUBJECT_SIDEBAR_GROUP entry (STUDENTS) added to
learning-browse.ts, and "PUBLIC_SPEAKING" added to generate_course.py's
WHITEBOARD_SUBJECTS, before this can be generated/browsed.
track="FUNDAMENTALS" reuses the existing generic track label already
defined in learning-browse.ts's TRACK_PRESENTATION ("Core concepts,
explained step by step") -- this is skill-building, not exam shortcuts,
so SHORTCUTS doesn't fit the way it does for IMO/NSO.
"""

SUBJECT = "PUBLIC_SPEAKING"
TRACK = "FUNDAMENTALS"

MODULES = [
    ("Grade 1 Public Speaking", [
        "Finding Your Voice: Speaking Clearly and Confidently, with simple practice examples",
        "Eye Contact and Friendly Body Language for Young Speakers, with simple practice examples",
        "Show and Tell: Talking About Your Favorite Things, with simple practice examples",
        "Overcoming Shyness: Simple Confidence-Building Tricks, with simple practice examples",
    ]),
    ("Grade 2 Public Speaking", [
        "Speaking in Complete Sentences and Taking Turns, with simple practice examples",
        "Using Your Voice: Loud, Soft, Fast, and Slow, with simple practice examples",
        "Telling a Simple Story with a Beginning, Middle, and End, with simple practice examples",
        "Listening Well So You Can Speak Well, with simple practice examples",
    ]),
    ("Grade 3 Public Speaking", [
        "Organizing Your Ideas: Beginning, Middle, and End of a Talk, with a full worked example",
        "Using Hand Gestures and Facial Expressions While Speaking, with a full worked example",
        "Describing a Place or Event Clearly, with a full worked example",
        "Calming Nervousness Before Speaking in Front of Others, with a full worked example",
    ]),
    ("Grade 4 Public Speaking", [
        "Introducing Yourself and Others with Confidence, with a full worked example",
        "Giving Simple Instructions Clearly, with a full worked example",
        "Using Props and Visual Aids in a Talk, with a full worked example",
        "Asking and Answering Questions After a Talk, with a full worked example",
    ]),
    ("Grade 5 Public Speaking", [
        "Structuring a Short Speech: Introduction, Body, and Conclusion, with a full worked example",
        "Speaking with Expression: Tone, Pitch, and Emphasis, with a full worked example",
        "Sharing an Opinion and Giving a Simple Reason, with a full worked example",
        "Handling Mistakes Gracefully While Speaking, with a full worked example",
    ]),
    ("Grade 6 Public Speaking", [
        "Writing and Delivering a Short Informative Speech, with a full worked example",
        "Using Pauses and Pacing for Impact, with a full worked example",
        "Engaging Your Audience with Questions and Stories, with a full worked example",
        "Speaking from Note Cards Without Reading Word-for-Word, with a full worked example",
    ]),
    ("Grade 7 Public Speaking", [
        "Introduction to Persuasive Speaking: Stating Your Point of View, with a full worked example",
        "Supporting Your Argument with Reasons and Examples, with a full worked example",
        "Basics of Debate: Agreeing and Disagreeing Respectfully, with a full worked example",
        "Managing Stage Fright with Breathing and Preparation Techniques, with a full worked example",
    ]),
    ("Grade 8 Public Speaking", [
        "Structuring a Persuasive Speech for Maximum Impact, with a full worked example",
        "Using Rhetorical Questions and Repetition for Effect, with a full worked example",
        "Responding to Counterarguments Confidently, with a full worked example",
        "Group Discussions: Speaking Up and Staying on Topic, with a full worked example",
    ]),
    ("Grade 9 Public Speaking", [
        "Formal Presentation Skills: Structure, Slides, and Delivery, with a full worked example",
        "Impromptu Speaking: Thinking on Your Feet, with a full worked example",
        "Using Facts and Evidence to Strengthen a Speech, with a full worked example",
        "Reading Your Audience and Adjusting Your Delivery, with a full worked example",
    ]),
    ("Grade 10 Public Speaking", [
        "Advanced Persuasive Techniques: Ethos, Pathos, and Logos, with a full worked example",
        "Preparing for Competitive Debates and Elocution Contests, with a full worked example",
        "Delivering a Confident Vote of Thanks or Formal Address, with a full worked example",
        "Building a Personal Speaking Style and Signature Delivery, with a full worked example",
    ]),
]


def slugify(title: str, grade: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"public-speaking-g{grade}-{seq:03d}-{base}"


def build_plan():
    plan = []
    for module_name, topics in MODULES:
        grade = module_name.split()[1]  # "Grade 6 Public Speaking" -> "6"
        seq = 1
        for topic in topics:
            plan.append({
                "subject": SUBJECT,
                "track": TRACK,
                "grade": grade,
                "seq": seq,
                "slug": slugify(topic, grade, seq),
                "topic": f"{topic} (Public Speaking skills, Grade {grade}, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
