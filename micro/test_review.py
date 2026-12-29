from pathlib import Path
from tempfile import TemporaryDirectory
from unittest import TestCase
from unittest.mock import Mock, patch

from .demo import SAMPLES
from .observe import phone
from .queue import cancel, enqueue, resume
from .runtime import Snapshot


class ReviewTests(TestCase):
    def setUp(self):
        tmp = TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.db = Path(tmp.name) / "test.sqlite"
        self.snap = SAMPLES["browser"]
        self.obj = dict(domain="browser", op="LINKS", first=1, count=5)
        self.key = enqueue(self.db, self.obj, self.snap, "blood")

    def deliver(self, approve=lambda _: True):
        return resume(self.db, self.key, self.snap, "blood", approve)

    def test_duplicate_returns_saved_result(self):
        self.assertEqual(self.deliver(lambda _: False)["delivery"], "pending")
        result = self.deliver()
        self.assertEqual(result["event"]["result"], "2")
        with patch("micro.queue.run", side_effect=AssertionError):
            self.assertEqual(self.deliver(Mock(side_effect=AssertionError)),
                             dict(delivery="cached", event=result["event"]))

    def test_cancel_during_review(self):
        def revoke(action):
            cancel(self.db, self.key)
            return True
        with self.assertRaises(ValueError):
            self.deliver(revoke)
        with self.assertRaises(ValueError):
            self.deliver()

    def test_interrupted_execution_is_never_repeated(self):
        with patch("micro.queue.run", side_effect=RuntimeError):
            with self.assertRaises(RuntimeError):
                self.deliver()
        with patch("micro.queue.run", side_effect=AssertionError):
            self.assertEqual(self.deliver(), {"delivery":"unknown"})

    def test_failed_execution_is_recorded(self):
        with patch("micro.queue.run", return_value={"status":"executor_error"}):
            self.assertEqual(self.deliver()["event"]["status"], "executor_error")
        self.assertEqual(self.deliver()["delivery"], "cached")

    def test_changed_source_or_executor(self):
        for snap, backend in [(Snapshot("browser", ("button",)*5), "blood"), (self.snap, "fire")]:
            with self.assertRaises(ValueError):
                resume(self.db, self.key, snap, backend, Mock(side_effect=AssertionError))

    def test_phone(self):
        xml = b'<hierarchy><node text="private" clickable="true" enabled="false"/><node clickable="false"/></hierarchy>'
        self.assertEqual(phone(xml), Snapshot("phone", (False,)))
        with self.assertRaises(ValueError):
            phone(xml.replace(b"false", b"unknown"))
        with self.assertRaises(ValueError):
            phone(b"<!DOCTYPE hierarchy>"+xml)
