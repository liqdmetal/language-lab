"""Compare compact grammar and local experts on the same public samples, one model at a time."""
import argparse
from collections import Counter
from hashlib import file_digest
import json
from pathlib import Path
from statistics import median
from time import perf_counter

from sheet.local_model import local_server
from .compact import compact_route
from .demo import SAMPLES
from .experts import propose
from .router import route
from .runtime import digest


def score(cases, router, request=None):
    calls = []
    counts = Counter()
    misses = []

    def infer(domain, phrase, first, count):
        start = perf_counter()
        action = propose(request, domain, phrase, first, count)
        calls.append((perf_counter() - start) * 1000)
        return action

    for index, (domain, text, expected) in enumerate(cases):
        d = router(text, SAMPLES, infer=infer if request else None)
        if expected == "NONE":
            outcome = "unwanted" if d.action else "stopped"
        elif not d.action:
            outcome = "missed"
        elif (d.domain, d.action["op"]) == (domain, expected):
            outcome = "correct"
        else:
            outcome = "wrong"
        counts[outcome] += 1
        if outcome not in ("correct", "stopped"):
            misses.append([index, outcome])
    return dict(counts=dict(counts), exceptions=misses, calls=len(calls),
                median_call_ms=round(median(calls), 2) if calls else None)


def compare(cases, models, server):
    results = dict(cases_sha256=digest(cases), exact=score(cases, route),
                   compact=score(cases, compact_route), models=[])
    for path in models:
        with path.open("rb") as f:
            sha = file_digest(f, "sha256").hexdigest()
        with local_server(server, path) as (request, pid, startup):
            baseline = score(cases, route, request)
            enhanced = score(cases, compact_route, request)
            peak = next(int(line.split()[1]) for line in Path(f"/proc/{pid}/status").read_text()
                        .splitlines() if line.startswith("VmHWM:"))
        results["models"].append(dict(sha256=sha, size_bytes=path.stat().st_size, startup_ms=startup,
                                      peak_server_kib=peak, original=baseline, compact=enhanced))
    return results


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("models", nargs="+", type=Path)
    parser.add_argument("--cases", type=Path, default=Path(__file__).with_name("routing_cases.json"))
    parser.add_argument("--server", default="llama-server")
    args = parser.parse_args()
    print(json.dumps(compare(json.loads(args.cases.read_text()), args.models, args.server), indent=2))
