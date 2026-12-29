# RTX 3090 round two, December 28

The [first round](../README.md) supplied the controls. Both lanes ran
serially with llama paused, the separate Python service resident and
22,237 MiB free. TileLang refused an initial 7% utilization sample and
ran after Mojo at zero utilization. No thresholds were relaxed.

## Cached Q8

The specialized 2048-square Mojo kernel u4w2l0s1 won a two-pass screen
of 16 variants in opposite orders. Validation balanced arm order over
12 rounds. Each process used 10 batches of 1,000 launches. Medians of
the process medians were 4.2445 microseconds for the new kernel, 4.4990
for CUDA r1w4l1d1 and 4.5158 for Mojo r1w8l1d1. Latency fell 5.66% and
6.01% respectively. The new kernel won every round against both controls.

All 32 screen and 36 validation outputs passed NumPy checks and shared
the prior output SHA-256. The JSONL files contain per-process summaries.
Output filenames identify artifacts kept on the rig. The cached fixture
does not exercise the serving engine or its packed activation layout.

## Residual addition and weighted RMSNorm

Five new TileLang configurations were screened against CUDA plans 7?10
and the previous TileLang winner for each row count. Width was 4096.
Selection favored a byte match with the fastest fused CUDA control first.
Both selected kernels matched that control exactly at selection and on
two independent holdout seeds. All numerical checks passed. Maximum
adjacent control drift was under 0.17%, within the 5% limit.

| Rows | New kernel | Holdout throughput vs CUDA | vs previous TileLang |
| ---: | --- | --- | --- |
| 64 | ordered512 | +1.51%, +1.60% vs plan 10 | -0.16%, -0.17% |
| 4096 | early128 | -0.29%, -0.28% vs plan 8 | -0.11%, -0.12% |

Each percentage is a median of four comparisons with adjacent controls.
Only 64 rows passed the speed and correctness gates. The accuracy fix
cost a small amount of throughput versus the earlier TileLang kernels.
Keep the full CUDA path available. No production backend was changed.

## Manifest SHA-256

- Mojo 0f4065ec1ae918adda4f8c77bf782aa18654be2e0c8a2efdc88198a520ce7a81
- TileLang dae625ce70ed8c330aa8b10e5c93474e4c1aaaa68c45db2412b8c75f7a2346a2
