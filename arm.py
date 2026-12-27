"""Cross-build Fire fixtures and compare QEMU with an optional USB Android device."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sys
import tempfile

from check import CASES, ROOT, check_lines, fire_rows, run


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def observe(execute):
    check_lines(execute("rows"))
    values = [execute("moving").strip() for _ in range(3)]
    return {"rows_passed": len(CASES), "moving": values,
            "status": "pass" if values == ["2"] * 3 else "mismatch"}


def device(adb, files):
    def shell(*args):
        return run(adb, "-d", "shell", *args)

    if shell("getprop", "ro.product.cpu.abi").strip() != "arm64-v8a":
        raise ValueError("Expected an ARM64 USB device")
    folder = shell("mktemp", "-d", "/data/local/tmp/language-lab.XXXXXXXX").strip()
    if not re.fullmatch(r"/data/local/tmp/language-lab\.[A-Za-z0-9]{8}", folder):
        raise ValueError("Unexpected device temporary directory")
    try:
        for file in files:
            local = run("wslpath", "-w", file).strip() if adb.endswith(".exe") else file
            remote = folder + "/" + file.name
            run(adb, "-d", "push", local, remote)
            if shell("sha256sum", remote).split()[0] != digest(file):
                raise ValueError("Transferred binary differs")
            shell("chmod", "700", remote)
        return observe(lambda name: shell("timeout", "10", folder + "/" + name))
    finally:
        shell("rm", "-f", folder + "/moving", folder + "/rows")
        shell("rmdir", folder)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("compiler", type=Path, help="Fire distribution directory")
    parser.add_argument("--adb", help="Run on the one authorized USB device as well")
    args = parser.parse_args()
    compiler = args.compiler.resolve(strict=True)
    report = {"firec_sha256": digest(compiler / ".fire-build/firec"),
              "zig": run("zig", "version").strip(),
              "qemu_version": run("qemu-aarch64-static", "--version").splitlines()[0]}
    with tempfile.TemporaryDirectory() as directory:
        root = Path(directory)
        (root / "rows.fire").write_text(fire_rows())
        (root / "moving.fire").write_bytes((ROOT / "moving.fire").read_bytes())
        files = [root / "rows", root / "moving"]
        for file in files:
            run(compiler / "fire", "build", file.with_suffix(".fire"),
                "--target", "linux-arm64", "-o", file)
        report["sha256"] = {file.name: digest(file) for file in files}
        report["qemu"] = observe(lambda name: run("qemu-aarch64-static", root / name))
        if args.adb:
            report["android"] = device(args.adb, files)
    print(json.dumps(report, indent=2))
    return int(any(report[k]["status"] != "pass" for k in ("qemu", "android") if k in report))


if __name__ == "__main__":
    sys.exit(main())
