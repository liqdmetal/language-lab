# Language Lab

Offline CPU checks for compiler behavior across targets. This is a correctness
suite, not a speed comparison. It never contacts a spreadsheet service.

## Fire regression

[Issue 192](https://github.com/justrach/firelang/issues/192) reports an incorrect
optimization for a loop whose limit changes. [moving.fire](moving.fire) reduces
the observation to the position alone. Two zero bits increment a 64-bit limit
from 2^64 − 2 to zero. Position 2 now exceeds it and scanning must stop.

Each target was compiled once per run. Each executable was run three times.

| Fire build | Linux x64 | Linux x64-v3 | Windows x64 |
|---|---|---|---|
| [0.0.3.13](release.json) | 2, 2, 2 | 7, 7, 7 | 2, 2, 2 |
| [153575cb](fixed.json) | 2, 2, 2 | 2, 2, 2 | untested |

The two builds print the same version. The JSON records the Linux compiler
binary SHA-256 to distinguish them. Windows was tested separately on build
19045 with Zig 0.15.2, using `fire.cmd build moving.fire -o moving.exe`.
The original issue's larger example prints 6007 on the affected target.

## Shared workload

Validate nonempty one-based spreadsheet row spans within 1,048,576 rows.
The domain is unsigned 32-bit inputs. Reject zero, rows beyond the end and
spans extending past the end. [check.py](check.py) compares the Cartesian
product of ten boundary values against Python integer arithmetic. It also
rejects truncated, extra or malformed output. This is a sample, not exhaustive.

All six configurations passed the same 100 inputs. Fire ran on two Linux
targets. Quod proved its contract before generating Python. Intent emitted
Rust compiled by rustc 1.100.1. Blood ran generated assertions. Zero traced
a C fixture compiled to WebAssembly by Clang 18 with wasm-ld. The Zero row
measures its interpreter, not a native Zero implementation.

## Reproduce on Linux x86-64 with x86-64-v3 support

Use trusted tools. Python 3.10+, taskset, Rust, Clang, wasm-ld and a C
toolchain are required. No GPU or Python packages are needed. Set LAB_TOOLS
(default ~/language-lab-tools) to a directory containing these unpacked releases.

- [Fire 0.0.3.13](https://github.com/justrach/firelang/releases/tag/v0.0.3.13) in fire-release with the driver and hidden .fire-build directory.
- [Quod 1.10.0](https://github.com/quod-lang/quodlang/releases/tag/v1.10.0) in quod-1.10.0-linux-x64.
- [Intent 0.4.0](https://github.com/lhaig/intent/releases/tag/v0.4.0) in intentc-v0.4.0-linux-amd64.
- [Zero 0.18.2](https://github.com/vercel-labs/zerolang/releases/tag/v0.18.2) as executable zero-linux-x64.
- Set BLOOD_DIR to the directory containing [Blood 0.0.24](https://github.com/anomalyco/blood/releases/tag/v0.0.24) (default ~/blood-probe/v24).

Verify downloaded assets against [SHA256SUMS](SHA256SUMS) before extracting.
For the comparison checkout [153575cb](https://github.com/justrach/firelang/commit/153575cb2055e7361280a19883b7f8ee978cf37f)
into fire-fix. From that directory run
`LIBRARY_PATH=../fire-release/.fire-build LD_LIBRARY_PATH=../fire-release/.fire-build sh bootstrap/build.sh --seed`.
The local build produced identical stage 2 and stage 3 compiler objects.

```sh
python3 -m unittest
sh local.sh fire fire-v3 quod intent blood zero
sh local.sh moving             # exit 1 on the affected release
FIRE_BUILD=fix sh local.sh     # all checks should pass
```

Set LAB_CPUS to an available CPU list if 0-3 is unavailable. Exit 0 means
all requested checks passed. Exit 1 identifies a moving-limit mismatch.
Exit 2 indicates another failed check, missing dependency or runner error.
Use the recorded results as evidence for these specific builds only.
