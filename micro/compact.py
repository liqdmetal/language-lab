"""Small whole-request grammar for offline use. Only canonical labels reach the router."""
import re

from .router import Decision, route


# The model may vary phrasing, never silently discard unknown filters or transformations.
WORDS = frozenset("""
a all an are can could do for get give how i i'd is me my of on please tell that the these this
there to what what's would you need like selected shown visible
sheet spreadsheet csv rows figures numbers values sum average mean add up combined value total
arithmetic calculate compute find count many number tally browser page webpage links hyperlinks
buttons phone android controls enabled disabled active inactive
""".split())


def normalize(text):
    if not isinstance(text, str) or len(text) > 256:
        return text
    phrase = " ".join(text.casefold().split()).removesuffix("?").removesuffix(".")
    phrase = re.sub(r"^(?:(?:could|would|can) you |please )", "", phrase)
    query = re.fullmatch(
        r"(?:how many|count|tally|give me (?:a|the) count of) (?:the )?"
        r"(links|hyperlinks|buttons|enabled controls|disabled controls|controls)"
        r"(?: are (there|visible|shown|enabled|disabled|active|inactive))?"
        r"(?: on (?:this|the) page)?", phrase)
    if query:
        noun, state = query.groups()
        if "controls" in noun and phrase.endswith(" page"):
            return text
        if noun == "controls" and state in ("enabled", "disabled", "active", "inactive"):
            return "count " + ("enabled" if state in ("enabled", "active") else "disabled") + " controls"
        if noun != "controls" and state in (None, "there", "visible", "shown"):
            return "count " + ("links" if noun == "hyperlinks" else noun)
    sheet = re.fullmatch(
        r"(?:(?:what is|what's|give me|calculate|compute|find) )?(?:the )?"
        r"(sum|total|combined value|add up|mean|average|arithmetic average)"
        r"(?: of)? (?:these |the )?(?:selected )?(?:figures|values|numbers|rows)", phrase)
    if sheet:
        return "mean" if sheet[1] in ("mean", "average", "arithmetic average") else "sum"
    return text


def compact_route(text, snapshots, first=1, count=None, infer=None):
    phrase = normalize(text)
    if phrase == text and isinstance(text, str) and len(text) <= 256:
        # Let the router identify definite writes and invalid selections first.
        initial = route(text, snapshots, first, count)
        if initial.status != "clarify" or infer is None:
            return initial
        words = text.casefold().replace("\u2019", "'").split()
        if any(word.rstrip("?.") not in WORDS for word in words):
            return Decision("clarify", reason="Use one unfiltered operation on the selected items.")
    return route(phrase, snapshots, first, count, infer)
