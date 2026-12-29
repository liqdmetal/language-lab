"""Read-only, one-column prototype. Never evaluate model text as code."""
import argparse
import csv
from fractions import Fraction
import json
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parent
SIZE = 12
OPS = {"sum": "sum", "add up": "sum", "total": "sum", "average": "mean", "mean": "mean"}
VERB = r"(sum|add up|total|average|mean)"


def parse_request(text):
    """Independent allowlist. Any unsupported wording needs clarification."""
    if len(text) > 256:
        return None
    text = text.strip().lower().removesuffix(".")
    start = re.fullmatch(r"starting at row ([0-9]+), " + VERB + r" ([0-9]+) rows", text)
    if start:
        return [OPS[start[2]], int(start[1]), int(start[3])]
    match = re.fullmatch(VERB + r"(?: of)? (.+)", text)
    if not match:
        return None
    verb, span = OPS[match[1]], match[2]
    if span == "all 12 rows":
        return [verb, 1, SIZE]
    if m := re.fullmatch(r"rows ([0-9]+) (?:through|to) ([0-9]+)(?: inclusive)?", span):
        return [verb, int(m[1]), int(m[2]) - int(m[1]) + 1]
    if m := re.fullmatch(r"the (first|last) ([0-9]+) rows", span):
        count = int(m[2])
        return [verb, 1 if m[1] == "first" else SIZE + 1 - count, count]
    if m := re.fullmatch(r"row ([0-9]+)(?: only)?", span):
        return [verb, int(m[1]), 1]
    return None


def authorize(text, proposal, mode, valid):
    expected = parse_request(text)
    if expected is None:
        return None
    if mode == "label":
        if proposal not in ("SUM", "MEAN") or proposal.lower() != expected[0]:
            return None
        action = expected
    elif mode == "host":
        action = expected
    else:
        if len(proposal) > 128:
            return None
        try:
            action = json.loads(proposal)
        except ValueError:
            return None
        if (not isinstance(action, list) or len(action) != 3 or
                any(type(n) is not int for n in action[1:]) or action != expected):
            return None
    _, first, count = action
    if not (1 <= first <= SIZE and 1 <= count <= SIZE):
        return None
    if not valid(first, count) or first + count - 1 > SIZE:
        return None
    return action


def load_sheet(path):
    with path.open(encoding="utf-8", newline="") as handle:
        return read_sheet(handle)


def read_sheet(handle):
    reader = csv.reader(handle, strict=True)
    if next(reader, None) != ["value"]:
        raise ValueError("expected a single value column")
    values = []
    for row in reader:
        if len(values) >= SIZE or len(row) != 1 or not re.fullmatch(r"-?[0-9]{1,9}", row[0]):
            raise ValueError("expected twelve integer rows")
        values.append(int(row[0]))
    if len(values) != SIZE or any(abs(v) > (2**31 - 1) // SIZE for v in values):
        raise ValueError("expected twelve values safe for signed 32-bit summation")
    return values


def backend(name):
    if name == "python":
        return (lambda a, n: a >= 1 and n >= 1 and a + n <= 1048577), sum
    if name != "hybrid":
        raise ValueError(name)
    import wasmtime as wasm
    import proven
    engine = wasm.Engine()
    module = wasm.Module.from_file(engine, str(ROOT / "sum.wasm"))
    if module.imports:
        raise ValueError("unexpected Wasm imports")
    store = wasm.Store(engine)
    add = wasm.Instance(store, module, []).exports(store)["main"]
    return proven.valid, lambda cells: add(store, *cells, *([0] * (SIZE - len(cells))))


def execute(text, proposal, mode, values, executor):
    valid, add = executor
    action = authorize(text, proposal, mode, valid)
    if action is None:
        return {"status": "declined"}
    op, first, count = action
    total = add(values[first - 1:first - 1 + count])
    result = str(Fraction(total, count if op == "mean" else 1))
    return {"status": "ok", "action": action, "result": result}


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("text")
    cli.add_argument("--csv", type=Path, default=ROOT / "sample.csv")
    cli.add_argument("--backend", choices=["python", "hybrid"], default="python")
    cli.add_argument("--model", type=Path)
    cli.add_argument("--server", default="llama-server")
    opts = cli.parse_args()
    proposal, mode = "", "host"
    if opts.model:
        from local_model import local_server, propose
        with local_server(opts.server, opts.model) as (request, _, _):
            proposal = propose(request, opts.text, "label")["proposal"]
            mode = "label"
    print(json.dumps(execute(opts.text, proposal, mode, load_sheet(opts.csv), backend(opts.backend))))
