"""Score Android's expanded operation set against shared cases and phone-only cases."""
import json
from pathlib import Path
import subprocess

android = Path(__file__).resolve().parents[1]
classes = android / "out" / "classes"
cases = []
for suite in ("routing_cases", "transfer_cases", "tree_cases"):
    for domain, request, label in json.loads((android.parent / (suite + ".json")).read_text()):
        if domain == "sheet":
            # Desktop still has no median operation.
            if request == "Calculate the median of my values":
                label = "MEDIAN"
            cases.append((label, request))
cases.extend([
    ("LEFT", "How much is left in my budget?"),
    ("USED", "What percent of my budget have I used?"),
    ("NONE", "Budget left after rent only"),
    ("NONE", "Email my budget remaining"),
    ("MIN", "What's the smallest number?"),
    ("MAX", "Please find the highest value"),
    ("MEDIAN", "Median"),
    ("RANGE", "Calculate the range of these numbers"),
    ("NONE", "Calculate the median of positive values"),
    ("NONE", "Range of the first five"),
    ("NONE", "Minimum and maximum"),
    ("NONE", "Send the median to my team"),
])
subprocess.run(["javac", "--release", "8", "-cp", str(classes), "-d", str(classes),
                str(android / "tests" / "Score.java")], check=True)
subprocess.run(["java", "-cp", str(classes), "lab.pocket.Score"], check=True,
               input="".join(f"{label}\t{request}\n" for label, request in cases), text=True)
