# Where to test cuTile, TileLang and Mojo

2026-12-28 · Research plan for the 5090. No application speedup has been measured.

## Start with Cutlass-LLM (210da82)

1. **Mojo Q8 decode.** In the [first run](results-5090/README.md), the small
   MoE case took 7.1924 µs in Mojo and 8.3930 µs in the original CUDA
   implementation. The dense case changed winner with matched tuning.
   Give both implementations the same tuning budget on MoE and cached
   decode. Run the same configurations on both, then compare each one's
   best on fresh inputs. Include the two largest cases as regression checks.
   Preserve the independent NumPy check and byte equality between ports.
   Before integrating, match the model's actual quantization block format,
   scale layout and expert routing. A Q8 label alone cannot establish that.
2. **TileLang fused residual plus weighted RMSNorm.** Match the existing
   4096 by 4096 FP32 contract, returning only normalized output. Keep the
   row sum of squares in FP32. Tune rows per block, threads and vector
   width against the best resident fused CUDA plan. Check register spills
   and global traffic. Repeat with thin batches as a separate workload.
   Retain the existing reference and GPU equality gates. A different
   reduction order can change rounding and disqualify a fast candidate.
3. **cuTile projection.** Keep the thin 64 by 12288 by 4096 case as a
   diagnostic. Tune it separately from square GEMM. Test a fused epilogue
   only where the target model actually has that adjacent operation.
   For SwiGLU, compare against the existing resident fused CUDA kernel and
   count both gate and up inputs. Verify on representative floating-point
   inputs in addition to the small exact-integer fixture.

The existing model benchmark runs an unchanged inference engine. Verify
the new kernel launches in a trace before attributing serving changes to it.
With fixed weights, prompts and concurrency, measure prompt tokens/s, decode
tokens/s, p95 time to first token and energy per generated token separately.

## Use cutlass-probe (584b28d) to measure all three

Add NVTX ranges for compilation, warmup, input transfer, resident compute
and output transfer in the benchmark wrappers. Keep the compiler and
autotuner out of steady-state timing. Record cold start separately.
Use Nsight Systems for a diagnostic run, then time unprofiled runs.
The current nsys_sqlite reader handles kernels, copies and memsets.
Inspect NVTX in the timeline until explicit range correlation is added.

Feed trial_capture and paired_rates one workload and unit at a time.
Bracket each candidate with the same control, reject over 5% control
drift, and repeat on fresh seeds. Preserve per-arm clocks, watts, wall
rate, CUDA event time and work per joule. A faster wall result with flat
GPU time suggests checking host setup and copies first. Gleam could
supervise independent replay jobs in shadow mode and flag missing results.
Keep it outside the timed path.

## Bound the cutlass_miner experiment (6d65b21f)

The SM120 Pearl kernel uses signed INT8 inputs and INT32 accumulators.
The FP16 measurements cannot predict this workload. Start with an offline
cuTile integer matrix reference at the bench2 shape (4096 by 4096 by
2048). Use TileLang to test a few operand layouts and staging depths
under the same memory budget. Compare exact integer outputs to a matching
CUDA matrix-only control. Measure staging copies separately, especially
the pitched B gather in the prepared-grid path.

The shipping kernel also produces a layout-dependent transcript. A matrix
match alone cannot qualify a replacement. Require identical transcripts
and result indices, independent proof verification, and unchanged accounting
and job attribution on saved fixtures. Keep live operation unchanged.
Any separate live qualification would need matched accepted on-time work
per joule and stale/reject counts under the existing qualification procedure.

## Implementation references

- NVIDIA documents [integer MMA types](https://docs.nvidia.com/cuda/cutile-python/generated/cuda.tile.mma.html)
  and [occupancy and memory hints](https://docs.nvidia.com/cuda/cutile-python/performance.html).
- TileLang documents [reductions](https://www.tilelang.com/autoapi/tilelang/language/reduce_op/index.html)
  and [autotuning with reference validation](https://www.tilelang.com/programming_guides/autotuning.html).
  The rig's 0.1.12 source includes reduce_sum and autotune. Check arguments
  locally because the published guides describe newer releases.
- Modular's [fused normalization example](https://docs.modular.com/api/mojo/nn/attention/gpu/mla_graph/fused_rope_rmsnorm_kernel/)
  illustrates Mojo fusion with a different operator contract.
- NVIDIA's [NVTX guide](https://docs.nvidia.com/nvtx/) covers Python ranges
  and their use in Nsight Systems and Compute.
