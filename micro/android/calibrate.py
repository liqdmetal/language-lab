"""Choose a joint margin on out-of-fold training predictions, without the test suite."""
import random
from .train_ensemble import training_groups, fit, features


def vote(table, keys):
    if not keys or any(k not in table for k in keys):
        return 0, 0
    scores = [sum(column) for column in zip(*(table[k] for k in keys))]
    first, second = sorted(range(len(scores)), key=scores.__getitem__, reverse=True)[:2]
    return first, (scores[first]-scores[second]) // max(3, len(keys))


def calibrate():
    samples = []
    for group in training_groups().values():
        labels = ["-"] + sorted(set(group)-{"-"})
        rows = list(dict.fromkeys((q, label) for label in labels for q in group[label]))
        random.Random(713).shuffle(rows)
        for fold in range(5):
            train = [r for i, r in enumerate(rows) if i % 5 != fold]
            tokens, grams = [fit(train, labels, chars) for chars in (False, True)]
            for q, label in rows[fold::5]:
                a, x = vote(tokens, features(q, False))
                b, y = vote(grams, features(q, True))
                if a == b and a:
                    samples.append((min(x, y), labels[a] == label))
    for cutoff in range(1, 1000):
        accepted = [right for margin, right in samples if margin >= cutoff]
        if accepted and all(accepted):
            return cutoff, len(accepted)
    raise ValueError("No usable margin. Review training examples.")


if __name__ == "__main__":
    print(calibrate())
