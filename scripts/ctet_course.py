#!/usr/bin/env python3
"""
CTET (Central Teacher Eligibility Test, Paper I) exam preparation course
-- real CBSE-conducted CTET syllabus for teachers of Classes 1-5. One of
the 22 "Preparation" subjects the founder flagged as "very very very
minimal", now getting genuine topic-by-topic content to the same
accuracy standard already used for cbse_math_course.py.

SUBJECT="CTET" matches ExamCatalog.java's COMPETITIVE_EXAM_LABELS entry
("CTET (Paper I)") and StudyNoteService.java's ASPIRANT_GATED_SUBJECTS
set. TRACK="EXAM_PREP" (not "EXAM_GUIDE"). This exam is genuinely
different IN KIND from the other 21 -- it tests education/child-
development content and pedagogy, not aptitude/reasoning/GK -- so unlike
the SSC/Banking/Railways-family files, there's no meaningful overlap
with this repo's shared reasoning_course.py/english_prep_course.py/
quantitative_aptitude_course.py/general_awareness_course.py content.

Real CTET Paper I pattern (150 questions, 150 minutes, 5 sections of 30
each, no negative marking) already verified in ExamCatalog.java's
COMPETITIVE_EXAM_PATTERNS entry for "CTET". Paper II (Classes 6-8) is a
distinct exam with a subject-choice section, not modeled here, same
single-paper scoping ExamCatalog.java already uses. Topic lists below
researched live (2026-10-24) against:
- https://www.pw.live/teaching/exams/ctet-syllabus (most detailed,
  matches ExamCatalog's 15/5/10/15/15 internal sub-splits)
- https://www.adda247.com/teaching-jobs-exam/ctet-syllabus-paper-1-and-2
The official ctet.nic.in/CBSE syllabus PDF wasn't directly fetchable
during this research; the two independent secondary sources checked
agree closely with each other, giving reasonable but not officially
independently confirmed confidence -- flagged here per this repo's
existing honesty standard (see ExamCatalog.java's own disputed-pattern
comments).
"""

SUBJECT = "CTET"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("Child Development and Pedagogy", [
        "Concept of Development and Its Relationship with Learning, with real-world examples",
        "Principles of Child Development, with real-world examples",
        "Influence of Heredity and Environment, with real-world examples",
        "Socialization Processes: The Social World and Children, with real-world examples",
        "Piaget, Kohlberg and Vygotsky: Constructs and Critical Perspectives, with real-world examples",
        "Child-Centred and Progressive Education, with real-world examples",
        "Critical Perspectives on Intelligence and Multi-Dimensional Intelligence, with real-world examples",
        "Language, Thought and the Role of Language in Learning, with real-world examples",
        "Gender as a Social Construct, with real-world examples",
        "Individual Differences Among Learners, with real-world examples",
        "Assessment for Learning versus Assessment of Learning, with real-world examples",
        "Formative and Summative Assessment, and Continuous Comprehensive Evaluation, with real-world examples",
        "Inclusive Education: Concept and Implementation, with real-world examples",
        "Addressing Children with Learning Difficulties, Impairments and Disabilities, with real-world examples",
        "Talented, Creative and Specially-Abled Learners, with real-world examples",
        "Learning and Pedagogy: How Children Think and Learn, with real-world examples",
        "The Child as a Problem Solver and Scientific Investigator, with real-world examples",
        "Alternative Conceptions of Learning and Errors as Learning Steps, with real-world examples",
        "Cognition, Emotions and Motivation, with real-world examples",
    ]),
    ("Language I: Comprehension and Pedagogy", [
        "Unseen Prose Passage: Comprehension and Inference, with real-world examples",
        "Unseen Poetry Passage: Comprehension and Inference, with real-world examples",
        "Grammar and Verbal Ability in Context, with real-world examples",
        "Learning and Acquisition of Language, with real-world examples",
        "Principles of Language Teaching, with real-world examples",
        "The Role of Listening and Speaking, with real-world examples",
        "A Critical Perspective on the Role of Grammar, with real-world examples",
        "Challenges of Teaching Language in a Diverse Classroom, with real-world examples",
        "Language Skills Evaluation, with real-world examples",
        "Teaching-Learning Materials and Remedial Teaching, with real-world examples",
    ]),
    ("Language II: Comprehension and Pedagogy", [
        "Unseen Prose Passage in a Second Language: Comprehension and Inference, with real-world examples",
        "Learning and Acquisition of a Second Language, with real-world examples",
        "Principles of Second Language Teaching, with real-world examples",
        "The Role of Listening and Speaking in a Second Language, with real-world examples",
        "Challenges of Teaching a Second Language in a Diverse Classroom, with real-world examples",
        "Language Skills Evaluation in a Second Language, with real-world examples",
        "Teaching-Learning Materials and Remedial Teaching for a Second Language, with real-world examples",
    ]),
    ("Mathematics: Content and Pedagogy", [
        "Geometry, Shapes and Spatial Understanding, with real-world examples",
        "Solids Around Us, with real-world examples",
        "Numbers and the Four Operations, with real-world examples",
        "Measurement: Weight, Time and Volume, with real-world examples",
        "Data Handling, with real-world examples",
        "Patterns, with real-world examples",
        "Money, with real-world examples",
        "The Nature of Mathematics and Logical Thinking, with real-world examples",
        "The Place of Mathematics in the Curriculum, with real-world examples",
        "The Language of Mathematics, with real-world examples",
        "Community Mathematics, with real-world examples",
        "Evaluation, Error Analysis and Diagnostic Teaching, with real-world examples",
    ]),
    ("Environmental Studies: Content and Pedagogy", [
        "Family and Friends, with real-world examples",
        "Food, with real-world examples",
        "Shelter, with real-world examples",
        "Water, with real-world examples",
        "Travel, with real-world examples",
        "Things We Make and Do, with real-world examples",
        "Concept and Scope of Environmental Studies, with real-world examples",
        "Integration of EVS with Science and Social Science, with real-world examples",
        "Learning Principles in Environmental Studies, with real-world examples",
        "Activities, Experiments and Discussion in Environmental Studies, with real-world examples",
        "Continuous and Comprehensive Evaluation in Environmental Studies, with real-world examples",
        "Teaching Materials and Common Problems in Environmental Studies, with real-world examples",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"ctet-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (CTET Paper I exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
