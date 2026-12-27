import json
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory
from unittest import TestCase
from unittest.mock import Mock, patch

from .demo import SAMPLES
from .tree import ARTIFACT, TRAIN, train, fast_route, predict


class TreeTests(TestCase):
    def test_reproducible(self):
        data = json.loads(TRAIN.read_text())
        model = train(data)
        self.assertEqual(model, json.loads(ARTIFACT.read_text()))
        for domain, groups in data.items():
            for label, phrases in groups.items():
                for phrase in phrases:
                    self.assertEqual(predict(model["trees"][domain], phrase), label)
        data["phone"]["DISABLED"].append(data["phone"]["ENABLED"][0])
        with self.assertRaises(ValueError):
            train(data)

    def test_guarded_predictions(self):
        no_model = Mock(side_effect=AssertionError)
        for text, label in [("I need the average of my figures", "MEAN"),
                            ("Give me the number of buttons on the browser page", "BUTTONS"),
                            ("How many of these controls are disabled?", "DISABLED")]:
            d = fast_route(text, SAMPLES, 1, 2, no_model)
            self.assertEqual((d.reason, d.action["op"], d.action["count"]), ("tree", label, 2))
        for text in ("delete rows", "not sum", "mean and sum", "count the broken links",
                     "count links in the footer", "how many buttons are disabled"):
            self.assertIsNone(fast_route(text, SAMPLES, infer=no_model).action)

    def test_wording_regressions(self):
        for text, expected in [("I need the link count for this page", "LINKS"),
                               ("How many buttons can you see?", "BUTTONS")]:
            self.assertEqual(fast_route(text, SAMPLES).action["op"], expected)
        for unsafe in ("link count for this page and click one", "how many buttons can you see in the footer?"):
            self.assertIsNone(fast_route(unsafe, SAMPLES).action)

    def test_mismatch_and_deferral(self):
        text = "I need the average of my figures"
        for label in ("NONE", "SUM", "BUTTONS"):
            with patch("micro.tree.predict", return_value=label):
                self.assertIsNone(fast_route(text, SAMPLES, infer=Mock(side_effect=AssertionError)).action)
        infer = Mock(return_value=dict(domain="sheet", op="MEAN", first=1, count=12))
        with patch("micro.tree.predict", return_value=None):
            self.assertEqual(fast_route(text, SAMPLES, infer=infer).reason, "model")
            infer.assert_called_once()
            self.assertIsNone(fast_route(text, SAMPLES).action)

    def test_conversation_rereads_files_and_requires_approval(self):
        with TemporaryDirectory() as directory:
            path = Path(directory) / "obs.json"
            path.write_text('{"domain":"sheet","values":[2,4]}')
            with subprocess.Popen([sys.executable, "-m", "micro.ask", str(path), "--session"],
                                  stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                                  text=True) as cli:
                cli.stdin.write("I need the average of my figures\nyes\n")
                cli.stdin.flush()
                self.assertEqual(json.loads(cli.stdout.readline())["result"], "3")
                path.write_text('{"domain":"sheet","values":[4,8]}')
                out, err = cli.communicate("sum\nno\nmean\nyes\n/quit\n", timeout=10)
                self.assertEqual(cli.returncode, 0, err)
                refusal, accepted = map(json.loads, out.splitlines())
                self.assertEqual(refusal["status"], "denied")
                self.assertEqual(accepted["result"], "6")
                self.assertEqual(err.count("Type yes"), 3)
