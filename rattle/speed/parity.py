#!/usr/bin/env python3
"""Strict output parity for the prefix_trie fixture. No timing and no builds.

  python3 parity.py run --input fixture/small.in \
      --arm rattle-O3=/path/to/prefix_trie_rattle \
      --arm rust-release-v3-checked=/path/to/prefix_trie_rust

Each arm is run with the input path as its only argument.  Each arm's
stdout must equal the independent Python oracle bytes pinned in
preregistration.json.  Comparisons are byte-for-byte against the oracle,
never against the first arm.  Changed registered files refuse comparison.
Missing binaries are blocked, not pass.

Exit codes: 0 all arms pass, 1 an arm failed or mismatched,
            2 blocked or not comparable (including no arms).
"""
from __future__ import annotations

import argparse
import hashlib
import json
import subprocess
import sys
from pathlib import Path

from fixture import oracle

HERE = Path(__file__).resolve().parent
PREREG_PATH = HERE / "preregistration.json"
SCHEMA = "language-lab-speed-parity/1"


class NotComparable(Exception):
    """Input/source/oracle data does not match the frozen registration."""


def sha256_bytes(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def sha256_file(path: Path) -> str:
    return sha256_bytes(path.read_bytes())


def verify_pinned_files(prereg: dict) -> None:
    """Refuse if any registered fixture/source file has changed."""
    pinned = dict(prereg.get("fixture_files", {}))
    workload = prereg.get("workload", {})
    source_path = workload.get("source_path")
    source_sha = workload.get("source_sha256")
    if source_path:
        if source_path in pinned and pinned[source_path] != source_sha:
            raise NotComparable("fixture_files and workload source hashes differ")
        pinned[source_path] = source_sha
        if workload.get("upstream_sha256") != source_sha:
            raise NotComparable("upstream and local source hashes differ in registration")
    for rel, digest in pinned.items():
        path = HERE / rel
        try:
            actual = sha256_file(path)
        except OSError as exc:
            raise NotComparable(f"cannot read pinned file {rel}: {exc}") from exc
        if actual != digest:
            raise NotComparable(
                f"pinned file {rel} sha256 {actual} disagrees with registration"
            )


def load_prereg(path: Path = PREREG_PATH) -> dict:
    data = json.loads(Path(path).read_text(encoding="utf-8"))
    if data.get("schema") != "language-lab-speed-prereg/1":
        raise NotComparable("unexpected preregistration schema")
    if data.get("status") != "frozen_before_measurement":
        raise NotComparable("preregistration is not frozen_before_measurement")
    if data.get("measured") is not False:
        raise NotComparable("preregistration does not say measured=false")
    verify_pinned_files(data)
    return data


def pinned_case(input_path: Path, prereg: dict | None = None) -> dict:
    """Return the registered entry and oracle bytes, or raise NotComparable."""
    if prereg is None:
        prereg = load_prereg()
    else:
        verify_pinned_files(prereg)
    data = Path(input_path).read_bytes()
    digest = sha256_bytes(data)
    entry = None
    profile = None
    for name, item in prereg["inputs"].items():
        if item.get("sha256") == digest:
            entry = item
            profile = name
            break
    if entry is None:
        raise NotComparable(
            f"input sha256 {digest} is not registered; refusing comparison"
        )
    expected = oracle.expected_bytes(data)
    expected_sha = sha256_bytes(expected)
    if expected_sha != entry.get("expected_sha256"):
        raise NotComparable(
            f"oracle output sha256 {expected_sha} disagrees with registration for {profile}"
        )
    if expected.decode("ascii") != entry.get("expected_text"):
        raise NotComparable(f"oracle output text disagrees with registration for {profile}")
    expected_path = entry.get("expected_path")
    if expected_path:
        pinned_file = HERE / expected_path
        if pinned_file.read_bytes() != expected:
            raise NotComparable(f"pinned expected file {expected_path} disagrees with oracle")
    return {
        "profile": profile,
        "path": str(input_path),
        "sha256": digest,
        "expected": expected,
        "expected_sha256": expected_sha,
        "expected_text": entry["expected_text"],
    }


def first_difference(actual: bytes, expected: bytes) -> int | None:
    """Return the first differing byte index, or None when bytes match."""
    if actual == expected:
        return None
    for i, (a, b) in enumerate(zip(actual, expected)):
        if a != b:
            return i
    return min(len(actual), len(expected))


def compare_output(actual: bytes, expected: bytes) -> None:
    """Strict byte comparison; raise ValueError with the first difference."""
    first = first_difference(actual, expected)
    if first is None:
        return
    raise ValueError(
        f"output differs at byte {first}: expected {len(expected)} bytes, "
        f"got {len(actual)} bytes"
    )


def run_arm(name: str, command: list[str], input_path: Path, expected: bytes,
            timeout: float = 120.0) -> dict:
    """Run one built binary on one input. Records parity only, never timing."""
    record = {
        "name": name,
        "command": [str(x) for x in command],
        "status": "fail",
        "expected_sha256": sha256_bytes(expected),
    }
    try:
        done = subprocess.run(
            [*map(str, command), str(input_path)],
            capture_output=True,
            timeout=timeout,
            check=False,
        )
    except subprocess.TimeoutExpired:
        record["error"] = "timeout"
        return record
    except OSError as exc:
        record["status"] = "blocked"
        record["error"] = f"{type(exc).__name__}: {exc}"
        return record
    record["exit_code"] = done.returncode
    record["stdout_sha256"] = sha256_bytes(done.stdout)
    try:
        compare_output(done.stdout, expected)
    except ValueError as exc:
        record["first_diff_byte"] = first_difference(done.stdout, expected)
        record["error"] = str(exc)
        if done.stderr:
            record["stderr_preview"] = done.stderr[:200].decode("utf-8", "replace")
        return record
    if done.returncode != 0:
        record["error"] = f"non-zero exit code {done.returncode}"
        return record
    record["status"] = "pass"
    return record


def run_parity(input_path: Path, arms: list[tuple[str, list[str]]],
               prereg: dict | None = None, timeout: float = 120.0) -> dict:
    """Run all arms and return a strict parity report (no timing fields)."""
    prereg = prereg if prereg is not None else load_prereg()
    case = pinned_case(input_path, prereg)
    names = [name for name, _ in arms]
    if len(set(names)) != len(names):
        raise ValueError("arm names must be unique")
    report = {
        "schema": SCHEMA,
        "workload": prereg["workload"]["name"],
        "input": {
            "profile": case["profile"],
            "path": case["path"],
            "sha256": case["sha256"],
        },
        "expected": {
            "text": case["expected_text"],
            "sha256": case["expected_sha256"],
        },
        "preregistration": {
            "path": str(PREREG_PATH),
            "sha256": sha256_file(PREREG_PATH),
        },
        "arms": [],
        "status": "blocked",
        "error": None,
    }
    if not arms:
        report["error"] = "no arms: nothing was compared"
        return report
    for name, command in arms:
        report["arms"].append(run_arm(name, command, Path(input_path),
                                      case["expected"], timeout))
    statuses = [arm["status"] for arm in report["arms"]]
    if any(s == "fail" for s in statuses):
        report["status"] = "fail"
    elif any(s == "blocked" for s in statuses):
        report["status"] = "blocked"
        blocked = [a["name"] for a in report["arms"] if a["status"] == "blocked"]
        report["error"] = "blocked arms: " + ", ".join(blocked)
    else:
        report["status"] = "pass"
    return report


def _exit_code(status: str) -> int:
    return {"pass": 0, "fail": 1, "blocked": 2}.get(status, 2)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="cmd", required=True)
    run = sub.add_parser("run", help="run arms on a registered input")
    run.add_argument("--input", type=Path, required=True)
    run.add_argument("--arm", action="append", default=[], metavar="NAME=PATH")
    run.add_argument("--timeout", type=float, default=120.0)
    args = parser.parse_args(argv)
    arms = []
    for text in args.arm:
        name, sep, path = text.partition("=")
        if not sep or not name or not path:
            parser.error("--arm must be NAME=PATH")
        arms.append((name, [path]))
    try:
        report = run_parity(args.input, arms, timeout=args.timeout)
    except NotComparable as exc:
        print(json.dumps({"schema": SCHEMA, "status": "not_comparable",
                          "error": str(exc)}, indent=2))
        return 2
    except (OSError, ValueError) as exc:
        print(json.dumps({"schema": SCHEMA, "status": "blocked",
                          "error": str(exc)}, indent=2))
        return 2
    print(json.dumps(report, indent=2))
    return _exit_code(report["status"])


if __name__ == "__main__":
    raise SystemExit(main())
