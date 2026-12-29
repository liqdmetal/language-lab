"""Deterministic shallow decision trees over token presence, one per domain."""
import argparse
from collections import Counter
from dataclasses import replace
from functools import lru_cache
import json
from pathlib import Path
import re

from .compact import compact_route
from .router import ALIASES
from .runtime import digest

HERE = Path(__file__).resolve().parent
TRAIN = HERE / "train_cases.json"
ARTIFACT = HERE / "tree.json"


IGNORE = frozenset("a an the of on are is my what do these this all there give me how many".split())


def tokens(text):
    return frozenset(re.findall("[a-z]+", text.casefold())) - IGNORE


def impurity(rows):
    counts = Counter(label for _, label in rows)
    return len(rows) - sum(n*n for n in counts.values()) / len(rows)


def grow(rows, depth=0):
    labels = Counter(label for _, label in rows)
    leaf = {"support": len(rows), "label": next(iter(labels)) if len(labels) == 1 else None}
    if len(labels) == 1 or depth >= 8:
        return leaf
    best, split = impurity(rows), None
    for token in sorted(set().union(*(words for words, _ in rows))):
        yes, no = [], []
        for row in rows:
            (yes if token in row[0] else no).append(row)
        if min(len(yes), len(no)) < 2:
            continue
        score = impurity(yes) + impurity(no)
        if score < best:
            best, split = score, (token, yes, no)
    if split is None:
        return leaf
    word, yes, no = split
    return {"word": word, "yes": grow(yes, depth+1), "no": grow(no, depth+1)}


def train(data):
    if set(data) != set(ALIASES):
        raise ValueError("expected one training set per domain")
    trees = {}
    for domain, groups in data.items():
        if set(groups) != set(ALIASES[domain].values()) | {"NONE"}:
            raise ValueError("unexpected labels")
        rows, seen = [], {}
        for label, examples in groups.items():
            if not isinstance(examples, list) or not examples:
                raise ValueError("missing examples")
            for text in examples:
                if type(text) is not str or len(text) > 256 or not tokens(text):
                    raise ValueError("invalid training example")
                features = tokens(text)
                if features in seen:
                    if seen[features] != label:
                        raise ValueError("conflicting labels for the same features")
                    continue
                seen[features] = label
                rows.append((features, label))
        trees[domain] = grow(rows)
    return {"version": 1, "training_sha256": digest(data), "trees": trees}


@lru_cache(maxsize=1)
def load():
    model = json.loads(ARTIFACT.read_text())
    if model["version"] != 1:
        raise ValueError("rebuild the router")
    return model["trees"]


def predict(node, text):
    features = tokens(text)
    while "word" in node:
        node = node["yes"] if node["word"] in features else node["no"]
    return node["label"] if node["support"] >= 3 else None


def phrasing(text):
    if not isinstance(text, str) or len(text) > 256:
        return text
    # Limit rewrites to the noun directly before "count" and a whole question.
    phrase = re.sub(r"\b(link|hyperlink|button) count\b", r"\1s count", text.casefold())
    return re.sub(r"^how many (buttons|links|hyperlinks) can you see[?]?$",
                  r"how many \1 are shown?", phrase.strip())


def fast_route(text, snapshots, first=1, count=None, infer=None):
    used_tree = False

    def expert(domain, phrase, start, length):
        nonlocal used_tree
        label = predict(load()[domain], phrase)
        if label is None:
            return infer(domain, phrase, start, length) if infer else None
        if label == "NONE":
            return None
        used_tree = True
        return dict(domain=domain, op=label, first=start, count=length)

    decision = compact_route(phrasing(text), snapshots, first, count, expert)
    if used_tree and decision.status == "review":
        return replace(decision, reason="tree")
    return decision


if __name__ == "__main__":
    cli = argparse.ArgumentParser()
    cli.add_argument("--check", action="store_true")
    args = cli.parse_args()
    encoded = json.dumps(train(json.loads(TRAIN.read_text())), sort_keys=True, indent=2) + "\n"
    if args.check:
        if ARTIFACT.read_text() != encoded:
            raise SystemExit("training data or tree changed, retrain before release")
    else:
        ARTIFACT.write_text(encoded, encoding="utf-8", newline="\n")
