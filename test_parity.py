import json
import unittest

from parity import CASES, LAST, ROOT, compare, corpus


class ParityTests(unittest.TestCase):
    def test_includes_signed_and_last_row_boundaries(self):
        cases = corpus()
        self.assertEqual(len(cases), len(set(cases)))
        self.assertTrue(set(CASES).issubset(cases))
        for pair in [(-1, 1), (2, -1), (LAST, 1), (LAST, 2), (2, LAST - 1)]:
            self.assertIn(pair, cases)

    def test_strict_output(self):
        pairs = [(LAST, 1), (LAST, 2)]
        self.assertEqual(compare("1\n0\n", pairs), 2)
        for output in ["", "1", "0\n0", "1\n0\n1", "1\nfalse"]:
            with self.assertRaises(ValueError):
                compare(output, pairs)

    def test_evidence_covers_full_corpus(self):
        report = json.loads((ROOT / "parity.json").read_text())
        self.assertEqual(set(report["matched"]), {
            "quod-python", "quod-rust", "intent-js", "intent-rust", "jac-source", "jac-sealed"})
        self.assertEqual(set(report["matched"].values()), {len(corpus())})
        self.assertEqual(report["verification"]["quod_original"], "verified")
        self.assertEqual(report["verification"]["quod_off_by_one"], "counterexample")
