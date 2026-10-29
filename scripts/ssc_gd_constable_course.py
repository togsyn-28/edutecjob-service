#!/usr/bin/env python3
"""
SSC GD Constable exam preparation course -- real Staff Selection
Commission General Duty Constable syllabus (shared across CRPF/BSF/CISF/
SSB/ITBP/Assam Rifles/SSF, and Delhi Police constable recruitment -- one
shared SSC exam across all these forces). One of the 22 "Preparation"
subjects the founder flagged as "very very very minimal", now getting
genuine topic-by-topic content to the same accuracy standard already
used for cbse_math_course.py.

SUBJECT="SSC_GD_CONSTABLE" matches ExamCatalog.java's
COMPETITIVE_EXAM_LABELS entry ("SSC GD Constable") and
StudyNoteService.java's ASPIRANT_GATED_SUBJECTS set. TRACK="EXAM_PREP"
(not "EXAM_GUIDE").

Real SSC GD Constable pattern (80 questions, 60 minutes, 4 parts of 20
each, -0.25 per wrong answer) already verified in ExamCatalog.java's
COMPETITIVE_EXAM_PATTERNS entry for "SSC_GD_CONSTABLE". Topic lists below
researched live (2026-10-24) against:
- https://www.mahendras.org/blogs/ssc-gd-syllabus
- https://www.pw.live/ssc/exams/ssc-gd-reasoning-syllabus
- https://www.pw.live/ssc/exams/ssc-gd-general-awareness-syllabus
- https://www.pw.live/ssc/exams/ssc-gd-english-hindi-syllabus
Elementary Mathematics confirmed genuinely narrower than SSC CGL/CHSL/
CPO's Quantitative Aptitude -- no trigonometry, and algebra limited to
basic algebra/linear equations only; kept that way rather than padded.
English/Hindi is a real dual-language option at this exam, modeled as
one combined module covering both tracks.
"""

SUBJECT = "SSC_GD_CONSTABLE"
TRACK = "EXAM_PREP"
GRADE = "ALL"

MODULES = [
    ("General Intelligence and Reasoning", [
        "Analogies, with a full worked example",
        "Classification, with a full worked example",
        "Coding-Decoding, with a full worked example",
        "Blood Relations, with a full worked example",
        "Direction Sense Test, with a full worked example",
        "Alphabet Test, with a full worked example",
        "Number Ranking and Series Completion, with a full worked example",
        "Mathematical Operations and Symbol Substitution, with a full worked example",
        "Venn Diagrams, with a full worked example",
        "Syllogism, with a full worked example",
        "Statement-Conclusion and Statement-Assumption, with a full worked example",
        "Mirror Images and Water Images, with a full worked example",
        "Embedded Figures, with a full worked example",
        "Paper Folding and Cutting, with a full worked example",
        "Figure Completion and Pattern Folding, with a full worked example",
    ]),
    ("General Knowledge and General Awareness", [
        "Indian History: Ancient, Medieval and Modern, with real-world examples",
        "The Indian Freedom Movement, with real-world examples",
        "Indian and World Geography, with real-world examples",
        "Indian Polity: Constitution, Rights and Duties, with real-world examples",
        "Indian Economy: Basic Concepts and Schemes, with real-world examples",
        "General Science: Physics, Chemistry and Biology Basics, with real-world examples",
        "Current Affairs: Sports, Awards and Appointments, with real-world examples",
        "Static GK: Books, Capitals and National Symbols, with real-world examples",
    ]),
    ("Elementary Mathematics", [
        "Number System and Simplification, with a full worked example",
        "LCM and HCF, with a full worked example",
        "Decimals and Fractions, with a full worked example",
        "Ratio and Proportion, with a full worked example",
        "Percentage, with a full worked example",
        "Averages, with a full worked example",
        "Profit, Loss and Discount, with a full worked example",
        "Simple and Compound Interest, with a full worked example",
        "Basic Algebra and Linear Equations, with a full worked example",
        "Basic Geometry: Lines, Angles, Triangles and Circles, with a full worked example",
        "Mensuration: Area, Perimeter, Volume and Surface Area, with a full worked example",
        "Data Interpretation: Bar Graph and Pie Chart, with a full worked example",
        "Time and Work, with a full worked example",
        "Time, Speed and Distance, with a full worked example",
        "Boat and Stream Problems, with a full worked example",
    ]),
    ("English/Hindi Language", [
        "English Grammar: Error Detection and Sentence Correction, with a full worked example",
        "English Vocabulary: Synonyms, Antonyms and One Word Substitution, with a full worked example",
        "English Comprehension: Cloze Test and Reading Passage, with a full worked example",
        "Hindi Grammar: Sandhi, Samas and Vilom Shabd (संधि, समास और विलोम शब्द), with a full worked example",
        "Hindi Vocabulary: Paryayvachi and Muhavare (पर्यायवाची और मुहावरे), with a full worked example",
        "Hindi Comprehension: Gadyansh (गद्यांश), with a full worked example",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"ssc-gd-examprep-{seq:03d}-{base}"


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
                "topic": f"{topic} (SSC GD Constable exam preparation, module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
    for module_name, topics in MODULES:
        print(f"  {module_name}: {len(topics)} lessons")
