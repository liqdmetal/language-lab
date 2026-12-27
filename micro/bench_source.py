"""Measure repeated local file checks only. No human wait, model, or executor."""
import json
from pathlib import Path
from statistics import median, quantiles
from time import perf_counter_ns

from .source import Source


def measure(path, repeats=1000):
    source = Source.load(path)
    source.check()
    samples = []
    for _ in range(repeats):
        start = perf_counter_ns()
        source.check()
        samples.append((perf_counter_ns() - start) / 1000)
    return dict(bytes=path.stat().st_size, checks=repeats, median_us=round(median(samples), 2),
                p95_us=round(quantiles(samples, n=100)[94], 2))


if __name__ == "__main__":
    base = Path(__file__).resolve().parent
    print(json.dumps({p.name: measure(p) for p in
                      [base / "sample.json", base.parent / "sheet" / "sample.csv"]}, indent=2))
