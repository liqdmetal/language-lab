import json
from pathlib import Path
from unittest import TestCase
from unittest.mock import Mock

from .compact import compact_route
from .compare import score
from .demo import SAMPLES


class CompactTests(TestCase):
    def test_development_set_never_loads_model(self):
        cases = json.loads(Path(__file__).with_name("routing_cases.json").read_text())
        report = score(cases, compact_route, Mock(side_effect=AssertionError))
        self.assertEqual(report["counts"], {"correct": 12, "stopped": 12})
        self.assertEqual(report["calls"], 0)

    def test_unsupported_never_sent(self):
        cases = json.loads(Path(__file__).with_name("transfer_cases.json").read_text())
        for _, text, expected in cases:
            if expected == "NONE":
                d = compact_route(text, SAMPLES, infer=Mock(side_effect=AssertionError))
                self.assertIsNone(d.action, text)

    def test_selection_and_unknown_qualifiers(self):
        infer = Mock(side_effect=AssertionError)
        d = compact_route("Please tally the buttons.", SAMPLES, 2, 3, infer)
        self.assertEqual(d.action, dict(domain="browser", op="BUTTONS", first=2, count=3))
        for phrase in ("Count links on page 3", "Count disabled controls on the page",
                       "count links in comments", "count links and send them", "sum blank rows"):
            self.assertIsNone(compact_route(phrase, SAMPLES, infer=infer).action)

    def test_request_with_question_mark_still_routes(self):
        infer = Mock(return_value=dict(domain="phone", op="DISABLED", first=1, count=4))
        d = compact_route("How many of these controls are disabled?", SAMPLES, infer=infer)
        self.assertEqual(d.reason, "model")
        infer.assert_called_once()
