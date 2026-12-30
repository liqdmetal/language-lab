# Rattle speed lane: `prefix_trie` (issue #457)

Status: **pre-measurement only**. No `rustc`, `cargo`, `cargo-rattle` or
Rattle invocation happened here. No GPU was used. No timing data exists.

This directory holds a frozen pre-measurement registration for one real
workload from Rattle issue #457, a shared Rust/Rattle CPU fixture, an
independent Python oracle, and strict parity tests.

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
| `parity.py` | Strict byte-for-byte parity harness and CLI. It runs no clocks and records no timing fields. |
| `test_speed.py` | stdlib `unittest` checks for preregistration hashes, oracle, deterministic inputs and the parity harness with synthetic arms only. |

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

## Parity against real builds (not run in this lane)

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

## Blockers

`rustc`, `cargo`, `cargo-rattle` and the Rattle package are absent from `PATH`
here, and local builds are forbidden for this lane. Real parity against
compiled binaries and all timing remain blocked for a measurement-capable
Linux x86-64 lane. No speed verdict exists.
