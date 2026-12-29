"""Compile the trained token splits and finite Quod policy into dependency-free Java."""
from pathlib import Path
import json

from micro import policy
from .out.document import document
from .out.statistics import statistic
from .out.extra import extra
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
        for op in range(1, 15):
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
    bounds = []
    for domain in range(4, 7):
        for op in range(15, 28):
            permitted = [n for n in range(1, limit+1) if extra(domain, op, n)]
            low, high = (permitted[0], permitted[-1]) if permitted else (1, 0)
            if permitted != list(range(low, high+1)) or extra(domain, op, 0) or extra(domain, op, limit+1):
                raise ValueError("invalid operation bounds")
            bounds.extend([low, high])
    return """package lab.pocket;
import java.util.Set;
final class Learned {
    static final int MAX_TEXT = %d;
    private static final int[] bounds = {%s};
    static boolean validExtra(int domain, int op, int size) {
        if(domain<4 || domain>6 || op<15 || op>27) return false;
        int offset=((domain-4)*13+op-15)*2;
        return size>=bounds[offset] && size<=bounds[offset+1];
    }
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
        return domain >= 1 && domain <= 3 && op >= 1 && op <= 14 && size >= 1 && size <= 12
            && (masks[(domain-1)*14+op-1] & (1<<size)) != 0;
    }
}
""" % (limit, ", ".join(map(str, bounds)), "\n            ".join(cases), ", ".join(map(str, masks)))


if __name__ == "__main__":
    print(generate(), end="")
