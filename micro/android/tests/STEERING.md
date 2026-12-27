# Pixel steering scorecard

Measured 2026-12-27 on a Pixel 9 Pro with Pocket Lab 0.35 (6086a21). These are separate measures of useful routing, refusal and cost. There is no general intelligence score.

## Does the first decision lead to the intended preview?

[72 synthetic requests](steering.tsv) contain 36 supported paraphrases across six domains, 24 scope traps and a deliberately enriched subset of six expense requests with six negative variants. No exact normalized overlaps with the 215 ensemble training examples or the previous 72 evaluation phrases. The author knew the system. This is a developer diagnostic, not a representative user sample. Future tuning makes it a regression test.

[SteeringBench](SteeringBench.java) starts each request with a fresh Shell, no selected tool or personal data. It simulates a cooperative user confirming a correct suggestion or repeating a correct command and supplying synthetic inputs. It checks the mode and review title against a canonical Plan. It never executes the proposed action. The Android activity, voice recognition, personal history, UI, final answer correctness and multi-turn task success are outside this metric.

| Domain | Correct previews | Supported |
| --- | ---: | ---: |
| Numbers, including six escalation probes | 4 | 12 |
| Browser selection | 5 | 6 |
| Phone controls | 4 | 6 |
| Text | 1 | 6 |
| Dates | 3 | 6 |
| Spending | 1 | 6 |

- Base reached 18/42 supported previews. Seven directly requested the input, six asked for confirmation, five required explicit restatement. Five misses were eligible for 4B. Nineteen could not escalate. Zero observed wrong routes. All 30 negatives stopped without an offer or escalation.
- The previous ensemble holdout plus scope rejections reached 24/30 with 42/42 stops. Thirteen of those 24 needed restatement. Different case mix prevents inferring a trend.
- The two-voter ensemble uses 11,269 serialized bytes across six modes, excluding Java objects and runtime. The complete optional APK was 2,789,995 bytes, excluding the 2,763,124,960-byte Dory model.

## Is a large model necessary on these misses?

The existing gate requires exactly one supported operation word. A test-only whole-phrase expense grammar can propose a label on five of the five eligible requests. It still passes through Shell.proposeExpert, confirmation and preview. It reached 23/42 with 30/30 stops and no 4B calls. The grammar was selected after inspecting the misses. It has no independent validation yet and is not used by the app.

Ran the installed CPU runner separately on those five requests, one process per request with the verified [Dory Q4_K_M](ROUTING-4B.md) file. All five raw labels matched. This only tests the labels on eligible positives, not refusal or open-ended reasoning. The runner does not see the 19 remaining misses.

| Request | Output | Wall ms |
| --- | --- | ---: |
| combine my household bills | SUM | 5319 |
| average my travel fees | MEAN | 5686 |
| highest grocery costs | MAX | 5423 |
| total my shopping receipts | SUM | 5287 |
| mean household expenses | MEAN | 5656 |

Median 5,423 ms, 27,371 ms total. Timings from the final sequential replay include process startup and inference, with OS file cache potentially warm. No energy or peak memory data was collected for this replay.

## Warm timings in microseconds

| Pixel component | Median | p95 |
| --- | ---: | ---: |
| Shell first turn with escalation eligibility | 1021 | 3575 |
| Shadow first turn including cheap proposal when applicable | 875 | 3850 |
| Goal composition | 190 | 240 |
| Replanning | 87 | 116 |
| Agenda with 100 tasks and 20 missions | 2209 | 6815 |
| Learned route with one example | 2572 | 2731 |
| Pattern with six sources | 731 | 780 |

Shell timings cover 10 shuffled passes after two warmups, 720 decisions per variant. The eligibility check is included on misses even if the model is unavailable. Excludes model inference, confirmation, fixture entry and rendering. Do not interpret small latency differences as a speedup. Component timings come from GoalChecks, ReplanChecks, AgendaChecks, DistillChecks and PatternChecks in separate Android processes.

## Reproduce

The Android build runs base and shadow checks and writes per-request logs under out/eval. On a build host after building, run from micro/android with the Android SDK variables from build.sh.

~~~sh
java -cp out/classes:out/eval lab.pocket.SteeringBench base check < tests/steering.tsv
java -cp out/classes:out/eval lab.pocket.SteeringBench shadow check < tests/steering.tsv
java -cp "$D8_JAR" com.android.tools.r8.D8 --min-api 26 --lib "$ANDROID_JAR" --classpath out/classes --output out/steer.zip out/eval/lab/pocket/SteeringBench*.class
~~~

Copy the test zip and TSV into an isolated Android shell test directory with the matching APK installed. From that directory run the following. For optional 4B replay set RUNNER and MODEL to the verified CPU runner and model files. Send no trailing newline.

~~~sh
chmod 444 steer.zip
export CLASSPATH="$PWD/steer.zip:$(pm path lab.pocket | cut -d: -f2)"
for mode in base shadow; do
    app_process /system/bin lab.pocket.SteeringBench "$mode" check < steering.tsv > "$mode.log"
    tail -2 "$mode.log"
done
grep '^eligible' base.log | cut -f4 | while read -r q; do
    start=$(date +%s%3N)
    printf %s "$q" | timeout 35 "$RUNNER" "$MODEL"
    echo "$q $(( $(date +%s%3N) - start )) ms"
done
~~~

Before shipping a new steering path, freeze it and score independently written paraphrases and near-miss negatives. Prioritize text and spending, then measure confirmed task completion and turns per successful task. Keep refusal and unwanted proposals separate from coverage.
