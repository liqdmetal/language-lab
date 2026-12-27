"""Compile the trained token splits and finite Quod policy into dependency-free Java."""
from pathlib import Path
import json

from micro import policy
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
    masks = [0] * 21
    for domain in DOMAINS.values():
        for op in OPS.values():
            masks[domain*7+op-7] = sum(1 << n for n in range(1, 13)
                                       if policy.allowed(domain, op, 1, n, n))
    return """package lab.pocket;
import java.util.Set;
final class Learned {
    static int predict(int domain, Set<String> words) {
        switch (domain) {
            %s
            default: return 0;
        }
    }
    private static final int[] masks = {%s};
    static boolean valid(int domain, int op, int size) {
        return domain >= 1 && domain <= 3 && op >= 1 && op <= 6 && size >= 1 && size <= 12
            && (masks[(domain-1)*7+op] & (1<<size)) != 0;
    }
}
""" % ("\n            ".join(cases), ", ".join(map(str, masks)))


if __name__ == "__main__":
    print(generate(), end="")
