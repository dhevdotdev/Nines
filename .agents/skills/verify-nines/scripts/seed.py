#!/usr/bin/env python3
"""Seed Nines in apksim with six habits and about 60 days of history.

Run after `launch.sh --apksim`. Used for screenshots and for driving past dates and numeric
habits. It replaces every habit, so it refuses to run against an attached device.

  seed.py
"""
import os, random, shutil, sqlite3, sys, tempfile, time

from target import DB_FILES, Apksim, current

DAYS = 60

def argb(v):
    return v - (1 << 32) if v >= 1 << 31 else v

target = current()
if not isinstance(target, Apksim):
    sys.exit("seed.py replaces every habit, so it only runs in apksim: run launch.sh --apksim first")
target.stop()
tmp = tempfile.mkdtemp()
db_path = os.path.join(tmp, "nines.db")
target.pull_db(tmp)

today = int(time.time()) // 86400
now_ms = int(time.time() * 1000)
start = today - DAYS
con = sqlite3.connect(db_path)
con.execute("PRAGMA foreign_keys=ON")
for t in ("entries", "schedule_versions", "reminders", "habits"):
    con.execute(f"DELETE FROM {t}")

# name, type, unit, color, icon, background, schedule (num, den, value, kind), daily completion chance
habits = [
    ("Meditate", "BOOLEAN", None, 0xFF00897B, "meditate", "waves", (1, 1, None, None), 0.88),
    ("Read", "NUMERICAL", "pages", 0xFFFFB300, "book", "dots", (1, 1, 20.0, "AT_LEAST"), 0.85),
    ("Run", "BOOLEAN", None, 0xFFF4511E, "run", "peaks", (3, 7, None, None), 0.45),
    ("Drink water", "NUMERICAL", "glasses", 0xFF00ACC1, "water", "rings", (1, 1, 8.0, "AT_LEAST"), 0.8),
    ("Lights out by 11", "BOOLEAN", None, 0xFF5E35B1, "sleep", "stars", (1, 1, None, None), 0.7),
    ("Practice piano", "BOOLEAN", None, 0xFFE53935, "piano", "sparkle", (4, 7, None, None), 0.55),
]
rng = random.Random(9)
for pos, (name, typ, unit, color, icon, bg, sched, chance) in enumerate(habits):
    created = start * 86400 * 1000
    cur = con.execute(
        "INSERT INTO habits (uuid,name,type,unit,color,iconKey,backgroundStyleKey,position,archivedAt,createdAt)"
        " VALUES (?,?,?,?,?,?,?,?,NULL,?)",
        (f"seed-{pos}", name, typ, unit, argb(color), icon, bg, pos, created),
    )
    hid = cur.lastrowid
    num, den, value, kind = sched
    con.execute(
        "INSERT INTO schedule_versions (habitId,effectiveFromDate,targetNumerator,targetDenominator,targetValue,targetKind)"
        " VALUES (?,?,?,?,?,?)",
        (hid, start, num, den, value, kind),
    )
    for d in range(start, today):  # leave today open so the list shows what is left to do
        if rng.random() > chance:
            continue
        v = None
        if typ == "NUMERICAL":
            v = round(value * rng.uniform(1.0, 1.4)) if rng.random() < 0.8 else round(value * rng.uniform(0.4, 0.9))
        con.execute(
            "INSERT INTO entries (habitId,date,state,numericValue,notes,tzOffsetMinutes,createdAt,updatedAt)"
            " VALUES (?,?,?,?,NULL,330,?,?)",
            (hid, d, "COMPLETED", v, now_ms, now_ms),
        )
    # today: Meditate done, Read in progress, the rest untouched
    if name == "Meditate":
        con.execute("INSERT INTO entries VALUES (?,?,?,?,NULL,330,?,?)", (hid, today, "COMPLETED", None, now_ms, now_ms))
    if name == "Read":
        con.execute("INSERT INTO entries VALUES (?,?,?,?,NULL,330,?,?)", (hid, today, "IN_PROGRESS", 12.0, now_ms, now_ms))
con.commit()
con.execute("PRAGMA wal_checkpoint(TRUNCATE)")
con.close()

for name in DB_FILES:
    (target.databases() / name).unlink(missing_ok=True)
shutil.copy(db_path, target.databases())
shutil.rmtree(tmp)
target.restart()
print(f"seeded {len(habits)} habits over {DAYS} days")
