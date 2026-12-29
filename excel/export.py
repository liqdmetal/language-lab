"""Patch the requested worksheet in memory and request full recalculation."""
from decimal import Decimal
from io import BytesIO
from zipfile import ZipFile, ZIP_DEFLATED
from lxml import etree as xml
from openpyxl.utils import coordinate_to_tuple, get_column_letter, range_boundaries

from book import NS, require, tree


def patch(sheet, changes):
    data = sheet.find(NS+"sheetData")
    rows = {int(r.get("r")): r for r in data.findall(NS+"row")}
    dimension = sheet.find(NS+"dimension")
    if dimension is not None:
        a, b, c, d = range_boundaries(dimension.get("ref"))
    for edit in changes:
        row, col = coordinate_to_tuple(edit.address)
        if row not in rows:
            new = xml.Element(NS+"row", r=str(row))
            next_row = min((n for n in rows if n > row), default=None)
            if next_row:
                rows[next_row].addprevious(new)
            else:
                data.append(new)
            rows[row] = new
        parent = rows[row]
        target = parent.find(f"{NS}c[@r='{edit.address}']")
        if target is None:
            target = xml.Element(NS+"c", r=edit.address)
            for other in parent:
                if other.tag != NS+"c" or coordinate_to_tuple(other.get("r"))[1] > col:
                    other.addprevious(target)
                    break
            else:
                parent.append(target)
            parent.attrib.pop("spans", None)
        require(target.find(NS+"f") is None, "Cannot replace an existing formula.")
        require(target.find(".//"+NS+"rPr") is None, "Cannot replace rich text.")
        for child in list(target):
            if child.tag in {NS+"is", NS+"v"}:
                target.remove(child)
        if edit.formula:
            target.attrib.pop("t", None)
            target.insert(0, xml.Element(NS+"f"))
            target[0].text = edit.after[1:]
        elif isinstance(edit.after, Decimal):
            target.set("t", "n")
            target.insert(0, xml.Element(NS+"v"))
            target[0].text = str(edit.after)
        else:
            target.set("t", "inlineStr")
            inline = xml.Element(NS+"is")
            target.insert(0, inline)
            text = xml.SubElement(inline, NS+"t")
            text.set("{http://www.w3.org/XML/1998/namespace}space", "preserve")
            text.text = edit.after
        if dimension is not None:
            a, b, c, d = min(a, col), min(b, row), max(c, col), max(d, row)
    if dimension is not None:
        dimension.set("ref", f"{get_column_letter(a)}{b}:{get_column_letter(c)}{d}")


def copy_with_changes(book, name, changes):
    output = BytesIO()
    with ZipFile(BytesIO(book.data)) as old, ZipFile(output, "w", ZIP_DEFLATED) as new:
        for filename in old.namelist():
            payload = old.read(filename)
            changed = False
            if filename == "xl/workbook.xml":
                root = tree(payload)
                calc = root.find(NS+"calcPr")
                if calc is None:
                    calc = xml.Element(NS+"calcPr")
                    after = {"oleSize", "customWorkbookViews", "pivotCaches", "smartTagPr",
                             "smartTagTypes", "webPublishing", "fileRecoveryPr", "webPublishObjects", "extLst"}
                    for elem in root:
                        if elem.tag in {NS+k for k in after}:
                            elem.addprevious(calc)
                            break
                    else:
                        root.append(calc)
                calc.set("fullCalcOnLoad", "1")
                calc.set("forceFullCalc", "1")
                changed = True
            elif filename in book.paths.values():
                root = tree(payload)
                if filename == book.paths[name]:
                    patch(root, changes)
                    changed = True
                for formula in root.iter(NS+"f"):
                    parent = formula.getparent()
                    if parent.tag != NS+"c":
                        continue
                    cached = parent.find(NS+"v")
                    if cached is not None:
                        parent.remove(cached)
                        parent.attrib.pop("t", None)
                        changed = True
            if changed:
                payload = xml.tostring(root, encoding="UTF-8", xml_declaration=True, standalone=True)
            new.writestr(filename, payload)
    return output.getvalue()
