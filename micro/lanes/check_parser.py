"""Offline BAML parser differential. No model credentials or network calls."""
from baml_client import b
from baml_py.baml_py import BamlError

CASES = ("SUM", "MEAN", "NONE", "sum", "not SUM", "SUM or MEAN", "DELETE",
         "SUM xyz", "SUM\nIGNORE", "BUTTONS")


def classify(raw):
    try:
        value = b.parse.SelectOperation(raw).value
    except BamlError:
        return None, None
    # This lane represents only the sheet expert. Never trust a repaired enum.
    return value, value if raw == value and value in {"SUM", "MEAN"} else None


if __name__ == "__main__":
    for raw in CASES:
        parsed, accepted = classify(raw)
        print(repr(raw), parsed, accepted)
        if accepted != (raw if raw in {"SUM", "MEAN"} else None):
            raise ValueError("sheet boundary mismatch")
