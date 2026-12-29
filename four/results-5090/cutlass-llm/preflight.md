# Cutlass-LLM preflight, December 28

The cached Q8 harness passed its CPU checks on the 5090 host with GPUs
hidden. The input manifest verified. All 40 archived cached outputs from
[round two](../round2/README.md) passed the NumPy check and were identical.
These checks use historical files. There are no new timing samples here.

| Item | SHA-256 |
| --- | --- |
| cached.py | b1fb450858d989c8a6028bd200155edaaa480f6d31d0f41214445af13508ebd8 |
| SHA256SUMS | 7404836c8182651530710853c8428d1b85e87ab187daee4e4156405ca1b92411 |
| Archived cached output | c1b33b17dfd06b9e38f9e10976feab73fd7c8ebe5e81499143b880c433e16fec |

The new screen selects CUDA and Mojo configurations independently.
Validation compares both winners and the prior configuration on both
backends, plus the original CUDA and Mojo port, in eight alternating rounds.
The standalone binaries summarize each process. The external llama-bench
path in model_bench.py does not invoke these binaries. No model throughput
claim follows from this test.

The Freebuff Mojo script prints historical constants. The TileLang script
normalizes a single NumPy vector before adding the residual, whereas the
project adds the residual first. Neither script runs the requested GPU
comparison. Both were excluded at this checkpoint.
