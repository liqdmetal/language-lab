"""Bounded read-only action runtime. Only the host supplies observations and grants."""
from dataclasses import dataclass, asdict
from fractions import Fraction
from functools import lru_cache
from hashlib import sha256
import json
import subprocess
from pathlib import Path

from . import policy

ROOT = Path(__file__).resolve().parents[1]
BACKENDS = {"fire": (ROOT / "micro" / "fire-sum", None),
            "edict": (ROOT / "sheet" / "sum.wasm", "main"),
            "blood": (ROOT / "micro" / "blood.wasm", "sum12")}
DOMAINS = {"sheet": 1, "browser": 2, "phone": 3}
OPS = {"SUM": 1, "MEAN": 2, "LINKS": 3, "BUTTONS": 4, "ENABLED": 5, "DISABLED": 6}


def digest(obj):
    return sha256(json.dumps(obj, sort_keys=True, separators=(",", ":")).encode()).hexdigest()


@dataclass(frozen=True)
class Snapshot:
    domain: str
    values: tuple

    def __post_init__(self):
        if (self.domain not in DOMAINS or type(self.values) is not tuple
                or not 1 <= len(self.values) <= 12):
            raise ValueError("invalid observation")
        for v in self.values:
            if self.domain == "sheet":
                ok = type(v) is int and abs(v) <= (2**31-1)//12
            elif self.domain == "browser":
                ok = type(v) is str and v in ("link", "button", "other")
            else:
                ok = type(v) is bool
            if not ok:
                raise ValueError("invalid observation value")

    @property
    def revision(self):
        return digest(asdict(self))


@dataclass(frozen=True)
class Action:
    domain: str
    op: str
    first: int
    count: int

    def __post_init__(self):
        if (type(self.domain) is not str or self.domain not in DOMAINS
                or type(self.op) is not str or self.op not in OPS
                or type(self.first) is not int or type(self.count) is not int):
            raise ValueError("invalid action type")

    @classmethod
    def decode(cls, obj):
        if type(obj) is not dict or set(obj) != {"domain", "op", "first", "count"}:
            raise ValueError("invalid proposal shape")
        return cls(**obj)


@dataclass(frozen=True)
class Grant:
    revision: str
    action: Action


@lru_cache(maxsize=2)
def module(blob):
    import wasmtime as wasm
    config = wasm.Config()
    config.consume_fuel = True
    engine = wasm.Engine(config)
    compiled = wasm.Module(engine, blob)
    if compiled.imports:
        raise ValueError("executor requires imports")
    return engine, compiled


def execute(action, snapshot, blob, export):
    import wasmtime as wasm
    start = action.first - 1
    cells = snapshot.values[start:start + action.count]
    if action.domain == "browser":
        role = {"LINKS": "link", "BUTTONS": "button"}[action.op]
        cells = tuple(int(v == role) for v in cells)
    elif action.domain == "phone":
        cells = tuple(int(v == (action.op == "ENABLED")) for v in cells)
    if export is None:
        # This is a trusted local native binary, not a sandbox. No user-supplied paths.
        output = subprocess.run([BACKENDS["fire"][0]], input=" ".join(map(str, cells)) + "\n",
                                capture_output=True, text=True, check=True, timeout=2).stdout
        total = int(output)
        if str(total) != output or not -(2**31) <= total < 2**31:
            raise ValueError("invalid native result")
    else:
        engine, compiled = module(blob)
        store = wasm.Store(engine)
        store.set_fuel(100_000)
        store.set_limits(memory_size=16 * 1024**2)
        add = wasm.Instance(store, compiled, []).exports(store)[export]
        total = add(store, *cells, *([0] * (12 - len(cells))))
    return str(Fraction(total, action.count if action.op == "MEAN" else 1))


def validate(proposal, snapshot):
    try:
        action = Action.decode(proposal)
    except ValueError:
        return None, "invalid"
    if not policy.allowed(DOMAINS[action.domain], OPS[action.op], action.first,
                          action.count, len(snapshot.values)):
        return action, "rejected"
    return action, None


def run(proposal, snapshot, grant, backend="blood", *, expected=None):
    event = dict(version=2, revision=snapshot.revision, action=None, result=None,
                 policy=sha256(Path(policy.__file__).read_bytes()).hexdigest(),
                 host=sha256(Path(__file__).read_bytes()).hexdigest(), artifact=None)
    event["backend"] = backend
    if expected is not None and any(expected.get(k) != event[k] for k in ("host", "policy")):
        raise ValueError("runtime or policy changed")
    action, error = validate(proposal, snapshot)
    if action:
        event["action"] = asdict(action)
    if error:
        return dict(event, status=error)
    if (grant is None or grant.revision != snapshot.revision or
            action.domain != snapshot.domain or action != grant.action):
        return dict(event, status="denied")
    try:
        path, export = BACKENDS[backend]
        blob = path.read_bytes()
        event["artifact"] = sha256(blob).hexdigest()
        if expected is not None and expected.get("artifact") != event["artifact"]:
            return dict(event, status="artifact_changed")
        result = execute(action, snapshot, blob, export)
    except Exception:
        return dict(event, status="executor_error")
    return dict(event, status="ok", result=result)


def replay(event, snapshot, grant, backend='blood'):
    """Caller supplies a fresh grant. Never infer authority from a recording."""
    if event.get("revision") != snapshot.revision or event.get("version") != 2:
        raise ValueError("snapshot or schema changed")
    if event.get("backend") != backend:
        raise ValueError("executor changed")
    actual = run(event["action"], snapshot, grant, backend, expected=event)
    if actual["status"] != "ok" and event["status"] == "ok":
        raise ValueError("execution no longer authorized or available")
    if digest(actual) != digest(event):
        raise ValueError("replay mismatch")
    return actual
