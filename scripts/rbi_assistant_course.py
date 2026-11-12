#!/usr/bin/env python3
"""
RBI Assistant (Prelims) exam preparation course -- real Reserve Bank of
India Assistant Preliminary recruitment syllabus. One of the 22
"Preparation" subjects the founder flagged as "very very very minimal",
now getting genuine topic-by-topic content to the same accuracy standard
already used for cbse_math_course.py.

SUBJECT="RBI_ASSISTANT" matches ExamCatalog.java's
COMPETITIVE_EXAM_LABELS entry ("RBI Assistant (Prelims)") and
StudyNoteService.java's ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP"
(not "EXAM_GUIDE").

Real RBI Assistant Prelims pattern (100 questions, 60 minutes, 20
minutes per section -- English Language 30, Reasoning 35, Numerical
Ability 35, -0.25 per wrong answer) already verified in ExamCatalog
.java's COMPETITIVE_EXAM_PATTERNS entry for "RBI_ASSISTANT". Topic lists
below researched live (2026-10-24) against:
- https://competition.careers360.com/articles/rbi-assistant-exam-pattern
- https://c4scourses.in/rbi-assistant/rbi-assistant-2026-exam-pattern-and-syllabus/
- https://www.practicemock.com/blog/rbi-assistant-syllabus/
No official rbi.org.in page with a detailed syllabus breakdown was
found during this research -- all sources are coaching/aggregator sites,
flagged here per this repo's existing honesty standard. The exam
pattern itself (100 questions/100 marks/60 minutes, 20 min/section,
-0.25 per wrong answer) is consistent across every source checked and
matches ExamCatalog.java.
"""

SUBJECT = "RBI_ASSISTANT"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("English Language", [
        "Reading Comprehension, with a full worked example",
        "Cloze Test, with a full worked example",
        "Sentence Fillers, with a full worked example",
        "Sentence Errors and Spotting Errors, with a full worked example",
        "Sentence Improvement, with a full worked example",
        "Jumbled Paragraph Rearrangement, with a full worked example",
        "Vocabulary: Synonyms, Antonyms and Spelling Correction, with a full worked example",
        "One Word Substitution, with a full worked example",
        "Sentence Completion, with a full worked example",
        "Direct and Indirect Speech, with a full worked example",
    ]),
    ("Numerical Ability", [
        "Quadratic Equations, with a full worked example",
        "Simplification and Approximation, with a full worked example",
        "Number Series, with a full worked example",
        "Data Interpretation, with a full worked example",
        "Percentage, with a full worked example",
        "Averages, with a full worked example",
        "Profit and Loss, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Time and Work, with a full worked example",
        "Pipes and Cisterns, with a full worked example",
        "Speed, Time and Distance, with a full worked example",
        "Age-Based Problems, with a full worked example",
        "LCM and HCF Problems, with a full worked example",
        "Partnership, with a full worked example",
        "Permutation and Combination, with a full worked example",
        "Probability, with a full worked example",
    ]),
    ("Reasoning", [
        "Odd Man Out and Classification, with a full worked example",
        "Blood Relations, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Analogy, with a full worked example",
        "Direction and Distance, with a full worked example",
        "Linear and Complex Seating Arrangement, with a full worked example",
        "Number and Symbol Series, with a full worked example",
        "Analytical Reasoning, with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"rbi-assistant-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (RBI Assistant Prelims exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
