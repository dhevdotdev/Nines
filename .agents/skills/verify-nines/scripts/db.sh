#!/usr/bin/env bash
# Copy the app's Room database off the target and run a sqlite3 query against it.
#   db.sh "select * from entries;"
set -euo pipefail
d=$(mktemp -d)
trap 'rm -rf "$d"' EXIT
python3 "$(dirname "$0")/target.py" pull-db "$d"
sqlite3 "$d/nines.db" "$1"
