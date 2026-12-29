# CPU model selection

This comparison predates the [trained decision trees](TREE.md). Use micro.compare to reproduce the model experiment separately from the current CLI default.

Use `python3 -m micro.ask micro/sample.json --rules` for a local read with no model. Try "What is the average of the numbers?" and check the proposed range. With --model, the same whole-request grammar runs first. Only a recognized but unresolved request can reach the model. Unrecognized vocabulary triggers clarification. The output still requires validation and approval.

## Trial

The [original 24 examples](routing_cases.json) informed the grammar. They all resolved without inference in the [development run](compact_results.json). A [second set](transfer_cases.json) varies wording and includes requests for unsupported filters. Both sets were written during development. Neither is independent.

| Second set, same 18 requests | Correct proposals out of 12 | Unsupported stopped out of 6 | Model calls | Peak server RSS | Median warm call |
| --- | ---: | ---: | ---: | ---: | ---: |
| Compact grammar alone | 6 | 6 | 0 | No server | N/A |
| + SmolLM2 135M Q4_K_M | 8 | 6 | 6 | 430 MiB | 18 ms |
| + SmolLM2 360M Q4_K_M | 7 | 6 | 6 | 644 MiB | 45 ms |
| + Qwen3.5 0.8B Q8 | 11 | 6 | 6 | 1,345 MiB | 176 ms |

The [first attempt](transfer_before.json) let Qwen suggest four unwanted actions. The [updated run](transfer_results.json) adds a vocabulary check before inference. Qwen still missed the paraphrase asking what the numbers add up to. Clarify when unsure. Word membership cannot establish meaning. No model can authorize execution.

Choose rules alone for predictable phrasing. Prefer Qwen for broader wording when memory allows. Try 135M on constrained machines. Test on the actual device before setting a minimum. These are single runs on a Linux CPU using four threads. Peak memory is the server high-water mark over both passes, excluding Python. Median latency covers only the six local HTTP calls in the compact pass. Interactive startup is extra.

## Repeat

Build the [core](README.md) and supply local GGUFs in the order below. The reports include model hashes, startup time, counts and zero-based exception indices. The original pass uses the earlier router. The compact pass uses the current CLI path with the same loaded server. This measures proposals only.

```sh
python3 -m micro.compare "$SMALL" "$MEDIUM" "$MODEL" --cases micro/transfer_cases.json
python3 -m micro.compare "$SMALL" "$MEDIUM" "$MODEL"
```

The small and medium files are Q4_K_M from [SmolLM2 135M](https://huggingface.co/bartowski/SmolLM2-135M-Instruct-GGUF/tree/09816acd5d99df7be770d85ea30822623dab342c) and [SmolLM2 360M](https://huggingface.co/bartowski/SmolLM2-360M-Instruct-GGUF/tree/7be6f65f1db715fe5dc5a4634c0d459b4eed42ec). The larger model matches the original local trial. No weights are distributed.
