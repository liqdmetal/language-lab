"""Linux CPU benchmark. Start in rattle/speed with a trusted Rattle kit path."""
import json
import os
import platform
import random
import shutil
import statistics
import subprocess
import sys
import tempfile
import time
from pathlib import Path

import parity
from fixture.gen_fixture import generate, PROFILES


def summary(rows, names):
    stats = {}
    for name in names:
        arm = [r for r in rows if r["name"] == name and r["round"] > 0]
        walls = [r["wall"] for r in arm]
        q1, mid, q3 = statistics.quantiles(walls, n=4, method="inclusive")
        stats[name] = dict(n=len(arm), wall=mid, spread=max(q3-mid, mid-q1)/mid,
                           cpu=statistics.median(r["cpu"] for r in arm))
    fastest = min((n for n in names if n.startswith("rust-")), key=lambda n: stats[n]["wall"])
    comparisons = {}
    for label, name in [("same_work", "rust-release-v3-checked"), ("fastest", fastest)]:
        a, b = stats["rattle-O3"], stats[name]
        threshold = max(.10, a["spread"], b["spread"])
        ratio = a["wall"] / b["wall"]
        verdict = "slower" if ratio > 1+threshold else "faster" if ratio < 1-threshold else "level"
        comparisons[label] = dict(rust=name, ratio=ratio, threshold=threshold, rattle=verdict)
    return dict(arms=stats, comparisons=comparisons)


def main(kit, work):
    source = Path("fixture/prefix_trie.rs").resolve()
    spec = parity.load_prereg()
    plan = spec["measurement_plan"]
    names = plan["primary_run_variants"]
    if parity.sha256_file(source) != spec["workload"]["source_sha256"]:
        raise ValueError("source changed")
    allowed = sorted(os.sched_getaffinity(0))
    if len(allowed) < 4:
        raise RuntimeError("need at least four CPUs")
    manifest = work / "Cargo.toml"
    manifest.write_text('[package]\nname="prefix_trie"\nversion="0.0.0"\nedition="2024"\n'
                        f'[[bin]]\nname="prefix_trie"\npath={json.dumps(str(source))}\n')
    for name, options in plan["rust_variants"].items():
        env = dict(os.environ, RUSTFLAGS=options["rustflags"], **options.get("env", {}))
        subprocess.run(["cargo", "build", "--offline", "--release", "-j1"], cwd=work,
                       env=env, check=True)
        shutil.copy2(work / "target/release/prefix_trie", work / name)
    libs = "core,os,access,heap,global,alloc,std"
    subprocess.run([kit/"rattle", "build", "--unproved", "-O3", "--crate-name", "prefix_trie",
                    "--output", work/"rattle-O3", "--library-crates", libs,
                    *(f"{n}={kit}/std/{n}.rti" for n in libs.split(",")),
                    f"prefix_trie={source},core,std"], check=True)
    os.sched_setaffinity(0, {allowed[0]})
    full = work / "full.in"
    full.write_bytes(generate(PROFILES["full"]))
    paths = [Path("fixture/edges.in"), Path("fixture/small.in"), full]
    cases = [parity.pinned_case(p) for p in paths]
    def hashes():
        return {n: parity.sha256_file(work/n) for n in names}
    def version(*args):
        return subprocess.check_output(args, text=True).strip()
    report = dict(cpu=next(s.split(":")[1].strip() for s in Path("/proc/cpuinfo").read_text().splitlines()
                           if s.startswith("model name")), core=allowed[0], kernel=platform.release(),
                  python=platform.python_version(), load=os.getloadavg(), rust=version("rustc","-vV"),
                  cargo=version("cargo","-V"), rattle=version(kit/"cargo-rattle","--version"),
                  compiler_sha256=parity.sha256_file(kit/"rattle"), binaries=hashes(),
                  registration=parity.sha256_file(Path("preregistration.json")),
                  inputs={c["profile"]: c["sha256"] for c in cases}, samples=[])
    for key in ("cpu.max", "memory.max", "cpuset.cpus.effective"):
        limit = Path("/sys/fs/cgroup")/key
        report[key] = limit.read_text().strip() if limit.exists() else None
    for path, case in zip(paths, cases):
        for name in names:
            out = subprocess.run([work/name, path], capture_output=True, check=True)
            parity.compare_output(out.stdout, case["expected"])
    report["parity"] = "all three inputs matched for all six binaries"
    rng = random.Random(20261223)
    for i in range(1-plan["warmup_runs_per_variant"], plan["measured_rounds"]+1):
        order = names.copy()
        if i > 0:
            rng.shuffle(order)
        for name in order:
            with tempfile.TemporaryFile() as output:
                start = time.perf_counter()
                with subprocess.Popen([work/name, full], stdout=output) as proc:
                    _, status, usage = os.wait4(proc.pid, 0)
                    proc.returncode = os.waitstatus_to_exitcode(status)
                elapsed = time.perf_counter()-start
                output.seek(0)
                actual = output.read()
            report["samples"].append(dict(name=name, round=i, wall=elapsed,
                cpu=usage.ru_utime+usage.ru_stime, exit=proc.returncode,
                match=actual == cases[-1]["expected"]))
            if proc.returncode or actual != cases[-1]["expected"]:
                print(json.dumps(report), flush=True)
                raise RuntimeError(f"{name} failed round {i}: {actual!r}")
    if hashes() != report["binaries"] or parity.sha256_file(full) != cases[-1]["sha256"]:
        raise ValueError("binary or input changed")
    report.update(summary(report["samples"], names))
    report["load_end"] = os.getloadavg()
    print(json.dumps(report, indent=2))


if __name__ == "__main__":
    with tempfile.TemporaryDirectory(dir=".") as tmp:
        main(Path(sys.argv[1]).resolve(), Path(tmp).resolve())
