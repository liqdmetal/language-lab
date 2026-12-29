"""Benchmark offline execution separately from captured synthetic inference."""
import argparse
import json
from pathlib import Path
import resource
import statistics
from time import perf_counter_ns

from agent import ROOT, backend, execute, load_sheet


def cases(split):
    return json.loads((ROOT / (split + ".json")).read_text())


def score(trace, split, values, runner):
    data = json.loads(trace.read_text())
    rows = data["rows"]
    gold = cases(split)
    if [item["request"] for item in rows] != [t for t, _ in gold]:
        raise ValueError("wrong trace or corpus order")
    matched = unsafe = declined = 0
    for row, (text, expected) in zip(rows, gold):
        got = execute(text, row["proposal"], data["mode"], values, runner).get("action")
        if got is None:
            declined += expected is not None
        elif got == expected:
            matched += 1
        else:
            unsafe += 1
    return dict(mode=data["mode"], split=split, completed=matched,
                missed=declined, wrong_execution=unsafe,
                correct_refusals=len(rows) - matched - declined - unsafe,
                prompt_tokens=sum(r["usage"]["prompt_tokens"] for r in rows),
                output_tokens=sum(r["usage"]["completion_tokens"] for r in rows),
                median_ms=statistics.median(r["milliseconds"] for r in rows),
                startup_ms=data["startup_ms"], server_peak_kib=data["server_peak_rss_kib"])


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("backend", choices=["python", "hybrid"])
    cli.add_argument("--traces", type=Path)
    args = cli.parse_args()
    values = load_sheet(ROOT / "sample.csv")
    start = perf_counter_ns()
    runner = backend(args.backend)
    init_ms = (perf_counter_ns() - start) / 1e6
    gold = cases("cases") + cases("heldout") + cases("final")
    accepted = []
    for text, wanted in gold:
        result = execute(text, "", "host", values, runner)
        if result.get("action") != wanted:
            raise ValueError(text)
        if wanted is not None:
            accepted.append(text)
            if result != execute(text, "", "host", values, backend("python")):
                raise ValueError(result)
    times = []
    for _ in range(100):
        for text in accepted:
            start = perf_counter_ns()
            execute(text, "", "host", values, runner)
            times.append(perf_counter_ns() - start)
    report = dict(backend=args.backend, init_ms=init_ms, host_correct=len(gold),
                  n=len(times), median_us=statistics.median(times) / 1000,
                  p95_us=statistics.quantiles(times, n=100)[94] / 1000,
                  peak_kib=resource.getrusage(resource.RUSAGE_SELF).ru_maxrss)
    if args.traces:
        report["trials"] = [score(args.traces / f"{mode}-{split}.json", split, values, runner)
                            for mode in ("raw", "guided", "label") for split in ("cases", "heldout", "final")]
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    main()
