"""Interactive review for bounded local observations. No implicit grants."""
import argparse
import json
from pathlib import Path
from xml.etree.ElementTree import ParseError
import sys

from sheet.local_model import local_server
from .runtime import BACKENDS, Grant, replay, run, validate
from .source import Source
from .experts import propose
from .compact import compact_route
from .tree import fast_route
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
    group = parser.add_mutually_exclusive_group()
    parser.add_argument("--session", action="store_true", help="Keep asking, refreshing inputs each turn")
    parser.add_argument("--also", type=Path, action="append", default=[],
                        help="Additional snapshot from a different domain")
    group.add_argument("--rules", action="store_true", help="Supported grammar without inference")
    group.add_argument("--model", type=Path)
    group.add_argument("--models", type=Path, help="Trusted directory of domain-specific GGUF files")
    group.add_argument("--replay", type=Path)
    group.add_argument("--resume", metavar="ID")
    group.add_argument("--cancel", metavar="ID")
    parser.add_argument("--queue", type=Path, help="Private SQLite file for deferred review")
    parser.add_argument("--max-age", type=int, metavar="SECONDS",
                        help="Reject expired or undated evidence")
    parser.add_argument("--server", default="llama-server")
    parser.add_argument("--first", type=int, default=1)
    parser.add_argument("--count", type=int)
    args = parser.parse_args()
    if args.session and (args.resume or args.replay or args.cancel):
        parser.error("resume, replay and cancel are single operations")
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
    while True:
        try:
            text = None
            if not (args.resume or args.replay):
                prompt = "Ask a question or type /quit." if args.session else "Enter one read-only request."
                print(prompt, file=sys.stderr, flush=True)
                text = input()
                if args.session and text.strip() == "/quit":
                    return
            handle(args, text)
        except EOFError:
            if args.session:
                return
            raise ValueError("request or approval input ended") from None
        except (OSError, ValueError, ParseError) as exc:
            if not args.session:
                raise
            print(json.dumps({"delivery": "stopped", "reason": str(exc)}), flush=True)
        if not args.session:
            return


def handle(args, text):
    snapshots = {}
    sources = {}
    for path in [args.snapshot, *args.also]:
        source = Source.load(path, args.max_age)
        snap = source.snapshot
        if snap.domain in snapshots:
            raise ValueError("choose only one snapshot per domain")
        snapshots[snap.domain] = snap
        sources[snap.domain] = source

    def describe(item):
        age = item.check()["age_ms"]
        stamp = "age unknown" if age is None else f"{item.clock} {age / 1000:.1f}s ago"
        print(f"Source {item.path.name!r}, {stamp}", file=sys.stderr)

    def confirm(question):
        print(question, f"Executor = {args.backend}. Type yes to approve.", file=sys.stderr)
        return input().strip() == "yes"

    if args.resume:
        def approve(action):
            end = action.first + action.count - 1
            return confirm(f"Allow {action.op} on {action.domain} items {action.first}-{end}?")
        describe(source)
        result = resume(args.queue, args.resume, snap, args.backend, approve, source=source)
    elif args.replay:
        describe(source)
        event = json.loads(args.replay.read_text())
        if event["revision"] != snap.revision:
            raise ValueError("observation changed")
        grant = review(event["action"], snap, confirm) if event["status"] == "ok" else None
        source.check()
        result = replay(event, snap, grant, args.backend)
    else:
        def infer(domain, text, first, count):
            sources[domain].check()
            model = args.models / (domain + ".gguf") if args.models else args.model
            if not model.is_file():
                raise ValueError(f"missing model for {domain}")
            with local_server(args.server, model) as (request, _, _):
                return propose(request, domain, text, first, count)

        router = compact_route if args.rules else fast_route
        fallback = infer if args.model or args.models else None
        decision = router(text, snapshots, args.first, args.count, fallback)
        if decision.status != "review":
            print(json.dumps({"delivery": decision.status, "reason": decision.reason}), flush=True)
            return
        snap = snapshots[decision.domain]
        source = sources[decision.domain]
        describe(source)
        proposal = decision.action
        print(f"Selected {snap.domain} via {decision.reason}", file=sys.stderr)
        if args.queue and proposal:
            result = {"delivery": "pending", "id": enqueue(args.queue, proposal, snap, args.backend, source=source),
                      "action": proposal}
        else:
            grant = review(proposal, snap, confirm)
            source.check()
            result = run(proposal, snap, grant, args.backend)
    print(json.dumps(result, sort_keys=True), flush=True)


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, ParseError) as exc:
        print(f"Stopped: {exc}", file=sys.stderr)
        raise SystemExit(2)
