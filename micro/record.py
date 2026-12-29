"""Record one synthetic model pass and verify identical proposals on all executors."""
import argparse
from hashlib import file_digest
import json
from pathlib import Path

from sheet.local_model import local_server
from .demo import CASES, HERE, trial
from .experts import propose
from .runtime import BACKENDS, digest


def fingerprint(path):
    with path.open("rb") as f:
        return file_digest(f, "sha256").hexdigest()


def main():
    parser = argparse.ArgumentParser()
    source = parser.add_mutually_exclusive_group(required=True)
    source.add_argument("--model", type=Path)
    source.add_argument("--replay", type=Path)
    parser.add_argument("--server", default="llama-server")
    args = parser.parse_args()
    if args.model:
        with local_server(args.server, args.model) as (request, _, _):
            proposals = [propose(request, domain, text, first, count)
                         for domain, text, first, count, _, _ in CASES]
        data = dict(model_sha256=fingerprint(args.model), cases=digest(CASES),
                    experts=fingerprint(HERE / "experts.py"),
                    runs={name: list(trial(backend=name, proposals=proposals)) for name in BACKENDS})
    else:
        data = json.loads(args.replay.read_text())
        if data["cases"] != digest(CASES) or data["experts"] != fingerprint(HERE / "experts.py"):
            raise ValueError("case set or expert definition changed")
        for name in BACKENDS:
            list(trial(recorded=data["runs"][name], backend=name))
    for name in BACKENDS:
        for a, b in zip(data["runs"]["blood"], data["runs"][name], strict=True):
            if any(a[key] != b[key] for key in ("action", "result", "status", "revision")):
                raise ValueError("backend disagreement")
    print(json.dumps(data, indent=2, sort_keys=True))


if __name__ == "__main__":
    main()
