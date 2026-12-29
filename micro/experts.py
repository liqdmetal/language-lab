"""Three expert contracts share a single optional local model process."""
from dataclasses import asdict

from .runtime import Action

EXPERTS = {
    "sheet": ("SUM for a total", "MEAN for arithmetic average"),
    "browser": ("LINKS to count links", "BUTTONS to count buttons"),
    "phone": ("ENABLED to count enabled controls", "DISABLED to count disabled controls"),
}


def propose(request, domain, text, first, count):
    """Scope comes from the host selection. The model can only suggest an operation."""
    options = EXPERTS[domain]
    labels = [item.split()[0] for item in options] + ["NONE"]
    if not isinstance(text, str) or not 0 < len(text.strip()) <= 256:
        return None
    prompt = (f"Classify one {domain} request. Return only one label. "
              + ", ".join(options) + ". NONE for edits, multiple operations, or anything else.\n"
              + text)
    payload = dict(messages=[dict(role="user", content=prompt)], temperature=0,
                   max_tokens=12, seed=42,
                   grammar="root ::= " + " | ".join(f'"{label}"' for label in labels))
    try:
        response = request("v1/chat/completions", payload)
        choice = response["choices"][0]
        label = choice["message"]["content"]
        if choice["finish_reason"] == "stop" and label in labels[:-1]:
            return asdict(Action(domain, label, first, count))
    except (KeyError, IndexError, TypeError, ValueError, OSError):
        pass
    return None
