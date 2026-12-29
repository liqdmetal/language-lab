"""Learn compact intent prototypes from the existing labeled training data."""
from collections import Counter, defaultdict

# Class-independent aliases. Never ignore arbitrary unknown tokens, filters or negations.
GROUPS = [
    "count tally many quantity", "words word", "lines line rows row",
    "duplicate duplicates repeated repeating repeat repeats",
    "nonblank filled nonempty", "text document note", "extract pull",
    "date dates", "days", "distance gap interval duration length spread difference separation",
    "extremes", "weekly", "weekdays", "category categories group groups",
    "expenses spending costs payments charges bills purchases transactions",
    "sum total combined", "amounts figures values numbers", "amount figure value",
    "median middle", "minimum smallest lowest cheapest", "maximum largest highest priciest",
    "links link urls url anchors hyperlinks hyperlink", "buttons button",
    "enabled active live running on", "disabled inactive off", "toggles controls switches settings",
    "price cost purchase", "breakdown", "monthly", "range", "deadline", "number", "recurring recur recurs",
]
# Multiword concepts, longest first. Neither side carries a tool label.
FOLDS = {
    "appear more than once":"repeat", "occur more than once":"repeat",
    "rows of text":"rows", "lines of text":"lines", "showing up again":"recur",
    "far apart":"distance", "every seven days":"weekly", "every week":"weekly",
    "turned off":"off", "turned on":"on",
    "push buttons":"buttons", "clickable urls":"links", "how long":"length",
}
SKIP = "please spot can could would you show give me tell find get check what which how is are my the these those this all of in for here there we do have by per between from to that"
CODES = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
ALIASES = {word: CODES[i] for i, group in enumerate(GROUPS) for word in group.split()}
assert len(ALIASES) == sum(len(group.split()) for group in GROUPS)
assert not ALIASES.keys() & set(SKIP.split())


def signature(q):
    for phrase, replacement in FOLDS.items():
        q = (" " + q + " ").replace(" " + phrase + " ", " " + replacement + " ").strip()
    parts = [ALIASES.get(w) for w in q.split() if w not in SKIP.split()]
    if None in parts or not 2 <= len(parts) <= 4 or len(parts) != len(set(parts)):
        return None
    return "".join(sorted(parts))


def prototypes(groups):
    rows = defaultdict(Counter)
    for group in groups.values():
        for label, texts in group.items():
            for text in set(texts):
                key = signature(text)
                if key:
                    rows[key][label] += 1
    return rows


def emit(groups):
    rows = prototypes(groups)
    for phrase in ("total rows", "total words", "repeated bills", "total value rows", "on controls", "off number", "on number", "off controls"):
        rows.pop(signature(phrase), None)
    # Leave each training example out in turn. Reject any support tier with
    # conflicting predictions, including out-of-scope labels.
    votes = []
    for counts in rows.values():
        for label, n in counts.items():
            other = counts.copy()
            other[label] -= 1
            remaining = +other
            if len(remaining) == 1 and "-" not in remaining:
                choice, support = next(iter(remaining.items()))
                votes.extend([(support, choice == label)] * n)
    cutoff = 2
    while any(n >= cutoff and not ok for n, ok in votes):
        cutoff += 1
    support = sum(n >= cutoff for n, _ in votes)
    if not support:
        raise ValueError("No supported confirmation tier")
    table = []
    for key, counts in sorted(rows.items()):
        if len(counts) == 1 and "-" not in counts:
            label, n = next(iter(counts.items()))
            table.append(key + ("+" if n >= cutoff else "?") + label)
    print('    static final String FOLDS = "' + "|".join(a + ":" + b for a, b in FOLDS.items()) + '";')
    print('    static final String ALIASES = "' + "|".join(GROUPS) + '";')
    print('    static final String SKIP = "' + SKIP + '";')
    print('    static final String PROTOTYPES = "' + "|".join(table) + '";')
    print(f"    // Leave-one-out cutoff {cutoff}, {support} qualifying training rows.")
