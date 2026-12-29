# Freebuff v3 on RTX 5090, December 28

The three script digests match Freebuff's readiness reports. The scripts
ran serially with 10,414 MiB free and 0% utilization before each lane.
The first two columns of preflight.txt identify lane and free MiB, the
third records utilization. See the [first run](../README.md) for context.
These are steady-state kernel measurements. No serving or mining code changed.

## FP16 GEMM

Median microseconds per launch, lower is better. Each original is the
64 x 64 x 32 configuration measured again in the same process.

| Implementation | M x N x K | Original | Selected | PyTorch | Selected faster than PyTorch |
| --- | --- | ---: | ---: | ---: | ---: |
| cuTile | 2048 x 2048 x 2048 | 107.153 | 95.199 | 96.273 | 9/9 rounds |
| cuTile | 64 x 12288 x 4096 | 64.045 | 52.195 | 49.601 | 0/9 rounds |
| TileLang | 2048 x 2048 x 2048 | 114.933 | 96.520 | 96.302 | 1/9 rounds |
| TileLang | 64 x 12288 x 4096 | 67.345 | 49.053 | 49.069 | 5/9 rounds |

Each selected configuration beat its original in all nine rounds. The
thin TileLang difference against PyTorch is negligible. The modest cuTile
square lead needs replication on fresh inputs and separate runs.

cuTile 1.8.1 uses corrected tile indices. TileLang 0.1.12 targets sm_120a.
Both used torch 2.14.0+cu130, seed 41, and values in {-1,0,1}. Original
and selected outputs matched FP32 products rounded to FP16 exactly.
The screen used five rounds of 20 launches. Validation used the same
inputs, 10 warmups and nine rotating rounds of 50 launches per arm.
The screen excluded the original from selection. cuTile accepted 18/18
square and 11/18 thin candidates. Seven did not divide the thin shape.
TileLang accepted 10/14 square and 7/14 thin candidates. Eight requested
too much shared memory and three produced a zero grid dimension. The JSON
files preserve validation samples and screen medians with errors reduced
to exception types.

## Q8 decode

The corrected wrapper links both phases to staged executables. Each
workload screens 36 Mojo variants once at five batches of 50 launches.
Validation rotates forward and reverse order over eight rounds of four
implementations with ten batches each. Per-batch launches are 100 for big,
150 for moe, 1000 for cached and 60 each for huge and moehuge. Table
entries are medians of the eight process medians in microseconds.
Matched CUDA uses the Mojo-selected configuration. CUDA did not receive
an independent tuning sweep. The port alias is r2w4l0d1.

| Case | Selected | CUDA original | Mojo port | Matched CUDA | Selected Mojo |
| --- | --- | ---: | ---: | ---: | ---: |
| big | r4w1l0d1 | 11.0400 | 10.5042 | 10.0510 | 10.1066 |
| moe | r2w1l0d1 | 8.4205 | 7.2472 | 7.1335 | 7.1821 |
| cached | r2w1l0d2 | 2.8430 | 2.5945 | 2.6080 | 2.4354 |
| huge | r1w4l0d2 | 128.0465 | 128.0658 | 128.9370 | 127.7826 |
| moehuge | r1w1l1d1 | 125.4685 | 125.5876 | 125.4525 | 125.0767 |

Cached decode was the clearest lead at 6.62% lower latency than matched
CUDA. All other matched differences were below 1%. Repeat cached decode
with an independent CUDA sweep before considering integration.

q8.csv records 180 screen and 160 validation process summaries. The
runner overwrites output files on each repetition. All 20 final files
passed the NumPy reference and all four files per case were identical.
checks.txt records reference results and a shared digest for each case.
