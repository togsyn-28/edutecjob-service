#!/usr/bin/env python3
"""
Practical Spoken English course -- everyday conversational situations,
not grammar rules (see english_prep_course.py for exam grammar). Standard
ESL/spoken-English course topic set (greetings, directions, shopping,
interviews, etc.) -- this is well-established, universal spoken-English
curriculum content, not a region-specific syllabus requiring the kind of
sourcing ExamCatalog/math_course.py needed.

grade="ALL" -- deliberately NOT grade-banded (unlike the original
Nursery-12 Phase-1 plan) for this pass: these topics are useful to any
learner regardless of school grade, and grade-banding would multiply the
content burden substantially. Supersedes the original 4 short-format
(30-47s) pilot lessons at grade="6" -- this course intentionally uses
grade="ALL" instead, so the new rows land as fresh additions rather than
colliding with (and needing the old ones deleted first).
"""

SUBJECT = "SPOKEN_ENGLISH"
TRACK = "SPOKEN_ENGLISH"
GRADE = "ALL"

MODULES = [
    ("Everyday Conversations", [
        "Greetings and Self-Introductions in English, with example dialogues",
        "Asking and Answering Everyday Questions in English, with example dialogues",
        "Making Small Talk and Casual Conversation in English, with example dialogues",
        "Talking About Your Daily Routine in English, with example sentences",
        "Describing People, Places, and Things in English, with example sentences",
        "Talking About Family and Relationships in English, with example dialogues",
        "Talking About Likes, Dislikes, and Hobbies in English, with example dialogues",
    ]),
    ("Practical Situations", [
        "Asking for and Giving Directions in English, with example dialogues",
        "Shopping and Bargaining in English, with example dialogues",
        "Ordering Food at a Restaurant in English, with example dialogues",
        "Making a Phone Call in English: Formal and Informal, with example dialogues",
        "Travel English: At the Airport and On a Flight, with example dialogues",
        "Travel English: At a Hotel and Taking a Taxi, with example dialogues",
        "Handling an Emergency and Talking to a Doctor in English, with example dialogues",
        "Banking and Post Office English, with example dialogues",
    ]),
    ("Professional & Social English", [
        "Job Interview English: Common Questions and Strong Answers, with example dialogues",
        "Making Requests, Offers, and Polite Refusals in English, with example dialogues",
        "Expressing Opinions, Agreeing, and Disagreeing Politely in English, with example dialogues",
        "Giving and Responding to Compliments in English, with example dialogues",
        "Apologizing and Making Excuses Politely in English, with example dialogues",
        "Professional Email and Workplace English Phrases, with example sentences",
    ]),
    ("Sounding More Natural", [
        "Common English Idioms for Daily Use, with example sentences",
        "Common Pronunciation Mistakes Indian Speakers Make, and How to Fix Them",
        "Using Numbers, Dates, and Time Naturally in English Conversation, with example sentences",
        "Filler Words and Natural Conversation Connectors in English, with example dialogues",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"spoken-english-{seq:03d}-{base}"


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
                "topic": f"{topic} (practical everyday spoken English, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
