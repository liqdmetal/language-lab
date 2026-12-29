# RTX 5090 benchmark record, 2026-12-28

All three Freebuff assignments supplied files. Codex ran them serially under
one lease. The GPU was idle at preflight with 10,414 MiB free and a resident
model. Timings are kernel microseconds, excluding compilation and model serving.

## FP16 GEMM

Freebuff cuTile 1.8.1 and TileLang 0.1.12 ran separately against torch
2.14.0+cu130, 10 warmups and 9 alternating rounds of 50 calls. Each used
seed 41 with inputs in {-1,0,1}. All outputs exactly matched the FP32
PyTorch product rounded to FP16. Each JSON contains all timed samples.

| M x N x K | cuTile | Paired torch | TileLang | Paired torch |
|---|---:|---:|---:|---:|
| 2048 x 2048 x 2048 | 107.733 | 96.292 | 114.993 | 96.291 |
| 64 x 12288 x 4096 | 62.361 | 49.572 | 67.608 | 49.530 |

## Q8 decode

The supplied wrapper passes every variant to both programs. Its defaults
are incompatible because orig is CUDA-only and port is Mojo-only. For those
use the existing q8_pairs.sh runner with ./q8_cuda:orig ./q8_mojo:port.
The unmodified Freebuff wrapper ran the additional matched case with
CASES=big:100 IMPLS=r2w4l0d1. All runs used 8 alternating pairs and 10
batches per process. Numbers below are medians of per-process medians.

| Case | Launches per batch | CUDA | Mojo |
|---|---:|---:|---:|
| big | 100 | 10.9505 | 10.4140 |
| moe | 150 | 8.3930 | 7.1924 |
| cached | 1000 | 2.8390 | 2.5936 |
| huge | 60 | 128.0375 | 128.0420 |
| moehuge | 60 | 125.4665 | 125.5730 |
| big matched | 100 | 10.1385 | 10.4606 |

All six final CUDA/Mojo output pairs were byte-identical and passed the
independent NumPy reference. The matched pair reverses the large dense result.
The two largest tests are effectively tied. No end-to-end inference measured.
sources.sha256 lists remote inputs. The wrapper hash refers to the unmodified
Freebuff file. Raw timing lines and reference checks are in the text files.
