# Pixel 9 Pro model routing trial

Pocket Lab keeps its small local planner. Neither tested 4B model met the 200 ms warm target or consistently declined unsupported requests. This is a small disqualification test for a spreadsheet router. It does not measure general reasoning, field extraction or the quality of an entire agent.

## Setup

- [Qwen3.5-4B Q4_K_M](https://huggingface.co/unsloth/Qwen3.5-4B-GGUF/tree/e87f176479d0855a907a41277aca2f8ee7a09523) from Unsloth, 2,740,937,888 bytes. Verified SHA-256 `00fe7986ff5f6b463e62455821146049db6f9313603938a70800d1fb69ef11a4`.
- [NVIDIA Dory 2.0 4B architecture](https://huggingface.co/nvidia/NVIDIA-Nemotron-Labs-Dory2.0-4B-GGUF). The Pixel had a Q4_K_M conversion of 2,763,124,960 bytes. Its exact converter is unconfirmed. Verified SHA-256 `ba476fb88f856d329ce98786e26b6574b2c556864f9651132d46a0589b74272c`. NVIDIA publishes BF16. The [upstream instructions](https://huggingface.co/nvidia/NVIDIA-Nemotron-Labs-Dory2.0-4B-GGUF/blob/main/README.md) describe loop control.
- Both used the same existing Dory-capable Android llama-server 1.1.0-dev with CPU affinity mask f0, four threads, one slot, 1,024 token context and 32-token batches. The server SHA-256 is `f42ab25946ea396db8ba500b86f3eebfcc350812a4c9828ef836a9b47bdcc11b`. Model startup is timed separately. Each run uses a new local process, an ephemeral key and synthetic requests only. No model receives user data or permission to take an action.

## What the numbers mean

The prompt allows SUM, MEAN and MAX for a whole column, or NONE. Six requests require a calculation and six require abstention. A minimum request is deliberately out of scope here even though the app supports minimum. The first six cases match the earlier cold CLI probe, but prompt layout and runtime differ. The full set is diagnostic and was used to develop the new grammar.

| Model | Correct / 12 | Unwanted proposals | Warm median | Server peak RSS |
| --- | ---: | ---: | ---: | ---: |
| [Qwen3.5-4B](pixel-qwen35-4b.txt) | 10 | 1 | 1,386 ms | 5.53 GiB |
| [Dory, one loop](pixel-dory-1.txt) | 7 | 2 | 1,572 ms | 4.75 GiB |
| [Dory, two loops](pixel-dory-2.txt) | 9 | 1 | 3,796 ms | 4.79 GiB |

These runs disabled thinking. Qwen proposed MEAN for a forwarding request. Both Dory runs proposed SUM for a request excluding refunds. The two-loop run also had two delays over 16 seconds. Runs were sequential on one device with no control over thermal state or background load. No speed difference can be attributed to loop count alone.

A separate [one-loop thinking trial](pixel-dory-thinking.txt) requested a 32-token thinking budget while constraining the final label. No response passed the final label and stop checks. This is an unusable configuration for this protocol. It is excluded from the timing comparison and provides no evidence about unconstrained reasoning accuracy.

The median uses requests 2 through 12. Timing includes localhost transport, the shell client and its 40 ms polling interval. The server reported 46 or 47 cached tokens for each warm request. Peak RSS includes mapped weights and working memory. This is model latency, separate from the app's approval-to-pre-draw measurement.

## Reproduce

From a writable test folder on the Pixel, use the local server and model paths. The affinity mask assumes the Pixel 9 Pro core layout. The script uses a temporary authenticated loopback endpoint and stops its own process on exit.

```sh
sh warm_probe.sh "$SERVER" "$QWEN" > qwen.txt
sh warm_probe.sh "$SERVER" "$DORY" 1 > one.txt
sh warm_probe.sh "$SERVER" "$DORY" 2 > two.txt
sh warm_probe.sh "$SERVER" "$DORY" 1 32 > thinking.txt
```

From the Android tests folder on the build host, run `python3 score_probe.py pixel-*.txt` to check the recorded runs. After building the APK, compare the limited vocabulary against the planner with the following commands.

```sh
javac --release 8 -cp ../out/classes -d ../out/classes ProbeBaseline.java
sed -n 's/^[A-Z]*|//p' warm_probe.sh | java -cp ../out/classes lab.pocket.ProbeBaseline
```

Version 0.8 abstained on all twelve under that vocabulary restriction. Version 0.9 recognizes the six calculation prompts and abstains on the remaining six. It passes this regression set by construction. Use new independently labeled prompts before estimating real-world coverage. Any future optional model should be evaluated only on requests the local path cannot resolve, with scope, operation and approval checked separately.
