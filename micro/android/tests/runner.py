"""Exercise actual Java subprocess cleanup in the host build without loading a model."""
from pathlib import Path
import subprocess
import tempfile


out = Path(__file__).resolve().parents[1] / "out"
with tempfile.TemporaryDirectory(dir=out) as temp:
    root = Path(temp)
    # Sparse length fixture for LocalExpert.installed, never passed to a real runner.
    with (root / "dory.gguf").open("wb") as model:
        model.truncate(2763124960)
    runner = root / "libpocket-expert.so"
    runner.write_text("""#!/bin/sh
case "$(cat)" in
    "combine all of my grocery purchases") echo SUM ;;
    "give me the highest of those payments") echo MAX ;;
    *) exit 1 ;;
esac
""")
    runner.chmod(0o700)
    result = subprocess.run(
        ["java", "-cp", f"{out / 'classes'}:{out / 'eval'}", "lab.pocket.SteeringBench",
         "confidence", root, root, "repeat"], stdout=subprocess.PIPE, text=True, check=True, timeout=20)
    if result.stdout.count("CPU expert ") != 4:
        raise AssertionError(result.stdout)
    print("PASS four sequential stub runner calls and explicit cancellation")
