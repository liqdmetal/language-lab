"""One local browser session. No workbook paths, model calls, or persistent storage."""
import argparse
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
from pathlib import Path
import secrets
import webbrowser

from book import Book, MAX_FILE, require
from export import copy_with_changes

PAGE = Path(__file__).with_name("index.html").read_bytes()


class Session:
    def __init__(self):
        self.book = None
        self.pending = None
        self.version = None
        self.original = None
        self.edits = 0

    def handle(self, path, data):
        if path == "/open":
            self.pending = self.book = self.original = None
            self.edits = 0
            self.book = Book(data)
            self.original = data
            self.version = secrets.token_hex(12)
            return dict(self.book.grid(self.book.sheets[0]), version=self.version)
        args = json.loads(data)
        require(self.book and args.get("version") == self.version, "Reopen this file before continuing.")
        if path == "/close":
            self.pending = self.book = self.original = None
            self.edits = 0
            return {}
        if path == "/save":
            require(self.edits and self.pending is None, "Review or cancel the pending edit first.")
            return self.book.data
        if path == "/reset":
            name = args["sheet"]
            self.book.sheet(name)
            self.book = Book(self.original)
            self.version = secrets.token_hex(12)
            self.pending = None
            self.edits = 0
            return dict(self.book.grid(name), version=self.version, edits=0)
        if path == "/cancel":
            self.pending = None
            return {}
        if path in ("/export", "/keep"):
            require(self.pending and args.get("token") == self.pending[0], "Review the proposed edit again.")
            _, name, changes = self.pending
            result = copy_with_changes(self.book, name, changes)
            validated = Book(result)
            self.pending = None
            if path == "/keep":
                self.book = validated
                self.edits += len(changes)
                self.version = secrets.token_hex(12)
                return dict(self.book.grid(name), version=self.version, edits=self.edits)
            return result
        self.pending = None
        name = args["sheet"]
        if path == "/grid":
            return self.book.grid(name, int(args["row"]), int(args["col"]))
        require(path == "/ask", "Unknown request.")
        result = self.book.ask(name, args["text"])
        if isinstance(result, list):
            token = secrets.token_hex(16)
            self.pending = token, name, result
            return {"token": token, "changes": [edit.view() for edit in result]}
        return result


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def respond(self, body, kind="application/json", status=200):
        self.send_response(status)
        self.send_header("Content-Type", kind)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("X-Content-Type-Options", "nosniff")
        self.send_header("Cache-Control", "no-store")
        self.send_header("Content-Security-Policy",
                         "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; "
                         "connect-src 'self'; frame-ancestors 'none'; base-uri 'none'")
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if self.path != "/" or self.headers.get("Host") != self.server.address:
            return self.send_error(404)
        self.respond(PAGE, "text/html; charset=utf-8")

    def do_POST(self):
        if (self.headers.get("Host") != self.server.address or
                self.headers.get("Origin") != "http://" + self.server.address or
                self.headers.get("X-Session") != self.server.key):
            return self.send_error(403)
        try:
            length = int(self.headers["Content-Length"])
            require(0 < length <= MAX_FILE, "Choose an .xlsx file under 12 MiB.")
            result = self.server.session.handle(self.path, self.rfile.read(length))
            if isinstance(result, bytes):
                return self.respond(result, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            self.respond(json.dumps(result, allow_nan=False).encode())
        except Exception as exc:
            message = str(exc)[:200] if type(exc) is ValueError else "Unable to process this workbook or command."
            self.respond(json.dumps({"error": message}).encode(), status=400)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--no-browser", action="store_true")
    args = parser.parse_args()
    with HTTPServer(("127.0.0.1", 0), Handler) as server:
        server.address = f"127.0.0.1:{server.server_port}"
        server.session, server.key = Session(), secrets.token_urlsafe(24)
        url = "http://" + server.address + "/#" + server.key
        print("Open", url, flush=True)
        if not args.no_browser:
            webbrowser.open(url)
        try:
            server.serve_forever()
        except KeyboardInterrupt:
            pass
