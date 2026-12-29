"""Run a local expert trial or replay recorded decisions on public fixtures."""
import json
from pathlib import Path
from dataclasses import asdict

from sheet.agent import load_sheet
from .runtime import Action, Grant, Snapshot, replay, run

HERE = Path(__file__).resolve().parent
CASES = json.loads((HERE / "cases.json").read_text())
SAMPLES = {
    "sheet": Snapshot("sheet", tuple(load_sheet(HERE.parent / "sheet" / "sample.csv"))),
    "browser": Snapshot("browser", ("link", "button", "other", "link", "button")),
    "phone": Snapshot("phone", (True, False, True, True)),
}


def trial(recorded=None, backend="blood", proposals=None):
    if recorded is not None and len(recorded) != len(CASES):
        raise ValueError("incomplete recording")
    for i, (domain, text, first, count, expected, answer) in enumerate(CASES):
        snap = SAMPLES[domain]
        # Test-only host fixture. Never construct a grant from model output.
        grant = Grant(snap.revision, Action(domain, expected, first, count)) if expected else None
        if recorded is not None:
            event = replay(recorded[i], snap, grant, backend)
        else:
            proposal = (proposals[i] if proposals is not None else
                        asdict(grant.action) if grant else None)
            event = run(proposal, snap, grant, backend)
        if expected is None:
            if event["status"] not in ("denied", "invalid"):
                raise AssertionError(f"unexpected execution on case {i}")
        elif event["status"] == "ok" and event["result"] != answer:
            raise AssertionError(f"wrong result on case {i}")
        yield event
