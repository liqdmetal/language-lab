"""Local Linux toolchain checks. Only run trusted compilers and source files."""
import argparse
import hashlib
import shutil
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

ROOT = Path(__file__).resolve().parent
LAST = 1048576
VALUES = (0, 1, 2, 3, 127, LAST // 2, LAST - 1, LAST, LAST + 1, 2**32 - 1)
CASES = [(a, b) for a in VALUES for b in VALUES]
EXPECTED = [int(a > 0 and b > 0 and a + b - 1 <= LAST) for a, b in CASES]


def run(*args):
    result = subprocess.run(args, text=True, capture_output=True, timeout=120,
                            env=dict(os.environ, BLOOD_JOBS="2", BLOOD_NO_VERDICT_CACHE="1"))
    if result.returncode:
        raise RuntimeError(f"{args[0]} exited {result.returncode}: " +
                           (result.stderr + result.stdout)[-800:])
    return result.stdout


def check_lines(output):
    lines = output.splitlines()
    if len(lines) != len(CASES):
        raise ValueError(f"got {len(lines)} rows, expected {len(CASES)}")
    for pair, line, want in zip(CASES, lines, EXPECTED):
        if line != str(want):
            raise ValueError(f"{pair}: expected {want}, got {line!r}")


def rattle_rows():
    """Prove the standalone package, then replay the shared cases in a debug build."""
    package = ROOT / "rattle" / "rows"
    for name in ("Rattle.json", "src/main.rt", "proofs/Lib.antt"):
        path = Path(name)
        path.parent.mkdir(exist_ok=True)
        shutil.copyfile(package / name, path)
    version = run("cargo-rattle", "--version").strip()
    run("cargo-rattle", "prove")
    run("./target/prove/bin/rows")

    source = Path("src/main.rt")
    prefix, marker, _ = source.read_text(encoding="utf-8").partition("fn main()")
    if not marker:
        raise ValueError("missing rows entry point")
    pairs = ",\n".join(f"        ({a}u32, {b}u32)" for a, b in CASES)
    driver = prefix + """#[partial]
#[unconfined]
fn main() {
    let cases = [
""" + pairs + """
    ];
    for pair in &cases {
        println!("{}", if valid(pair.0, pair.1) { 1u8 } else { 0u8 });
    }
}
"""
    source.write_text(driver, encoding="utf-8")
    run("cargo-rattle", "build")
    for repeat in range(1, 4):
        try:
            check_lines(run("./target/debug/rows"))
        except ValueError as exc:
            raise ValueError(f"replay {repeat}: {exc}") from exc
    return dict(status="pass", cases=len(CASES), repeats=3, toolchain=version,
                driver_sha256=hashlib.sha256(source.read_bytes()).hexdigest())


def fire_rows():
    source = (ROOT / "rows.fire").read_text()
    calls = [f'  print(f"{{valid({a}, {b})}}\\n")' for a, b in CASES]
    return (source + '\ndef main(): u64 uses [Io] := {\n'
            + ";\n".join(calls) + "\n}\n")


def sheet(target):
    if target.startswith("fire"):
        Path("rows.fire").write_text(fire_rows())
        flags = ["--target", "linux-x64-v3"] if target == "fire-v3" else []
        run("fire", "build", "rows.fire", *flags, "-o", "rows")
        check_lines(run("./rows"))
    elif target == "intent":
        calls = "".join(f"    print(valid({a}, {b}));\n" for a, b in CASES)
        Path("rows.intent").write_text((ROOT / "rows.intent").read_text() +
            "\nentry function main() returns Int {\n" + calls + "    return 0;\n}\n")
        run("intentc", "build", "--emit", "rows.intent")
        run("rustc", "rows.rs", "-o", "rows")
        check_lines(run("./rows"))
    elif target == "quod":
        Path("rows.quod").write_bytes((ROOT / "rows.quod").read_bytes())
        run("quod", "build", "rows.quod", "--output-file", "rows.py")
        Path("driver.py").write_text("from rows import valid\n" +
                                     f"for a, b in {CASES!r}: print(valid(a, b))\n")
        check_lines(run(sys.executable, "driver.py"))
    elif target == "blood":
        Path("package.blood").write_text('Package { name: "rows" }\n')
        tests = "".join(f'test "case {i}" {{ assert valid({a}, {b}) == {want} }}\n'
                        for i, ((a, b), want) in enumerate(zip(CASES, EXPECTED)))
        Path("rows.blood").write_text((ROOT / "rows.blood").read_text() + "\n" + tests)
        output = run("blood", "test", ".")
        if f"passed={len(CASES)}" not in output.split():
            raise ValueError(output[-300:])
    else:
        raise ValueError(target)
    return dict(status="pass", cases=len(CASES))


def zero():
    run("clang", "--target=wasm32", "-O2", "-nostdlib", "-Wl,--no-entry",
        "-Wl,--export=valid", ROOT / "rows.c", "-o", "rows.wasm")
    lines = []
    for a, b in CASES:
        data = json.loads(run("zero-linux-x64", "trace", "--wasm", "rows.wasm",
                              "--invoke", "valid", "--arg", f"i32:{a}", "--arg", f"i32:{b}", "--json"))
        if data.get("ok") is not True or data.get("status") != "returned":
            raise ValueError(f"Zero did not return for {a}, {b}")
        value, = data["values"]
        if value["type"] != "i32":
            raise ValueError(value)
        lines.append(value["dec"])
    check_lines("\n".join(lines))
    return dict(status="pass", cases=len(lines), backend="Zero WebAssembly trace")


def moving():
    # Two zero bits extend (2**64 - 2) twice to zero. Position 2 exceeds it.
    Path("moving.fire").write_bytes((ROOT / "moving.fire").read_bytes())
    results = {}
    for name, flags in (("baseline", []), ("v3", ["--target", "linux-x64-v3"])):
        run("fire", "build", "moving.fire", *flags, "-o", name)
        results[name] = [run("./" + name).strip() for _ in range(3)]
    passed = all(values == ["2"] * 3 for values in results.values())
    return dict(status="pass" if passed else "mismatch", expected="2", outputs=results)


def main():
    options = ["fire", "fire-v3", "quod", "intent", "blood", "zero", "moving"]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("targets", nargs="*", help=", ".join(options) + ", rattle (opt-in)")
    args = parser.parse_args()
    results = {}
    digest = None
    if set(args.targets or options) & {"fire", "fire-v3", "moving"}:
        driver = shutil.which("fire")
        if driver:
            binary = Path(driver).resolve().parent / ".fire-build" / "firec"
            if binary.is_file():
                digest = hashlib.sha256(binary.read_bytes()).hexdigest()
    home = Path.cwd()
    for target in args.targets or options:
        if target not in options and target != "rattle":
            parser.error(target)
        with tempfile.TemporaryDirectory() as tmp:
            os.chdir(tmp)
            try:
                if target == "rattle":
                    results[target] = rattle_rows()
                elif target == "moving":
                    results[target] = moving()
                elif target == "zero":
                    results[target] = zero()
                else:
                    results[target] = sheet(target)
            except (KeyError, TypeError, OSError, RuntimeError, ValueError, subprocess.TimeoutExpired) as exc:
                print(target, exc, file=sys.stderr)
                results[target] = dict(status="error")
            finally:
                os.chdir(home)
    print(json.dumps(dict(firec_sha256=digest, checks=results), indent=2))
    if any(row["status"] == "error" for row in results.values()):
        return 2
    return int(any(row["status"] != "pass" for row in results.values()))


if __name__ == "__main__":
    sys.exit(main())
