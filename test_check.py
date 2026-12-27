import unittest
from unittest.mock import patch

import check


class RunnerTests(unittest.TestCase):
    def test_boundaries(self):
        data = dict(zip(check.CASES, check.EXPECTED))
        self.assertEqual(len(data), 100)
        for pair in [(1, check.LAST), (check.LAST, 1), (check.LAST - 1, 2)]:
            self.assertEqual(data[pair], 1)
        for pair in [(0, 1), (1, 0), (check.LAST, 2), (2**32 - 1, 2)]:
            self.assertEqual(data[pair], 0)

    def test_no_missing_extra_or_wrong_results(self):
        lines = list(map(str, check.EXPECTED))
        check.check_lines("\n".join(lines))
        for changed in [lines[:-1], lines + ["1"], ["1"] + lines[1:], []]:
            with self.assertRaises(ValueError):
                check.check_lines("\n".join(changed))

    @patch("check.run", return_value='{"ok":true, "status":"trapped"}')
    def test_zero_requires_return(self, run):
        with self.assertRaises(ValueError):
            check.zero()

    @patch("check.Path.write_bytes")
    @patch("check.run")
    def test_moving_requires_all_repeats(self, run, write):
        run.side_effect = ["", "2", "2", "2", "", "2", "7", "2"]
        self.assertEqual(check.moving()["status"], "mismatch")
        run.side_effect = ["", "2", "2", "2"] * 2
        self.assertEqual(check.moving()["status"], "pass")
