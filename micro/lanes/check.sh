#!/bin/sh
# Run after building the core and replaying results.json.
set -eu
cd "$(dirname "$0")"
poly check approval.poly
# Negative control: a repeated delivery must be reachable under a deliberately weakened guard.
python3 - <<'PY'
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

source = Path("approval.poly").read_text()
bad = source.replace('phase is Approved else reject "no-live-grant"',
                     'phase is Approved || phase is Completed else reject "no-live-grant"')
with TemporaryDirectory() as d:
    Path(d, "unsafe.poly").write_text(bad)
    p = subprocess.run(["poly", "check", "unsafe.poly"], cwd=d, capture_output=True, text=True)
    if not p.returncode or "INVARIANT_REACHABLE  at-most-once" not in p.stdout + p.stderr:
        raise ValueError("Poly did not catch duplicate delivery")
PY
baml-cli check
baml-cli generate
python3 check_parser.py
promise build inspect.pr -o inspect
cd ..
python3 - <<'PY'
import json
import subprocess

runs = json.load(open("results.json"))["runs"]
for name, events in runs.items():
    statuses = [event["status"] for event in events]
    output = subprocess.check_output(["lanes/inspect"], input="\n".join(statuses)+"\n", text=True)
    done = statuses.count("ok")
    failed = statuses.count("executor_error")
    blocked = len(events) - done - failed
    if output.strip() != f"{done} completed, {blocked} blocked, {failed} failed":
        raise ValueError("Promise disagrees with host")
    print(name, output.strip())
if subprocess.check_output(["lanes/inspect"], input="unknown\n", text=True).strip() != "invalid status":
    raise ValueError("Promise accepted an unknown status")
PY
jac run lanes/audit.jac
