#!/usr/bin/env python3
"""Independent pure-Python reference for the prefix_trie fixture.

Input contract (ASCII, LF only):
  dictionary entries, one per line, then a blank line, then one query
  prefix per line.  For each query the program counts it, and adds the
  number of dictionary entries that have that prefix (duplicates counted
  once per entry).  A missing prefix counts as a miss.  Output is one
  line: "<queries> <misses> <entry_sum>\\n".

This file never reads timing data and never runs a compiler.
"""
from pathlib import Path


def rust_lines(text: str) -> list[str]:
    """Mirror Rust str::lines() for the ASCII inputs this fixture allows."""
    if not text:
        return []
    lines = text.split("\n")
    if lines and lines[-1] == "":
        lines.pop()
    return [line[:-1] if line.endswith("\r") else line for line in lines]


def parse(data: bytes) -> tuple[list[str], list[str]]:
    try:
        text = data.decode("ascii")
    except UnicodeDecodeError as exc:
        raise ValueError("prefix_trie input must be ASCII") from exc
    if "\r" in text:
        raise ValueError("prefix_trie fixture uses LF line endings only")
    if "\n\n" not in text:
        raise ValueError("missing dictionary/query separator (blank line)")
    dictionary_part, query_part = text.split("\n\n", 1)
    dictionary = rust_lines(dictionary_part)
    queries = rust_lines(query_part)
    for word in dictionary:
        if not word or any(not ("a" <= ch <= "z") for ch in word):
            raise ValueError(f"invalid dictionary word {word!r}")
    for prefix in queries:
        if any(not ("a" <= ch <= "z") for ch in prefix):
            raise ValueError(f"invalid query prefix {prefix!r}")
    return dictionary, queries


def expected_text(data: bytes) -> str:
    dictionary, queries = parse(data)
    counts: dict[str, int] = {}
    for word in dictionary:
        for end in range(1, len(word) + 1):
            key = word[:end]
            counts[key] = counts.get(key, 0) + 1
    misses = 0
    total = 0
    for prefix in queries:
        if prefix in counts:
            total += counts[prefix]
        else:
            misses += 1
    return f"{len(queries)} {misses} {total}\n"


def expected_bytes(data: bytes) -> bytes:
    return expected_text(data).encode("ascii")


def main() -> int:
    import argparse

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path)
    args = parser.parse_args()
    import sys

    sys.stdout.buffer.write(expected_bytes(args.input.read_bytes()))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
