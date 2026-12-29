# Cutlass-LLM on RTX 3090, December 28

The SM86 builds ran serially with llama-server paused, 0% utilization
and 22,237 MiB free at each start. A separate Python service remained
resident. For TileLang only, a scratch copy allowed that specific process
or none, required zero utilization, under 3,000 MiB used and at least
20,000 MiB free. The two changed lines only affect the admission check.
The original [preflight](preflight-1228.md) required an empty GPU.

## Residual addition and weighted RMSNorm

Width 4096, FP32. The input and residual are added before normalization.
Each shape used one selection seed and two new holdout seeds. Selection
included the separate CUDA plan 7, fused plans 8?10 and three TileLang
thread counts. For each holdout the fastest fused CUDA plan bracketed
four measurements of the selected TileLang kernel. Each arm uses the
median of nine resident CUDA-event samples after four warmup batches.
Reported gains are median changes in rows/s relative to adjacent controls.

| Rows | TileLang threads | CUDA plan | Holdout 1 | Holdout 2 |
| ---: | ---: | ---: | ---: | ---: |
| 64 | 512 | 10 | +1.66% | +1.63% |
| 4096 | 256 | 8 | -0.18% | -0.18% |

All outputs passed the NumPy tolerance (absolute 2e-6 plus relative 2e-5).
Adjacent control drift stayed below 0.04%, within the 5% limit. Neither
shape matched the fastest fused CUDA output byte for byte on the holdouts.
Both failed the promotion gate. Keep the existing CUDA implementation.

## Cached Q8 decode

The automatic llama restart interrupted the initial screen after 14
processes. The memory guard aborted it. The retry started from scratch
with the restart timer paused. Only the complete retry is included.

Each backend screened 36 configurations with five batches of 50
launches. Validation used eight alternating rounds of ten batches of
1,000 launches for each arm. All 136 process outputs matched the NumPy
reference within tolerance and were byte-identical across processes.
The raw files record per-process timing summaries, not individual batches.

| Configuration | CUDA median ?s | Mojo median ?s |
| --- | ---: | ---: |
| Original CUDA and initial Mojo port | 4.8395 | 4.6882 |
| CUDA selection r1w4l1d1 | 4.5095 | 4.5572 |
| Mojo selection r1w8l1d1 | 5.0910 | 4.5198 |
| Previous 5090 Mojo selection r2w1l0d2 | 4.6990 | 4.6912 |

Comparing independently selected configurations, Mojo took 0.23% longer.
Treat this as a near tie on one cached fixture. No model serving was
benchmarked. The separate activation and scale arrays still require
integration with the inference engine's packed activation layout.

The TileLang JSON and Q8 summaries are from the complete runs. Q8 output
names identify binary artifacts retained on the rig. Input identifiers
and checksums below describe this run only.

| Artifact | SHA-256 |
| --- | --- |
| TileLang admission-adjusted harness | 11b98081385e45aaf7ac94e2666ff14c1f265f45e41c599ce1ff07ba5fa13cd8 |
| TileLang and CUDA shared library | 1b21b8bec60340eaf69c35d3f5c341a78548daecc4923b16dbbfcc0a054249c1 |
| Cached Q8 harness | 3c6e8faa65702be712fd0d079a95f64707868020d9876d35338df809f09cebc1 |
| CUDA Q8 | 1d561e5dfba1b88f01eabb9d765b7eea04bcece43178bcc1850cd067280f05bc |
| Mojo Q8 | 56cccb2869b19137adfd9f60a7f454df256865f57af396b143d5b01007552a52 |
