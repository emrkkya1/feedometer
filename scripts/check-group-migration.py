#!/usr/bin/env python3
"""Offline SQL/schema check; not a substitute for the Android Room migration test."""
import json
from pathlib import Path
import re
import sqlite3

root = Path(__file__).resolve().parents[1]
schemas = root / "app/schemas/app.feedometer.data.FeedometerDatabase"
old_schema = json.loads((schemas / "1.json").read_text())["database"]
new_schema = json.loads((schemas / "2.json").read_text())["database"]
old = sqlite3.connect(":memory:")
expected = sqlite3.connect(":memory:")
for db, schema in [(old, old_schema), (expected, new_schema)]:
    for entity in schema["entities"]:
        db.execute(entity["createSql"].replace("${TABLE_NAME}", entity["tableName"]))
schedule = '{"version":1,"windows":[]}'
old.execute("INSERT INTO rules VALUES (?,?,?,?,?,?,?,?,?,?)", ("keep", "Rule name", "com.instagram.android", "REEL_VIEWER", "DM_ONLY", 0, 1, schedule, "boot", 12345))
old.execute("INSERT INTO usage VALUES (?,?,?,?,?,?,?,?)", ("com.instagram.android", "", "2026-12-19", 0, 1234, 2, 3, 4))
source = (root / "app/src/main/kotlin/app/feedometer/data/Database.kt").read_text()
migration = source.split("val MIGRATION_1_2", 1)[1].split("/** Versioned", 1)[0]
statements = re.findall(r'db\.execSQL\("([^"\n]+)"\)', migration)
assert len(statements) == 8, f"Unexpected migration statement count: {len(statements)}"
for statement in statements:
    old.execute(statement)
for entity in new_schema["entities"]:
    table = entity["tableName"]
    # PRAGMA order can differ after ALTER TABLE; compare column metadata by name.
    actual = {row[1]: row[2:] for row in old.execute(f"PRAGMA table_info('{table}')")}
    target = {row[1]: row[2:] for row in expected.execute(f"PRAGMA table_info('{table}')")}
    assert actual == target, f"Schema mismatch in {table}: {actual} != {target}"
assert old.execute("SELECT title,enabled,schedules,pauseBoot,pauseUntil FROM rule_groups WHERE id='keep'").fetchone() == ("Rule name", 1, schedule, "boot", 12345)
assert old.execute("SELECT mode,groupId,entryId,exemptDm FROM rules WHERE id='keep'").fetchone() == ("DM_ONLY", "keep", "keep", 0)
assert old.execute("SELECT millis,opens,items,blocked,dmItems FROM usage").fetchone() == (1234, 2, 3, 4, 0)
print("PASS: v1 → v2 migration matches exported column schemas and preserves sample rule/history data.")
print("Android Room runtime and device UI tests still need a connected device.")
