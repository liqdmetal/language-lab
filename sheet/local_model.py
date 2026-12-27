"""Start an isolated CPU llama.cpp server for a single local trial."""
import argparse
import contextlib
import hashlib
import json
import os
from pathlib import Path
import secrets
import socket
import subprocess
import time
import urllib.request

ROOT = Path(__file__).resolve().parent
PROMPT = "Read-only sheet, 12 integer rows numbered 1..12, one column. Return only JSON [op,first,count] with op \"sum\" or \"mean\". Count includes both endpoints. Return null for requests that are ambiguous, unsupported, or outside the sheet. Request: "


@contextlib.contextmanager
def local_server(executable, model):
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    key = secrets.token_hex(24)
    args = [executable, "-m", str(model), "--host", "127.0.0.1", "--port", str(port),
            "--device", "none", "-ngl", "0", "-t", "4", "-tb", "4", "-c", "2048",
            "-np", "1", "--reasoning", "off", "--no-webui", "--api-key", key]
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))

    def request(route, data=None):
        req = urllib.request.Request(f"http://127.0.0.1:{port}/{route}",
                                     data=None if data is None else json.dumps(data).encode(),
                                     headers={"Content-Type": "application/json",
                                              "Authorization": "Bearer " + key})
        with opener.open(req, timeout=60) as response:
            return json.load(response)

    start = time.perf_counter()
    proc = subprocess.Popen(args, env=dict(os.environ, CUDA_VISIBLE_DEVICES="-1"),
                            stdout=subprocess.DEVNULL)
    try:
        while time.perf_counter() - start < 90:
            if proc.poll() is not None:
                raise RuntimeError("llama-server exited before readiness")
            try:
                if request("health").get("status") == "ok":
                    break
            except OSError:
                pass
            time.sleep(0.1)
        else:
            raise TimeoutError("model load")
        yield request, proc.pid, round((time.perf_counter() - start) * 1000)
    finally:
        proc.terminate()
        try:
            proc.wait(timeout=10)
        except subprocess.TimeoutExpired:
            proc.kill()
            proc.wait()


def propose(request, text, mode="guided"):
    payload = dict(messages=[dict(role="user", content=PROMPT + text)],
                   temperature=0, max_tokens=40, seed=42)
    if mode == "label":
        payload["messages"][0]["content"] = (
            "Choose the operation requested. Respond only SUM for total or addition, "
            "MEAN for arithmetic average, or NONE for all other actions.\n" + text)
        payload["grammar"] = 'root ::= "SUM" | "MEAN" | "NONE"'
    if mode == "guided":
        payload["grammar"] = (ROOT / "format.txt").read_text()
        payload["messages"][0]["content"] = (PROMPT.removesuffix("Request: ") +
            (ROOT / "examples.txt").read_text().strip() + " " + text)
    start = time.perf_counter()
    result = request("v1/chat/completions", payload)
    elapsed = round((time.perf_counter() - start) * 1000, 2)
    choice = result["choices"][0]
    if choice["finish_reason"] != "stop":
        raise ValueError("incomplete response")
    return dict(request=text, proposal=choice["message"]["content"],
                milliseconds=elapsed, usage={k: result["usage"][k] for k in
                                             ("prompt_tokens", "completion_tokens")})


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("model", type=Path)
    parser.add_argument("--server", default="llama-server")
    parser.add_argument("--request", help="Single request instead of the synthetic corpus")
    parser.add_argument("--mode", choices=["raw", "guided", "label"], default="label")
    parser.add_argument("--split", choices=["cases", "heldout", "final"], default="cases")
    args = parser.parse_args()
    texts = [args.request] if args.request is not None else [
        text for text, _ in json.loads((ROOT / (args.split + ".json")).read_text())]
    with local_server(args.server, args.model) as (call, pid, startup):
        rows = [propose(call, text, args.mode) for text in texts]
        peak = next(int(line.split()[1]) for line in Path(f"/proc/{pid}/status").read_text()
                    .splitlines() if line.startswith("VmHWM:"))
    with args.model.open("rb") as f:
        digest = hashlib.file_digest(f, "sha256").hexdigest()
    print(json.dumps(dict(mode=args.mode, model_sha256=digest, startup_ms=startup,
                          server_peak_rss_kib=peak, rows=rows), indent=2))
