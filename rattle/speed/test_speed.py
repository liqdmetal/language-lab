"""Checks for the frozen prefix_trie speed fixture and parity harness.

These tests do not build or run real Rust/Rattle binaries and do not
measure time.  They verify the preregistration hashes, the recorded
Preview 4 evidence, the independent oracle, the deterministic inputs, and
the strict parity harness using synthetic commands only.

  python3 -m unittest -v test_speed
"""
import json
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from fixture import gen_fixture, oracle
import measure
import parity

ROOT = Path(__file__).resolve().parent
PREREG_PATH = ROOT / "preregistration.json"
EDGES = ROOT / "fixture" / "edges.in"
SMALL = ROOT / "fixture" / "small.in"
FULL_SHA = "69a03e6ea44f45d0768da973501936b1fb00d2f180bc752e1e91b724a159683f"


def sha(path: Path) -> str:
    return parity.sha256_file(path)


class PreregistrationTests(unittest.TestCase):
    def setUp(self):
        self.prereg = json.loads(PREREG_PATH.read_text(encoding="utf-8"))

    def test_frozen_before_measurement(self):
        self.assertEqual(self.prereg["schema"], "language-lab-speed-prereg/1")
        self.assertEqual(self.prereg["status"], "frozen_before_measurement")
        self.assertIs(self.prereg["measured"], False)
        self.assertIs(self.prereg["local_builds_performed"], False)
        self.assertIs(self.prereg["timing_data_collected"], False)
        self.assertEqual(self.prereg["deviations"], [])
        self.assertIn("not a pass", self.prereg["parity_gate"]["no_empty_pass"])

    def test_every_pinned_file_matches(self):
        for rel, digest in self.prereg["fixture_files"].items():
            path = ROOT / rel
            self.assertTrue(path.is_file(), rel)
            self.assertEqual(sha(path), digest, rel)
        source = ROOT / self.prereg["workload"]["source_path"]
        self.assertEqual(sha(source), self.prereg["workload"]["source_sha256"])
        self.assertEqual(self.prereg["workload"]["source_sha256"],
                         self.prereg["workload"]["upstream_sha256"])

    def test_registered_edges_and_small(self):
        inputs = self.prereg["inputs"]
        for name in ("edges", "small"):
            item = inputs[name]
            path = ROOT / item["path"]
            data = path.read_bytes()
            self.assertEqual(parity.sha256_bytes(data), item["sha256"], name)
            expected = oracle.expected_bytes(data)
            self.assertEqual(expected.decode("ascii"), item["expected_text"], name)
            self.assertEqual(parity.sha256_bytes(expected), item["expected_sha256"], name)
            self.assertEqual((ROOT / item["expected_path"]).read_bytes(), expected, name)
        self.assertEqual(inputs["edges"]["expected_text"], "14 5 21\n")
        self.assertEqual(inputs["small"]["expected_text"], "2271 60 12326\n")
        dictionary, queries = oracle.parse(SMALL.read_bytes())
        self.assertEqual(len(dictionary), inputs["small"]["dictionary_entries"])
        self.assertEqual(len(queries), inputs["small"]["query_prefix_lines"])

    def test_small_input_is_reproducible(self):
        self.assertEqual(gen_fixture.generate(0.01), SMALL.read_bytes())

    def test_full_input_matches_pinned_hash_and_output(self):
        item = self.prereg["inputs"]["full"]
        data = gen_fixture.generate(1.0)
        self.assertEqual(parity.sha256_bytes(data), item["sha256"])
        self.assertEqual(parity.sha256_bytes(data), FULL_SHA)
        info = gen_fixture.summary(1.0, data)
        for key in ("scale", "dictionary_entries", "query_sequences",
                    "query_prefix_lines", "bytes", "sha256"):
            self.assertEqual(info[key], item[key], key)
        expected = oracle.expected_bytes(data)
        self.assertEqual(expected.decode("ascii"), item["expected_text"])
        self.assertEqual(parity.sha256_bytes(expected), item["expected_sha256"])
        self.assertEqual(expected, b"224911 6000 100207506\n")

    def test_full_input_is_not_committed(self):
        self.assertFalse((ROOT / "fixture" / "full.in").exists())
        self.assertIs(self.prereg["inputs"]["full"]["committed"], False)

    def test_preview4_registration_digest_and_summary(self):
        preview = json.loads((ROOT / "preview4.json").read_text(encoding="utf-8"))
        self.assertEqual(preview["registration"], sha(PREREG_PATH))
        names = self.prereg["measurement_plan"]["primary_run_variants"]
        self.assertEqual(len(preview["samples"]), len(names) * 22)
        self.assertTrue(all(s["match"] and s["exit"] == 0
                            for s in preview["samples"]))
        summary = measure.summary(preview["samples"], names)
        self.assertEqual(summary["arms"], preview["arms"])
        self.assertEqual(summary["comparisons"], preview["comparisons"])


class OracleTests(unittest.TestCase):
    def test_edges_known_answer(self):
        self.assertEqual(oracle.expected_text(EDGES.read_bytes()), "14 5 21\n")

    def test_duplicates_shared_prefixes_and_empty_query(self):
        data = b"a\na\nab\n\na\nab\nac\n\na\nq\n"
        # prefix a: 3 entries (a, a, ab); prefix ab: 1 entry.
        # queries: a +3, ab +1, ac miss, empty miss, a +3, q miss -> 6 3 7.
        self.assertEqual(oracle.expected_text(data), "6 3 7\n")

    def test_empty_dictionary_matches_rust_lines(self):
        self.assertEqual(oracle.expected_text(b"\n\na\n"), "1 1 0\n")

    def test_invalid_inputs_are_rejected(self):
        for data in (b"abc\n", b"\xc3\xa9\n\na\n", b"a\n\na\n".replace(b"\n", b"\r\n"),
                     b"A\n\na\n", b"a\n\nA\n", b"a1\n\na\n"):
            with self.assertRaises(ValueError, msg=repr(data)):
                oracle.expected_text(data)

    def test_oracle_never_times_or_builds(self):
        source = (ROOT / "fixture" / "oracle.py").read_text(encoding="utf-8")
        for forbidden in ("import time", "import subprocess", "perf_counter"):
            self.assertNotIn(forbidden, source)


class ParityHarnessTests(unittest.TestCase):
    @staticmethod
    def fake(output: bytes, rc: int = 0):
        code = f"import sys;sys.stdout.buffer.write({output!r});sys.exit({rc})"
        return [sys.executable, "-c", code]

    def test_two_synthetic_arms_pass(self):
        report = parity.run_parity(EDGES, [
            ("rattle-O3", self.fake(b"14 5 21\n")),
            ("rust-release-v3-checked", self.fake(b"14 5 21\n")),
        ])
        self.assertEqual(report["status"], "pass")
        self.assertEqual([a["status"] for a in report["arms"]], ["pass", "pass"])
        self.assertEqual(report["expected"]["text"], "14 5 21\n")
        self.assertEqual(report["input"]["profile"], "edges")
        self.assertEqual(report["preregistration"]["sha256"], sha(PREREG_PATH))

    def test_each_arm_is_checked_against_oracle_not_first_arm(self):
        report = parity.run_parity(EDGES, [
            ("good", self.fake(b"14 5 21\n")),
            ("same-wrong", self.fake(b"14 5 20\n")),
            ("also-wrong", self.fake(b"14 5 20\n")),
        ])
        self.assertEqual(report["status"], "fail")
        self.assertEqual(report["arms"][0]["status"], "pass")
        self.assertEqual(report["arms"][1]["status"], "fail")
        self.assertIn("differs at byte", report["arms"][1]["error"])
        self.assertEqual(report["arms"][1]["first_diff_byte"], 6)
        self.assertEqual(report["arms"][1]["expected_sha256"],
                         parity.sha256_bytes(b"14 5 21\n"))
        self.assertEqual(report["arms"][1]["stdout_sha256"],
                         parity.sha256_bytes(b"14 5 20\n"))
        self.assertEqual(report["arms"][2]["status"], "fail")

    def test_strict_byte_comparison(self):
        for bad in (b"", b"14 5 20\n", b"14 5 21", b"14 5 21\n\n",
                    b"14 5 21 \n", b"14 5 21\r\n", b" 14 5 21\n"):
            with self.assertRaises(ValueError, msg=repr(bad)):
                parity.compare_output(bad, b"14 5 21\n")
            report = parity.run_parity(EDGES, [("bad", self.fake(bad))])
            self.assertEqual(report["status"], "fail", repr(bad))

    def test_nonzero_exit_fails_even_with_expected_output(self):
        report = parity.run_parity(EDGES, [("crash", self.fake(b"14 5 21\n", 3))])
        self.assertEqual(report["status"], "fail")
        self.assertEqual(report["arms"][0]["exit_code"], 3)
        self.assertIn("non-zero", report["arms"][0]["error"])

    def test_missing_binary_is_blocked_not_pass(self):
        missing = str(ROOT / "fixture" / "no-such-prefix-trie-binary")
        report = parity.run_parity(EDGES, [("missing", [missing])])
        self.assertEqual(report["status"], "blocked")
        self.assertEqual(report["arms"][0]["status"], "blocked")
        mixed = parity.run_parity(EDGES, [
            ("good", self.fake(b"14 5 21\n")),
            ("missing", [missing]),
        ])
        self.assertEqual(mixed["status"], "blocked")

    def test_no_arms_is_blocked_not_pass(self):
        report = parity.run_parity(EDGES, [])
        self.assertEqual(report["status"], "blocked")
        self.assertEqual(report["arms"], [])
        self.assertIn("nothing was compared", report["error"])

    def test_unregistered_input_is_refused_before_running_arms(self):
        with tempfile.TemporaryDirectory() as tmp:
            tampered = Path(tmp) / "tampered.in"
            tampered.write_bytes(SMALL.read_bytes() + b"q\n")
            marker = Path(tmp) / "ran.txt"
            code = f"open({str(marker)!r}, 'w').write('ran')"
            with self.assertRaises(parity.NotComparable):
                parity.run_parity(tampered, [("arm", [sys.executable, "-c", code])])
            self.assertFalse(marker.exists())

    def test_unfrozen_preregistration_is_refused(self):
        with tempfile.TemporaryDirectory() as tmp:
            changed = json.loads(PREREG_PATH.read_text(encoding="utf-8"))
            changed["measured"] = True
            path = Path(tmp) / "prereg.json"
            path.write_text(json.dumps(changed), encoding="utf-8")
            with self.assertRaises(parity.NotComparable):
                parity.load_prereg(path)

    def test_changed_pinned_file_is_not_comparable(self):
        changed = json.loads(PREREG_PATH.read_text(encoding="utf-8"))
        changed["fixture_files"]["fixture/prefix_trie.rs"] = "0" * 64
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "prereg.json"
            path.write_text(json.dumps(changed), encoding="utf-8")
            with self.assertRaises(parity.NotComparable):
                parity.load_prereg(path)
        with self.assertRaises(parity.NotComparable):
            parity.run_parity(EDGES, [("good", self.fake(b"14 5 21\n"))],
                              prereg=changed)

    def test_report_has_no_timing_fields(self):
        report = parity.run_parity(EDGES, [("good", self.fake(b"14 5 21\n"))])
        forbidden = {"elapsed", "elapsed_ns", "seconds", "wall", "cpu_time",
                     "duration", "median", "timing"}
        def keys(value):
            if isinstance(value, dict):
                for key, child in value.items():
                    yield key
                    yield from keys(child)
            elif isinstance(value, list):
                for child in value:
                    yield from keys(child)
        self.assertFalse(forbidden & set(keys(report)))

    def test_cli_blocked_exit_code_and_json(self):
        missing = str(ROOT / "fixture" / "no-such-prefix-trie-binary")
        done = subprocess.run(
            [sys.executable, str(ROOT / "parity.py"), "run",
             "--input", str(EDGES), "--arm", "missing=" + missing],
            capture_output=True, text=True, check=False,
        )
        self.assertEqual(done.returncode, 2)
        report = json.loads(done.stdout)
        self.assertEqual(report["status"], "blocked")


if __name__ == "__main__":
    unittest.main()
