"""Integration fixtures. Run after build.sh with openpyxl installed."""
from datetime import date
from pathlib import Path
import subprocess
from tempfile import TemporaryDirectory

from openpyxl import Workbook

HERE = Path(__file__).resolve().parent
CLASSES = HERE.parent / "out" / "classes"


def verify(path, expected="reject"):
    subprocess.run(["java", "-cp", str(CLASSES), "lab.pocket.FileCheck", str(path), expected], check=True)


def fixture(path, change=None):
    wb = Workbook()
    ws = wb.active
    ws.append(["Item", "Units"])
    ws.append(["A", 7])
    ws.append(["B", -2])
    if change:
        change(wb, ws)
    wb.save(path)


def main():
    subprocess.run(["javac", "--release", "8", "-cp", str(CLASSES), "-d", str(CLASSES),
                    str(HERE / "FileCheck.java")], check=True)
    with TemporaryDirectory() as directory:
        path = Path(directory) / "test.xlsx"
        fixture(path)
        verify(path, "7 -2")
        fixture(path, lambda wb, ws: setattr(ws["B3"], "value", 4.25))
        verify(path, "7 4.25")
        for change in [
            lambda wb, ws: wb.create_sheet(),
            lambda wb, ws: ws.merge_cells("A1:B1"),
            lambda wb, ws: setattr(ws.row_dimensions[2], "hidden", True),
            lambda wb, ws: setattr(ws.column_dimensions["A"], "hidden", True),
            lambda wb, ws: setattr(ws["B3"], "value", "=SUM(B2)"),
            lambda wb, ws: setattr(ws["B3"], "value", date(2025, 1, 1)),
            lambda wb, ws: setattr(ws["B3"], "value", 4.555),
            lambda wb, ws: setattr(ws["B3"], "value", None),
            lambda wb, ws: setattr(ws["B3"], "number_format", "0%"),
            lambda wb, ws: ws.append(["C", 178956971]),
        ]:
            fixture(path, change)
            verify(path)
        print("PASS 12 openpyxl import fixtures")


if __name__ == "__main__":
    main()
