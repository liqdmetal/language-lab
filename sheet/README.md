# Local spreadsheet pilot

Read a CSV with one column named `value` and exactly 12 integer rows. The
host supports sum and arithmetic mean. It never edits the file. A mean is
returned as a reduced fraction when needed. This is a bounded experiment,
not a general spreadsheet assistant.

From the repository root with Python 3.11+:

```sh
python3 sheet/agent.py "Sum rows 2 through 5."
python3 sheet/agent.py "Mean of the last 3 rows." --csv sheet/sample.csv
python3 sheet/agent.py "Delete row 2."
python3 -m unittest discover -s sheet
```

The first command returns 42. Deletion returns a decline. Supported wording
is defined by [parse_request](agent.py). The host rejects unrecognized text,
partial matches, ambiguous ranges, invalid types and model disagreements.
Only the request text goes to an optional local model. Cells never enter a
prompt. The host loads the CSV locally and passes only an authorized slice
to the computation. Do not treat this narrow parser as a general permission
system.

## Results and decision

**Use plain Python for this grammar.** The rules already understand every
supported request. Here an optional model can veto a correct request, but
cannot extend the grammar. Use an out-of-grammar set and user-confirmed
previews to test added coverage before considering wider deployment.

We froze the three prompt strategies before running [20 final cases](final.json).
The first two sets helped develop the strategies. The file named heldout
was inspected during development and is not an independent test. This small
synthetic evaluation does not estimate accuracy on real user traffic.

| Final set | Valid requests completed / 12 | Invalid requests declined / 8 | Median model call | Input + output tokens, entire set |
|---|---:|---:|---:|---:|
| Host rules alone | 12 | 8 | none | 0 |
| Raw JSON proposal | 0 | 8 | 348.48 ms | 1,579 + 237 |
| Examples and constrained JSON | 4 | 8 | 464.78 ms | 3,579 + 175 |
| SUM / MEAN / NONE label | 11 | 8 | 140.65 ms | 939 + 49 |

These are **system** outcomes. A wrong shape counts as a refusal even when
a human could recover the right answer. The label model selected SUM for
some invalid requests. Host checks blocked them. The single missed label
was NONE for “Starting at row 11, total 2 rows.” Across 44 requests the
label system completed 25 of 28 valid tasks. No wrong action was executed
in these samples. Model prompt tokens are API usage counts with repeated
prefixes, not unique uncached tokens.

Chef supplied a separate [batch of 12 predictions](chef.json) from a local
Muse Glimmer 1.5 30B bot. All eight actions and four refusals matched the
first set. Token counts and timings were unavailable. This was one batched
prompt on different hardware, not a direct speed comparison.

### Execution only

| CPU backend | Median | p95 | Process peak RSS |
|---|---:|---:|---:|
| [Python](python-report.json) | 2.16 µs | 2.37 µs | 17.6 MiB |
| [Quod + Edict](hybrid-report.json) | 52.37 µs | 54.10 µs | 33.9 MiB |

Each process timed parsing, authorization, selection, aggregation and result
formatting over 100 repetitions of the 28 valid requests. This excludes
file I/O, inference and compiler setup. Hybrid initialization took 11.28 ms.
Each backend matched all 44 expected decisions. The additional cost includes
the Python to Wasm call and argument conversion. This does not isolate the
speed of any one language.

The [Quod rule](../rows.quod) proves bounds for the full spreadsheet row
limit, not authorization, language understanding or CSV length. The host
separately checks the actual 12-row limit. [Edict](compile.mjs) compiles one
host-written pure sum function with zero imports. This uses compileBrowser,
without Z3 proof of the sum. Inputs are bounded to prevent signed i32 sum
overflow and zero padded to 12 cells. The host computes the exact mean.
Neither model output nor user input becomes executable code.

## Reproduce the optional paths

Measurements used Linux x86-64 on a Ryzen 7 9800X3D, CPU affinity 0–3,
Python 3.12.16, Node 26.13.1, Edict 2.0.0, Quod 1.10.0 and Wasmtime 39.0.0.
Install the [Quod release](https://github.com/quod-lang/quodlang/releases/tag/v1.10.0)
and its included solver, then use an isolated Python environment:

```sh
python3 -m pip install wasmtime==39.0.0
npm install --prefix sheet --ignore-scripts --no-save --no-audit edict-lang@2.0.0
sh sheet/build.sh
python3 sheet/agent.py "Sum rows 2 through 5." --backend hybrid
taskset -c 0-3 python3 sheet/bench.py python --traces sheet/measured
taskset -c 0-3 python3 sheet/bench.py hybrid --traces sheet/measured
```

Tests and replay use [saved synthetic outputs](measured/) and require no
model. To repeat inference, supply your own local llama.cpp server executable
and Qwen3.5-0.8B Q8 GGUF. The exact model SHA-256 is in each trace. The run
used llama.cpp build 13004, greedy decoding, reasoning off, four threads,
a 2,048-token context and GPU offload disabled. The program starts its own
loopback-only server with a temporary key, then stops it. Each split uses
one process with prefix caching. Median calls include local HTTP but exclude
startup. The final label server used about 1.11 GiB peak RSS separately
from the executor and took 407 ms to start. The demo CLI starts a fresh
server per invocation.

```sh
python3 sheet/agent.py "Sum rows 2 through 5." --backend hybrid --model "$MODEL" --server "$SERVER"
mkdir -p replay
for mode in raw guided label; do
  for split in cases heldout final; do
    taskset -c 0-3 python3 sheet/local_model.py "$MODEL" --server "$SERVER" \
      --mode "$mode" --split "$split" > "replay/$mode-$split.json" || exit 1
  done
done
python3 sheet/bench.py hybrid --traces replay
```

The model runner uses Linux process counters. Keep personal requests out of
saved traces. Only the synthetic examples belong in version control.
