"""Offline .xlsx queries and bounded edits. Never execute workbook formulas."""
from collections import defaultdict
from dataclasses import dataclass
from decimal import Decimal
from io import BytesIO
from headers import parse_query, headers, column
from openpyxl.worksheet.cell_range import CellRange
import json
import posixpath
import re
from zipfile import ZipFile

from lxml import etree as xml
from openpyxl import load_workbook
from openpyxl.cell import Cell
from openpyxl.utils import coordinate_to_tuple
from openpyxl.utils import get_column_letter as letter, range_boundaries

MAX_FILE = 12 * 1024**2
MAX_CELLS = 100_000
NS = "{http://schemas.openxmlformats.org/spreadsheetml/2006/main}"
RID = "{http://schemas.openxmlformats.org/officeDocument/2006/relationships}id"
ADDR = r"[A-Z]{1,3}[1-9][0-9]{0,6}"
SPAN = rf"{ADDR}(?::{ADDR})?"
OPS = {"sum": "SUM", "total": "SUM", "mean": "AVERAGE", "average": "AVERAGE",
       "min": "MIN", "minimum": "MIN", "max": "MAX", "maximum": "MAX", "count": "COUNT"}


def lookup(ws, addr):
    # Indexing an empty cell through ws[addr] would expand the used range.
    key = coordinate_to_tuple(addr)
    return ws._cells.get(key) or Cell(ws, row=key[0], column=key[1])


def require(ok, message):
    if not ok:
        raise ValueError(message)


def tree(data):
    root = xml.fromstring(data, xml.XMLParser(resolve_entities=False, no_network=True))
    require(not root.getroottree().docinfo.doctype, "Unsupported XML declaration.")
    return root


def bounds(address):
    require(re.fullmatch(SPAN, address), "Use an A1 address or range.")
    a, b, c, d = range_boundaries(address)
    require(a <= c <= 16384 and b <= d <= 1048576, "Invalid Excel range.")
    require((c - a + 1) * (d - b + 1) <= MAX_CELLS, "Select at most 100,000 cells.")
    return a, b, c, d


def coordinates(address):
    a, b, c, d = bounds(address)
    for row in range(b, d + 1):
        for col in range(a, c + 1):
            yield f"{letter(col)}{row}"


def display(value):
    return "" if value is None else str(value)


def numeric(value):
    return type(value) in (int, float, Decimal)


def number(value):
    return format(Decimal(str(value)), ",.6f").rstrip("0").rstrip(".")


def literal(text):
    if text.startswith('"'):
        value = json.loads(text)
        require(type(value) is str and value, "Enter nonempty quoted text.")
    elif re.fullmatch(r"-?(?:0|[1-9]\d*)(?:\.\d+)?", text):
        value = Decimal(text)
        require(len(value.as_tuple().digits) <= 15, "Excel supports 15 significant digits. Quote long IDs.")
        return value
    else:
        value = text
    require(len(value) <= 2048 and value.strip() and not re.search(r"[\x00-\x1f]", value),
            "Use short, single-line text.")
    require(not value.lstrip().startswith(("=", "+", "-", "@")), "Formula-like text is disabled.")
    return value


@dataclass(frozen=True)
class Change:
    address: str
    before: object
    after: object
    formula: bool = False

    def view(self):
        return [self.address, display(self.before), display(self.after)]


class Book:
    def __init__(self, data):
        require(len(data) <= MAX_FILE, "Choose an .xlsx file under 12 MiB.")
        self.data = data
        with ZipFile(BytesIO(data)) as archive:
            parts = archive.infolist()
            require(len(parts) <= 2000 and sum(p.file_size for p in parts) <= 64 * 1024**2,
                    "Workbook too large after decompression.")
            names = archive.namelist()
            require(len(set(names)) == len(names), "Duplicate workbook parts.")
            require(not any(re.search(r"vbaproject|activex|externallinks/|_xmlsignatures|embeddings/|macrosheets/", n, re.I)
                            for n in names), "Use a workbook without macros, embedded files or external workbooks.")
            require(b"macroenabled" not in archive.read("[Content_Types].xml").lower(), "Macros are unsupported.")
            workbook = tree(archive.read("xl/workbook.xml"))
            rel = tree(archive.read("xl/_rels/workbook.xml.rels"))
            targets = {e.get("Id"): posixpath.normpath(posixpath.join("xl", e.get("Target"))).lstrip("/")
                       for e in rel if e.get("Type", "").endswith("/worksheet")}
            self.paths = {e.get("name"): targets[e.get(RID)] for e in workbook.find(NS+"sheets")
                          if e.get(RID) in targets}
            require(all(n.startswith("xl/worksheets/") for n in self.paths.values()), "Unrecognized sheet paths.")
            count = 0
            for name in self.paths.values():
                root = tree(archive.read(name))
                count += sum(1 for _ in root.iter(NS+"c"))
                require(count <= MAX_CELLS, "Workbook exceeds 100,000 stored cells.")
                for merged in root.iter(NS+"mergeCell"):
                    a, b, c, d = bounds(merged.get("ref"))
                    count += (d-b+1)*(c-a+1)
                    require(count <= MAX_CELLS, "Too many merged cells.")
        self.wb = load_workbook(BytesIO(data), keep_links=False)
        self.sheets = [s.title for s in self.wb.worksheets if s.sheet_state == "visible"]
        require(self.sheets, "No visible worksheets.")
        self.cache = None

    def sheet(self, name):
        require(name in self.sheets, "Select a visible sheet.")
        return self.wb[name]

    def grid(self, name, row=1, col=1):
        ws = self.sheet(name)
        require(1 <= row <= 1048576 and 1 <= col <= 16384, "Invalid starting cell.")
        cols = range(col, min(col+12, 16385, max(col+6, ws.max_column+1)))
        rows = range(row, min(row+30, 1048577, max(row+10, ws.max_row+1)))
        return dict(sheets=self.sheets, sheet=name, width=ws.max_column, height=ws.max_row,
                    columns=[letter(c) for c in cols], first=row, col=col,
                    rows=[[display(ws._cells.get((r, c)).value)[:300] if (r, c) in ws._cells else ""
                           for c in cols] for r in rows])

    def ask(self, name, text):
        ws = self.sheet(name)
        text = text.strip()
        require(0 < len(text) <= 350, "Enter a short worksheet request.")
        if text.lower() in ("summary", "summarize", "describe"):
            cells = [c for c in ws._cells.values() if c.value is not None]
            return {"answer": f"{len(cells):,} populated cells · {sum(c.data_type == 'f' for c in cells):,} formulas · "
                              f"{sum(c.data_type == 'e' for c in cells):,} stored errors."}
        if re.fullmatch(r"(?:show |list )?(formulas|errors)", text, re.I):
            kind = "f" if text.lower().endswith("formulas") else "e"
            hits = [[c.coordinate, display(c.value)[:300]] for c in ws._cells.values() if c.data_type == kind]
            return {"answer": f"{len(hits)} stored matches.", "table": hits[:50]}
        if text.lower() in ("columns", "headers"):
            labels, last = headers(ws)
            return {"answer": f"Row 1 headers, data through row {last:,}.",
                    "table": [[c, ws[c+"1"].value] for cols in labels.values() for c in cols][:100]}
        query = parse_query(ws, text, SPAN)
        if query:
            op, address, by, condition, wanted = query
            addresses = list(coordinates(address))
            a, b, c, d = bounds(address)
            if by:
                require(op in OPS, "Use a numeric summary when grouping.")
            for other in (by, condition):
                if other:
                    x, y, z, t = bounds(other)
                    require(a == c and x == z and (b, d) == (y, t), "Use columns covering the same rows.")
            keys = list(coordinates(by)) if by else [None] * len(addresses)
            filters = list(coordinates(condition)) if condition else [None] * len(addresses)
            used_cache = False

            def read(addr):
                nonlocal used_cache
                cell = lookup(ws, addr)
                if cell.data_type == "f":
                    if self.cache is None:
                        self.cache = load_workbook(BytesIO(self.data), data_only=True, keep_links=False)
                    cell = self.cache[name][addr]
                    require(cell.value is not None, f"{addr} has no saved formula result. Recalculate in Excel and save.")
                    used_cache = True
                require(cell.data_type != "e", f"Check the Excel error in {addr}.")
                return cell.value

            groups = defaultdict(list)
            for addr, key, check in zip(addresses, keys, filters):
                if check and display(read(check)).strip().casefold() != wanted.strip().casefold():
                    continue
                groups[read(key) if key else None].append(read(addr))

            def calc(values):
                present = [v for v in values if v is not None]
                if op == "blanks":
                    return str(len(values) - len(present))
                if op in ("duplicates", "unique"):
                    unique = len({(type(v), v) for v in present})
                    return str(unique if op == "unique" else len(present)-unique)
                nums = [Decimal(str(v)) for v in present if numeric(v)]
                if op == "count":
                    return str(len(nums))
                if op in ("sum", "total"):
                    return number(sum(nums))
                if not nums:
                    return "No numeric cells"
                if op in ("mean", "average"):
                    return number(sum(nums) / len(nums))
                return number((min if op.startswith("min") else max)(nums))

            note = " Uses saved Excel formula results, which may be stale." if used_cache else ""
            if not groups:
                return {"answer": "No matching rows." + note}
            if by:
                table = [[display(k) if k is not None else "(blank)", calc(v)] for k, v in groups.items()]
                return {"answer": f"{len(table)} groups. Showing up to 100.{note}", "table": table[:100]}
            return {"answer": f"{op.title()} · {address.upper()} = {calc(groups[None])}.{note}"}
        return self.plan(ws, text)

    def plan(self, ws, text):
        require(not ws.protection.sheet, "This worksheet is protected.")
        formula = False
        named = re.fullmatch(r"(trim|uppercase|lowercase|increase|decrease) (.+?)( by [0-9]+(?:[.][0-9]+)?%)?", text, re.I)
        if named and not re.fullmatch(SPAN, named[2], re.I):
            text = named[1] + " " + column(ws, named[2]) + (named[3] or "")
        if m := re.fullmatch(rf"(?:put|write) (sum|average|min|max|count)(?: of)? ({SPAN}) (?:in|into) ({ADDR})", text, re.I):
            source, dest = m[2].upper(), m[3].upper()
            require(dest not in coordinates(source), "The total cannot reference itself.")
            bounds(dest)
            require(lookup(ws, dest).value is None, "Choose an empty destination for the formula.")
            formula = True
            def replacement(old):
                return f"={OPS[m[1].lower()]}({source})"
        elif m := re.fullmatch(rf"(set|fill blanks in) ({SPAN}) (?:to|with) (.+)", text, re.I):
            dest = m[2].upper()
            value = literal(m[3])
            def replacement(old):
                return old if m[1].lower().startswith("fill") and old is not None else value
        elif m := re.fullmatch(rf"(trim|uppercase|lowercase|increase|decrease) ({SPAN})(?: by ([0-9]+(?:\.[0-9]+)?)%)?", text, re.I):
            op, dest = m[1].lower(), m[2].upper()
            percent = op in ("increase", "decrease")
            require(percent == bool(m[3]), "Only increase or decrease accepts a percentage.")
            if percent:
                factor = Decimal(m[3])
                require(factor <= 100, "Use a percentage between 0 and 100.")
                factor = 1 + factor / (100 if op == "increase" else -100)

            def replacement(old):
                if old is None:
                    return old
                if percent:
                    require(numeric(old), "Choose a numeric range for percentages.")
                    return Decimal(str(old)) * factor
                require(isinstance(old, str), "Choose a text range.")
                return {"trim": str.strip, "uppercase": str.upper, "lowercase": str.lower}[op](old)
        else:
            raise ValueError("Try “sum C2:C12 by A2:A12”, “trim B2:B8” or “put sum C2:C12 in C13”.")
        cells = list(coordinates(dest))
        require(len(cells) <= 500, "Preview up to 500 cells at a time.")
        changes = []
        for table in ws.tables.values():
            area = CellRange(table.ref)
            area.max_row = area.min_row
            require(not any(addr in area for addr in cells), "Table headers must be renamed in Excel.")
        for reference in ws.array_formulae.values():
            area = CellRange(reference)
            require(not any(addr in area for addr in cells), "Array formulas cannot be edited.")
        for addr in cells:
            cell = lookup(ws, addr)
            require(cell.data_type not in ("f", "e") and not cell.hyperlink and
                    addr not in ws.merged_cells, f"Cannot replace a formula, link, error or merged cell at {addr}.")
            new = replacement(cell.value)
            if isinstance(new, Decimal) and new != cell.value:
                require(len(new.normalize().as_tuple().digits) <= 15, "Result exceeds Excel precision.")
            if new != cell.value or (type(cell.value) is bool and numeric(new)):
                changes.append(Change(addr, cell.value, new, formula))
        require(changes, "Nothing to change.")
        return changes
