# Four languages on two rig CPUs

The fixtures adapt Nine commercial libraries b615a57 and Fullbore model replay.
They are standalone inner-loop comparisons, not full product tests.
No live captures, external requests or real customer data are used.

| Workload | CPU | Zig ms | Mojo ms | MoonBit ms | Gleam JS ms |
| --- | --- | ---: | ---: | ---: | ---: |
| NestForge | 9800X3D | 26.26 | 58.85 | 37.29 | 205.34 |
| NestForge | 5900X | 33.74 | 81.77 | 46.76 | 334.61 |
| MeterForge | 9800X3D | 92.19 | 122.50 | 68.28 | 290.46 |
| MeterForge | 5900X | 137.67 | 175.98 | 125.07 | 535.39 |
| Replay | 9800X3D | 49.05 | 48.75 | | |
| Replay | 5900X | 80.19 | 60.83 | | |

- NestForge maximizes count for 2 million rectangular jobs, rotation enabled, 2440 by 1220 sheet with 3 mm kerf. No trim, plan reconstruction or tie-breaking. Python enumerates the opposite orientation.
- MeterForge aggregates 40 million valid quarter-hour readings with gaps. The checksum sums total and idle Wh, peak and first peak time, and missing intervals. No invalid-input handling or overflow checks.
- Fullbore generates one million synthetic pairs of 64-token sequences. It aggregates first mismatch offsets and mismatch counts. Optimizers can simplify the synthetic generator. This does not measure actual capture I/O or model inference.

One warm-up then seven shuffled trials per implementation on logical CPU 4.
Median wall time includes process start, synthetic generation, computation and output.
The Python oracle uses periodicity and checks every aggregate. Matching checksums
do not guarantee per-record equality. Raw milliseconds, CPU load and artifact
hashes are in 5090.json and 3090.json. Both hosts used identical artifacts.
Gleam 1.19.2 targets JavaScript on Node 22.23.5. This says nothing about BEAM
actor throughput. A new Node process starts each trial, so JIT costs recur.

## Reproduce

Use a scratch directory on Linux x86-64-v3 with Zig 0.17.1, Mojo 1.3.0,
MoonBit 1.0.0-rc2 (moon 0.1.20261207), and the gleam binary in this directory.
Set MOJO to the compiler path. Run bash build.sh, copy Node into bin/node,
then run LD_LIBRARY_PATH=bin taskset -c 4 python3 measure.py.
Transfer bin, prelude.mjs and measure.py together for a second host.
The runner writes result.json. Keep toolchains and binaries out of git.

## GPU work

gpu.py is a separate, lease-only experiment for cuTile and TileLang.
It checks exact small-integer FP16 products against FP32 before timing.
The square case measures compute and the thin matrix models a batched projection.
Separately use mojo-model-kernels 3e15877 Q8_0 decode with its own CUDA
baseline and NumPy reference. These workloads cannot be ranked against each other.
GPU timings are pending.
