"""Extract a small snapshot from a supplied Android UI dump or local CSV."""
import argparse
from dataclasses import asdict
import json
from pathlib import Path

from .runtime import Snapshot


def phone(data):
    from defusedxml import ElementTree
    if len(data) > 2_000_000:
        raise ValueError("UI dump too large")
    root = ElementTree.fromstring(data, forbid_dtd=True)
    if root.tag != "hierarchy":
        raise ValueError("expected Android hierarchy")
    values = []
    for node in root.iter("node"):
        if node.get("clickable") != "true":
            continue
        if node.get("enabled") not in ("true", "false"):
            raise ValueError("unknown control state")
        values.append(node.get("enabled") == "true")
    return Snapshot("phone", tuple(values))


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("domain", choices=["phone", "sheet"])
    parser.add_argument("source", type=Path)
    args = parser.parse_args()
    from .source import Source
    source = Source.load(args.source)
    if source.snapshot.domain != args.domain:
        parser.error("requested domain does not match source")
    print(json.dumps(dict(asdict(source.snapshot), observed_ms=source.observed_ms, clock=source.clock)))
