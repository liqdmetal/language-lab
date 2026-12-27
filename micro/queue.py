"""Local review queue for pure reads only. Never store the raw observation or prompt."""
from contextlib import closing
from dataclasses import asdict
import json
import secrets
import sqlite3

from .runtime import BACKENDS, Grant, run, validate


def connect(path):
    db = sqlite3.connect(path, timeout=5)
    db.execute("""CREATE TABLE IF NOT EXISTS reviews (
        id TEXT PRIMARY KEY, revision TEXT NOT NULL, proposal TEXT NOT NULL,
        backend TEXT NOT NULL, state TEXT NOT NULL, event TEXT)""")
    db.execute("""CREATE TABLE IF NOT EXISTS sources (
        id TEXT PRIMARY KEY, identity TEXT NOT NULL, expiry INTEGER)""")
    return db


def enqueue(path, proposal, snap, backend, *, source=None):
    action, error = validate(proposal, snap)
    if error or action.domain != snap.domain or backend not in BACKENDS:
        raise ValueError("no valid action to review")
    key = secrets.token_hex(12)
    with closing(connect(path)) as db, db:
        db.execute("INSERT INTO reviews VALUES (?, ?, ?, ?, 'pending', NULL)",
                   (key, snap.revision, json.dumps(asdict(action)), backend))
        if source is not None:
            if source.snapshot != snap:
                raise ValueError("source does not match snapshot")
            source.check()
            db.execute("INSERT INTO sources VALUES (?, ?, ?)", (key, source.identity, source.expiry))
    return key


def cancel(path, key):
    with closing(connect(path)) as db, db:
        changed = db.execute("UPDATE reviews SET state='cancelled' WHERE id=? AND state='pending'",
                             (key,)).rowcount
        if not changed:
            raise ValueError("no pending review")


def resume(path, key, snap, backend, confirm, *, source=None):
    with closing(connect(path)) as db:
        sql = "SELECT revision, proposal, backend, state, event FROM reviews WHERE id=?"
        row = db.execute(sql, (key,)).fetchone()
        if row is None or (row[0], row[2]) != (snap.revision, backend):
            raise ValueError("unknown review, changed input or different executor")
        binding = db.execute("SELECT identity, expiry FROM sources WHERE id=?", (key,)).fetchone()
        if binding is not None or source is not None:
            if (not binding or not source or source.identity != binding[0] or source.snapshot != snap):
                raise ValueError("source binding missing or changed, start a new review")
            source.check(binding[1])
        if row[3] == "completed":
            return {"delivery": "cached", "event": json.loads(row[4])}
        if row[3] == "started":
            return {"delivery": "unknown"}
        if row[3] != "pending":
            raise ValueError("review closed")
        proposal = json.loads(row[1])
        action, error = validate(proposal, snap)
        if error or action.domain != snap.domain:
            raise ValueError("invalid stored action")
        # Never hold a write lock while waiting for a human.
        if not confirm(action):
            return {"delivery": "pending"}
        with db:
            db.execute("BEGIN IMMEDIATE")
            if db.execute(sql, (key,)).fetchone() != row:
                raise ValueError("review changed during approval")
            if binding:
                source.check(binding[1])
            db.execute("UPDATE reviews SET state='started' WHERE id=?", (key,))
        # Persist intent before entering the executor. A crash leaves an uncertain outcome.
        result = run(proposal, snap, Grant(snap.revision, action), backend)
        with db:
            db.execute("UPDATE reviews SET state='completed', event=? WHERE id=?",
                       (json.dumps(result), key))
        return {"delivery": "executed", "event": result}
