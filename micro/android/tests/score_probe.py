"""Score saved shell logs. A passing smoke test still requires an independent evaluation."""
import json
from pathlib import Path
import re
from statistics import median
import sys

HERE = Path(__file__).resolve().parent
CASES = [row.split("|", 1) for row in (HERE / "warm_probe.sh").read_text().split("<<'END'\n")[1].split("\nEND")[0].splitlines()]


def score(log):
    start = re.search(r"startup_ms=(\d+) loops=(\d+) thinking=(\d+)", log)
    rows = re.findall(r"(?m)^(\d+) expected=(\w+) actual=(\w+) ms=(\d+) cached=(\d+)\s*$", log)
    peak = re.search(r"VmHWM:\s+(\d+) kB", log)
    if not start or not peak or len(rows) != len(CASES):
        raise ValueError("Missing startup, complete request data or peak memory")
    correct = rejected = unwanted = invalid = wrong = 0
    for n, ((i, expected, actual, ms, cached), (label, request)) in enumerate(zip(rows, CASES), 1):
        if int(i) != n or expected != label or int(ms) <= 0:
            raise ValueError(f"Unexpected record for case {n}")
        if actual == expected:
            correct += 1
        elif actual == "INVALID":
            invalid += 1
        elif actual == "NONE":
            rejected += 1
        elif actual not in {"SUM", "MEAN", "MAX"}:
            raise ValueError("Unknown output")
        elif expected == "NONE":
            unwanted += 1
        else:
            wrong += 1
    timings = [int(r[3]) for r in rows]
    return dict(loops=int(start[2]), thinking=int(start[3]), startup_ms=int(start[1]),
                first_ms=timings[0], warm_median_ms=median(timings[1:]), warm_max_ms=max(timings[1:]),
                peak_rss_kib=int(peak[1]), correct=correct, cases=len(rows), missed=rejected,
                unwanted=unwanted, wrong_operation=wrong, invalid=invalid,
                meets_200ms_smoke_target=correct == len(rows) and max(timings[1:]) <= 200)


if __name__ == "__main__":
    for path in sys.argv[1:]:
        print(Path(path).name, json.dumps(score(Path(path).read_text())))
