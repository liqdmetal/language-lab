import json
import re
from pathlib import Path


def load():
    with Path("replay.jsonl").open() as f:
        patterns = json.loads(next(f))["patterns"]
        rows = list(map(json.loads, f))
    rules = [re.compile(pattern, re.I) for pattern in patterns]
    checks = {}
    encoded = []
    multi = 0
    for row in rows:
        item = row["item"]
        assert re.fullmatch("m[0-9]+", item["id"])
        assert item["id"] not in checks
        text = item["task_id"] + " " + item["body"]
        hits = [i for i, p in enumerate(rules) if p.search(text)]
        multi += len(hits) > 1
        assert next(iter(hits), len(rules)) == row["expected"], item["id"]
        checks[item["id"]] = row["expected"]
        encoded.append(json.dumps(item, separators=(",", ":")).encode())
    assert len(encoded) > 100
    return rules, checks, encoded, multi


if __name__ == "__main__":
    rules, checks, encoded, multi = load()
    print(len(encoded), multi, sum(i == len(rules) for i in checks.values()))
