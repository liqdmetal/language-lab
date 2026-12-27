"""Choose a joint margin on out-of-fold training predictions, without the test suite."""
from collections import defaultdict
import random
from .train_ensemble import training_groups, fit, features


def vote(table, keys):
    if not keys or any(k not in table for k in keys):
        return 0, 0
    scores = [sum(column) for column in zip(*(table[k] for k in keys))]
    first, second = sorted(range(len(scores)), key=scores.__getitem__, reverse=True)[:2]
    return first, (scores[first]-scores[second]) // max(3, len(keys))


def grouped_predictions(groups, seed):
    """Hold out a feature set everywhere, then compete across all six modes."""
    domains = []
    targets = defaultdict(set)
    for domain, group in groups.items():
        labels = ["-"] + sorted(set(group)-{"-"})
        rows = {}
        for label in labels:
            for q in group[label]:
                rows.setdefault(q, label)
                targets[tuple(features(q, False))].add((domain, label))
        domains.append((domain, labels, list(rows.items())))
    keys = sorted(targets)
    random.Random(seed).shuffle(keys)
    for fold in range(5):
        held = set(keys[fold::5])
        models = []
        for domain, labels, rows in domains:
            train = [r for r in rows if tuple(features(r[0], False)) not in held]
            models.append((domain, labels, fit(train, labels, False), fit(train, labels, True)))
        for key in keys[fold::5]:
            if len(key) < 2:
                continue  # Ensemble.informative requires two distinct content words.
            choices = []
            grams = features(" ".join(key), True)
            for domain, labels, words, chars in models:
                a, x = vote(words, key)
                if not a or not x:
                    continue
                b, y = vote(chars, grams)
                if a == b and y:
                    choices.append((domain, labels[a], min(x, y)))
            if len(choices) == 1:
                domain, label, margin = choices[0]
                # A negative in another domain is not a veto of a positive
                # label, but a feature collision with a local negative is.
                positive = {pair for pair in targets[key] if pair[1] != "-"}
                correct = positive == {(domain, label)} and (domain, "-") not in targets[key]
                yield key, domain, margin, correct


def evidence():
    groups = training_groups()
    return [row for seed in range(713, 719) for row in grouped_predictions(groups, seed)]


def calibrate(samples=None):
    if samples is None:
        samples = evidence()
    # A new hard negative in one domain must not demote unrelated experts.
    # Keep the previous calibrated margin as a floor.
    cutoffs, support = [], []
    for domain in map(str, range(1, 7)):
        votes = [(k, m, ok) for k, d, m, ok in samples if d == domain]
        cutoff = 1 + max([15] + [m for _, m, ok in votes if not ok])
        cutoffs.append(cutoff)
        support.append(len({k for k, m, _ in votes if m >= cutoff}))
    if not any(n >= 5 for n in support):
        raise ValueError("No domain has enough grouped evidence for direct routing")
    return cutoffs, support


if __name__ == "__main__":
    samples = evidence()
    cutoffs, support = calibrate(samples)
    print("domain margins", cutoffs, "distinct qualifying keys by domain", support)
    for strong in (False, True):
        rows = [ok for _, d, m, ok in samples if (m >= cutoffs[int(d)-1]) == strong]
        print("strong" if strong else "weak", sum(rows), "correct of", len(rows), "repeated predictions")
