from unittest import TestCase
from unittest.mock import Mock

from .demo import SAMPLES
from .router import route


class RoutingTests(TestCase):
    def test_no_model_for_exact_commands(self):
        for phrase, domain, op in [
            ("SUM", "sheet", "SUM"), ("average", "sheet", "MEAN"),
            ("Count links.", "browser", "LINKS"), ("count buttons", "browser", "BUTTONS"),
            ("count enabled controls", "phone", "ENABLED"),
            ("count disabled controls", "phone", "DISABLED"),
        ]:
            result = route(phrase, SAMPLES, infer=Mock(side_effect=AssertionError))
            self.assertEqual(result.reason, "rules")
            self.assertEqual(result.action, dict(domain=domain, op=op, first=1,
                                                 count=len(SAMPLES[domain].values)))

    def test_ambiguity_and_writes_do_not_load_model(self):
        for text in ("delete rows", "click payment button", "enable disabled controls",
                     "send the sum", "count links then tap them", "open browser links"):
            self.assertEqual(route(text, SAMPLES, infer=Mock(side_effect=AssertionError)).status, "blocked")
        for text in ("count", "how many links and buttons", "count phone links", "not sum",
                     "sum the last rows", "average rows 3-4", "mean plus sum", "buttons",
                     "count enabled disabled controls", "sum; mean", "x" * 257,
                     "count broken links", "how many disabled controls yesterday",
                     "sum values above zero", "count hidden buttons"):
            self.assertEqual(route(text, SAMPLES, infer=Mock(side_effect=AssertionError)).status,
                             "clarify", text)

    def test_no_cross_domain_fallback(self):
        missing = {"sheet": SAMPLES["sheet"]}
        self.assertEqual(route("count links", missing).status, "clarify")
        for first, count in [(True, 2), (1, False), (0, 1), (2, 12)]:
            self.assertEqual(route("sum", missing, first, count).status, "clarify")

    def test_bound_selection_and_disagreement(self):
        text = "How many links are visible?"
        valid = dict(domain="browser", op="LINKS", first=2, count=3)
        infer = Mock(return_value=valid)
        result = route(text, SAMPLES, 2, 3, infer)
        self.assertEqual(result.action, valid)
        infer.assert_called_once_with("browser", text, 2, 3)
        for bad in (dict(valid, op="BUTTONS"), dict(valid, domain="phone", op="ENABLED"),
                    dict(valid, first=1), dict(valid, count=4), dict(valid, grant=True), None):
            decision = route(text, SAMPLES, 2, 3, Mock(return_value=bad))
            self.assertEqual(decision.status, "clarify")
            self.assertIsNone(decision.action)
