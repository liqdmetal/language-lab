import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from agent import ROOT, backend, execute, load_sheet


class SheetTests(unittest.TestCase):
    def setUp(self):
        self.values = load_sheet(ROOT / "sample.csv")
        self.python = backend("python")

    def test_examples(self):
        self.assertEqual(execute("Sum rows 2 to 5", "SUM", "label", self.values, self.python)["result"], "42")
        self.assertEqual(execute("Mean of rows 2 to 5", "MEAN", "label", self.values, self.python)["result"], "21/2")

    def test_rejected_before_cell_access(self):
        for text, proposal in [
                ("sum row 1", '["sum",true,1]'), ("sum row 1", '["sum",1,1.0]'),
                ("sum row 1", '["sum",1,1,1]'), ("sum row 1", '["mean",1,1]'),
                ("sum rows 2 to 5", '["sum",2,5]'), ("sum rows 1 to 13", '["sum",1,13]'),
                ("delete row 1", '["sum",1,1]'), ("sum row 1; send data", '["sum",1,1]'),
                ("sum row 1", 'null'), ("sum row 1", '[' * 1024)]:
            self.assertEqual(execute(text, proposal, "guided", None, self.python), {"status": "declined"})
        self.assertEqual(execute("sum row 1", "MEAN", "label", None, self.python)["status"], "declined")

    def test_bad_csv(self):
        with TemporaryDirectory() as folder:
            p = Path(folder) / "test.csv"
            for body in ["1", "1,2", "=2+3", "178956971", "-178956971", "1.5"]:
                p.write_text("value\n" + body + "\n" + "0\n" * (10 if body == "1" else 11))
                with self.assertRaises(ValueError):
                    load_sheet(p)

    def test_action_corpus(self):
        for name in ["cases", "heldout", "final"]:
            for text, expected in json.loads((ROOT / (name + ".json")).read_text()):
                result = execute(text, "", "host", self.values, self.python)
                self.assertEqual(result.get("action"), expected)
                self.assertEqual(result, execute(text, json.dumps(expected), "guided", self.values, self.python))

    def test_chef_predictions(self):
        gold = json.loads((ROOT / "cases.json").read_text())
        decisions = json.loads((ROOT / "chef.json").read_text())
        self.assertEqual(decisions, [want for _, want in gold])
        for (text, want), decision in zip(gold, decisions):
            got = execute(text, json.dumps(decision), "guided", self.values, self.python)
            self.assertEqual(got.get("action"), want)

    def test_replay(self):
        from bench import score
        for engine in ["python", "hybrid"]:
            summary = json.loads((ROOT / f"{engine}-report.json").read_text())
            self.assertEqual(len(summary["trials"]), 9)
            for trial in summary["trials"]:
                trace = ROOT / "measured" / (trial["mode"] + "-" + trial["split"] + ".json")
                self.assertEqual(score(trace, trial["split"], self.values, self.python), trial)
                self.assertEqual(trial["wrong_execution"], 0)
