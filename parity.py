"""Offline comparison of signed row-span checks. Run with trusted local tools."""
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

from check import CASES, LAST, ROOT, run


def corpus():
    pairs = set(CASES)
    for first in (-2147483648, -1, 0, 1, 2, 3, 127, 65536, LAST // 2,
                  LAST - 1, LAST, LAST + 1, 2**31 - 1, 2**32 - 1):
        remaining = LAST + 1 - first
        for count in (-2147483648, -1, 0, 1, 2, remaining - 1, remaining,
                      remaining + 1, 2**31 - 1, 2**32 - 1):
            pairs.add((first, count))
    return sorted(pairs)


def compare(output, cases):
    lines = output.splitlines()
    if len(lines) != len(cases):
        raise ValueError(f"expected {len(cases)} lines, got {len(lines)}")
    for (start, count), value in zip(cases, lines):
        if value != str(int(start > 0 and count > 0 and start + count - 1 <= LAST)):
            raise ValueError(f"wrong output {value!r} at {(start, count)}")
    return len(lines)


def rust_calls(cases, name):
    return 'fn main() {\n' + ''.join(
        f'println!("{{}}", {name}({a}, {b}));\n' for a, b in cases) + '}\n'


def proof_control():
    # Work on temporary copies after executing the original implementations.
    statuses = {}
    for language in ("quod", "intent"):
        path = Path("rows." + language)
        original = path.read_text()
        if original.count("if count > ") != 1:
            raise ValueError("expected a single upper bound")
        for variant, source in (("original", original),
                                ("off_by_one", original.replace("if count > ", "if count >= "))):
            path.write_text(source)
            tool = ["quod", "check"] if language == "quod" else ["intentc", "verify"]
            result = subprocess.run([*tool, path], text=True, timeout=30, capture_output=True)
            diagnostic = result.stdout + result.stderr
            if result.returncode == 0:
                status = "verified"
            elif language == "quod" and "counterexample:" in diagnostic:
                status = "counterexample"
            elif language == "intent" and "2 unverified" in diagnostic:
                status = "unverified"
            else:
                raise RuntimeError(diagnostic[-500:])
            statuses[f"{language}_{variant}"] = status
            if language == "quod" and status == "counterexample":
                statuses["quod_witness"] = diagnostic.split("counterexample:", 1)[1].splitlines()[0].strip()
    return statuses


def probe(cases):
    results = {}
    for suffix in ("intent", "quod"):
        shutil.copyfile(ROOT / f"rows.{suffix}", f"rows.{suffix}")
    run("quod", "build", "rows.quod", "--output-file", "rows.py")
    Path("driver.py").write_text("from rows import valid\n" +
                                 f"for a,b in {cases!r}: print(valid(a,b))\n")
    results["quod-python"] = compare(run(sys.executable, "driver.py"), cases)
    run("quod", "build", "rows.quod", "--target", "rust", "--output-file", "rows.rs")
    Path("driver.rs").write_text("mod rows;\n" + rust_calls(cases, "rows::valid"))
    run("rustc", "--edition=2021", "driver.rs", "-o", "quod-rows")
    results["quod-rust"] = compare(run("./quod-rows"), cases)
    run("intentc", "build", "--emit", "rows.intent")
    with Path("rows.rs").open("a") as handle:
        handle.write("\n" + rust_calls(cases, "valid"))
    run("rustc", "rows.rs", "-o", "intent-rows")
    results["intent-rust"] = compare(run("./intent-rows"), cases)
    run("intentc", "build", "--target", "js", "--emit", "rows.intent")
    code = Path("rows.js").read_text() + "\n" + "".join(
        f"console.log(valid({a},{b}));\n" for a, b in cases)
    node = shutil.which("node") or shutil.which("node.exe")
    if not node:
        raise RuntimeError("Node.js required")
    js = subprocess.run([node, "-"], input=code, text=True, capture_output=True,
                        check=True, timeout=30)
    results["intent-js"] = compare(js.stdout, cases)
    Path("jac.toml").write_text('[project]\nname = "sheet"\nversion = "0.1.0"\n'
                                'entry-point = "main"\nkind = "cli"\n')
    source = (ROOT / "rows.jac").read_text()
    Path("main.jac").write_text(source + "\nwith entry {\n" + "".join(
        f"    print(valid({a},{b}));\n" for a, b in cases) + "}\n")
    results["jac-source"] = compare(run("jac", "run", "main.jac"), cases)
    run("jac", "build")
    results["jac-sealed"] = compare(run("jac", "run", "dist/sheet.jab"), cases)
    return {"matched": results, "verification": proof_control()}


if __name__ == "__main__":
    home = Path.cwd()
    with tempfile.TemporaryDirectory() as tmp:
        os.chdir(tmp)
        try:
            print(json.dumps(probe(corpus()), indent=2))
        finally:
            os.chdir(home)
