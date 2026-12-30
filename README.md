# Language Lab

Language Lab checks how compilers handle the same boundary cases across languages
and hardware. The spreadsheet check asks whether a range fits in 1,048,576 rows
without overflowing the arithmetic used to validate it.

## Start here

| Goal | Run or read |
|---|---|
| Check the Python runner without installing compilers | `python3 -m unittest test_check` |
| Prove the range rule and replay 100 cases three times | [Rattle Preview 4](rattle/README.md) |
| Reproduce a compiler regression | [Fire example](moving.fire) and [ARM64 instructions](ARM64.md) |
| Compare local spreadsheet assistants | [Read-only pilot](sheet/README.md) and [Workbook Assistant](excel/README.md) |
| Check and replay model-generated actions | [Micro-model pipeline](micro/README.md) |
| Inspect signed inputs and browser experiments | [Agent language study](RESEARCH.md) |

## Results

**Rattle Preview 4** proved the range rule for two unsigned 32-bit inputs. A
separate debug build matched the Python oracle in all 300 comparisons.
Changing one inclusive bound to a strict one made the proof fail on the last row.

**Fire 0.0.3.13** returned 8 instead of 2 on a Pixel 9 Pro. The
upstream fix and a later source build both returned 2. All three passed
100 spreadsheet range checks on that phone.

## Fire regression

[Issue 192](https://github.com/justrach/firelang/issues/192) reports an incorrect
optimization for a loop whose limit changes. [moving.fire](moving.fire) reduces
the observation to the position alone. Two zero bits increment a 64-bit limit
from 2^64 − 2 to zero. Position 2 now exceeds it and scanning must stop.

Each cell shows the result of three runs of one executable. All three agreed.
Click a build for its Linux x64 results or a number for its ARM64 report.

| Fire build | Linux x64 | Linux x64-v3 | Windows x64 | QEMU ARM64 | Pixel 9 Pro |
|---|---:|---:|---:|---:|---:|
| [0.0.3.13](release.json) | 2 | **7** | 2 | [**8**](arm-release.json) | [**8**](arm-release.json) |
| [153575cb](fixed.json) | 2 | 2 | untested | [2](arm-fix.json) | [2](arm-fix.json) |
| [6a7f3d7a](current.json) | 2 | 2 | untested | [2](arm-current.json) | [2](arm-current.json) |

The release and first fix print the same version. The JSON reports include
compiler hashes. Windows was tested on build 19045 with Zig 0.15.2 using
`fire.cmd build moving.fire -o moving.exe`. The larger example from the issue
encodes more state. Its results are listed [separately](ARM64.md).

To report a difference, include the exact compiler revision or archive digest,
target, build flags, minimal input, expected answer and actual output.
Leave out device identifiers, private data and credentials.

## Shared workload

Validate nonempty one-based spreadsheet row spans within 1,048,576 rows.
The domain is unsigned 32-bit inputs. Reject zero, rows beyond the end and
spans extending past the end. [check.py](check.py) compares the Cartesian
product of ten boundary values against Python integer arithmetic. It also
rejects truncated, extra or malformed output. This is a sample, not exhaustive.

The release and fix reports cover six configurations, each with the same 100 inputs.
The later snapshot covers only Fire on x64 and x64-v3. Quod proved its contract before generating Python. Intent emitted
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
Repeat that bootstrap in fire-current at [6a7f3d7a](https://github.com/justrach/firelang/commit/6a7f3d7a2518d86ef79fa314234235a4e1ca3690).
Keep fire-release installed for the shared Z3 library. Windows results were
checked manually, outside the JSON runner.

```sh
python3 -m unittest
sh local.sh fire fire-v3 quod intent blood zero
sh local.sh moving             # exit 1 on the affected release
FIRE_BUILD=fix sh local.sh     # all checks should pass
FIRE_BUILD=current sh local.sh fire fire-v3 moving
```

Set LAB_CPUS to an available CPU list if 0-3 is unavailable. Exit 0 means
all requested checks passed. Exit 1 identifies a moving-limit mismatch.
Exit 2 indicates another failed check, missing dependency or runner error.
Use the recorded results as evidence for these specific builds only.
