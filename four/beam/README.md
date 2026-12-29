# Gleam on BEAM

Gleam 1.19.2 with gleam_erlang 1.3.0 and gleam_stdlib 1.3.2 on Erlang/OTP
28.5.0.9 JIT. Both CentOS Stream 10 hosts ran identical BEAM files.
The comparison uses local typed subjects in Gleam and direct tagged Erlang
messages with the same wire format. The common Erlang driver handles setup,
synchronization, timekeeping and OTP supervision. No GPU was involved.

## Results

Median throughput in millions of checked request/reply pairs per second.
Each cell shows Gleam / Erlang. One outstanding request per client, no shared
worker, no network, no disk, no persistence. Scaling depends on workload.

| Rig CPU | Schedulers | 1 pair | 64 pairs | 1,024 pairs |
|---|---:|---:|---:|---:|
| 9800X3D | 1 | 1.96 / 1.92 | 2.09 / 2.06 | 1.75 / 1.79 |
| 9800X3D | 4 | 1.95 / 2.11 | 3.87 / 3.56 | 3.79 / 3.88 |
| 5900X | 1 | 1.68 / 1.71 | 1.70 / 1.76 | 1.44 / 1.50 |
| 5900X | 4 | 1.76 / 1.80 | 2.43 / 2.36 | 2.34 / 2.36 |

Four schedulers, microseconds. Each cell shows p50 / p95 / p99.

| CPU | Language | Single idle pair round trip | Kill to replacement reply |
|---|---|---:|---:|
| 9800X3D | Gleam | 0.511 / 0.761 / 1.162 | 3.176 / 4.970 / 7.083 |
| 9800X3D | Erlang | 0.501 / 0.712 / 1.002 | 3.045 / 4.558 / 6.653 |
| 5900X | Gleam | 0.640 / 0.850 / 2.020 | 4.020 / 5.870 / 8.600 |
| 5900X | Erlang | 0.610 / 0.860 / 1.910 | 3.990 / 6.040 / 8.850 |

At 1,024 pairs, four schedulers gave Gleam 2.16x and 1.63x the single
scheduler throughput respectively. The eight-round throughput ranges overlap
with Erlang on both machines. A small difference in medians does not establish
a winner. Test realistic payloads and shared queues before sizing a service.

For the previous numeric workloads, seven measured fresh VM launches after
one warm-up on CPU 4 produced the original checksums. Median milliseconds
including startup on 9800X3D / 5900X were 211.82 / 310.31 for NestForge
and 383.40 / 501.75 for MeterForge. These are separate from actor timings.

## Protocol and verification

- CPU affinity 4 or 2-5, one or four online schedulers. Shared hosts.
- One warm-up per implementation then eight timed rounds, alternating order.
  A barrier excludes worker creation. Timing includes start and done messages.
  One pair completes 100,000 transactions. Larger trials complete 262,144.
  Every response and each client's final sum are checked.
- Each round samples 5,000 single-pair round trips and 200 sequential forced
  terminations. OTP one_for_one restarts a stateless worker. The driver checks
  the new PID and the first response. Logging is suppressed. No state reload,
  requeue or fault under traffic is measured. Percentiles pool raw samples.
- A discarded pilot trapped normal exits, causing the driver to scan stale
  messages. Final runs disable exit trapping in the driver and assert empty
  mailboxes before latency and recovery sampling and at completion.
- Both machines warned about missing libtinfo symbol version metadata on the
  Ubuntu OTP distribution. The VM ran successfully and reported JIT enabled.

## Reproduce

On a Linux rig, place OTP at otp/ and Gleam at ../gleam. Keep the parent
bench.gleam beside that compiler. From this directory run

    PATH="$PWD/otp/bin:$PATH" bash build.sh
    python3 run.py
    python3 verify.py .

To reproduce across machines transfer ebin/ unchanged with run.py and verify.py.
The captured directories 5090 and 3090 each hold a summary and gzip JSON samples.
To recheck either run python3 verify.py 5090 or python3 verify.py 3090.
The actors key means Gleam and baseline means Erlang. Raw times are nanoseconds.
Summary throughput is round trips/s and percentile arrays are microseconds.
The OTP archive from builds.hex.pm/builds/otp/ubuntu-24.04/OTP-28.5.0.9.tar.gz
had SHA256 3ad819b0b70b89312b7a9420ed0f77448a1f5970a5fb577bd44321231496c15d.
