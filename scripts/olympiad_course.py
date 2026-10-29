#!/usr/bin/env python3
"""
Full syllabus-style Olympiad curriculum -- subject codes (IMO/NSO/IEO/NCO)
match ai-service's ExamCatalog.OLYMPIAD_SUBJECT_LABELS exactly, so Learning
and Mock Tests stay aligned on what each Olympiad is. Scoped to grade 6 as
a representative mid-band (SOF Olympiads span grades 1-12; see Math's
scoping note for the same reasoning) -- one real grade proven out first,
expand to more grades/subjects later if wanted.
"""

TRACK = "OLYMPIAD_PREP"
GRADE = "6"

SUBJECT_TOPICS = {
    "IMO": [
        "What is the Math Olympiad? Format and Preparation Strategy",
        "Logical Reasoning: Patterns and Number Series",
        "Logical Reasoning: Analogy and Classification",
        "Logical Reasoning: Coding-Decoding for Olympiad",
        "Logical Reasoning: Ranking and Ordering Puzzles",
        "Mathematical Reasoning: Number System Applications",
        "Mathematical Reasoning: Fractions and Decimals in Olympiad Problems",
        "Mathematical Reasoning: Geometry Shortcuts for Olympiad",
        "Mathematical Reasoning: Algebra Basics for Olympiad",
        "Everyday Mathematics: Word Problems and Real-Life Applications",
        "Everyday Mathematics: Time, Speed, and Distance Problems",
        "Everyday Mathematics: Profit, Loss, and Percentage Problems",
        "Achievers Section: Higher-Order Thinking Math Problems",
        "Common Mistakes in Math Olympiad and How to Avoid Them",
        "Math Olympiad Previous Year Question Patterns",
    ],
    "NSO": [
        "What is the Science Olympiad? Format and Preparation Strategy",
        "Physics Concepts for Science Olympiad: Force and Motion",
        "Physics Concepts for Science Olympiad: Light and Sound",
        "Chemistry Concepts for Science Olympiad: Matter and Materials",
        "Chemistry Concepts for Science Olympiad: Changes Around Us",
        "Biology Concepts for Science Olympiad: Living Organisms",
        "Biology Concepts for Science Olympiad: Human Body Systems",
        "Biology Concepts for Science Olympiad: Plants and Their Functions",
        "Reasoning in Science Olympiad: Scientific Logic",
        "Everyday Science: Applications in Daily Life",
        "Achievers Section: Higher-Order Thinking Science Problems",
        "Common Mistakes in Science Olympiad and How to Avoid Them",
        "Science Olympiad Previous Year Question Patterns",
        "Diagram-Based Questions in Science Olympiad",
        "Science Olympiad Quick Revision: Key Facts",
    ],
    "IEO": [
        "What is the English Olympiad? Format and Preparation Strategy",
        "Grammar for Olympiad: Parts of Speech Recap",
        "Grammar for Olympiad: Tenses and Their Usage",
        "Grammar for Olympiad: Articles and Prepositions",
        "Vocabulary Building: Synonyms and Antonyms",
        "Vocabulary Building: One-Word Substitutions",
        "Vocabulary Building: Idioms and Phrases",
        "Reading Comprehension Strategies for Olympiad",
        "Spotting Errors in Sentences for Olympiad",
        "Sentence Completion and Rearrangement",
        "Achievers Section: Higher-Order Thinking English Problems",
        "Common Mistakes in English Olympiad and How to Avoid Them",
        "English Olympiad Previous Year Question Patterns",
        "Spelling and Word Usage for Olympiad",
        "English Olympiad Quick Revision: Key Rules",
    ],
    "NCO": [
        "What is the Cyber Olympiad? Format and Preparation Strategy",
        "Computer Fundamentals: Hardware and Software",
        "Computer Fundamentals: Input and Output Devices",
        "Understanding Computer Memory and Storage",
        "Introduction to the Internet and the World Wide Web",
        "Internet Safety and Cyber Security Basics",
        "MS Word Basics for Cyber Olympiad",
        "MS PowerPoint Basics for Cyber Olympiad",
        "Introduction to Programming Concepts for Cyber Olympiad",
        "Logical Reasoning for Cyber Olympiad",
        "Achievers Section: Higher-Order Thinking Computer Problems",
        "Common Mistakes in Cyber Olympiad and How to Avoid Them",
        "Cyber Olympiad Previous Year Question Patterns",
        "Latest Technology Trends for Cyber Olympiad",
        "Cyber Olympiad Quick Revision: Key Facts",
    ],
}


def slugify(subject: str, title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"{subject.lower()}-g{GRADE}-{seq:03d}-{base}"


def build_plan():
    plan = []
    for subject, topics in SUBJECT_TOPICS.items():
        seq = 1
        for topic in topics:
            plan.append({
                "subject": subject,
                "track": TRACK,
                "grade": GRADE,
                "seq": seq,
                "slug": slugify(subject, topic, seq),
                "topic": f"{topic} (Grade {GRADE} SOF Olympiad preparation)",
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(SUBJECT_TOPICS)} Olympiad subjects")
    for subject in SUBJECT_TOPICS:
        print(f"  {subject}: {len(SUBJECT_TOPICS[subject])} lessons")
