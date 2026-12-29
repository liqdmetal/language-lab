# FleetMail routing and delivery replay

Fleet task lorca-gleam-001. CPU only, 2026-12-28 Mountain time.

The input comes from 2,030 already delivered Chef messages and the eleven
priority lanes then in use. The exporter reads only cur. It substitutes sequential
IDs and masks text except for routing terms, preserving word boundaries and
approximate lengths. It records the first matching lane on the original text.
326 messages matched multiple lanes and 607 fell through to the default.
The rig-side Python checker verified the masked decisions before timing.
The corpus contains 1,902,256 bytes of projected JSON. It excludes references
and other metadata. No live mailbox writes, network dispatch or agent calls.

## Measurements

Median milliseconds per batch. Each cell is routing / first delivery / repeat read.
Routing includes JSON decoding from memory. First delivery reads new, parses,
moves each file into cur and classifies it. Repeat reads use the same IDs
after delivery. Setup, file generation, VM startup, ID selection, partitioning,
driver IPC and final checks are outside the timers. These are warm-cache tests.

| CPU | Implementation | 32 messages | 2,030 messages |
|---|---|---:|---:|
| 9800X3D | Python | 2.519 / 3.733 / 3.062 | 162.155 / 243.687 / 228.599 |
| 9800X3D | Python prefilter | 0.378 / 1.478 / 1.180 | 21.630 / 80.483 / 65.120 |
| 9800X3D | Gleam 1 | 0.254 / 1.693 / 1.185 | 11.099 / 60.833 / 33.938 |
| 9800X3D | Gleam 4 | 0.255 / 1.688 / 1.194 | 7.333 / 57.389 / 27.688 |
| 5900X | Python | 3.361 / 6.266 / 5.156 | 216.102 / 415.744 / 335.880 |
| 5900X | Python prefilter | 0.403 / 3.578 / 2.494 | 25.776 / 231.620 / 156.186 |
| 5900X | Gleam 1 | 0.259 / 1.772 / 0.821 | 14.195 / 116.161 / 50.385 |
| 5900X | Gleam 4 | 0.271 / 1.363 / 0.612 | 4.515 / 89.731 / 38.377 |

The Python variants use Lorca 71fe682's actual fleet_mcp.read_message on
a temporary FLEET_HOME and a benchmark implementation of documented routing.
The prefilter skips regex calls when all literal alternatives are absent.
Gleam spawns one or four workers per batch and implements priority dispatch.
OTP helpers supply JSON, regex and file operations. The algorithms use different
regex engines and file APIs. These are implementation comparisons, not language
speed ratios or end-to-end production measurements.

On both machines the four-worker median beat the prefilter for a full backlog
(7/8 paired rounds on 9800X3D, 8/8 on 5900X). On 9800X3D it won only 20/40
small batches, with a 183 ms worst full-batch time. Do not infer a tail latency
guarantee. Concurrent attempts on the same ID, Unicode behavior, corrupt files,
durable acknowledgements and network transport are outside this test.

## Reproduce

Use the parent BEAM setup in an isolated rig workspace. Copy the Lorca
fleet_mcp.py module here. Pipe export.ps1 output from the authorized source
into replay.jsonl on the rig. Keep the export private. Inspect any changed
routing rules before exporting. Re-exporting a growing mailbox changes the sample.

With OTP on PATH and the parent Gleam project built, run bash build.sh then
taskset -c 2-5 python3 run.py using Python 3.12. Use the same ebin and input
for both rigs. Each runs one warm-up per size, 40 randomized contiguous small
batches and eight full passes in shuffled variant order. Every phase checks
the ID-to-lane map and disk phases verify the delivered file set. Timings and
hashes are in the numbered JSON files. Run python3 verify.py to check both.

## Read-only shadow

Compile shadow.erl into ebin alongside the existing dispatcher and spool on
the rig. Pass the remote fleet directory and an aggregate log outside Git to
shadow.ps1 via -Remote and -Log. The Windows relay runs at Idle, defaults to
120 minutes and samples every 30 seconds. It masks pending Chef mail and
recent arrivals already in cur, deduplicating by filename in memory. Only
masked fields, sequential IDs, routing patterns and expected lane numbers
travel over SSH. The rig starts a fresh BEAM for each nonempty batch.
dispatch_ns excludes masking, SSH and startup. A failed poll is logged.
This samples rule agreement. It cannot prove delivery, latency or completeness
for messages that disappear between polls. The relay never moves or replies
to mail. Stop it by ending the relay process or let the time limit expire.
