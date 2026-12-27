"""Compile the trained token splits and finite Quod policy into dependency-free Java."""
from pathlib import Path
import json

from micro import policy
from .out.document import document
from .out.statistics import statistic
from micro.runtime import DOMAINS, OPS
from micro.tree import ARTIFACT, TRAIN, train


def branch(node):
    if "word" in node:
        return '(words.contains("' + node["word"] + '") ? ' + branch(node["yes"]) + ' : ' + branch(node["no"]) + ')'
    return str(OPS.get(node["label"], 0) if node["support"] >= 3 else 0)


def generate():
    learned = json.loads(ARTIFACT.read_text())
    if learned != train(json.loads(TRAIN.read_text())):
        raise ValueError("retrain before packaging")
    cases = [f"case {code}: return {branch(learned['trees'][name])};" for name, code in DOMAINS.items()]
    # The phone always reads the full, user-visible selection. Bit n represents size n.
    masks = []
    for domain in range(1, 4):
        for op in range(1, 13):
            if op in OPS.values():
                allowed = lambda n: policy.allowed(domain, op, 1, n, n)
            else:
                allowed = lambda n: statistic(domain, op, n)
            masks.append(sum(1 << n for n in range(1, 13) if allowed(n)))
    limit = 32768
    for domain in range(6):
        for op in range(10):
            for size in (-1, 0, 1, limit, limit+1):
                assert document(domain, op, size) == (domain == 4 and op in (7, 8) and 1 <= size <= limit)
    for op in (7, 8):
        if not all(document(4, op, n) for n in range(1, limit+1)):
            raise ValueError("non-contiguous document policy")
    return """package lab.pocket;
import java.util.Set;
final class Learned {
    static final int MAX_TEXT = %d;
    static boolean validText(int domain, int op, int size) {
        return domain == 4 && (op == 7 || op == 8) && size >= 1 && size <= MAX_TEXT;
    }
    static int predict(int domain, Set<String> words) {
        switch (domain) {
            %s
            default: return 0;
        }
    }
    private static final int[] masks = {%s};
    static boolean valid(int domain, int op, int size) {
        return domain >= 1 && domain <= 3 && op >= 1 && op <= 12 && size >= 1 && size <= 12
            && (masks[(domain-1)*12+op-1] & (1<<size)) != 0;
    }
}
""" % (limit, "\n            ".join(cases), ", ".join(map(str, masks)))


if __name__ == "__main__":
    print(generate(), end="")
