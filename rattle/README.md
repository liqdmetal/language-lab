# Spreadsheet ranges in Rattle

Can a range start at row `first` and cover `count` rows without passing row
1,048,576? Both inputs must be positive. A single cell on the last row fits.
Two cells starting there do not.

[The package](rows/src/main.rt) states the rule as a mathematical sum in its
contract. The implementation first checks the starting row, then compares
`count` with the remaining space. This avoids adding two potentially large
`u32` values or subtracting an out-of-range starting row.

## Run the standalone proof

Use the [Rattle Foundation Preview 4 Linux x86-64 kit](https://github.com/rattle-foundation/rattle/releases/tag/v0.1.0-preview.4)
on an AVX2 machine with Python 3.11 or later. Verify the unpacked kit with
`sha256sum --check --quiet SHA256SUMS` from its directory and add that directory
to `PATH`. From the Language Lab root run

```sh
cd rattle/rows
cargo-rattle prove
./target/prove/bin/rows
echo "$?"  # expected 0
```

The package needs only its own files and the kit. Preview 4 checked both
`valid` and `main` with the default tactic. The result depends on the preview
checker, its standard library and the stated contract.

For a negative control, work in a copy and change `count <= 1048577 - first`
to `count < 1048577 - first`. Leave the contract alone. Preview 4 rejected
the changed program with exit 101 and showed `first = 1048576, count = 1`.

## Replay the lab cases

From the repository root run

```sh
python3 -m unittest test_check
python3 check.py rattle
```

The runner proves and runs the unchanged package in a temporary directory.
It then replaces only the entry point there with a printing driver, builds
in debug mode and runs that binary three times. Each run must return all
100 answers in the order of [the shared Python cases](../check.py). A mismatch
reports the replay number and input pair. Missing tools, proof failures and
wrong answers exit with code 2.

[The recorded run](preview4.json) covers 100 distinct cases and 300 comparisons
on Linux x86-64. The SHA-256 identifies the generated driver source, including
the function and ordered inputs. The printing driver is tested separately
from the proved executable. The default lab run does not require Rattle.
