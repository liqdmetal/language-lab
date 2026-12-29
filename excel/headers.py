"""Resolve a unique row-one label to a bounded column, never to executable text."""
from collections import defaultdict
import re

from openpyxl.utils import get_column_letter


def headers(ws):
    labels = defaultdict(list)
    last = 1
    for (row, col), cell in ws._cells.items():
        if cell.value is None:
            continue
        last = max(last, row)
        if row == 1 and cell.data_type == "s" and isinstance(cell.value, str):
            name = cell.value.strip().casefold()
            if name:
                labels[name].append(get_column_letter(col))
    return labels, last


def column(ws, text):
    labels, last = headers(ws)
    matches = labels.get(text.strip().casefold(), [])
    if len(matches) != 1:
        raise ValueError(f"Use a unique row-one header or an A1 range instead of “{text}”.")
    if last == 1:
        raise ValueError("No data below the header.")
    col = matches[0]
    return f"{col}2:{col}{last}"


def parse_query(ws, text, span):
    match = re.fullmatch(
        r"(?:what is (?:the )?)?(sum|total|average|mean|minimum|min|maximum|max|count|blanks|duplicates|unique)"
        r"(?: of| in)? (.+?)(?: by (.+?))?(?: where (.+?) = (.+?))?\??", text, re.I)
    if not match:
        return None

    def resolve(label):
        if label is None:
            return None
        return label.upper() if re.fullmatch(span, label, re.I) else column(ws, label)
    op, label, group, key, value = match.groups()
    return op.lower(), resolve(label), resolve(group), resolve(key), value
