import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import arm
import check


class ArmTests(unittest.TestCase):
    def test_reports_agree_with_each_build(self):
        for variant, expected in [("release", "8"), ("fix", "2"), ("current", "2")]:
            record = json.loads((arm.ROOT / f"arm-{variant}.json").read_text())
            native = "fixed" if variant == "fix" else variant
            other = json.loads((arm.ROOT / f"{native}.json").read_text())
            self.assertEqual(record["firec_sha256"], other["firec_sha256"])
            self.assertEqual(record["android"], record["qemu"])
            self.assertEqual(record["android"]["moving"], [expected] * 3)
            self.assertEqual(record["android"]["rows_passed"], len(check.CASES))

    def test_detect_single_bad_repeat(self):
        responses = iter(["\n".join(map(str, check.EXPECTED)), "2", "8", "2"])
        self.assertEqual(arm.observe(lambda name: next(responses))["status"], "mismatch")

    @patch("arm.run")
    def test_reject_unexpected_directory_without_cleanup(self, run):
        run.side_effect = ["arm64-v8a", "/data/local/tmp/"]
        with self.assertRaises(ValueError):
            arm.device("adb", [])
        self.assertEqual(run.call_count, 2)

    @patch("arm.run")
    def test_corrupt_transfer_cleans_up_before_execution(self, run):
        folder = "/data/local/tmp/language-lab.01234567"
        run.side_effect = ["arm64-v8a", folder, "", "wrong  rows", "", ""]
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "rows"
            path.write_bytes(b"fixture")
            with self.assertRaisesRegex(ValueError, "Transferred"):
                arm.device("adb", [path])
        self.assertEqual(run.call_args_list[-2].args[3:], ("rm", "-f", folder + "/moving", folder + "/rows"))
        self.assertEqual(run.call_args.args[3:], ("rmdir", folder))
        self.assertFalse(any("chmod" in call.args for call in run.call_args_list))
