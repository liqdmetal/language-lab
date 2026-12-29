"""Warm CPU routing, reproducible accuracy and one synthetic approved read."""
from collections import Counter
import json
from statistics import median, quantiles
from time import perf_counter_ns

from .compact import compact_route
from .demo import SAMPLES
from .router import CUES, matches
from .runtime import Action, Grant, run
from .source import Source
from .tree import ARTIFACT, HERE, TRAIN, fast_route, phrasing, train


def direct(text, snapshots):
    def cue(domain, phrase, first, count):
        op, = [op for op, pattern in CUES.items() if matches(pattern, phrase.casefold())]
        return dict(domain=domain, op=op, first=first, count=count)
    return compact_route(phrasing(text), snapshots, infer=cue)


def timing(function, items, iterations):
    for item in items:
        function(item)
    times = []
    for _ in range(iterations):
        for item in items:
            start = perf_counter_ns()
            function(item)
            times.append((perf_counter_ns() - start) / 1000)
    return dict(samples=len(times), median_us=round(median(times), 2),
                p95_us=round(quantiles(times, n=100)[94], 2))


def evaluate(router, cases):
    counts = Counter()
    exceptions = []
    for i, (domain, text, label) in enumerate(cases):
        result = router(text, SAMPLES)
        if label == "NONE":
            status = "unwanted" if result.action else "stopped"
        elif not result.action:
            status = "missed"
        else:
            status = "correct" if (result.domain, result.action["op"]) == (domain, label) else "wrong"
        counts[status] += 1
        if status not in ("correct", "stopped"):
            exceptions.append(i)
    return dict(counts=dict(counts), exceptions=exceptions)


def read(path):
    source = Source.load(path)
    snap = source.snapshot
    decision = fast_route("I need the average of my figures", {"sheet": snap})
    source.check()
    action = Action.decode(decision.action)
    source.check()
    event = run(decision.action, snap, Grant(snap.revision, action), "blood")
    if event["status"] != "ok" or event["result"] != "181/12":
        raise ValueError(event)


if __name__ == "__main__":
    data = json.loads(TRAIN.read_text())
    sets = {name: json.loads((HERE / (name + ".json")).read_text())
            for name in ("routing_cases", "transfer_cases", "tree_cases")}
    report = dict(training=timing(train, [data], 30), artifact_bytes=ARTIFACT.stat().st_size,
                  examples=sum(len(items) for groups in data.values() for items in groups.values()),
                  read=timing(read, [HERE / "sample.json"], 300))
    for name, router in (("grammar", compact_route), ("cue", direct), ("tree", fast_route)):
        report[name] = {key: evaluate(router, cases) for key, cases in sets.items()}
        report[name]["routing"] = timing(lambda t: router(t, SAMPLES),
                                         [r[1] for r in sets["tree_cases"]], 50)
    print(json.dumps(report, indent=2))
