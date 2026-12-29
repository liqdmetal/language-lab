# RTX 3090 preflight, December 28 at 22:22 Mountain

Both SM86 packages passed manifest verification. No duplicate benchmark
was running. The two existing TileLang JSON records were deliberate
hidden-device refusal checks. Neither contains timing samples.

Two readings under the lease showed 0% utilization and 357 MiB free.
The resident llama server held 21,876 MiB and the Python service held
1,876 MiB. Neither benchmark launched. The lease was released with both
services unchanged.

| Benchmark | Required preflight | Entry point SHA-256 |
| --- | --- | --- |
| TileLang fused RMSNorm | At least 24,000 MiB free, under 1,024 MiB used, no compute processes, utilization at most 5% | 2de296e01c460f0988a565e2306dd9349a4042650a418a93d88f7a03ecf24834 |
| Mojo and CUDA cached Q8 | At least 1,300 MiB free and 0% utilization | 3c6e8faa65702be712fd0d079a95f64707868020d9876d35338df809f09cebc1 |

These are harness admission limits. Actual GPU memory use, numerical
agreement, control stability and performance remain unmeasured.
