#!/usr/bin/env python3
"""
Competitive-exam English SHORTCUTS course -- SSC/Banking-style speed
techniques (error spotting, cloze test, vocabulary, comprehension), not
general spoken-English teaching (see learning-watch's existing
SPOKEN_ENGLISH track for that). Topics sourced from real, commonly-taught
SSC CGL/CHSL and Banking (IBPS/SBI) English-section exam-prep curricula --
not invented, matching this project's established real-pattern-sourcing
standard (see ExamCatalog.java, math_course.py, reasoning_course.py).

track="SHORTCUTS" under subject="ENGLISH" (distinct from the existing
subject="SPOKEN_ENGLISH"/track="SPOKEN_ENGLISH" conversational content).
"""

SUBJECT = "ENGLISH"
TRACK = "SHORTCUTS"
GRADE = "ALL"  # exam-prep content, not grade-banded
# Expanded 2026-10-13: 17 -> 29 lessons (2 new modules appended, see below).

MODULES = [
    ("Grammar & Error Spotting", [
        "Error Spotting: Subject-Verb Agreement Rule Checklist, with a full worked example",
        "Error Spotting: Common Preposition Mistakes Shortcut, with a full worked example",
        "Error Spotting: Tense Error Identification Technique, with a full worked example",
        "Sentence Improvement: Quick Elimination Technique, with a full worked example",
        "Active to Passive Voice: Quick Conversion Rule, with a full worked example",
        "Direct to Indirect Speech: Quick Conversion Rule, with a full worked example",
        "Spotting Errors in Articles (a, an, the): Shortcut Rule Checklist, with a full worked example",
    ]),
    ("Vocabulary & Word Power", [
        "Synonyms: Root-Word Memory Technique, with a full worked example",
        "Antonyms: Prefix-Based Quick Identification Trick, with a full worked example",
        "One-Word Substitution: High-Frequency Exam Words Technique, with a full worked example",
        "Idioms and Phrasal Verbs: Common Exam-Favorite Shortcut List, with a full worked example",
        "Homophones: Commonly Confused Word Pairs Shortcut, with a full worked example",
    ]),
    ("Comprehension & Sentence Structure", [
        "Cloze Test: Context Clue Strategy, with a full worked example",
        "Reading Comprehension: Skimming and Scanning Shortcut Strategy, with a full worked example",
        "Para Jumbles: Logical Sequencing Shortcut Technique, with a full worked example",
        "Fill in the Blanks: Collocation-Based Shortcut Technique, with a full worked example",
        "Sentence Rearrangement: Connector-Spotting Shortcut Technique, with a full worked example",
    ]),
    # Appended as NEW modules (2026-10-13 expansion), not inserted into the
    # 3 modules above -- doing that would shift every later topic's
    # sequence_no and silently duplicate already-uploaded lessons instead
    # of adding to them (upload_lessons.py's existence check is keyed by
    # (subject, track, grade, sequence_no), not by title/slug).
    ("Core Grammar Rules", [
        "Present Tense Rules and Common Exam Traps, with a full worked example",
        "Past and Future Tense Rules and Common Exam Traps, with a full worked example",
        "Modal Verbs (Can, Could, May, Might, Must, Should): Usage Rules and Shortcuts, with a full worked example",
        "Conjunctions and Linking Words: Common Usage Rules, with a full worked example",
        "Degrees of Comparison: Positive, Comparative, Superlative Shortcut Rules, with a full worked example",
        "Punctuation Rules for Competitive Exams, with a full worked example",
        "Error Spotting: Noun and Pronoun Errors Shortcut, with a full worked example",
        "Error Spotting: Adjective and Adverb Errors Shortcut, with a full worked example",
    ]),
    ("More Vocabulary & Common Errors", [
        "Commonly Confused Word Pairs (Its/It's, Their/There/They're, Affect/Effect): Shortcut Guide, with a full worked example",
        "One-Word Substitution Part 2: More High-Frequency Exam Words, with a full worked example",
        "Spelling Rules and Commonly Misspelled Exam Words, with a full worked example",
        "Most Common Phrasal Verbs for Competitive Exams Part 2, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"english-prep-{seq:03d}-{base}"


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
