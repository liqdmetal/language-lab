import io
import json
import unittest
from unittest.mock import patch

import check


class RunnerTests(unittest.TestCase):
    @patch("check.sys.argv", ["check.py", "rattle"])
    @patch("check.run")
    def test_rattle_proof_and_replays(self, run):
        answers = "\n".join(map(str, check.EXPECTED))
        run.side_effect = ["kit", "", "", "", answers, answers, answers]
        with patch("sys.stdout", new_callable=io.StringIO) as output:
            self.assertEqual(check.main(), 0)
        report = json.loads(output.getvalue())["checks"]["rattle"]
        self.assertEqual((report["cases"], report["repeats"]), (100, 3))
        self.assertEqual(run.call_args_list[1].args, ("cargo-rattle", "prove"))
        self.assertEqual(run.call_args_list[2].args, ("./target/prove/bin/rows",))

        run.side_effect = ["kit", "", "", "", answers, answers, "1" + answers[1:]]
        with patch("sys.stdout", new_callable=io.StringIO), patch("sys.stderr", new_callable=io.StringIO) as err:
            self.assertEqual(check.main(), 2)
        self.assertIn("replay 3: (0, 0)", err.getvalue())

    @patch("check.sys.argv", ["check.py", "rattle"])
    @patch("check.run", side_effect=["kit", RuntimeError("proof failed")])
    def test_rattle_stops_before_execution_when_proof_fails(self, run):
        with patch("sys.stdout", new_callable=io.StringIO), patch("sys.stderr", new_callable=io.StringIO):
            self.assertEqual(check.main(), 2)
        self.assertEqual(run.call_count, 2)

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
