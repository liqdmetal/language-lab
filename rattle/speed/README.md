# Rattle speed lane: `prefix_trie` (issue #457)

This directory holds a frozen pre-measurement registration for one real
workload from Rattle issue #457, a shared Rust/Rattle CPU fixture, an
independent Python oracle, and strict parity tests.

## Preview 4 result

On one shared Linux Ryzen 9 5900X host, Rattle Preview 4 (`-O3 --unproved`)
took **31.21 ms** median wall time. Rust 1.100.1 took **70.36 ms** with
the matched checks and **68.80 ms** in its fastest configuration (checked
fat LTO). Both comparisons meet the registered faster criterion, with
ratios of 0.4435 and 0.4536. This result applies only to this prefix trie
workload and these builds. We did not measure hardware counters or proof time.

All six binaries matched the independent oracle on all three inputs.
Each ran twice for warm-up and 20 times in shuffled rounds on the full
input, pinned to one logical CPU. All 132 full-input runs matched. See
[raw samples and environment](preview4.json) and [runner](measure.py).
The registration describes the state before measurement.

To reproduce on Linux x86-64 with Rust on PATH and the extracted Preview 4
kit, run `python3 measure.py "$KIT" > rerun.json` from this directory with
at least four CPUs available. The runner sets affinity before parity and timing,
and sends build logs to stderr so stdout is the JSON report.

## Files

| Path | What it is |
|---|---|
| `PRE-REGISTRATION.md` | Human-readable frozen design: workload, inputs, parity gate, later measurement protocol, decision rule, failure policy. |
| `preregistration.json` | Machine-readable registration with pinned SHA-256 values for source, inputs, expected outputs, protocol and precedents. |
| `fixture/prefix_trie.rs` | Shared Rust/Rattle CPU fixture source, byte-identical to upstream `rattle/benchmarks/rust/programs/prefix_trie.rs` at commit `628a31c` (Apache-2.0). |
| `fixture/gen_fixture.py` | Deterministic input generator (upstream seed-27 recipe): `small` and `full` profiles. |
| `fixture/oracle.py` | Independent pure-Python reference for `<queries> <misses> <entry_sum>`. |
| `fixture/edges.in` | Curated parity edge corpus (duplicates, missing prefixes, empty query line, `z`). |
| `fixture/small.in` | 0.01-scale parity/smoke input (800 dictionary entries, 2,271 query lines). |
| `fixture/expected/` | Pinned expected stdout bytes for `edges.in` and `small.in`. |
| `parity.py` | Strict byte-for-byte parity harness and CLI. It checks the pinned fixture and source hashes, runs no clocks and records no timing fields. |
| `test_speed.py` | stdlib `unittest` checks for preregistration hashes, Preview 4 evidence, oracle, deterministic inputs and the parity harness with synthetic arms only. |
| `measure.py` | Linux CPU runner: builds the Rust and Rattle variants, checks parity, pins one CPU, records 2 warm-ups and 20 shuffled rounds. |
| `preview4.json` | Recorded Preview 4 environment, binary hashes, raw samples and summary. |

`fixture/prefix_trie.rs` is Apache-2.0, copyright 2026 Open Rattle
contributors; its header is retained.

## Check what runs without compilers

```sh
python3 -m unittest -v test_speed
```

This verifies the frozen hashes, regenerates the full input to check its
pinned digest and expected output, checks the oracle and strict byte
comparison, and tests the parity harness with synthetic commands. It does
not compile or time anything.

Generate the full primary input (not committed):

```sh
python3 fixture/gen_fixture.py --profile full --out /tmp/prefix_trie.in
# expected SHA-256:
# 69a03e6ea44f45d0768da973501936b1fb00d2f180bc752e1e91b724a159683f
```

## Parity against real builds

After a later lane builds the shared source with Rust and Rattle, run for
`fixture/edges.in`, `fixture/small.in`, and the generated full input:

```sh
python3 parity.py run --input fixture/small.in \
  --arm rattle-O3=/path/to/prefix_trie_rattle \
  --arm rust-release-v3-checked=/path/to/prefix_trie_rust
```

Each arm must exit 0 and match the oracle bytes pinned in
`preregistration.json`. Exit codes: 0 all pass, 1 mismatch/failure, 2 blocked
or not comparable (including no arms). A missing binary is blocked, never pass.
