# Reproduce Fire on ARM64

We built static Linux ARM64 executables on Ubuntu 24.04 x86-64 under WSL,
then ran identical binaries under QEMU 8.2.2 and on a Pixel 9 Pro
(Android 17, arm64-v8a) via the ADB shell. This exercises the Linux target
on an Android kernel. It does not test an APK, the NDK or a mobile UI.

## Quick check

Use a trusted Fire installation, Zig 0.15.2 on PATH for cross-linking and
qemu-aarch64-static. The [release](https://github.com/justrach/firelang/releases/tag/v0.0.3.13)
returns 8 for this [reduced input](moving.fire). The expected answer is 2.

```sh
fire build moving.fire --target linux-arm64 -o moving
qemu-aarch64-static ./moving
```

## Full comparison

Use the tool layout in the [setup guide](README.md#reproduce-on-linux-x86-64-with-x86-64-v3-support).
The source builds use the same bootstrap procedure at
[153575cb](https://github.com/justrach/firelang/commit/153575cb2055e7361280a19883b7f8ee978cf37f)
and [6a7f3d7a](https://github.com/justrach/firelang/commit/6a7f3d7a2518d86ef79fa314234235a4e1ca3690).
The latter is the fixed snapshot named fire-current in these commands.

```sh
tools="${LAB_TOOLS:-$HOME/language-lab-tools}"
export LD_LIBRARY_PATH="$tools/fire-release/.fire-build${LD_LIBRARY_PATH:+:$LD_LIBRARY_PATH}"
python3 arm.py "$tools/fire-release"  # exit 1 for the regression
python3 arm.py "$tools/fire-fix"
python3 arm.py "$tools/fire-current"
```

To include a phone, connect one authorized USB ARM64 device and append
`--adb adb` to each command. For WSL with Windows platform-tools, pass
the WSL path to adb.exe. The runner copies only the two executables to
a fresh temporary directory, checks each SHA-256 on the device, then runs
100 range checks and three repeats of the moving-limit example. It removes
the two files and the temporary directory in a finally block. No root,
package installation or device settings changes are needed.

A mismatch exits 1. A build, transport or range failure aborts the run.
The reports contain tool and executable hashes, counts and outputs.
They do not contain device serial numbers.

## Original issue input

For [Fire #192](https://github.com/justrach/firelang/issues/192), save the
original code block as scan.fire with LF line endings and one final newline.
Its SHA-256 is `4cc98b1da539e221cfad86e693c51f5378b9ae3c190ab851774e762ac755d819`.
Replace moving.fire with that file in a disposable copy for this comparison.

| Original scan.fire | 0.0.3.13 | 153575cb |
|---|---:|---:|
| Windows x64 | 2 | untested |
| Linux x64 | 2 | untested |
| Linux x64-v3 | 6007 | untested |
| QEMU ARM64 | 6008 | 2 |
| Pixel 9 Pro | 6008 | 2 |

The original program combines the budget and position in its return value.
The reduced version returns only the position. Both should return 2.
