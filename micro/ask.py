"""Interactive review for bounded local observations. No implicit grants."""
import argparse
import json
from pathlib import Path
import sys

from sheet.local_model import local_server
from .runtime import BACKENDS, Grant, Snapshot, replay, run, validate
from .experts import propose
from .compact import compact_route
from .queue import enqueue, resume, cancel


def review(proposal, snap, confirm):
    action, error = validate(proposal, snap)
    if error or action.domain != snap.domain:
        return None
    end = action.first + action.count - 1
    question = f"Allow {action.op} on {action.domain} items {action.first}-{end} of {len(snap.values)}?"
    if confirm(question):
        return Grant(snap.revision, action)
    return None


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("snapshot", type=Path, help="JSON with domain and values")
    parser.add_argument("--backend", choices=BACKENDS, default="blood")
    group = parser.add_mutually_exclusive_group(required=True)
    parser.add_argument("--also", type=Path, action="append", default=[],
                        help="Additional snapshot from a different domain")
    group.add_argument("--rules", action="store_true", help="Supported grammar without inference")
    group.add_argument("--model", type=Path)
    group.add_argument("--models", type=Path, help="Trusted directory of domain-specific GGUF files")
    group.add_argument("--replay", type=Path)
    group.add_argument("--resume", metavar="ID")
    group.add_argument("--cancel", metavar="ID")
    parser.add_argument("--queue", type=Path, help="Private SQLite file for deferred review")
    parser.add_argument("--server", default="llama-server")
    parser.add_argument("--first", type=int, default=1)
    parser.add_argument("--count", type=int)
    args = parser.parse_args()
    if (args.resume or args.cancel) and not args.queue:
        parser.error("provide --queue for saved reviews")
    if args.replay and args.queue:
        parser.error("replay is separate from the review queue")
    if args.cancel:
        cancel(args.queue, args.cancel)
        print(json.dumps({"delivery": "cancelled"}))
        return
    if args.also and (args.resume or args.replay):
        parser.error("select one snapshot for resume or replay")
    snapshots = {}
    for path in [args.snapshot, *args.also]:
        obj = json.loads(path.read_text())
        if type(obj.get("values")) is not list:
            parser.error("expected values array")
        snap = Snapshot(obj["domain"], tuple(obj["values"]))
        if snap.domain in snapshots:
            parser.error("choose only one snapshot per domain")
        snapshots[snap.domain] = snap

    def confirm(question):
        print(question, f"Executor = {args.backend}. Type yes to approve.", file=sys.stderr)
        return input().strip() == "yes"

    if args.resume:
        def approve(action):
            end = action.first + action.count - 1
            return confirm(f"Allow {action.op} on {action.domain} items {action.first}-{end}?")
        result = resume(args.queue, args.resume, snap, args.backend, approve)
    elif args.replay:
        event = json.loads(args.replay.read_text())
        if event["revision"] != snap.revision:
            parser.error("observation changed")
        grant = review(event["action"], snap, confirm) if event["status"] == "ok" else None
        result = replay(event, snap, grant, args.backend)
    else:
        def infer(domain, text, first, count):
            model = args.models / (domain + ".gguf") if args.models else args.model
            if not model.is_file():
                parser.error(f"missing model for {domain}")
            with local_server(args.server, model) as (request, _, _):
                return propose(request, domain, text, first, count)

        print("Enter one read-only request.", file=sys.stderr)
        decision = compact_route(input(), snapshots, args.first, args.count, None if args.rules else infer)
        if decision.status != "review":
            print(json.dumps({"delivery": decision.status, "reason": decision.reason}))
            return
        snap = snapshots[decision.domain]
        proposal = decision.action
        print(f"Selected {snap.domain} via {decision.reason}", file=sys.stderr)
        if args.queue and proposal:
            result = {"delivery": "pending", "id": enqueue(args.queue, proposal, snap, args.backend),
                      "action": proposal}
        else:
            grant = review(proposal, snap, confirm)
            result = run(proposal, snap, grant, args.backend)
    print(json.dumps(result, sort_keys=True))


if __name__ == "__main__":
    main()
