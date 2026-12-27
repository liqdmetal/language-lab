"""Bounded local observations with explicit age and file identity checks."""
from dataclasses import dataclass
from hashlib import sha256
from io import StringIO
import json
import os
from pathlib import Path
import time

from sheet.agent import read_sheet
from .runtime import Snapshot, digest


def now_ms():
    return time.time_ns() // 1_000_000


def _read(path):
    with path.open("rb") as f:
        before = os.fstat(f.fileno())
        data = f.read(2_000_001)
        after = os.fstat(f.fileno())
    if len(data) > 2_000_000:
        raise ValueError("observation exceeds 2 MB")
    current = path.stat()
    def version(st):
        return st.st_dev, st.st_ino, st.st_size, st.st_mtime_ns, st.st_ctime_ns

    if len(data) != before.st_size or not version(before) == version(after) == version(current):
        raise ValueError("source changed while reading")
    identity = digest([str(path.resolve()), before.st_mtime_ns, sha256(data).hexdigest()])
    return data, identity, before.st_mtime_ns // 1_000_000


@dataclass(frozen=True)
class Source:
    path: Path
    snapshot: Snapshot
    identity: str
    observed_ms: int | None
    clock: str
    max_age: int | None

    @classmethod
    def load(cls, path, max_age=None):
        raw, identity, modified = _read(path)
        suffix = path.suffix.lower()
        if suffix in (".xml", ".csv"):
            if suffix == ".xml":
                from .observe import phone
                snap = phone(raw)
            else:
                snap = Snapshot("sheet", tuple(read_sheet(StringIO(raw.decode("utf-8"), newline=""))))
            observed, clock = modified, "file modified"
        else:
            obj = json.loads(raw)
            if not isinstance(obj, dict) or type(obj.get("values")) is not list:
                raise ValueError("expected a snapshot with a values array")
            snap = Snapshot(obj.get("domain"), tuple(obj["values"]))
            observed = obj.get("observed_ms")
            clock = obj.get("clock", "captured" if observed is not None else "unknown")
            if clock not in ("captured", "file modified", "unknown"):
                raise ValueError("unknown timestamp type")
        if observed is not None and (type(observed) is not int or observed < 0 or clock == "unknown"):
            raise ValueError("invalid observation timestamp")
        if max_age is not None and (type(max_age) is not int or not 0 < max_age <= 2**31-1):
            raise ValueError("max age must be positive seconds within signed 32-bit range")
        return cls(path, snap, identity, observed, clock, max_age)

    @property
    def expiry(self):
        if self.max_age is None:
            return None
        if self.observed_ms is None:
            raise ValueError("source age unknown, capture a timestamped snapshot")
        return self.observed_ms + 1000 * self.max_age

    def check(self, deadline=None):
        if _read(self.path)[1] != self.identity:
            raise ValueError("source changed, request a new review")
        now = now_ms()
        if self.observed_ms is not None and self.observed_ms > now:
            raise ValueError("source timestamp is in the future")
        if any(limit is not None and now >= limit for limit in (self.expiry, deadline)):
            raise ValueError("source expired, refresh it and request a new review")
        return {"clock": self.clock, "observed_ms": self.observed_ms, "checked_ms": now,
                "age_ms": None if self.observed_ms is None else now - self.observed_ms}
