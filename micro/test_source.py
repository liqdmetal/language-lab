import json
import os
import subprocess
import sys
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest import TestCase
from unittest.mock import Mock, patch

from .queue import enqueue, resume
from .source import Source


class FreshnessTests(TestCase):
    def setUp(self):
        directory = TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.path = Path(directory.name) / "sheet.json"
        self.db = self.path.with_suffix(".sqlite")
        self.raw = dict(domain="sheet", values=[12, 13], observed_ms=10_000)
        self.path.write_text(json.dumps(self.raw))
        self.op = dict(domain="sheet", op="SUM", first=1, count=2)
        timer = patch("micro.source.now_ms", return_value=11_000)
        self.clock = timer.start()
        self.addCleanup(timer.stop)

    def enqueue(self):
        src = Source.load(self.path, 5)
        return enqueue(self.db, self.op, src.snapshot, "blood", source=src)

    def deliver(self, key, src, confirm=lambda _: True):
        return resume(self.db, key, src.snapshot, "blood", confirm, source=src)

    def test_deadline_persists_on_resume_and_cached_result(self):
        key = self.enqueue()
        src = Source.load(self.path)
        self.assertEqual(self.deliver(key, src)["event"]["result"], "25")
        self.assertEqual(self.deliver(key, src)["delivery"], "cached")
        self.clock.return_value = 15_000
        with self.assertRaisesRegex(ValueError, "expired"):
            self.deliver(key, src)

    def test_different_path_same_bytes(self):
        key = self.enqueue()
        other = self.path.with_name("other.json")
        other.write_bytes(self.path.read_bytes())
        os.utime(other, ns=(self.path.stat().st_atime_ns, self.path.stat().st_mtime_ns))
        with self.assertRaisesRegex(ValueError, "binding"):
            self.deliver(key, Source.load(other), Mock(side_effect=AssertionError))

    def test_change_while_waiting(self):
        key = self.enqueue()
        src = Source.load(self.path)
        def replace(action):
            self.path.write_text(json.dumps(dict(self.raw, values=[12, 14])))
            return True
        with patch("micro.queue.run", side_effect=AssertionError), self.assertRaisesRegex(ValueError, "changed"):
            self.deliver(key, src, replace)

    def test_expiry_during_approval(self):
        key = self.enqueue()
        def expire(action):
            self.clock.return_value = 16_000
            return True
        with self.assertRaisesRegex(ValueError, "expired"):
            self.deliver(key, Source.load(self.path, 3600), expire)

    def test_undated_and_future(self):
        self.path.write_text('{"domain":"phone","values":[true]}')
        self.assertIsNone(Source.load(self.path).check()["age_ms"])
        with self.assertRaisesRegex(ValueError, "unknown"):
            Source.load(self.path, 10).check()
        for bad in (True, -1, 11_001, "100"):
            self.path.write_text(json.dumps(dict(self.raw, observed_ms=bad)))
            with self.assertRaises(ValueError):
                Source.load(self.path).check()

    def test_cli_change_after_prompt(self):
        self.path.write_text('{"domain":"sheet","values":[1,2]}')
        with subprocess.Popen([sys.executable, "-m", "micro.ask", str(self.path), "--rules"],
                              stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
                              text=True) as app:
            app.stdin.write("sum\n")
            app.stdin.flush()
            for line in app.stderr:
                if "Type yes" in line:
                    break
            else:
                self.fail("no approval prompt")
            self.path.write_text('{"domain":"sheet","values":[1,3]}')
            out, err = app.communicate("yes\n", timeout=10)
            self.assertEqual(app.returncode, 2)
            self.assertEqual(out, "")
            self.assertIn("source changed", err)

    def test_raw_csv_and_xml(self):
        csv = self.path.with_suffix(".csv")
        csv.write_text("value\n" + "2\n"*12)
        xml = self.path.with_suffix(".xml")
        xml.write_text('<hierarchy><node clickable="true" enabled="false"/></hierarchy>')
        for path, expected in ((csv, (2,)*12), (xml, (False,))):
            os.utime(path, (10, 10))
            src = Source.load(path, 2)
            self.assertEqual(src.snapshot.values, expected)
            self.assertEqual(src.check()["age_ms"], 1000)
