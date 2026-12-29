# Micro-model action runtime

[Pocket Lab for Android](android/README.md) runs a native, offline subset of this runtime.

[Start a fast local session or retrain the decision trees](TREE.md). The default path runs without a model server.

One CPU model serves three expert prompts. The [request router](ROUTING.md) selects a domain from caller-supplied snapshots and checks the selection. The model receives the user request and a short list of permissible labels, never the observation values. The same interface can later take separate small models. This prototype has no learned router or independent expert weights.

## Decision path

1. [Experts](experts.py) constrain the output of a loopback llama.cpp process to two labels or NONE. Incomplete or unavailable inference produces no action.
2. [Action](runtime.py) combines the label with the host selection. The decoder requires exactly domain, op, first and count. It rejects booleans as integers and ignores no extra fields.
3. [Quod](policy.quod) checks the domain/operation pairing and the 1-based slice against the actual length. The contract covers this integer predicate only. It makes no claim about intent, authorization, compiler correctness or the rest of the system.
4. [The interactive host](ask.py) displays the validated operation and selection. An explicit yes grants that action on the content fingerprint of this immutable snapshot. The synthetic harness uses independently specified grants from [cases](cases.json). A model cannot grant itself permission.
5. The host extracts the approved values or maps roles and control states to indicator bits. [Blood](blood/reduce.blood) or [Edict](../sheet/compile.mjs) sums twelve zero-padded i32 inputs in an import-free Wasmtime instance with memory and fuel limits. Python formats exact means. No dynamic code generation from requests. The optional [Fire](reduce.fire) execution path uses a trusted native program with a two-second timeout. It reads bounded signed integers from stdin. It has no Wasm sandbox. Only use a trusted local build directory.
6. An event captures the action, outcome, result and fingerprints of the snapshot, runtime, generated policy and executed artifact. Replay requires the observation and new permission for successful reads, then compares the recomputed event. It skips inference. Logs are unsigned and may reveal results. Keep them private. Trust the local build and host, never a downloaded binary or a recording as authorization.

## Build and replay

From the repository root on Linux, use Python 3.12, Wasmtime 39.0.0, Quod 1.10.0, Blood 0.0.24, Fire 0.0.3.13 (Linux x64) and Node 26.13.1. Put the compilers on PATH.

```sh
python3 -m pip install wasmtime==39.0.0
npm install --prefix sheet --ignore-scripts --no-save --no-audit edict-lang@2.0.0
sh micro/build.sh
python3 -m micro.record --replay micro/results.json
```

Exact replay requires matching generated files. Rebuild and record a new trial after a compiler or runtime change. Run fresh inference with llama-server on PATH and MODEL set to a local Qwen3.5-0.8B Q8 GGUF.

```sh
python3 -m micro.record --model "$MODEL" > trial.json
python3 -m micro.ask micro/sample.json --first 2 --count 4 --model "$MODEL" > event.json
python3 -m micro.ask micro/sample.json --replay event.json
```

For the interactive example, ask for the total and check the preview before approving. The answer is 42. Use --backend edict or --backend fire on both commands to switch executors. Observation files contain a domain and 1 to 12 values.

| Domain | Values | Operations |
| --- | --- | --- |
| sheet | Integers of magnitude at most 178956970 | SUM, MEAN |
| browser | link, button, other | LINKS, BUTTONS |
| phone | Boolean enabled flags | ENABLED, DISABLED |

These are read-only snapshots. The [observation adapters and deferred review queue](REVIEW.md) can inspect a Playwright region or imported phone dump. There is no click, tap or workbook control. The original Excel app still runs separately.

## First recorded trial

[Results](results.json) contain one pass over nine synthetic prompts. The six supported reads returned the expected answers on all three backends. The model made no usable proposal for a sheet edit. It proposed counts for two state-changing UI requests. Both were denied by the fixture grants. These cases demonstrate why authorization must remain independent of inference. They do not establish model accuracy in production.

Next evaluate blind requests with mixed intent, stale selections and ambiguous scopes before adding writes. Measure proposal errors, inappropriate approvals and completed tasks separately. Compare memory and latency only with the same inputs and authorization rules.

See [experimental checks](lanes/README.md) for Poly, BAML, Promise and Jac.
