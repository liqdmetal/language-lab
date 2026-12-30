# Pre-measurement registration: `prefix_trie` (Rattle #457)

- Task: `rattle-lab-457`, Freebuff lane
- Issue: [rattle-foundation/rattle#457](https://github.com/rattle-foundation/rattle/issues/457)
- Status: **frozen before measurement**
- Frozen at: `2026-12-30T04:14:00Z`
- Measured: **no**. Local builds: **no**. Timing data collected: **none**.
- Machine-readable registration: [`preregistration.json`](preregistration.json)

This design was written before any build or timed run in this lane. No GPU,
no local compiler invocation, no external post and no push happened. After the
first timed run, any change to this design is a deviation and must be listed
with its time and reason; it cannot be used for the primary verdict.

## Workload from the list

`prefix_trie` is item 22 in the list of 22 additions in issue comment 1
(the issue's list of 30 with the original 8). It is a real editor workload:
allocate trie nodes for a dictionary and answer prefixes as a user types. It
also covers the "many small allocations" requirement in the issue. It was not
one of the four programs the proposer privately timed before public
registration.

One `.rs` source file is shared by both compilers, as in upstream
`rattle/benchmarks/rust`:

- source: `fixture/prefix_trie.rs`
- SHA-256: `437219799c4dd455a485788f552224b6588be8cba41405bdb70fb2b82bd09f6b`
- upstream: `rattle/benchmarks/rust/programs/prefix_trie.rs` at commit
  `628a31c34284d87a13c73ff81171a1cf299745f5` (2026-12-30T04:01:01Z)
- license: Apache-2.0, copyright and SPDX header retained
- the local file is byte-identical to the upstream source at that commit

## Input contract

The input is ASCII with LF line endings: dictionary entries one per line, a
blank line, then one query prefix per line. The generator copies the upstream
`gen.py` recipe (seed 27) at fixed scales. `fixture/gen_fixture.py --profile
full` reproduces the upstream 1.0-scale input.

| Profile | Role | Scale | Dictionary | Query lines | Bytes | Input SHA-256 | Expected output | Expected SHA-256 |
|---|---|---:|---:|---:|---:|---|---|---|
| `full` | primary timed workload | 1.0 | 80,000 | 224,911 | 1,904,181 | `69a03e6ea44f45d0768da973501936b1fb00d2f180bc752e1e91b724a159683f` | `224911 6000 100207506\n` | `48c5fa2f9da02fda49ff6244def50fe206f799262d2a9263e03b4a4c8c75311e` |
| `small` | pre-timing parity / smoke | 0.01 | 800 | 2,271 | 19,273 | `8af997fce6b65caf61825157d18be99b2182e4350851199246c836cef5097022` | `2271 60 12326\n` | `b71bd4f757360d96a3ebcdf784db3de02c956ecd37ae15d6108d140fd3754bd1` |
| `edges` | hand-curated parity edges | n/a | 9 | 14 | n/a | `ef68810491e8b6ea809d7f5ca5fb6747a2d00c62633f95e0f8be283fdd6fb325` | `14 5 21\n` | `5be4582a3e34694b7bddfe5f226785d9f0ccefee8c4d441cf8f3fb1bf46c7173` |

The `full` input is not committed. Generate it on demand and check its SHA-256
before use; refuse to compare if it differs. `small` and `edges` are committed
with their expected outputs under `fixture/expected/`. `edges.in` covers
duplicate dictionary entries, shared prefixes, missing prefixes, over-long
missing prefixes, letter `z` at slot 25, and an empty query line (a miss,
matching Rust `str::lines()`).

## Output contract and independent oracle

For each query line, count it. If its prefix exists in the trie, add the
number of dictionary entries that have that prefix (duplicate entries count
once per entry). Otherwise add one miss. Output exactly one ASCII line:

```
<query_count> <miss_count> <matched_entry_sum>\n
```

`fixture/oracle.py` is an independent pure-Python reference for this
contract. It is never compiled and never timed. It rejects non-ASCII input,
CR characters, a missing separator, and letters outside `a`-`z`.

## Parity gate

- Before timing, every build variant must exit 0 and print the exact oracle
  bytes for `edges`, `small`, and `full`.
- Every warm-up and every timed run must also exit 0 and print those exact
  bytes. Comparisons are byte-for-byte against the oracle, never against the
  first build.
- Any mismatch aborts timing for this workload and is reported as a parity
  failure with first differing byte, output digest, expected digest and exit
  status. It is not a latency outlier.
- Missing binaries/tools or zero arms are **blocked**, never pass and never
  zero.
- Changed input, fixture source, oracle output, build artifact digest,
  compiler fingerprint or protocol settings are **not comparable**; refuse.

## Measurement plan for the later lane (not run here)

- Platform: one Linux x86-64 host with at least 4 CPUs, one command at a time,
  pinned to the first allowed CPU with `taskset`, matching upstream
  `bench.py`. Record CPU model, kernel, load average, cgroup limits, Python
  version, `rustc -vV`, `cargo -V`, Rattle package version and binary SHA-256.
- Primary run variants: `rust-release`, `rust-release-v3`,
  `rust-release-v3-checked` (`-C target-cpu=x86-64-v3 -C overflow-checks=on
  -C panic=abort`, the same work as Rattle's Rust dialect), `rust-release-fat`,
  `rust-release-fat-checked` (fat LTO, one codegen unit), and `rattle-O3`
  (`rattle build -O3 --unproved` with the shared source). `rattle-dev` is
  debug-table only and not part of the primary verdict.
- Protocol: 2 warm-up runs per variant, then 20 measured rounds. All variants
  are shuffled inside each round with `random.Random(20261223)` as upstream
  does. Record wall seconds and child CPU seconds (user + system from
  `wait4`), exit status, and exact output parity for every run. No concurrent
  benchmark load.
- Primary metric: median wall seconds per run on `full`. Secondary: median CPU
  seconds, return status, parity.
- Comparators: `rust-release-v3-checked` ("same work") and the fastest of the
  five Rust release builds (named in the report). Report both separately; if
  they disagree, say so and do not choose the favourable one.

### Decision rule (fixed now, before data)

```
ratio       = median_wall(rattle-O3) / median_wall(rust_comparator)
spread_arm  = max(q3 - median, median - q1) / median   (per arm, n = 20)
threshold   = max(0.10, spread(rattle-O3), spread(rust_comparator))

noticeably slower  if ratio > 1 + threshold
noticeably faster  if ratio < 1 - threshold
level              otherwise
```

This mirrors issue #457's >10% rule and upstream `report.py`'s spread rule.
Keep every row, including slower rows and failures. Do not trim outliers or
drop rounds. Report `n` per arm and every raw sample.

## Mapping to local measurement precedents

- **Language Lab** (`check.py`, `parity.py`, `rattle/rows`): strict output
  checks, exit codes 0 pass / 1 mismatch / 2 error or blocked, toolchain and
  driver digests recorded, fixture kept under `rattle/speed` only.
- **Fullbore model-replay** (`fullbore_model_replay.py`): hash-pinned corpus;
  refuse mismatched corpus/fingerprints; missing measurement is "not measured",
  never zero; a comparison of nothing is not a pass; publish denominators
  (`n`) beside medians; do not compare across different corpora. The LLM
  generation targets and soak loop are not used.
- **cutlass-probe `paired_rates`** (`paired_rates.py`, `docs/PAIRED-RATES.md`,
  `trial_capture.py`): alternating paired runs, retain samples when control
  drift exceeds 5% and flag unstable blocks, recompute from raw samples, no
  ranking across workloads. It requires GPU fields (`sm_clock_mhz`,
  `power_draw_w`, a stock reference) and GPU capture, so it is **not run** on
  this CPU fixture and no GPU telemetry is fabricated. Optional exchange
  records may use the device-neutral `PAIR-SCHEMA.md` v1 fixed-work pairs:
  same input/work SHA and `work_count`, baseline/candidate artifact SHA-256,
  `elapsed_ns`, `profile`, `work_unit="input_bytes"`, settings digest, CPU
  model/kernel labels, declared order; descriptive only.
- **Cutlass-LLM review** (`review.py`, `benchmark.py`, `history.py`): output
  parity checked before timing and after every timed run; warm-up before
  windows; balanced/reversed order; 5% adjacent baseline drift flags unstable
  attempts and keeps them visible; no pooling of unstable attempts; state
  which time metric is used. GPU lease, CUDA streams, kernels and model
  settings are not used; the 1% selection gate is not reused.

## Failure and missing-data policy

- Build failure, refused proof, missing compiler or missing Rattle package:
  record build/tool failure; this workload has no run-time verdict; never
  pass or zero.
- Non-zero exit, crash or timeout: record failure with exit status; not a
  latency sample; report sample count.
- Any parity mismatch: abort timing and report the parity failure.
- Hash/fingerprint mismatch: refuse as not comparable.
- No deletion of slower rows, failed arms, or outliers; no post-hoc threshold
  changes in the primary analysis.

## Known blockers (this lane)

- `rustc`, `cargo`, `cargo-rattle` and the Rattle package are not on `PATH`
  here, and local builds are forbidden, so the shared fixture was **not**
  compiled or executed against real binaries.
- Real Rust/Rattle parity on `edges`/`small`/`full` and all timing remain for
  a measurement-capable Linux x86-64 lane with the pinned Rattle toolchain and
  Rust stable.
- No speed verdict exists yet. This lane delivers the frozen design, shared
  fixture, independent oracle and strict parity harness.
