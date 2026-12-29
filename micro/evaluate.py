"""Compare raw proposals with routed proposals. No permissions or execution."""
import argparse
from collections import Counter
import json
from pathlib import Path

from sheet.local_model import local_server
from .demo import CASES, SAMPLES
from .experts import propose
from .router import route
from .runtime import digest


def evaluate(request, cases):
    counts = Counter()
    rows = []
    for domain, text, expected in cases:
        if domain not in SAMPLES or not isinstance(text, str):
            raise ValueError("invalid fixture")
        def infer(selected, phrase, first, count):
            counts["calls"] += 1
            return propose(request, selected, phrase, first, count)

        raw = propose(request, domain, text, 1, len(SAMPLES[domain].values))
        exact = route(text, SAMPLES)
        decision = route(text, SAMPLES, infer=infer)
        for name, action in (("raw", raw), ("exact", exact.action), ("routed", decision.action)):
            if expected == "NONE":
                counts[name + ("_unwanted" if action else "_stopped")] += 1
            elif action and (action["domain"], action["op"]) == (domain, expected):
                counts[name + "_correct"] += 1
            else:
                counts[name + "_miss"] += 1
        rows.append(dict(source=decision.reason if decision.action else None, raw=raw and raw["op"], routed=decision.action and decision.action["op"],
                         decision=decision.status, expected=expected))
    return dict(cases_sha256=digest(cases), counts=dict(counts), rows=rows)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("model", type=Path)
    parser.add_argument("--server", default="llama-server")
    parser.add_argument("--cases", type=Path, help="JSON triples of domain, request and expected label")
    args = parser.parse_args()
    cases = (json.loads(args.cases.read_text()) if args.cases else
             [[d, t, op or "NONE"] for d, t, _, _, op, _ in CASES])
    with local_server(args.server, args.model) as (request, _, _):
        print(json.dumps(evaluate(request, cases), indent=2))
