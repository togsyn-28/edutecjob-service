#!/usr/bin/env python3
"""
Run on the EC2 box (has S3 + DB access via instance role / local psql) --
NOT part of either backend service's deployed code, same offline-only
boundary as generate_lesson.py. scp this file + a generated --out-dir
(containing manifest.json and its .mp4s) to EC2, then run it there.

Reads manifest.json (produced by generate_lesson.py/generate_batch.py/
generate_course.py), uploads each video to S3, and inserts one `lessons`
row per entry. Skips any (subject, track, grade, sequence_no) that already
exists in the DB, so it's safe to re-run after a partial failure.

Pass --overwrite to instead REPLACE an existing (subject, track, grade,
sequence_no)'s video and duration in place (re-uploads to the SAME
S3 key, UPDATEs the existing row) -- used for regenerating already-live
lessons with a new voice/pipeline (2026-10-20: macOS `say` -> AWS Polly
Kajal) rather than for new content, where the default skip-if-exists
behavior is still what you want.

Usage (on EC2):
  python3 upload_lessons.py /tmp/some_course_upload
  python3 upload_lessons.py /tmp/some_course_upload --overwrite
"""
import json
import os
import subprocess
import sys

BUCKET = "edutecjob-storage-614817375350-ap-south-1-an"
DB_HOST = "techdb.cjwg6cawaxvs.ap-south-1.rds.amazonaws.com"
DB_PASS = "Tyghbn$2026"

# Free/official supplementary material per subject -- same link repeated
# across every lesson in that subject (no separate course-level table
# exists yet, see Lesson.referenceUrl). Both verified live before adding
# here (not guessed): NCERT's own homepage links to textbook.php for its
# PDF library; the NPTEL pages were fetched directly and confirmed real.
# Subjects with no verified match (ANGULAR, KAFKA -- NPTEL's academic
# catalog doesn't cover these) are deliberately left out rather than
# forcing a weak/wrong link.
REFERENCE_URLS = {
    "MATH": "https://ncert.nic.in/textbook.php",
    "JAVA": "https://archive-elearn.nptel.ac.in/?p=4827",
    "AWS": "https://nptel.ac.in/courses/106105167",
}

def psql(sql: str) -> str:
    env = dict(os.environ, PGPASSWORD=DB_PASS)
    result = subprocess.run(
        ["psql", "-h", DB_HOST, "-U", "postgres", "-d", "postgres", "-t", "-A", "-c", sql],
        env=env, capture_output=True, text=True, check=True,
    )
    return result.stdout.strip()

def sql_escape(s: str) -> str:
    return s.replace("'", "''")

def main():
    args = [a for a in sys.argv[1:] if a != "--overwrite"]
    overwrite = "--overwrite" in sys.argv[1:]
    lessons_dir = args[0] if args else "/tmp/lessons"
    manifest_path = os.path.join(lessons_dir, "manifest.json")
    with open(manifest_path) as f:
        manifest = json.load(f)

    inserted, skipped, updated = 0, 0, 0
    for item in manifest:
        subject, track, grade, seq = item["subject"], item["track"], item["grade"], item["sequence_no"]
        existing = psql(
            f"SELECT id, video_s3_key FROM lessons WHERE subject='{subject}' AND track='{track}' "
            f"AND grade='{grade}' AND sequence_no={seq}"
        )
        existing_id, existing_s3_key = (existing.split("|", 1) + [None])[:2] if existing else (None, None)

        if existing_id and not overwrite:
            print(f"SKIP (exists, id={existing_id}): {subject}/{track}/{grade}#{seq} {item['title']}")
            skipped += 1
            continue

        # manifest.json's video_path is the generating machine's local
        # path -- only the basename is meaningful once the files have been
        # copied elsewhere (here, EC2's lessons_dir).
        base_name = os.path.basename(item["video_path"])
        video_path = os.path.join(lessons_dir, base_name)
        # Overwrite reuses the EXISTING row's S3 key (so the live app's
        # presigned URLs keep working unchanged) rather than the key a
        # fresh upload would compute from today's filename -- the new
        # video simply replaces the old object at that same key.
        s3_key = existing_s3_key if (existing_id and overwrite) else \
            f"lessons/{subject.lower()}/{track.lower()}/grade-{grade.lower()}/{base_name}"

        print(f"Uploading {video_path} -> s3://{BUCKET}/{s3_key}")
        subprocess.run(
            ["aws", "s3", "cp", video_path, f"s3://{BUCKET}/{s3_key}", "--only-show-errors"],
            check=True,
        )

        title = sql_escape(item["title"])
        module = item.get("module")
        module_sql = f"'{sql_escape(module)}'" if module else "NULL"
        reference_url = REFERENCE_URLS.get(subject)
        reference_url_sql = f"'{sql_escape(reference_url)}'" if reference_url else "NULL"

        if existing_id and overwrite:
            sql = (
                f"UPDATE lessons SET title='{title}', video_s3_key='{s3_key}', "
                f"duration_seconds={item['duration_seconds']}, module={module_sql} "
                f"WHERE id={existing_id}"
            )
            psql(sql)
            print(f"UPDATED: {subject}/{track}/{grade}#{seq} {item['title']}")
            updated += 1
            continue

        sql = (
            f"INSERT INTO lessons (subject, track, grade, title, sequence_no, "
            f"video_s3_key, duration_seconds, status, module, reference_url) VALUES "
            f"('{subject}', '{track}', '{grade}', '{title}', {seq}, "
            f"'{s3_key}', {item['duration_seconds']}, 'READY', {module_sql}, {reference_url_sql})"
        )
        psql(sql)
        print(f"INSERTED: {subject}/{track}/{grade}#{seq} {item['title']}")
        inserted += 1

    print(f"\nDone. inserted={inserted} updated={updated} skipped={skipped} total={len(manifest)}")

if __name__ == "__main__":
    main()
