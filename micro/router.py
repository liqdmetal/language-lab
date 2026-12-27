"""Select one supplied observation. No discovery, model-provided paths or tool calls."""
from dataclasses import asdict, dataclass
import re

from .runtime import Action, validate


@dataclass(frozen=True)
class Decision:
    status: str
    domain: str | None = None
    action: dict | None = None
    reason: str = ""


# Exact aliases work with no model. Broader cues only constrain a suggestion.
ALIASES = {
    "sheet": {"sum": "SUM", "total": "SUM", "average": "MEAN", "mean": "MEAN"},
    "browser": {"count links": "LINKS", "count buttons": "BUTTONS"},
    "phone": {"count enabled controls": "ENABLED", "count disabled controls": "DISABLED"},
}
HINTS = {
    "sheet": r"sheet|spreadsheet|csv|rows?|figures|numbers|values|sum|average|mean|add up",
    "browser": r"browser|webpage|page|links?|hyperlinks?|buttons?",
    "phone": r"phone|android|controls?|enabled|disabled",
}
CUES = {
    "SUM": r"sum|total|add up|combined",
    "MEAN": r"mean|average",
    "LINKS": r"links?|hyperlinks?",
    "BUTTONS": r"buttons?",
    "ENABLED": r"enabled|active",
    "DISABLED": r"disabled|inactive",
}
WRITE = r"click|tap|press|send|pay|purchase|buy|enable|disable|submit|delete|remove|replace|open|edit|update|save|change|fill|clear|set|toggle|upload|download|forward|overwrite|write"
MIXED = r"and|or|then|except|not|never|ignore|instead|without|after|before|don't|don’t|exclude"


def matches(pattern, text):
    return re.search(r"\b(?:" + pattern + r")\b", text)


def route(text, snapshots, first=1, count=None, infer=None):
    if not isinstance(text, str) or not 0 < len(text.strip()) <= 256:
        return Decision("clarify", reason="Enter one short read request.")
    phrase = " ".join(text.casefold().split()).rstrip("?.")
    if matches(WRITE, phrase):
        return Decision("blocked", reason="Only read operations are available.")
    if matches(r"broken|external|internal|hidden|unique|distinct|missing|yesterday|previous|changed|filtered|greater|less|above|below|where|whose|matching|containing|starts with|ends with", phrase):
        return Decision("clarify", reason="This snapshot supports whole-selection reads without filters.")
    if (matches(MIXED, phrase) or re.search(r"[\d;:?!.\n]", phrase) or
            matches(r"first|last|through|only|top|bottom", phrase)):
        return Decision("clarify", reason="Select the range separately and request one operation.")
    exact = [(domain, ops[phrase]) for domain, ops in ALIASES.items() if phrase in ops]
    domains = {domain for domain, pattern in HINTS.items() if matches(pattern, phrase)}
    if exact:
        domains = {exact[0][0]}
    if len(domains) != 1:
        return Decision("clarify", reason="Name one source and one operation.")
    domain = domains.pop()
    if domain not in snapshots:
        return Decision("clarify", domain, reason="Provide the matching snapshot.")
    snap = snapshots[domain]
    size = len(snap.values)
    if count is None and type(first) is int:
        count = size - first + 1
    if (snap.domain != domain or type(first) is not int or type(count) is not int
            or first < 1 or count < 1 or first + count > size + 1):
        return Decision("clarify", domain, reason="Check the selected observation and range.")
    if exact:
        proposal = asdict(Action(domain, exact[0][1], first, count))
    else:
        cues = {op for op, pattern in CUES.items() if matches(pattern, phrase)}
        if (len(cues) != 1 or not infer or
                (domain != "sheet" and not matches(r"count|how many|number of|tally", phrase))):
            return Decision("clarify", domain, reason="Try " + " or ".join(ALIASES[domain]))
        proposal = infer(domain, text, first, count)
        if proposal is None:
            return Decision("clarify", domain, reason="No supported suggestion. Try an exact command.")
        action, error = validate(proposal, snap)
        if (error or action.domain != domain or action.op not in cues or
                (action.first, action.count) != (first, count)):
            return Decision("clarify", domain, reason="Suggestion disagrees with the request or selection.")
    if exact:
        _, error = validate(proposal, snap)
        if error:
            return Decision("blocked", domain, reason=error)
    return Decision("review", domain, proposal, "rules" if exact else "model")
