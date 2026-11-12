#!/usr/bin/env python3
"""
Drives generate_lesson.py over a fixed content plan, producing local .mp4s
plus a manifest.json describing what was made (used by the upload/insert
step afterward -- this script never touches S3 or the DB, same offline-only
boundary as generate_lesson.py itself). Resumable: skips any (subject,
track, grade, sequence_no) whose output file already exists, so a crash or
rate-limit abort partway through doesn't require redoing earlier lessons.

Usage:
  GEMINI_API_KEY=... python3 generate_batch.py --out-dir /tmp/lessons
"""
import argparse
import json
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from generate_lesson import generate_script, generate_narration_audio, render_slide_image, build_slide_clip, concat_clips, ffprobe_duration
import tempfile

CONTENT_PLAN = [
    # -- IT & Software (ungraded -- grade="ALL") --
    {"subject": "JAVA", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 1, "slug": "java-01-basics",
     "topic": "Core Java Basics: variables, data types, and operators for someone learning Java for the first time"},
    {"subject": "JAVA", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 2, "slug": "java-02-oop",
     "topic": "Object-Oriented Programming in Java: classes, objects, inheritance, and polymorphism"},
    {"subject": "JAVA", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 3, "slug": "java-03-collections",
     "topic": "Java Collections and Exception Handling: lists, maps, sets, and try-catch basics"},

    {"subject": "ANGULAR", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 1, "slug": "angular-01-components",
     "topic": "Angular Fundamentals: components, templates, and the Angular CLI"},
    {"subject": "ANGULAR", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 2, "slug": "angular-02-binding",
     "topic": "Angular Data Binding and Directives: interpolation, ngIf, ngFor, and event binding"},
    {"subject": "ANGULAR", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 3, "slug": "angular-03-services",
     "topic": "Angular Services and Dependency Injection: sharing data and logic across components"},

    {"subject": "KAFKA", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 1, "slug": "kafka-01-fundamentals",
     "topic": "Apache Kafka Fundamentals: topics, partitions, and brokers"},
    {"subject": "KAFKA", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 2, "slug": "kafka-02-producers-consumers",
     "topic": "Kafka Producers and Consumers: how messages are published and read"},
    {"subject": "KAFKA", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 3, "slug": "kafka-03-offsets",
     "topic": "Kafka Consumer Groups and Offsets: scaling message consumption"},

    {"subject": "AWS", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 1, "slug": "aws-01-ec2-s3",
     "topic": "AWS Fundamentals: EC2 and S3 for beginners"},
    {"subject": "AWS", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 2, "slug": "aws-02-iam",
     "topic": "AWS IAM and Security Basics: users, roles, and permissions"},
    {"subject": "AWS", "track": "FUNDAMENTALS", "grade": "ALL", "seq": 3, "slug": "aws-03-lambda",
     "topic": "AWS Lambda and Serverless Basics: running code without managing servers"},

    # -- Students / Education (Academic track, grade-wise: 6, 8, 10) --
    {"subject": "MATH", "track": "ACADEMIC", "grade": "6", "seq": 1, "slug": "math-g6-01-fractions",
     "topic": "Fractions and Decimals for Grade 6 students"},
    {"subject": "MATH", "track": "ACADEMIC", "grade": "6", "seq": 2, "slug": "math-g6-02-geometry",
     "topic": "Basic Geometry for Grade 6: lines, angles, and shapes"},
    {"subject": "MATH", "track": "ACADEMIC", "grade": "6", "seq": 3, "slug": "math-g6-03-algebra",
     "topic": "Introduction to Algebra for Grade 6: variables and simple equations"},

    {"subject": "MATH", "track": "ACADEMIC", "grade": "8", "seq": 1, "slug": "math-g8-01-linear-equations",
     "topic": "Linear Equations for Grade 8 students"},
    {"subject": "MATH", "track": "ACADEMIC", "grade": "8", "seq": 2, "slug": "math-g8-02-mensuration",
     "topic": "Mensuration for Grade 8: area and perimeter of common shapes"},
    {"subject": "MATH", "track": "ACADEMIC", "grade": "8", "seq": 3, "slug": "math-g8-03-statistics",
     "topic": "Data Handling and Statistics for Grade 8: mean, median, and mode"},

    {"subject": "MATH", "track": "ACADEMIC", "grade": "10", "seq": 1, "slug": "math-g10-01-quadratic",
     "topic": "Quadratic Equations for Grade 10 students"},
    {"subject": "MATH", "track": "ACADEMIC", "grade": "10", "seq": 2, "slug": "math-g10-02-trigonometry",
     "topic": "Trigonometry Basics for Grade 10: sine, cosine, and tangent"},
    {"subject": "MATH", "track": "ACADEMIC", "grade": "10", "seq": 3, "slug": "math-g10-03-coordinate-geometry",
     "topic": "Coordinate Geometry for Grade 10: distance formula and section formula"},

    # -- Competitive Exams (ungraded -- grade="ALL") --
    {"subject": "SSC", "track": "EXAM_PREP", "grade": "ALL", "seq": 1, "slug": "ssc-01-reasoning",
     "topic": "SSC exam reasoning basics: coding-decoding for competitive exam aspirants"},
    {"subject": "SSC", "track": "EXAM_PREP", "grade": "ALL", "seq": 2, "slug": "ssc-02-general-awareness",
     "topic": "SSC exam general awareness: static GK essentials for competitive exam aspirants"},
    {"subject": "SSC", "track": "EXAM_PREP", "grade": "ALL", "seq": 3, "slug": "ssc-03-quant",
     "topic": "SSC exam quantitative aptitude: percentages and ratios for competitive exam aspirants"},

    {"subject": "BANKING", "track": "EXAM_PREP", "grade": "ALL", "seq": 1, "slug": "banking-01-awareness",
     "topic": "Banking awareness basics for competitive bank exam aspirants"},
    {"subject": "BANKING", "track": "EXAM_PREP", "grade": "ALL", "seq": 2, "slug": "banking-02-quant",
     "topic": "Bank exam quantitative aptitude: simplification and approximation techniques"},
    {"subject": "BANKING", "track": "EXAM_PREP", "grade": "ALL", "seq": 3, "slug": "banking-03-reasoning",
     "topic": "Bank exam reasoning: puzzles and seating arrangement basics"},
]


def generate_one(item: dict, out_path: str) -> dict:
    with tempfile.TemporaryDirectory() as workdir:
        script = generate_script(item["topic"], item["grade"])
        slides = script["slides"]
        print(f"      Title: {script['title']} -- {len(slides)} slides", file=sys.stderr)

        clip_paths = []
        for i, slide in enumerate(slides, start=1):
            audio_path = os.path.join(workdir, f"slide_{i}.aiff")
            png_path = os.path.join(workdir, f"slide_{i}.png")
            clip_path = os.path.join(workdir, f"clip_{i}.mp4")
            generate_narration_audio(slide["narration"], audio_path)
            render_slide_image(slide["caption"], i, len(slides), png_path)
            build_slide_clip(png_path, audio_path, clip_path)
            clip_paths.append(clip_path)

        os.makedirs(os.path.dirname(os.path.abspath(out_path)), exist_ok=True)
        concat_clips(clip_paths, out_path, workdir)
        duration = round(ffprobe_duration(out_path))

        return {
            "subject": item["subject"], "track": item["track"], "grade": item["grade"],
            "sequence_no": item["seq"], "title": script["title"],
            "video_path": out_path, "duration_seconds": duration,
        }


def main():
    if not os.environ.get("GEMINI_API_KEY"):
        print("ERROR: GEMINI_API_KEY environment variable is required", file=sys.stderr)
        sys.exit(1)

    parser = argparse.ArgumentParser()
    parser.add_argument("--out-dir", required=True)
    args = parser.parse_args()

    manifest_path = os.path.join(args.out_dir, "manifest.json")
    manifest = []
    if os.path.exists(manifest_path):
        with open(manifest_path) as f:
            manifest = json.load(f)
    done_slugs = {os.path.splitext(os.path.basename(m["video_path"]))[0] for m in manifest}

    for i, item in enumerate(CONTENT_PLAN, start=1):
        if item["slug"] in done_slugs:
            print(f"[{i}/{len(CONTENT_PLAN)}] SKIP (already done): {item['slug']}", file=sys.stderr)
            continue
        out_path = os.path.join(args.out_dir, f"{item['slug']}.mp4")
        print(f"[{i}/{len(CONTENT_PLAN)}] Generating: {item['slug']} ({item['topic'][:60]}...)", file=sys.stderr)
        try:
            result = generate_one(item, out_path)
        except Exception as e:
            print(f"      FAILED: {e}", file=sys.stderr)
            continue
        manifest.append(result)
        with open(manifest_path, "w") as f:
            json.dump(manifest, f, indent=2)
        print(f"      OK: {result['title']} ({result['duration_seconds']}s)", file=sys.stderr)

    print(f"\nDone. {len(manifest)}/{len(CONTENT_PLAN)} lessons in manifest: {manifest_path}", file=sys.stderr)


if __name__ == "__main__":
    main()
