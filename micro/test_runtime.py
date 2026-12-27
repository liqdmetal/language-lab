from dataclasses import asdict
import json
from unittest import TestCase
from unittest.mock import Mock, patch

from .ask import review
from .demo import SAMPLES, trial
from .experts import propose
from .runtime import Action, Grant, Snapshot, replay, run, policy


class Checks(TestCase):
    def setUp(self):
        self.snap = SAMPLES["sheet"]
        self.action = Action("sheet", "SUM", 2, 4)
        self.obj = asdict(self.action)
        self.grant = Grant(self.snap.revision, self.action)

    def test_contract_edges(self):
        for size in range(0, 14):
            for first in (-1, 0, 1, size, size+1):
                for count in (-1, 0, 1, size, size+1):
                    for domain in range(5):
                        for op in range(8):
                            expected = (1 <= domain <= 3 and (op+1)//2 == domain
                                        and 1 <= size <= 12 and 1 <= first <= size
                                        and 1 <= count <= size-first+1)
                            self.assertEqual(policy.allowed(domain, op, first, count, size), expected)

    def test_bad_shapes(self):
        for proposal in (None, [], {}, dict(self.obj, first=True), dict(self.obj, count=1.0),
                         dict(self.obj, op="DELETE"), dict(self.obj, permission=True)):
            self.assertEqual(run(proposal, self.snap, self.grant)["status"], "invalid")
        for values in ((True,), (2**31,), (), (1,)*13):
            with self.assertRaises(ValueError):
                Snapshot("sheet", values)

    @patch("micro.runtime.execute")
    def test_denials_never_reach_executor(self, execute):
        for obj in (dict(self.obj, op="BUTTONS"), dict(self.obj, count=12),
                    dict(self.obj, first=0), dict(self.obj, count=-1)):
            self.assertEqual(run(obj, self.snap, self.grant)["status"], "rejected")
        for grant in (None, Grant("old", self.action), Grant(self.snap.revision, Action("sheet","MEAN",2,4))):
            self.assertEqual(run(self.obj, self.snap, grant)["status"], "denied")
        wrong = Action("phone", "ENABLED", 1, 2)
        self.assertEqual(run(asdict(wrong), self.snap, Grant(self.snap.revision, wrong))["status"], "denied")
        execute.assert_not_called()

    def test_review(self):
        confirm = Mock(return_value=False)
        self.assertIsNone(review(dict(self.obj, count=90), self.snap, confirm))
        confirm.assert_not_called()
        self.assertIsNone(review(self.obj, self.snap, confirm))
        confirm.return_value = True
        self.assertEqual(review(self.obj, self.snap, confirm), self.grant)

    def test_model_failure(self):
        for label, reason in [("NONE", "stop"), ("LINKS", "stop"), ("SUM", "length"), ("SUM extra", "stop")]:
            req = Mock(return_value={"choices": [{"finish_reason": reason, "message":{"content":label}}]})
            self.assertIsNone(propose(req, "sheet", "test", 1, 2))
        self.assertIsNone(propose(Mock(side_effect=TimeoutError), "sheet", "test", 1, 2))

    def test_replay(self):
        event = run(self.obj, self.snap, self.grant)
        self.assertEqual(event["result"], "42")
        self.assertEqual(replay(json.loads(json.dumps(event)), self.snap, self.grant), event)
        for key in ("artifact", "policy", "result", "host", "revision", "backend"):
            with self.assertRaises(ValueError):
                replay(dict(event, **{key:"changed"}), self.snap, self.grant)
        with self.assertRaises(ValueError):
            replay(event, self.snap, None)

    def test_changed_artifact_does_not_execute(self):
        event = run(self.obj, self.snap, self.grant)
        with patch("micro.runtime.execute") as execute, self.assertRaises(ValueError):
            replay(dict(event, artifact="different"), self.snap, self.grant)
        execute.assert_not_called()

    def test_backends(self):
        for backend in ("blood", "edict", "fire"):
            events = list(trial(backend=backend))
            self.assertEqual([e["result"] for e in events], ["42","16/3",None,"2","2",None,"3","1",None])
            self.assertEqual(list(trial(recorded=events, backend=backend)), events)

    def test_signed_limits(self):
        limit = (2**31 - 1) // 12
        for values in ((-limit,)*12, (limit,)*12, (-limit, limit)*6, (-3,), (0,)):
            snap = Snapshot("sheet", values)
            action = Action("sheet", "SUM", 1, len(values))
            for backend in ("blood", "edict", "fire"):
                result = run(asdict(action), snap, Grant(snap.revision, action), backend)
                self.assertEqual(result["result"], str(sum(values)), backend)

    def test_execution_failure_is_not_success(self):
        with patch("micro.runtime.execute", side_effect=RuntimeError):
            event = run(self.obj, self.snap, self.grant)
            self.assertEqual(event["status"], "executor_error")
            self.assertIsNone(event["result"])
