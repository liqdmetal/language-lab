# Fast local decisions

Run the [core build](README.md) first. Start a session from the repository root with no model file or network service.

```sh
python3 -m micro.ask micro/sample.json --session
```

Try "I need the average of my figures", review the range and type yes. Try "sum" next. Type /quit at the request prompt to leave. Each turn reloads the supplied files. A change during approval stops that read. See [source age limits](REVIEW.md) for --max-age, and use --also to add a different domain. No approval carries over. A session keeps the interpreter, learned trees and compiled Wasm module warm. No training occurs on private requests.

## Train and verify

```sh
python3 -m micro.tree
python3 -m micro.tree --check
python3 -m unittest micro.test_tree
python3 -m micro.bench_tree
```

Edit [labeled examples](train_cases.json) only after reviewing corrections. The trainer builds a binary tree per domain using token presence and Gini impurity. It drops filler words, deduplicates identical feature sets, rejects conflicting labels and caps depth at eight. The [JSON artifact](tree.json) contains split words and leaf support, so never feed the trainer confidential text. The check regenerates the trees and compares the full artifact.

The CLI uses exact commands and a compact grammar first. For unresolved but recognized phrasing the tree can suggest a label. The host checks that the label agrees with the domain, single operation cue and exact selected range. NONE stops, as does a conflicting suggestion. A mixed leaf or fewer than three examples can defer to a supplied --model or --models. The current artifact has only pure leaves meeting the threshold, so it never needs that fallback. --rules selects the previous compact grammar alone. Quod and human approval remain mandatory for execution.

## Measured limits

The [first run](tree_before.json) missed singular link count and a question ending in "can you see?". Two bounded wording rewrites addressed these. The [updated results](tree_results.json) include 36 supported reads and 30 unsupported requests across three synthetic development sets. Both the tree and the explicit keyword baseline matched all 66. The keyword baseline uses the same wording rewrites and host checks. There is no demonstrated accuracy advantage for training in this small vocabulary. The tests include examples used to improve the implementation, so these are regression results.

Warm Linux CPU timings for the saved run used 1,200 routes over the 24 examples in [the newest set](tree_cases.json). Tree routing took 14.14 microseconds median and 18.81 at p95. The keyword baseline took 13.80 and 19.48. The three trees fit in 2,233 bytes and trained on 68 authored examples in 0.44 ms median across 30 fits, excluding file I/O. A separate 300-read benchmark uses the small local sample and a synthetic grant. It includes parsing, routing, two freshness checks, Blood Wasm execution and event creation. It excludes startup, terminal interaction, human wait, persistent queue and model inference. These are warm measurements on the lab machine, not phone or end-user latency.
