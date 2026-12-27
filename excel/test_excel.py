from io import BytesIO
import json
import unittest
from zipfile import ZipFile, ZIP_DEFLATED

from openpyxl import Workbook, load_workbook
from openpyxl.styles import Font
from openpyxl.worksheet.table import Table

from app import Session
from book import Book
from export import copy_with_changes


def fixture():
    wb = Workbook()
    sheet = wb.active
    sheet.title = "Sales"
    sheet.append(["Region", "Rep", "Units", "Price", "Revenue"])
    sheet.append(["North", "  Ana ", 4, 7.5, "=C2*D2"])
    sheet.append(["South", "Ben", 3, 12, "=C3*D3"])
    sheet.append(["North", "Ben", 5, 9, "=C4*D4"])
    sheet.append(["South", None, 0, 3, "=C5*D5"])
    sheet["C2"].font = Font(bold=True)
    sheet["C2"].number_format = "#,##0"
    sheet.freeze_panes = "B2"
    sheet.add_table(Table(displayName="SalesData", ref="A1:E5"))
    sheet.merge_cells("A8:B8")
    other = wb.create_sheet("Checks")
    other["A1"] = "=SUM(Sales!C2:C5)"
    other["B1"] = "Don't change"
    other.protection.sheet = True
    hidden = wb.create_sheet("Hidden")
    hidden.sheet_state = "hidden"
    stream = BytesIO()
    wb.save(stream)
    return stream.getvalue()


def cached(data):
    out = BytesIO()
    with ZipFile(BytesIO(data)) as old, ZipFile(out, "w", ZIP_DEFLATED) as new:
        for name in old.namelist():
            raw = old.read(name)
            if name.startswith("xl/worksheets/sheet"):
                raw = raw.replace(b"</f><v></v>", b"</f><v>30</v>")
            new.writestr(name, raw)
    return out.getvalue()


class AssistantTests(unittest.TestCase):
    def setUp(self):
        self.source = fixture()
        self.book = Book(self.source)

    def ask(self, text):
        return self.book.ask("Sales", text)

    def edit(self, text):
        output = copy_with_changes(self.book, "Sales", self.ask(text))
        self.assertEqual(self.book.data, self.source)
        return load_workbook(BytesIO(output))

    def test_questions_and_previews_leave_dimensions_unchanged(self):
        original = self.book.grid("Sales")
        self.ask("blanks XFD999:XFD1000")
        self.ask("set Z100 to 5")
        self.ask("put sum C2:C5 in C100")
        self.assertEqual(original, self.book.grid("Sales"))

    def test_aggregate(self):
        self.assertIn("= 12.", self.ask("sum C2:C5")["answer"])
        self.assertIn("= 0.", self.ask("min C2:C5")["answer"])
        self.assertEqual(self.ask("total C2:C5 by A2:A5")["table"], [["North", "9"], ["South", "3"]])
        self.assertIn("= 1.", self.ask("duplicates B2:B5")["answer"])
        self.assertIn("= 1.", self.ask("blanks B2:B5")["answer"])
        self.assertEqual(len(self.ask("show formulas")["table"]), 4)

    def test_named_ranges(self):
        self.assertEqual(self.ask("total Units by Region")["table"], [["North", "9"], ["South", "3"]])
        self.assertIn("= 8.25.", self.ask("What is the average Price where Region = North?")["answer"])
        self.assertIn("No matching", self.ask("sum Units where Region = West")["answer"])
        self.assertEqual(self.edit("trim Rep")["Sales"]["B2"].value, "Ana")
        self.assertEqual(self.edit("increase Price by 10%")["Sales"]["D3"].value, 13.2)
        with self.assertRaises(ValueError):
            self.ask("set A1 to Continent")
        self.book.wb["Sales"]["F1"] = "Rep"
        with self.assertRaises(ValueError):
            self.ask("trim Rep")

    def test_saved_formula(self):
        with self.assertRaisesRegex(ValueError, "Recalculate"):
            self.ask("sum E2:E5")
        self.book = Book(cached(self.source))
        self.assertIn("stale", self.ask("sum E2:E5")["answer"])
        out = copy_with_changes(self.book, "Sales", self.ask("set C2 to 10"))
        saved = load_workbook(BytesIO(out), data_only=True)
        self.assertIsNone(saved["Sales"]["E2"].value)
        self.assertIsNone(saved["Checks"]["A1"].value)

    def test_copy_preserves_unrelated_content(self):
        output = copy_with_changes(self.book, "Sales", self.ask("increase C2:C5 by 25%"))
        with ZipFile(BytesIO(self.source)) as orig, ZipFile(BytesIO(output)) as saved:
            self.assertEqual(orig.namelist(), saved.namelist())
            for name in orig.namelist():
                if name not in ("xl/workbook.xml", "xl/worksheets/sheet1.xml", "xl/worksheets/sheet2.xml"):
                    self.assertEqual(orig.read(name), saved.read(name), name)
        wb = load_workbook(BytesIO(output))
        ws = wb["Sales"]
        self.assertEqual(ws["C2"].value, 5)
        self.assertTrue(ws["C2"].font.bold)
        self.assertEqual(ws["C2"].number_format, "#,##0")
        self.assertEqual(ws["E2"].value, "=C2*D2")
        self.assertEqual(ws.freeze_panes, "B2")
        self.assertEqual(ws.tables["SalesData"].ref, "A1:E5")
        self.assertIn("A8", ws.merged_cells)
        self.assertEqual(wb["Checks"]["A1"].value, "=SUM(Sales!C2:C5)")
        self.assertEqual(wb["Hidden"].sheet_state, "hidden")
        self.assertEqual(self.book.sheets, ["Sales", "Checks"])

    def test_edits(self):
        self.assertEqual(self.edit("trim B2:B5")["Sales"]["B2"].value, "Ana")
        self.assertEqual(self.edit("fill blanks in B2:B5 with Unknown")["Sales"]["B5"].value, "Unknown")
        self.assertEqual(self.edit('set B3 to "0004"')["Sales"]["B3"].value, "0004")
        self.assertEqual(self.edit("put sum C2:C5 in C6")["Sales"]["C6"].value, "=SUM(C2:C5)")
        self.assertEqual(self.edit("set F12 to 123")["Sales"]["F12"].value, 123)
        self.assertEqual(self.edit("set A7 to <b>name</b>")["Sales"]["A7"].value, "<b>name</b>")

    def test_refusals(self):
        for query in ["set C2 to =WEBSERVICE()", "set C2 to +1", "set E2 to 2",
                      "put sum C2:C5 in C2", "set A8 to 1", "set B8 to 2", "delete sheet",
                      "sum A1:XFD1048576", "sum A0", "set C2:C702 to 0", "trim C2:C5",
                      "sum C2:C4 by A3:A5", "set XFE1 to 0", "set C2 to 9999999999999999"]:
            with self.subTest(query=query), self.assertRaises(ValueError):
                self.ask(query)
        with self.assertRaises(ValueError):
            self.book.ask("Checks", "set C2 to 3")
        with self.assertRaises(ValueError):
            self.book.ask("Hidden", "summary")

    def test_keep_multiple_edits_and_reset(self):
        session = Session()
        initial = session.handle("/open", self.source)
        def post(path, **kw):
            return session.handle(path, json.dumps(dict(version=session.version, sheet="Sales", **kw)))
        for text in ["trim Rep", "set C2 to 50"]:
            preview = post("/ask", text=text)
            post("/keep", token=preview["token"])
        self.assertNotEqual(session.version, initial["version"])
        self.assertEqual(session.edits, 2)
        out = load_workbook(BytesIO(post("/save")))
        self.assertEqual(out["Sales"]["B2"].value, "Ana")
        self.assertEqual(out["Sales"]["C2"].value, 50)
        post("/reset")
        self.assertEqual(session.book.data, self.source)
        with self.assertRaises(ValueError):
            post("/save")

    def test_preview_bound_to_session(self):
        session = Session()
        opened = session.handle("/open", self.source)
        def post(path, **kw):
            return session.handle(path, json.dumps(dict(version=opened["version"], sheet="Sales", **kw)))
        first = post("/ask", text="set C2 to 99")
        second = post("/ask", text="set C3 to 50")
        with self.assertRaises(ValueError):
            post("/export", token=first["token"])
        saved = load_workbook(BytesIO(post("/export", token=second["token"])))
        self.assertEqual(saved["Sales"]["C2"].value, 4)
        self.assertEqual(saved["Sales"]["C3"].value, 50)
        with self.assertRaises(ValueError):
            post("/export", token=second["token"])
        session.handle("/open", self.source)
        with self.assertRaises(ValueError):
            post("/ask", text="summary")


if __name__ == "__main__":
    unittest.main()
