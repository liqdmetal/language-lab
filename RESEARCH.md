# Which language belongs in a small agent stack?

Research snapshot, 26 December 2026 in Denver. Measurements are local.
Project descriptions and issue reports are linked separately. None of these
tests establish a speed advantage, safe execution of arbitrary model output,
or sponsorship interest.

## Decision

Start with **Quod for a narrow spreadsheet policy** and **Edict for an
offline browser experiment**. Keep the existing host in charge of permissions
and execution. A small model proposes a typed action. The host rejects unknown
fields, booleans masquerading as integers, fractions and out-of-range values
before dispatch. A verified row-span predicate answers only whether a proposed
selection fits. It cannot decide who may edit a workbook.

For a first pilot, generate Python from the Quod predicate at build time and
run it alongside the existing rule on synthetic or redacted requests. Log
only disagreements and case IDs. Do not install a solver on the phone.
Require exact parity, rejection of invalid inputs and measured device costs
before letting the candidate affect execution. Keep a plain integer predicate
as the control. The benefit to demonstrate is catching changed behavior
before release.

## What we ran

[Recorded output](parity.json) comes from [parity.py](parity.py). The
original 100 pairs are a subset of 182 unique pairs with negative integers,
large values and values either side of the final valid row. This is a
separate experiment from the original unsigned matrix. The oracle uses
Python integer arithmetic. Each path matched every expected answer twice.

| Tool and version | Paths | Finding |
|---|---|---|
| [Quod 1.10.0](https://github.com/quod-lang/quodlang/releases/tag/v1.10.0) | Python, Rust | Both 182/182. Proved the original postcondition and rejected a deliberately broken boundary. C# generation succeeded but execution was not tested. |
| [Intent 0.4.0](https://github.com/lhaig/intent/tree/v0.4.0) | Rust, JavaScript | Both 182/182. Static verification was inconclusive for this function. Useful as a second implementation. |
| [Jac 0.40.4](https://github.com/jaseci-labs/jac/releases/tag/v0.40.4) | Source, sealed .jab | Both 182/182. First installation extracted a runtime cache of about 480 MB on this host. That is disk footprint, not RAM or a minimum deployment size. Keep on the desktop for now. |

### Why the mutation matters

We changed only the upper-bound rejection in temporary copies, from
`count > remaining` to `count >= remaining`. The broken version rejects
a valid span ending on the last row. Quod produced the witness
`first = 1048576, count = 1`. The intended row is valid, so rejecting it
would incorrectly block a user's last-row edit.

The contracts are different. Quod specifies the full predicate, whereas
Intent specifies only that the answer is zero or one. Those bounds alone
cannot catch this change. More importantly, in Intent 0.4.0 the
[verification call](https://github.com/lhaig/intent/blob/v0.4.0/internal/verify/verifier.go#L112-L119)
uses a [translator](https://github.com/lhaig/intent/blob/v0.4.0/internal/verify/smt.go#L13-L66)
that declares the result, assumes preconditions and negates the postcondition
without relating the result to this function's return statements. Both
versions reported two unverified clauses. That does not show a runtime bug.
The finding is specific to that release and code path.

[Jac issue 11134](https://github.com/jaseci-labs/jac/issues/11134) describes a
build failure for a different program. Our small CLI packaged successfully.
We did not reproduce the reporter's workload.

### Edict in an offline browser

[Edict 2.0.0](https://github.com/Sowiedu/Edict/releases/tag/v2.0.0) exposes
a JSON syntax tree and an effect checker. In Chrome 159.0.8154.113 with
network access disabled for the page, both shipped bundles accepted the
package's hello example, then rejected the same print call declared pure
with `effect_in_pure`. The full bundle also compiled and ran the original
as WebAssembly and printed the expected greeting. This used compileBrowser,
which skips Z3 contract proofs. No model, Android browser or action execution
was involved.

| Shipped file | Bytes | gzip level 6 bytes on this run |
|---|---:|---:|
| browser.bundle.js | 785,078 | 120,991 |
| browser-full.bundle.js | 2,234,231 | 510,109 |

These are individual files, excluding optional solver assets and startup
memory. For a micro-model, measure the tokens needed for a full syntax tree
against a compact action object before choosing a format. A promising design
is to let the host expand a compact action into a fixed template.

## Where else to invest

| Candidate | Evidence and decision |
|---|---|
| [Fire](https://github.com/justrach/firelang/issues/192) | Keep testing releases. Our [physical phone result](ARM64.md) is stronger evidence than an emulator alone. Retest the next tag before adopting it. |
| [Blood](https://github.com/anomalyco/blood) | Keep as a native baseline. Pin compiler and fixture outputs. The existing [release checks](https://github.com/liqdmetal/blood-probe) are reusable. |
| [Zero](https://github.com/vercel-labs/zerolang) | Existing 100 cases use its Wasm interpreter on C output. Keep that distinction visible. A direct Zero implementation remains open. |
| [BAML](https://github.com/BoundaryML/baml) | Evaluate typed model calls against strict parsing of malformed actions. Measure how often invalid proposals get accepted and how often a retry is required. |
| [Poly](https://github.com/cognitive-fab/poly) | Prototype a finite approval workflow with duplicate deliveries, retries and cancellation. Compare its replay ledger to a small host state machine. |
| [Promise](https://github.com/promise-language/promise) | Best new outreach experiment. Its [Zoo](https://github.com/promise-language/zoo) documents agent-built examples with prompts and recordings. Build a CSV range inspector and publish the failed iterations too. External acceptance is unconfirmed. |
| [Agent Design Language](https://github.com/agent-logic/agent-design-language) | Consider for workflow records. Runtime ownership is split across projects, so verify the complete offline path before adopting. |
| [Lumen](https://github.com/lumen-source/lumen/issues/93) | A useful test-reduction problem, but the last default-branch commit observed was in August. Check maintainer interest first. |
| [Anthropic Rattle](https://github.com/anthropics/rattle) | Original research release. The separate [Rattle Foundation project](https://github.com/rattle-foundation/rattle) accepts contributions. We ran [the range check](rattle/README.md) on its Preview 4 kit. |

BAML, Poly, Promise, ADL, Lumen and the original Anthropic Rattle were reviewed from public sources,
not executed. No grant or paid engagement was identified in this survey.

## Reproduce locally

Use trusted releases in an isolated environment. On Linux x86-64 put quod,
intentc, z3, rustc, node and jac on PATH along with Python 3.10+. The run
used the versions above, rustc 1.100.1, Z3 4.12.1 and Node 26.13.1 through
WSL. The Linux Jac binary SHA-256 was
`095f37d54a662f583ff22fe1f7f102dc03933cf1cea2fd702099cce3e124b448`.
Use a clean Jac runtime directory if measuring first-run disk usage.

```sh
python3 -m unittest
taskset -c 0-3 python3 parity.py > replay.json
diff -u parity.json replay.json
```

The script reports verification outcomes, including negative controls.
A zero exit alone is insufficient. Inspect the report or compare it with the
recorded one. For the browser check use a separate npm directory, local
Chrome and Playwright. Package installation requires network access.
The actual browser test disables page networking.

```sh
npm install --prefix ./scratch --ignore-scripts --no-audit --no-fund --no-save edict-lang@2.0.0
uv run --no-project --with playwright python edict_smoke.py ./scratch/node_modules/edict-lang
```
