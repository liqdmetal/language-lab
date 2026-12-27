# Workbook Assistant

Open a trusted Excel workbook, ask questions on a visible sheet, and review changes before saving a separate copy. Uses predictable commands on CPU. No model, account or Excel installation is required for the assistant.

## Start

On Windows, double-click **Start Workbook Assistant.cmd** with [uv](https://docs.astral.sh/uv/) installed. Or run this from the excel folder.

```sh
uv run --no-project --python 3.12 --with-requirements requirements.txt python app.py
```

The first start may download Python and packages. The browser connects to a temporary local server. Keep its terminal open and use one tab. Workbook data stays local. Use Close to clear the file or Ctrl+C to stop the server. Refreshing the page loses access to unsaved edits.

## Try these commands

Start with `columns` to see which headers are available. Substitute your own labels or ranges.

| Goal | Command |
| --- | --- |
| Inspect a sheet | `summary`, `formulas`, `errors` |
| Compare groups | `total Units by Region` |
| Filter rows | `average Price where Region = North` |
| Check quality | `duplicates Rep`, `blanks B2:B50`, `unique Region` |
| Clean text | `trim Rep`, `uppercase A2:A20` |
| Fill missing values | `fill blanks in B2:B20 with "Unknown"` |
| Change numbers | `increase Price by 5%`, `set C2 to 50` |
| Add a formula to an empty cell | `put sum C2:C50 in C51` |

Review the cell addresses and before/after values. **Keep change** applies a preview in memory. Repeat as needed and select **Download copy**. **Reset all** discards all kept edits. **Save edited copy** includes the current preview with earlier changes in the download only. Choose a new filename when saving.

## Scope

- Unique text headers in row 1 cover rows 2 through the last populated row, including subtotals, hidden rows and filtered rows. Use explicit ranges for narrower selections. Filters match trimmed text ignoring case.
- Count counts numeric cells. Duplicates counts extra occurrences of nonblank values. The grid shows raw values or formulas, truncated to 300 characters. Summaries display up to six decimal places. Group results show the first 100 groups.
- Formula queries use saved values, which can be stale. Edits clear worksheet formula caches and request recalculation. Open the copy in Excel, recalculate and save before querying formula results again. Check dependent formulas and charts before relying on the copy.
- Ordinary .xlsx files up to 12 MiB and 100,000 stored cells, with at most 500 cells per edit. Avoid complex workbooks. Macros and linked workbooks are unsupported. Protected sheets, existing formulas, merged cells and table headers are guarded against edits.
- This is a command parser. It does not run arbitrary formulas, VBA or free-form instructions.

## Tests

Run `python -m unittest` in this folder with the requirements installed. For the end-to-end checks, use Linux with Python 3 on PATH, Node, Playwright and Chromium. Run `node browser_test.mjs` with optional `CHROMIUM_PATH` pointing to the browser binary. Both suites generate their own sample data.
