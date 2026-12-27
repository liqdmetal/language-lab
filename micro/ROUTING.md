# Select an expert from one request

The CLI now uses the [compact grammar](COMPACT.md) before this router. The evaluation below records the original baseline.

The [review CLI](REVIEW.md) takes one snapshot per supplied domain. The host controls the available files and range. The model receives only the request and expert instructions. Use the selected snapshot alone when resuming a queued action.

```sh
python3 -m micro.observe sheet sheet/sample.csv > rows.json
node micro/test_observe.mjs > browser.json
python3 -m micro.ask rows.json --also browser.json --rules
python3 -m micro.ask rows.json --also browser.json --model "$MODEL" --queue review.sqlite
```

1. Reject known write verbs and ask for clarification on recognized filters, mixed intents and ambiguous sources. These English heuristics cannot detect every unsupported instruction.
2. Pick one supplied domain from the words in the request. Missing observations and invalid ranges stop before inference. Use --first and --count for a selection.
3. Exact commands work offline without a model. Try sum, total, mean, average, count links, count buttons, count enabled controls or count disabled controls. For other supported wording the CLI loads one model and checks the returned label against the operation cue. --rules asks for clarification instead. No automatic model escalation.
4. Only a matching typed action can go to review. Quod validates its bounds and allowed operation. The host requires explicit approval. Review the full selection before approving because the model cannot inspect or filter snapshot contents.

## Development evaluation

Run after the [core build](README.md) with the same local Qwen3.5-0.8B Q8 model as the core trial.

```sh
python3 -m micro.evaluate "$MODEL" --cases micro/routing_cases.json
```

The [24 cases](routing_cases.json) are authored development examples. The [saved report](routing_results.json) compares the raw expert given the correct domain, the exact-command path, and the router given all three observations. It scores proposals before authorization. It performs no grants or execution. The runner keeps one model loaded to collect baseline and routed outputs. The calls field counts routed requests to the model alone. It excludes the 24 raw baseline calls.

Six exact commands needed no inference. Six paraphrases produced matching suggestions. All twelve unsupported examples stopped. The raw expert suggested a read for eleven unsupported examples. This does not establish general accuracy or prove that inference beats a broader ruleset. The next comparison needs independently authored, unseen examples.
