"""Train two small integer voters per mode and emit compact Java model data."""
import base64
from collections import defaultdict
import hashlib
import json
from pathlib import Path
import random
import re
import struct
import zlib

HERE = Path(__file__).parent
STOP = "a an the me my all these those this is are please can could would you i we it here there how many give show find get out what do does work check have in of for to altogether"
STOP_SET = set(STOP.split())


def words(q):
    return set(q.lower().split()) - STOP_SET


def features(q, chars):
    tokens = words(q)
    if not chars:
        return sorted(tokens)
    return sorted({p[i:i+3] for t in tokens for p in ["^"+t+"$"] for i in range(len(t))})


def fit(rows, labels, chars):
    # Averaged multiclass perceptron with one margin update per example at most.
    x = [(features(q, chars), labels.index(label)) for q, label in rows]
    weights = defaultdict(lambda: [0]*len(labels))
    totals = defaultdict(lambda: [0]*len(labels))
    rng = random.Random(713)
    steps = 16*len(x)
    for epoch in range(16):
        rng.shuffle(x)
        for index, (keys, target) in enumerate(x):
            for k in keys:
                weights[k]
            scores = [sum(weights[k][j] for k in keys) for j in range(len(labels))]
            other = max((j for j in range(len(labels)) if j != target), key=scores.__getitem__)
            if scores[target] <= scores[other] + max(1, len(keys)//4):
                remaining = steps - epoch*len(x) - index
                for k in keys:
                    weights[k][target] += 1
                    weights[k][other] -= 1
                    totals[k][target] += remaining
                    totals[k][other] -= remaining
    return {k: [max(-127, min(127, round(16*v/steps))) for v in totals[k]] for k in sorted(weights)}


def training_groups():
    groups = json.loads((HERE / "ensemble_train.json").read_text())
    # Reuse the original three experts' labeled examples, including abstentions.
    original = json.loads((HERE.parent / "train_cases.json").read_text())
    labels = {"SUM":"Sum", "MEAN":"Average", "LINKS":"Count links", "BUTTONS":"Count buttons",
              "ENABLED":"Count enabled controls", "DISABLED":"Count disabled controls", "NONE":"-"}
    for d,name in enumerate(("sheet","browser","phone"),1):
        for label, phrases in original[name].items():
            groups[str(d)][labels[label]].extend(phrases)
    return groups


def train():
    groups = training_groups()
    seen = set()
    blobs = []
    for d in range(1,7):
        groups_d = groups[str(d)]
        names = ["-"] + sorted(set(groups_d)-{"-"})
        rows = []
        for name in names:
            for q in groups_d[name]:
                if not re.fullmatch("[a-z ]+",q) or (not words(q) and name != "-"):
                    raise ValueError(q)
                key = (d, q)
                if key in seen:
                    continue
                seen.add(key)
                rows.append((q,name))
        blob = bytearray([len(names)])
        for name in names:
            blob.extend(bytes([len(name)]) + name.encode("ascii"))
        for chars in (False,True):
            weights = fit(rows,names,chars)
            blob.extend(struct.pack(">H",len(weights)))
            for token, row in weights.items():
                blob.extend(bytes([len(token)]) + token.encode("ascii") + bytes(v & 255 for v in row))
        blobs.append(bytes(blob))
    training = {q for _, q in seen}
    keys = {tuple(features(q, False)) for q in training}
    for suite in ("ensemble_holdout", "scope_rejections", "steering", "transfer36", "novel37", "scope37", "focus42", "transfer42"):
        for line in (HERE / "tests" / (suite + ".tsv")).read_text().splitlines():
            query = " ".join(line.split("\t")[2].lower().split())
            if suite == "transfer42" and tuple(features(query, False)) in keys:
                raise ValueError("Transfer feature set also used for training: " + query)
            if query in training:
                raise ValueError("Evaluation phrase also used for training: " + query)
    return seen,blobs


def render():
    from .calibrate import calibrate
    from .concepts import emit
    cutoffs, support = calibrate()
    seen,blobs=train()
    digest=hashlib.sha256(b"".join(blobs)).hexdigest()
    print("package lab.pocket;\nfinal class ExpertData {")
    print('    static final String STOP = "' + STOP + '";')
    print('    static final String SHA = "' + digest + '";')
    print("    static final int ROWS = "+str(len(seen))+";")
    print("    static final int[] STRONG = {0,"+",".join(map(str, cutoffs))+"};")
    print("    static final int[] SUPPORT = {0,"+",".join(map(str, support))+"};")
    emit(training_groups())
    print("    static final String[] MODELS = {")
    for blob in blobs:
        print('        "' + base64.b64encode(zlib.compress(blob, 9)).decode() + '",')
    print("    };\n}")


if __name__ == "__main__":
    render()
