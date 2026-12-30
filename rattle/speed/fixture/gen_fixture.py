#!/usr/bin/env python3
"""Deterministic inputs for the prefix_trie speed fixture.

The recipe is copied from the Rattle benchmark generator (gen.py, seed 27)
so that the ``full`` profile has the same bytes as the upstream
``prefix_trie.in`` at scale 1.0.  No timing happens here.

  python3 gen_fixture.py --profile small --out fixture/small.in
  python3 gen_fixture.py --profile full --out /tmp/prefix_trie.in
"""
import argparse
import hashlib
import random
from pathlib import Path

DICTIONARY_AT_SCALE_1 = 80_000
SEQUENCES_AT_SCALE_1 = 30_000
ALPHABET = "abcdefghijklmnopqrstuvwxy"
PROFILES = {"full": 1.0, "small": 0.01}


def scaled(n: int, scale: float) -> int:
    return max(1, int(n * scale))


def generate(scale: float) -> bytes:
    """Return the upstream-shaped prefix_trie input for a fixed scale."""
    if not (scale > 0):
        raise ValueError("scale must be positive")
    rng = random.Random(27)
    dictionary = [
        "".join(rng.choices(ALPHABET, k=rng.randrange(5, 11)))
        for _ in range(scaled(DICTIONARY_AT_SCALE_1, scale))
    ]
    out = bytearray()
    for word in dictionary:
        out += (word + "\n").encode("ascii")
    out += b"\n"
    for i in range(scaled(SEQUENCES_AT_SCALE_1, scale)):
        word = rng.choice(dictionary)
        if i % 5 == 0:
            word = word[:-1] + "z"
        for end in range(1, len(word) + 1):
            out += (word[:end] + "\n").encode("ascii")
    return bytes(out)


def summary(scale: float, data: bytes) -> dict:
    """Counts and digest for preregistration; parses the emitted bytes."""
    dictionary_part, sep, query_part = data.partition(b"\n\n")
    if not sep:
        raise ValueError("missing dictionary/query separator")
    dictionary_lines = dictionary_part.split(b"\n") if dictionary_part else []
    query_lines = query_part.split(b"\n")
    if query_lines and query_lines[-1] == b"":
        query_lines.pop()
    return {
        "scale": scale,
        "dictionary_entries": len(dictionary_lines),
        "query_sequences": scaled(SEQUENCES_AT_SCALE_1, scale),
        "query_prefix_lines": len(query_lines),
        "bytes": len(data),
        "sha256": hashlib.sha256(data).hexdigest(),
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--profile", choices=sorted(PROFILES), default="full")
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    data = generate(PROFILES[args.profile])
    args.out.parent.mkdir(parents=True, exist_ok=True)
    args.out.write_bytes(data)
    print(hashlib.sha256(data).hexdigest())
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
