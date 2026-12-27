# Pixel steering scorecard

## Version 0.46 on Pixel 9 Pro

Run SteeringBench with **local** to compare the previous escalation gate and the new local offer on 28 developer-selected phrases. All 28 previously qualified for Dory with the expert enabled. The test checks eligibility without starting 28 model processes. All 28 now produced a local offer with no automatic escalation. Each ran 20 times with an unrelated prior selection. All 560 runs required new data, showed a preview and returned the expected result after approval. Median time through Shell.submitLocal to the offer was 2012 microseconds and p95 was 3713 microseconds. This excludes Android rendering, input, speech and the calculation. The test also checks cancellation, expiry, explicit escalation with simulated labels and 12 unsupported requests. The six operation families were already known to the gate. These measurements do not estimate savings on everyday traffic or general language comprehension.

Run **production** with the 252 rows assembled in build.sh to exercise the new path on the previous steering suite. It retained 107 direct completions, nine restatements, two clarifications, two misses and 132 stops. None of those rows needed the new fallback. The separate 28 examples measure its coverage.

For the explicit handoff run **second LIB_DIR MODEL_AND_CACHE_DIR** with the optional ARM64 build. A live Dory CPU call for the word tally cue took 6271 ms. The harness simulated opt-in and acceptance, checked the result and verified that a lesson was available only after Run. In the Pixel UI with Dory disabled, asking for a second opinion preserved Use, fresh input, review and the correct word count. The enabled handoff was exercised in the harness, outside the UI.

Standard APK 233942 bytes, optional APK 2806379 bytes. Compressed DEX grew by 398 bytes from version 0.45. The model is separate.

## Version 0.45 on Pixel 9 Pro

Use **reads** with SteeringBench for simulated labels or **reads LIB_DIR MODEL_AND_CACHE_DIR** to invoke the CPU runner. Append **WORD**, **DAY** or **COST** to the live command to run one pair of lessons in isolation. The live test uses the installed ARM64 runner and a verified Dory 2.0 4B Q4_K_M model. The initial full-request prompt stopped on "what is the word tally for my memo". The final implementation sends just the matched phrase ("word tally") and checks the returned label against the original request. The prompt includes examples of operation vocabulary. The closed grammar already identifies the action, so this measures teacher agreement and rule reuse. It does not show a benefit over a grammar alone.

Two consecutive six-call attempts against the final prompt timed out at the existing 35-second cutoff on calls six and four respectively. A separate weekday attempt timed out on its first call. Shorter trial prompts rejected valid phrases and were discarded. A timeout stops teaching and offers no rule. The CLI harness fails the test on timeout. The app handles the error by offering a rephrase or shortcut.

With separate runs for each task, Dory returned Count words in 6991 and 6992 ms and Category totals in 6877 ms for both examples. The weekday retry returned Weekdays in 6477 and 6485 ms. All 240 local replays across the three successful sessions passed. Each successful pair was followed by 80 local replays. These are selected successful sessions and should not be used to estimate 4B reliability.

The combined simulated-label Pixel test passed all 240 replays with median 1605 microseconds and p95 4144 microseconds. Existing suites completed 118 of 120 positive requests and stopped all 132 negative requests.

The harness simulated Teach and Expand approvals in temporary maps. It used four developer-written variants per action, two reusing taught phrases with new objects and two using expanded wording. All 12 were misses eligible for escalation before teaching. Each ran 20 times starting from an unrelated prior selection. Timing covers Shell.submit through the proposed action, excluding UI, preference loading, data entry and execution. Each replay also checked fresh input, review and the computed result. Repeats test consistency on fixed inputs. There was no blind evaluation or training of neural weights.

Negative cases cover mismatched teacher labels, filters, appended commands, calendar edits, payment requests, conflicting shortcuts and revocation before execution. The Pixel UI refused **expand pattern weekdays** with insufficient evidence. Successful approval dialogs and persistence were not tested end to end.

Standard debug APK 233942 bytes, optional APK 2802283 bytes. Both remained the same packaged size as 0.44. Compressed DEX grew from 223102 to 224349 bytes and the raw ARM64 runner grew from 6138592 to 6139168 bytes. Model weights are separate.

## Version 0.44 on Pixel 9 Pro

Run SteeringBench with **multi** for simulated teacher labels or **multi LIB_DIR MODEL_AND_CACHE_DIR** for the live CPU runner. The Pixel test used six actual Dory decisions, two different operation words per action. The harness simulated the separate Teach and Expand approvals with temporary maps. The Android command was also checked with missing evidence. The successful dialog and persistence path was not exercised on the device.

The eight developer-selected variants comprised three Sum requests, three Maximum requests and two arithmetic mean variants. Six were eligible for Dory without expansion. The two arithmetic variants were previously unsupported. Each variant was tested 20 times with fresh shell state and an unrelated prior selection. All 160 replays proposed the expected action locally and returned the correct answer after simulated approval. Median local suggestion latency was 2065 microseconds, p95 6791 microseconds. Timing excludes the teacher, input, review and execution. These repetitions measure consistency on eight requests, not accuracy on unseen language.

Checks also cover duplicate evidence, no approval, revoked supporting words during review, a revoked expansion before acceptance, corrupt or conflicting examples, disabled routing, unrelated domains and unsupported modifiers. The earlier suites retained 118/120 completions and 132/132 stops. Standard debug APK 233942 bytes, optional runner APK 2802283 bytes.

## Version 0.43 on Pixel 9 Pro

Use **distill** for host checks with simulated teacher labels or **distill LIB_DIR MODEL_AND_CACHE_DIR** for the verified Dory CPU runner on Android. Both use temporary maps to simulate a user enabling routing and pressing Teach. Android preference writes and the confirmation dialog were not exercised. The device settings were left unchanged.

The live teacher proposed Sum in 5253 ms, Maximum in 5356 ms and Average in 5564 ms. All three requests were reviewed and executed in the harness. Six different developer-written requests qualified for escalation without those rules. With the rules, all six produced correct results using fresh data and no model call. Over 20 repetitions each, median local time to offer the suggestion was 2238 microseconds, p95 5816 microseconds. These timings exclude speech, user approval and calculation. The teacher times include subprocess startup. This small synthetic set measures reuse of the same operation word across changed requests.

Checks cover disabled routing, cancellation, mismatched labels, expiry, forgetting during review, conflicting shortcuts, corrupt actions, no self-training, and 12 additional Freebuff scope probes. The original suites retained 118/120 completions and 132/132 stops. Standard debug APK 233942 bytes, optional runner APK 2802283 bytes.

## Version 0.42 on Pixel 9 Pro

Text, date and spending training grew from 72 to 196 rows including negatives. The six domain margins in order are 16, 16, 16, 16, 17 and 30. Distinct qualifying keys were 9, 13, 13, 34, 21 and 10. The grouped folds ignore single-content-word keys. The 258 correct strong predictions are repeated calibration observations used to choose thresholds. They do not measure independent accuracy. Compressed weights grew from 5985 to 6797 bytes. Standard and optional debug APK sizes remained 229846 and 2798187 bytes.

* On [focus42](focus42.tsv) the previous host build completed 15/22 with 4 direct routes. The final host and Pixel builds completed 22/22 with 8 direct and 14 explicit restatements. Both stopped all 18 negatives. Four supported requests have token sets shared with training. These are developer-written regression cases.
* On [transfer42](transfer42.tsv), which excludes training token sets, the first Pixel pass completed 9/12 and stopped 11/12. A repeated-word request elicited an unwanted suggestion. After a scope guard and date grammar updates the final run completed 11/12 (5 direct) and stopped all 12. The remaining miss was "spot matching payments each month". This set now informs development too.
* On the existing suites 118/120 completed, including 107 direct, 9 restatements and 2 choices. All 132 negatives stopped. Warm first-turn median was 640 microseconds and p95 1926 microseconds over 2400 samples, excluding speech and model startup.

Use **base focus42** or **base transfer42** with the matching TSV on stdin. The standard host build also runs **tests/runner.py** with a stub subprocess and sparse model length fixture. For live testing run **confidence LIB_DIR MODEL_AND_CACHE_DIR repeat** using the verified Dory model described below. Each round alternates Sum and Maximum, checks the result after simulated review and tests that explicit cancellation prevents further launches.

The final Pixel run completed all four sequential calls in 5167, 5273, 5263 and 5366 ms, then correctly rejected a restart after cancellation. This tests two distinct queries, not long-duration reliability.

The earlier exit 137 was preceded by an uncaught InterruptedException at LocalExpert.run line 56 in both Android crash records. Cleanup previously called cancel even after success, so the next call on the same job failed before launching a second native process. This was a job reuse failure in the harness. The Android activity already creates one job per escalation.

## Version 0.41 on Pixel 9 Pro

Run **python -m micro.android.calibrate** from the repository root. The grouped folds produced 112 correct strong votes from 46 distinct feature sets and 305 correct weak votes out of 356. Repeated folds share examples and the cutoff was selected on these same predictions. These figures describe threshold selection only. Strong support by mode was 13 numbers, 15 web, 16 phone, 0 text, 2 dates and 0 spending. The five-pattern floor is a conservative design choice. Calibration simulates the integer voters, excluding application grammar and permissions.

The existing synthetic benchmark completed 118 of 120 supported requests in 367 submissions. Of these, 105 went directly to input, 2 needed a choice and 11 needed explicit restatement. All 132 unsupported requests stopped. The inline variant went directly to review for 105 supported requests. Several wording rules were adjusted against these suites. Warm first-turn median was 622 microseconds, p95 1774 microseconds across 2400 samples. This excludes speech, UI and model startup. Standard debug APK 229846 bytes, optional runner APK 2798187 bytes.

Run SteeringBench with **confidence** for a separate 21-case routing check. Three direct, three choice, one restatement, two simulated expert and twelve stop cases passed. For a live CPU test use **confidence LIB_DIR MODEL_AND_CACHE_DIR Sum** and repeat in a fresh process with **Maximum**. The directory must contain the verified Dory Q4_K_M as dory.gguf. Each test checks agreement, fresh input, simulated approval and the computed result.

The live Pixel runs took 5257 ms for Sum and 5061 ms for Maximum. A single harness process attempting both was killed twice during the second call (exit 137 observed). The cause is unresolved. Separate invocations succeeded. This verifies the two routes individually and does not establish sustained model reliability or Android activity lifecycle behavior.

## Version 0.40 on Pixel 9 Pro

Pass **clarify** as the only SteeringBench argument to run the clarification suite without stdin. Eight developer-written phrases, two answers each and three ways to supply data yielded 48 correct runs. The checks include invalid replies, stale and replaced data, cancellation, backgrounding, clock rollback and simulated explicit shortcut approval. The Android UI was exercised for a median calculation and a cancelled text question. Voice recognition and actual saving to Android preferences were not exercised.

On the four existing synthetic suites, 105 requests went to data entry directly, 11 required restating the command and two required a choice. Two missed. Successful tasks still took 367 submissions in total. The harness supplies the intended operation as the answer to each question. All 132 unsupported requests stopped, including the separate scope checks. The inline variant reached review immediately for 105 supported cases. First-turn median 689 microseconds and p95 2811 microseconds across 2400 warm samples exclude speech and UI. Standard debug APK 229846 bytes. Optional runner APK 2798187 bytes.

## Version 0.39 on Pixel 9 Pro

The four text suites guided changes to the grammar. These are regression results. They cannot estimate accuracy on unseen speech. A weak ensemble match can ask for fresh input when an independent whole-request grammar agrees. The trained weights are unchanged.

* 118/120 completed correctly in 367 submissions (3.11 per success), including 105 direct and 13 restatements. Two misses remained, for travel payment amounts and a deadline relative to today. The inline variant reached review directly on 105/120. All 132 unsupported requests stopped in both formats.
* First-turn warm median 711 microseconds, p95 2424 microseconds over 2400 samples, excluding speech and UI. Standard debug APK 225750 bytes. Optional runner APK 2794091 bytes.
* Run SteeringBench with the sole argument context and no input for a separate deterministic test. All 14 follow-ups passed with result checks after explicit approval. Each was also tested against nine invalid states. Eight out-of-scope phrases were tested against all six data types. These developer-written cases are separate from the 120 requests above.

## Version 0.38 on Pixel 9 Pro

On the same four synthetic suites, 106 of 120 supported tasks completed and 14 missed. All 120 unsupported requests and 12 additional scope checks stopped. The harness counts each user submission through Run on successful tasks only. It excludes retries after misses, speech recognition, UI latency and human delay.

* 0.37 required 417 turns (3.93 per success), reconstructed from 7 direct requests at three turns and 99 confirmations or restatements at four turns.
* 0.38 measured 349 turns (3.29 per success). 75 went straight to data entry and 31 required restatement. No separate yes was necessary. Median first-turn routing was 816 microseconds, p95 2634 microseconds over 2400 warm samples.
* A separate inline test appends a colon and the same fixture to each request. 75 of 120 reached review immediately and returned the correct result on Run. The other 45 deferred. All 132 negatives stopped. The build rejects any inline promotion of a weak or missed request.

Run the standard build for host checks. On device, concatenate steering.tsv, transfer36.tsv, ensemble_holdout.tsv, scope_rejections.tsv and novel37.tsv in that order for the base run. Append scope37.tsv for the inline run and pass inline as the sole SteeringBench argument.

## Version 0.37 on Pixel 9 Pro

The new [harness](SteeringBench.java) supplies fixed synthetic selections and checks the actual result after simulated approval against explicit expected values for 20 actions. Each supported request starts with a fresh Shell. A cooperative test user confirms only matching offers and explicitly repeats correct hints. These figures exclude speech, Android activity routing, user delay, and live data. They measure constrained tool use, not general reasoning.

| Supported completions | 0.36 | 0.37 |
| --- | ---: | ---: |
| Development | 37/42 | 38/42 |
| Transfer | 18/24 | 19/24 |
| Legacy | 24/30 | 27/30 |
| [Additional wording](novel37.tsv) | 11/24 | 22/24 |
| Total | 90/120 | 106/120 |
| Unsupported requests stopped | 119/120 | 120/120 |

The earlier three suites guided development. The last set was written by the same developer after fitting the concept voter. One unsupported request about rows with dates exposed an unwanted suggestion in both initial runs. The final version blocks the word ?with? in the learned ensemble and retains exact supported phrases in the separate grammar. All four sets are regression tests. No independent or representative sample is claimed.

Of 106 successes, 7 went directly to data entry, 68 needed confirmation and 31 needed restatement. Fourteen requests were missed. None escalated to 4B. The new fallback groups synonymous tokens, rejects unknown content and looks up a sorted concept key learned from existing training labels. Disagreements and explicitly ambiguous keys abstain. A leave-one-out check on training data chose a minimum of two supporting examples for a confirmation, with 44 qualifying held-out training predictions. A singleton can only prompt restatement. This threshold is not a probability estimate.

A separate [Freebuff challenge](scope37.tsv) initially stopped 11/12. The inline word counter treated a reference to a memo and notes as literal text. After adding a clarification for source references, all 12 stopped on the Pixel. Use **count words: my memo and my notes** to explicitly count those literal words. These 12 cases are excluded from the comparison above.

The combined 240-case run on the Pixel measured 0.866 ms median and 2.683 ms p95 for the warm first turn across 2,400 decisions. Three additional passes through the complete mixed suite took 854.531 ms for 318 successful reads, or 2.69 ms of batch wall time per success including stops, misses, fixtures and checks. This is not user-facing latency. The phone was AC powered, so energy per task was not measured. The 221,654-byte standard APK and 2,789,995-byte optional APK stayed the same size as 0.36. Compressed DEX grew from 209,232 to 211,145 bytes. The fixed suite delivered 47.8 successes per 100,000 standard APK bytes, up from 40.6. This ratio only compares these builds on this exact suite.

Use the reproduction commands below with mode **base** for both builds. Omit the second argument for comparisons. For the combined result concatenate steering.tsv, transfer36.tsv, ensemble_holdout.tsv, scope_rejections.tsv and novel37.tsv in that order. The build checks the four suites separately.

## Version 0.36 on Pixel 9 Pro

Measured on the same phone with the same test harness against the installed 0.35 and 0.36 APKs. Each case starts with a fresh Shell. Correct means a matching mode and preview title after supplying synthetic input and cooperating with clarifications. The benchmark does not cover speech, Android activity routing, personalized data or general reasoning.

| Suite | Supported previews 0.35 | Supported previews 0.36 | Unsupported stopped in both | 4B eligible 0.35 to 0.36 |
| --- | ---: | ---: | ---: | ---: |
| [Development](steering.tsv) | 18/42 | 37/42 | 30/30 | 5 to 0 |
| [Transfer](transfer36.tsv) | 8/24 | 18/24 | 24/24 | 3 to 0 |
| [Older holdout](ensemble_holdout.tsv) plus [scope checks](scope_rejections.tsv) | 24/30 | 24/30 | 42/42 | 0 to 0 |

The development set guided the grammar. The transfer set was written after freezing the rules by the same developer, with extra text and spending examples. It is not an independent sample. The build rejects exact training overlap and checks preview floors, stops and escalation counts on the first two suites. The older holdout remains a separate regression. No 4B model ran during these comparisons.

All 29 additional previews required confirmation. On the development set, 0.36 reached 7 directly, 25 after confirmation and 5 after restatement. On transfer it reached 15 after confirmation and 3 after restatement. Six transfer misses remain, including indirect wording about word count, repeats, spending and dates. Wrong or unwanted suggestions observed across the three suites were zero. This does not guarantee behavior on unseen requests.

| Warm first turn in milliseconds | 0.35 median / p95 | 0.36 median / p95 |
| --- | ---: | ---: |
| Development, 720 trials | 0.942 / 3.852 | 0.703 / 3.757 |
| Transfer, 480 trials | 0.920 / 3.881 | 0.965 / 3.249 |

The [new fallback](../Phrasing.java) matches whole phrases after the original router misses. Numeric offers retain the existing agreement check. The earlier shadow benchmark now has no additional matches on the development set. Both APK variants stayed the same size across versions (221,654 bytes standard and 2,789,995 bytes with the optional native runner). The compressed DEX entry grew 249 bytes from 208,983 to 209,232. Raw DEX shrank from 438,344 to 434,072 bytes. The 11,269 weight bytes are stored as 5,985 zlib bytes before Base64. This is a storage change, not a measured RAM reduction.

Use the reproduction steps below with **base check** for steering.tsv and **base transfer36** for transfer36.tsv. Omit the second argument when scoring earlier APKs without enforcing new thresholds. Run the same harness against both builds.

## Historical 0.35 baseline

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
